package io.github.ew2266.battlemap.client.tactical;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.client.hud.ActionBarHud;
import io.github.ew2266.battlemap.server.action.ActionKind;
import io.github.ew2266.battlemap.server.action.LeapAction;
import io.github.ew2266.battlemap.server.action.SyncedActions;
import io.github.ew2266.battlemap.server.action.UseActionPayload;
import io.github.ew2266.battlemap.rules.path.Cell;
import io.github.ew2266.battlemap.rules.path.PathFinder;
import io.github.ew2266.battlemap.rules.path.PathResult;
import io.github.ew2266.battlemap.server.movement.SyncedMovementState;
import io.github.ew2266.battlemap.server.sync.SyncedTurnState;
import io.github.ew2266.battlemap.client.movement.Floating;
import io.github.ew2266.battlemap.tactical.LevelGridWorld;
import io.github.ew2266.battlemap.tactical.TacticalBlocks;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;

/**
 * Tactical clicks and click-to-move. Left click: walk to the hovered cell, or attack / use the hovered entity / block
 * (walking into reach first). Right click or any WASD key cancels a walk. Steering happens in
 * {@link MovementInputUpdateEvent} at HIGH priority, so the movement gate (client.movement, NORMAL) clamps after it.
 * The server stays authoritative: attacks are bar actions, block use goes through vanilla's MultiPlayerGameMode packets.
 */
