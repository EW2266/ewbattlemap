package io.github.ew2266.battlemap.server.action;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.rules.path.Leap;
import io.github.ew2266.battlemap.server.action.ActionBar.Reasons;
import io.github.ew2266.battlemap.server.encounter.CombatEncounter;
import io.github.ew2266.battlemap.server.encounter.EncounterManager;
import io.github.ew2266.battlemap.server.sync.TurnActionHandler;
import io.github.ew2266.battlemap.server.sync.TurnActionPayload;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Gives bar actions time to be seen: the click is checked at once, everyone nearby gets the animation, and
 * {@link ActionHandler#handle} (which checks and pays for everything again) runs at the action's impact tick
 * ({@link ActionTiming}). One action at a time; End turn waits for it. Nothing is spent when it is broken off before the
 * impact. Server thread.
 */
@EventBusSubscriber(modid = BattleMapMod.MODID)
public final class ActionWindup {
    private static final class Pending {
        final ServerPlayer player;
        final UseActionPayload payload;
        final ItemStack stack;
        final boolean free;
        final int start, impact, total;
        final boolean load;
        boolean acted;
        boolean endTurn;
        boolean ending;

        Pending(ServerPlayer player, UseActionPayload payload, ItemStack stack, boolean free) {
            this.player = player;
            this.payload = payload;
            this.stack = stack;
            this.free = free;
            this.start = player.server.getTickCount();
            this.impact = ActionTiming.impact(payload.kind(), stack, player);
            this.total = ActionTiming.total(payload.kind(), stack, player);
            this.load = payload.kind() == ActionKind.SHOOT && stack.getItem() instanceof CrossbowItem && !CrossbowItem.isCharged(stack);
        }
    }

    private static final Map<UUID, Pending> PENDING = new ConcurrentHashMap<>();

    private ActionWindup() { }

    /** In the middle of an action. */
    public static boolean busy(ServerPlayer player) {
        return PENDING.containsKey(player.getUUID());
    }

    /** A bar action from the client. Returns true if it started (or, for End turn, was done or queued). */
    public static boolean request(ServerPlayer player, UseActionPayload payload) {
        if (payload.kind() == ActionKind.END_TURN) return turnAction(player, TurnActionPayload.Action.END_TURN);
        Component failure = busy(player) ? Reasons.tooSoon() : ActionHandler.check(player, payload);
        if (failure != null) {
            player.displayClientMessage(failure.copy().withStyle(ChatFormatting.RED), true);
            return false;
        }
        ItemStack stack = player.getItemInHand(hand(payload));
        Pending pending = new Pending(player, payload, stack, EncounterManager.find(player).isEmpty());
        PENDING.put(player.getUUID(), pending);
        ActionAnimPayload.sendNearby(player, new ActionAnimPayload(player.getId(), payload.kind(), payload.offHand(),
            payload.targetEntity(), pending.impact, pending.total));
        startMoving(player, pending);
        return true;
    }

    /** Dash and End turn from their own keys. */
    public static boolean turnAction(ServerPlayer player, TurnActionPayload.Action action) {
        if (action == TurnActionPayload.Action.DASH) {
            return request(player, new UseActionPayload(ActionKind.DASH, false, UseActionPayload.NO_ENTITY, java.util.Optional.empty()));
        }
        Pending pending = PENDING.get(player.getUUID());
        if (pending == null) return TurnActionHandler.handle(player, action);
        pending.endTurn = true;
        return true;
    }

    /** Turns to the target; a leap's arc starts being drawn (the player really moves when it lands). */
    private static void startMoving(ServerPlayer player, Pending pending) {
        UseActionPayload p = pending.payload;
        Entity target = p.targetEntity() == UseActionPayload.NO_ENTITY ? null : player.serverLevel().getEntity(p.targetEntity());
        Vec3 from = player.position();
        Vec3 landing = null;
        float height = 1.0F;
        if (p.kind() == ActionKind.JUMP) {
            LeapAction.Plan plan = LeapAction.plan(player.level(), player, p.targetBlock().orElseThrow(),
                LeapAction.range(EncounterManager.find(player).orElse(null), player));
            landing = plan.landing();
            height = (float) Leap.arcHeight(plan.rise());
        } else if (p.kind() == ActionKind.MACE_SMASH && target instanceof LivingEntity living) {
            landing = MeleeActions.planSmash(player, living).map(MeleeActions.SmashPlan::landing).orElse(null);
        }
        if (target != null) {
            player.lookAt(EntityAnchorArgument.Anchor.EYES, target, EntityAnchorArgument.Anchor.EYES);
        } else if (landing != null) {
            float yaw = (float) (Mth.atan2(landing.z - from.z, landing.x - from.x) * Mth.RAD_TO_DEG) - 90.0F;
            player.lookAt(EntityAnchorArgument.Anchor.EYES, player.getEyePosition().add(Vec3.directionFromRotation(0, yaw)));
        } else {
            p.targetBlock().ifPresent(pos -> player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(pos)));
        }
        if (landing != null) {
            ActionAnimPayload.sendNearby(player, new LeapPayload(player.getId(), from, landing, height, ActionTiming.TAKE_OFF,
                pending.impact - ActionTiming.TAKE_OFF));
        }
    }

    /** Before the encounter's own tick, which may end the turn. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) return;
        for (Pending pending : List.copyOf(PENDING.values())) tick(pending.player, pending);
    }

    private static void tick(ServerPlayer player, Pending pending) {
        int age = player.server.getTickCount() - pending.start;
        if (pending.ending) { // End turn waits for a projectile in the air
            endTurn(player);
            return;
        }
        if (!pending.acted) {
            if (brokenOff(player, pending)) {
                cancel(player);
                return;
            }
            sounds(player, pending, age);
            if (pending.load && age == ActionTiming.loaded(pending.stack, player)) {
                ActionHandler.loadCrossbow(player, hand(pending.payload), pending.stack);
            }
            if (age >= pending.impact) {
                pending.acted = true;
                if (!ActionHandler.handle(player, pending.payload)) {
                    cancel(player);
                    return;
                }
                FreeActions.forget(player.getUUID()); // the animation was the wait
            }
        }
        if (age < pending.total) return;
        if (pending.endTurn) {
            pending.ending = true;
            endTurn(player);
        } else {
            PENDING.remove(player.getUUID());
        }
    }

    private static void endTurn(ServerPlayer player) {
        if (EncounterManager.requestEndTurn(player) != CombatEncounter.EndTurnResult.PENDING_RESOLUTION) {
            PENDING.remove(player.getUUID());
        }
    }

    private static boolean brokenOff(ServerPlayer player, Pending pending) {
        if (!player.isAlive() || player.isRemoved()) return true;
        CombatEncounter enc = EncounterManager.find(player).orElse(null);
        return pending.free != (enc == null) || enc != null && !enc.isActing(player)
            || !ItemStack.isSameItem(pending.stack, player.getItemInHand(hand(pending.payload)));
    }

    private static void cancel(ServerPlayer player) {
        Pending pending = PENDING.remove(player.getUUID());
        if (pending == null) return;
        ActionAnimPayload.sendNearby(player, new ActionAnimPayload(player.getId(), pending.payload.kind(), false,
            UseActionPayload.NO_ENTITY, 0, 0));
        if (pending.endTurn) EncounterManager.requestEndTurn(player);
    }

    /** What vanilla would play while the item is used. */
    private static void sounds(ServerPlayer player, Pending pending, int age) {
        ItemStack stack = pending.stack;
        if (pending.payload.kind() == ActionKind.USE && age >= 8 && age % 4 == 0 && age < pending.impact) {
            if (stack.getUseAnimation() == UseAnim.DRINK) play(player, stack.getDrinkingSound(), 0.5F);
            else if (stack.getUseAnimation() == UseAnim.EAT) play(player, stack.getEatingSound(), 0.6F);
        }
        if (pending.load && age == ActionTiming.RAISE) play(player, SoundEvents.CROSSBOW_LOADING_START.value(), 0.5F);
        if (pending.load && age == ActionTiming.RAISE + 12) play(player, SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), 0.5F);
        if (pending.payload.kind() == ActionKind.PULL && age == 8) play(player, SoundEvents.FISHING_BOBBER_THROW, 0.5F);
    }

    private static void play(ServerPlayer player, SoundEvent sound, float volume) {
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), sound, SoundSource.PLAYERS, volume,
            0.9F + player.getRandom().nextFloat() * 0.2F);
    }

    private static InteractionHand hand(UseActionPayload payload) {
        return payload.offHand() || payload.kind() == ActionKind.OFFHAND_ATTACK ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        PENDING.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        PENDING.clear();
    }
}
