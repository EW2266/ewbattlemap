package io.github.ew2266.turnbase.client.freeze;

import io.github.ew2266.turnbase.TurnbaseEngine;
import io.github.ew2266.turnbase.server.freeze.FreezeSyncPayload;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Client half of the freeze (S1 §3-4): the client simulates projectiles and living entities itself, so it must
 * skip their tick too, or a server-frozen arrow visibly flies on and snaps back. Holds the synced id set.
 */
@EventBusSubscriber(modid = TurnbaseEngine.MODID, value = Dist.CLIENT)
public final class ClientFreezeState {
    private static final IntSet FROZEN_IDS = new IntOpenHashSet();

    private ClientFreezeState() { }

    /** Payload handler; runs on the client main thread (PayloadRegistrar default HandlerThread.MAIN, L29). */
    public static void handle(FreezeSyncPayload payload) {
        ClientLevel level = Minecraft.getInstance().level;
        for (int id : payload.entityIds()) {
            if (payload.frozen()) {
                FROZEN_IDS.add(id);
                // The entity may not exist yet (ids are kept anyway); snap now so the first frames are still.
                Entity entity = level == null ? null : level.getEntity(id);
                if (entity != null) {
                    snapRenderState(entity);
                }
            } else {
                FROZEN_IDS.remove(id);
            }
        }
    }

    /** True if the server told us this (client-side) entity is frozen. */
    public static boolean isFrozen(Entity entity) {
        return !FROZEN_IDS.isEmpty() && FROZEN_IDS.contains(entity.getId());
    }

    /** ClientLevel.tickNonPassenger L296-302: setOldPosAndRot and tickCount++ already ran when Pre fires. */
    @SubscribeEvent
    public static void onEntityTickPre(EntityTickEvent.Pre event) {
        Entity entity = event.getEntity();
        if (FROZEN_IDS.isEmpty() || !entity.level().isClientSide() || !isFrozen(entity)) {
            return;
        }
        // Same exemptions as the server; the server's unfreeze packet follows shortly.
        if (entity instanceof Player || entity.countPlayerPassengers() > 0
                || (entity instanceof LivingEntity living && living.isDeadOrDying())) {
            return;
        }
        event.setCanceled(true);
        entity.tickCount--; // stops tickCount-driven idle animations (LivingEntityRenderer L200, L223-224)
        snapRenderState(entity);
    }

    /**
     * Makes the renderer's "old" copies equal the current values so interpolation is a no-op. These copies are
     * normally refreshed only inside tick() (LivingEntity L396, L503-505). Re-done every frozen tick because
     * server packets (head rotation, hurt animation) can still change the current values.
     */
    private static void snapRenderState(Entity entity) {
        if (!(entity instanceof LivingEntity living)) {
            return; // position/rotation O-fields: Entity.setOldPosAndRot already ran before Pre
        }
        living.yBodyRotO = living.yBodyRot;      // public, LivingEntity L204-207
        living.yHeadRotO = living.yHeadRot;
        living.oAttackAnim = living.attackAnim;  // public, LivingEntity L197-198
        living.walkAnimation.setSpeed(0.0F);     // WalkAnimationState L10-18: speedOld = speed = 0, legs stop
        living.walkAnimation.update(0.0F, 1.0F);
        if (living.hurtTime > 0) {
            living.hurtTime--;                   // red hurt tint would otherwise stay (decrement is in baseTick L473)
        }
        // Server teleports of a frozen living entity only queue a lerp target (LivingEntity.lerpTo L2971+,
        // consumed in aiStep). Apply the target directly; lerpTargetX/Y/Z return the current pos when idle (L2981+).
        double x = living.lerpTargetX();
        double y = living.lerpTargetY();
        double z = living.lerpTargetZ();
        if (x != living.getX() || y != living.getY() || z != living.getZ()) {
            living.setPos(x, y, z);
        }
    }

    @SubscribeEvent
    public static void onLeaveLevel(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            FROZEN_IDS.remove(event.getEntity().getId());
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        FROZEN_IDS.clear();
    }
}