@EventBusSubscriber(modid = BattleMapMod.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class TacticalInteraction implements TacticalState.ClickListener {
    static final TacticalInteraction INSTANCE = new TacticalInteraction();

    /** Waypoint reached when the feet are this close (horizontally) to its centre; tighter on the last one. */
    private static final double WAYPOINT_RADIUS = 0.4;
    private static final double GOAL_RADIUS = 0.3;
    /** Jump towards a higher cell once this close to it (horizontally). */
    private static final double JUMP_DISTANCE = 1.3;
    /** Hop once this close to the landing cell's centre: a quarter block before the edge of the hole. */
    private static final double HOP_TAKEOFF = 1.75;
    /** Give up when the player moved less than this within {@link #STUCK_TICKS}. */
    private static final double STUCK_MOVE = 0.15;
    private static final int STUCK_TICKS = 20;

    private static List<Cell> path;
    private static int index;
    private static LivingEntity pendingAttack;
    private static BlockHitResult pendingUse;
    private static Vec3 progressPos;
    private static int ticksWithoutProgress;

    private TacticalInteraction() { }

    // ---- clicks -----------------------------------------------------------------------------------------------

    @Override
    public void leftClick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.gameMode == null) return;
        // HUD first: the cursor is over a hotbar slot or an action bar button (no walking is cancelled by these).
        double[] mouse = ActionBarHud.mouseGui(mc);
        if (mouse != null) {
            int slot = ActionBarHud.hotbarSlotAt(mouse[0], mouse[1]);
            if (slot >= 0) {
                selectHotbarSlot(player, slot);
                return;
            }
            int button = ActionBarHud.buttonAt(mouse[0], mouse[1]);
            if (button >= 0) {
                ActionSelection.pick(button);
                return;
            }
            if (ActionBarHud.overPanel(mouse[0], mouse[1])) return;
        }
        stop();
        if (SyncedTurnState.inCombat() && !SyncedTurnState.current().myTurn()) {
            message(player, "message.ewbattlemap.tactical.not_your_turn", "Not your turn");
            return;
        }
        HoverTarget target = TacticalHover.resolveNow(mc);
        ActionSelection.Selected selected = ActionSelection.selected();
        if (selected != null) {
            targetClick(mc, player, selected, target);
            return;
        }
        if (target == null) return;
        switch (target.kind()) {
            case ENTITY -> entityClick(mc, player, target);
            case BLOCK -> {
                if (target.inReach()) use(mc, player, target.blockHit());
                else if (target.path() != null && fitsThisTurn(target.path())) start(target.path(), null, target.blockHit());
                else if (target.path() != null) message(player, "message.ewbattlemap.tactical.not_this_turn", "Can't reach this turn");
                else message(player, "message.ewbattlemap.tactical.no_path", "Can't get there");
            }
            case CELL -> {
                if (target.path() == null) message(player, "message.ewbattlemap.tactical.no_path", "Can't get there");
                else if (target.path().cells().size() > 1) start(target.path(), null, null);
            }
        }
    }

    /** Walk into reach and attack (or attack at once): today's click-a-mob path, also ATTACK from the bar. */
    private static void entityClick(Minecraft mc, LocalPlayer player, HoverTarget target) {
        if (target.inReach()) attack(mc, player, target.entity());
        else if (target.path() != null && fitsThisTurn(target.path())) start(target.path(), target.entity(), null);
        else if (target.path() != null) message(player, "message.ewbattlemap.tactical.not_this_turn", "Can't reach this turn");
        else message(player, "message.ewbattlemap.tactical.no_path", "Can't get there");
    }

    /**
     * A left click while a bar action waits for its target. ATTACK walks into reach first (plan
     * decision 1); the others send {@link UseActionPayload} with the creature (or, if it takes one, the block
     * under the cursor). The server checks range, line of sight, hands and cost again.
     */
    private static void targetClick(Minecraft mc, LocalPlayer player, ActionSelection.Selected selected, HoverTarget target) {
        if (selected.takesCreature() && target != null && target.kind() == HoverTarget.Kind.ENTITY) {
            ActionSelection.cancel();
            if (selected.kind() == ActionKind.ATTACK) {
                entityClick(mc, player, target);
            } else {
                face(player, target.entity().getBoundingBox().getCenter());
                ActionSelection.send(selected.kind(), selected.offHand(), target.entity().getId(), Optional.empty());
            }
            TacticalHover.invalidate();
            return;
        }
        if (selected.takesCell()) {
            BlockPos cell = TacticalHover.landingCell(mc);
            if (cell == null) return;
            LeapAction.Plan plan = LeapAction.plan(mc.level, player, cell, ActionSelection.jumpRange());
            if (!plan.ok()) { // keep choosing
                player.displayClientMessage(plan.failure(), true);
                return;
            }
            ActionSelection.cancel();
            ActionSelection.send(selected.kind(), false, UseActionPayload.NO_ENTITY, Optional.of(cell));
            TacticalHover.invalidate();
            return;
        }
        if (selected.takesBlock()) {
            BlockPos pos = TacticalHover.blockUnderCursor(mc);
            if (pos != null) {
                ActionSelection.cancel();
                face(player, Vec3.atCenterOf(pos));
                ActionSelection.send(selected.kind(), selected.offHand(), UseActionPayload.NO_ENTITY, Optional.of(pos));
                return;
            }
            player.displayClientMessage(Component.translatable(selected.takesCreature()
                ? "ewbattlemap.actionbar.pick_target" : "ewbattlemap.actionbar.pick_block"), true);
            return;
        }
        player.displayClientMessage(Component.translatable("ewbattlemap.actionbar.pick_creature"), true);
    }

    /**
     * Clicking a hotbar slot swaps the held item (plan decision 2; free, user decision). Same as the vanilla hotbar
     * keys (Minecraft.handleKeybinds, Minecraft.java L1956-1959): only {@code selected} changes;
     * MultiPlayerGameMode.tick (L278-279) sends ServerboundSetCarriedItemPacket through ensureHasSentCarriedItem
     * (L292-297). Sending the packet by hand would leave its carriedIndex stale and send twice.
     */
    private static void selectHotbarSlot(LocalPlayer player, int slot) {
        if (player.isSpectator() || slot < 0 || slot >= 9) return;
        player.getInventory().selected = slot;
    }

    /** In combat, walking to attack/use must fit the movement left this turn (user decision 2026-12-16). */
    private static boolean fitsThisTurn(PathResult path) {
        return path.cost() <= TacticalHover.budget() + 1.0E-6;
    }

    @Override
    public void rightClick() {
        stop();
        ActionSelection.cancel();
    }

    // ---- path following ---------------------------------------------------------------------------------------

    private static void start(PathResult result, LivingEntity attack, BlockHitResult use) {
        if (SyncedMovementState.isLocked()) return;
        path = result.cells();
        index = 1;
        pendingAttack = attack;
        pendingUse = use;
        progressPos = null;
        ticksWithoutProgress = 0;
        TacticalState.followingPath = true;
        if (path.size() <= 1) arrive();
    }

    /** Stop walking and forget any pending attack/use. */
    static void stop() {
        path = null;
        pendingAttack = null;
        pendingUse = null;
        progressPos = null;
        TacticalState.followingPath = false;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onMovementInput(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) return;
        Input input = event.getInput();
        boolean deep = Floating.inDeepWater(player);
        // The jump key is an action key in this view: stay afloat without it.
        if (deep && TacticalState.cameraActive && !input.shiftKeyDown) input.jumping = true;
        if (SyncedActions.of(player.getId()) != null) { // stand still during a bar action
            stop();
            zero(input);
            input.jumping = deep;
            return;
        }
        if (path == null) return;
        // KeyboardInput.tick (run just before this event) sets up/down/left/right from the movement keys.
        if (input.up || input.down || input.left || input.right) {
            stop();
            return;
        }
        if (SyncedMovementState.isLocked()
            || (SyncedMovementState.isInTurn() && SyncedMovementState.predictedRemaining() <= 0)) {
            stop();
            return;
        }
        int feetY = LevelGridWorld.feetCellY(player.getY());
        Cell next = path.get(index);
        double dx = next.x() + 0.5 - player.getX();
        double dz = next.z() + 0.5 - player.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        boolean last = index == path.size() - 1;
        while (dist < (last || besideHop() ? GOAL_RADIUS : WAYPOINT_RADIUS) && feetY >= next.y()
            && (player.onGround() || !hopping())) {
            index++;
            if (index >= path.size()) {
                zero(input);
                arrive();
                return;
            }
            next = path.get(index);
            dx = next.x() + 0.5 - player.getX();
            dz = next.z() + 0.5 - player.getZ();
            dist = Math.sqrt(dx * dx + dz * dz);
            last = index == path.size() - 1;
        }
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        input.leftImpulse = 0;
        input.forwardImpulse = last ? (float) Mth.clamp(dist * 2.0, 0.3, 1.0) : 1.0F;
        input.shiftKeyDown = false;
        input.jumping = deep || next.y() > feetY && (player.isInWater() || player.onGround()) && dist < JUMP_DISTANCE;
        if (hopping()) hop(player, input, dx, dz, dist);
    }

    /** Walking onto {@code path[index]} is a hop over a hole. */
    private static boolean hopping() {
        return index > 0 && PathFinder.isHop(path.get(index - 1), path.get(index));
    }

    /** The next or the current step is a hop: line up properly first, land properly after. */
    private static boolean besideHop() {
        return hopping() || (index + 1 < path.size() && PathFinder.isHop(path.get(index), path.get(index + 1)));
    }

    /** Runs up to the edge and jumps; in the air steers so the player comes down on the landing cell. */
    private static void hop(LocalPlayer player, Input input, double dx, double dz, double dist) {
        if (player.onGround()) {
            input.forwardImpulse = 1.0F;
            // The hole ends 0.5 before the landing cell's centre and starts 1.5 before it.
            boolean atEdge = dist > 1.0 && dist <= HOP_TAKEOFF;
            if (dist > 1.0 && SyncedMovementState.isInTurn()
                && SyncedMovementState.predictedRemaining() < dist + SyncedMovementState.jumpCost() - 0.3) {
                zero(input); // not enough movement to get across: stay on this side
                stop();
                return;
            }
            if (atEdge) input.jumping = true;
            return;
        }
        if (dist < 1.0E-3) return;
        Vec3 v = player.getDeltaMovement();
        double towards = (v.x * dx + v.z * dz) / dist; // blocks per tick
        input.forwardImpulse = (float) Mth.clamp((dist - towards * 4) * 3, -1.0, 1.0);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (TacticalState.clickListener != INSTANCE) TacticalState.clickListener = INSTANCE;
        if (path == null) {
            if (TacticalState.followingPath) TacticalState.followingPath = false;
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (!TacticalState.cameraActive || player == null || mc.level == null || mc.screen != null
            || !player.isAlive() || player.level() != mc.level) {
            stop();
            return;
        }
        Vec3 pos = player.position();
        // Bobbing in water is no progress.
        if (progressPos == null || pos.subtract(progressPos).multiply(1, player.isInWater() ? 0.15 : 1, 1).length() >= STUCK_MOVE) {
            progressPos = pos;
            ticksWithoutProgress = 0;
        } else if (++ticksWithoutProgress >= STUCK_TICKS) {
            stop();
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        stop();
        TacticalHover.clear();
    }

    private static void arrive() {
        LivingEntity attack = pendingAttack;
        BlockHitResult use = pendingUse;
        stop();
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.gameMode == null) return;
        if (attack != null) attack(mc, player, attack);
        else if (use != null) use(mc, player, use);
    }

    private static void zero(Input input) {
        input.forwardImpulse = 0;
        input.leftImpulse = 0;
        input.jumping = false;
    }

    // ---- actions ----------------------------------------------------------------------------------------------

    private static void attack(Minecraft mc, LocalPlayer player, LivingEntity target) {
        if (target.isRemoved() || !target.isAlive()) return;
        if (SyncedTurnState.inCombat() && !SyncedTurnState.current().myTurn()) {
            message(player, "message.ewbattlemap.tactical.not_your_turn", "Not your turn");
            return;
        }
        if (!player.canInteractWithEntity(target, 0)
            || !TacticalHover.hasLineOfSight(player, player.getEyePosition(), target.getBoundingBox(), null)) {
            message(player, "message.ewbattlemap.tactical.out_of_reach", "Out of reach");
            return;
        }
        face(player, target.getBoundingBox().getCenter());
        if (!ActionSelection.send(ActionKind.ATTACK, false, target.getId(), Optional.empty())) {
            mc.gameMode.attack(player, target);
            player.swing(InteractionHand.MAIN_HAND);
        }
        TacticalHover.invalidate();
    }

    private static void use(Minecraft mc, LocalPlayer player, BlockHitResult hit) {
        BlockPos pos = hit.getBlockPos();
        if (!TacticalBlocks.isInteractable(mc.level, pos, mc.level.getBlockState(pos))) return;
        if (SyncedTurnState.inCombat() && !SyncedTurnState.current().myTurn()) {
            message(player, "message.ewbattlemap.tactical.not_your_turn", "Not your turn");
            return;
        }
        if (!player.canInteractWithBlock(pos, 0)
            || !TacticalHover.hasLineOfSight(player, player.getEyePosition(), new AABB(pos), pos)) {
            message(player, "message.ewbattlemap.tactical.out_of_reach", "Out of reach");
            return;
        }
        face(player, hit.getLocation());
        InteractionResult result = mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hit);
        if (result.shouldSwing()) player.swing(InteractionHand.MAIN_HAND);
        TacticalHover.invalidate();
    }

    private static void face(LocalPlayer player, Vec3 target) {
        Vec3 eye = player.getEyePosition();
        double dx = target.x - eye.x, dy = target.y - eye.y, dz = target.z - eye.z;
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG);
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.setXRot(Mth.clamp(pitch, -90.0F, 90.0F));
    }

    private static void message(LocalPlayer player, String key, String english) {
        player.displayClientMessage(Component.translatableWithFallback(key, english), true);
    }
}
