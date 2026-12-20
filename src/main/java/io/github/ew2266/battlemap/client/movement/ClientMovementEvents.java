package io.github.ew2266.battlemap.client.movement;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.rules.turn.MovementLedger;
import io.github.ew2266.battlemap.server.movement.ServerMovementGate;
import io.github.ew2266.battlemap.server.movement.SyncedMovementState;
import io.github.ew2266.battlemap.tactical.LevelGridWorld;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

/**
 * Client side of the movement gate (S2 §2): input gating, local budget prediction, FOV fix while locked.
 * The server stays authoritative; this only makes honest clients stop smoothly.
 */
@EventBusSubscriber(modid = BattleMapMod.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class ClientMovementEvents {
    /** Below this remaining budget, input is scaled down to reduce momentum overshoot. */
    private static final double SOFT_STOP_BLOCKS = 0.5;
    private static final float MIN_SOFT_SCALE = 0.25f;

    private static int seenVersion = -1;
    private static double lastX;
    private static double lastZ;

    private ClientMovementEvents() { }

    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) return;
        Input input = event.getInput();
        // Swimming up is no jump and costs nothing: nobody has to sink because it isn't their turn.
        boolean swimUp = input.jumping && Floating.inDeepWater(player);
        if (SyncedMovementState.isLocked()) {
            stop(input);
            input.jumping = swimUp;
            return;
        }
        if (!SyncedMovementState.isInTurn()) return;
        double remaining = SyncedMovementState.predictedRemaining();
        if (remaining <= 0) {
            stop(input);
            input.jumping = swimUp;
            return;
        }
        if (remaining < SyncedMovementState.jumpCost()) input.jumping = swimUp;
        if (remaining < SOFT_STOP_BLOCKS) {
            float scale = Math.max(MIN_SOFT_SCALE, (float) (remaining / SOFT_STOP_BLOCKS));
            input.forwardImpulse *= scale;
            input.leftImpulse *= scale;
        }
    }

    private static void stop(Input input) {
        input.forwardImpulse = 0;
        input.leftImpulse = 0;
        input.up = false;
        input.down = false;
        input.left = false;
        input.right = false;
        input.jumping = false;
    }

    /** Local prediction of the spent path (same metric as the server ledger) between server syncs. */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !SyncedMovementState.isInTurn()) {
            seenVersion = -1;
            return;
        }
        if (seenVersion != SyncedMovementState.version()) {
            seenVersion = SyncedMovementState.version();
            lastX = player.getX();
            lastZ = player.getZ();
            return;
        }
        double delta = Math.hypot(player.getX() - lastX, player.getZ() - lastZ);
        if (delta >= MovementLedger.MIN_STEP) {
            SyncedMovementState.spend(delta * (LevelGridWorld.isSwimming(player) ? SyncedMovementState.swimCost() : 1));
            lastX = player.getX();
            lastZ = player.getZ();
        }
    }

    @SubscribeEvent
    public static void onJump(LivingEvent.LivingJumpEvent event) {
        if (event.getEntity() instanceof LocalPlayer && SyncedMovementState.isInTurn()) {
            SyncedMovementState.spend(SyncedMovementState.jumpCost());
        }
    }

    /** The -100% speed modifier would zoom the FOV in to 50% (AbstractClientPlayer#getFieldOfViewModifier); undo that. */
    @SubscribeEvent
    public static void onFov(ComputeFovModifierEvent event) {
        Player player = event.getPlayer();
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null || !speed.hasModifier(ServerMovementGate.SPEED_MODIFIER_ID)) return;
        float walking = player.getAbilities().getWalkingSpeed();
        if (walking == 0) return;
        float speedFactor = ((float) speed.getValue() / walking + 1.0f) / 2.0f;
        if (speedFactor > 0.01f) event.setNewFovModifier(event.getNewFovModifier() / speedFactor);
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        SyncedMovementState.reset();
        seenVersion = -1;
    }
}
