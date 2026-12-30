package io.github.ew2266.battlemap.server.action;

import io.github.ew2266.battlemap.api.event.RodPullEvent;
import io.github.ew2266.battlemap.server.encounter.CombatEncounter;
import io.github.ew2266.battlemap.server.movement.ServerMovementGate;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Pulling a creature with a fishing rod in an encounter. Vanilla only changes its speed, which does nothing to a creature
 * frozen between turns, so it is moved at once: up to 2 blocks straight towards the player. Server thread.
 */
public final class RodPull {
    /** 10 ft, the usual distance of the SRD's pushes and pulls. */
    public static final double BLOCKS = 2.0;
    /** The bar's Pull reaches this far: about a vanilla cast. */
    public static final double RANGE = 10.0;

    private RodPull() { }

    public static void pull(@Nullable CombatEncounter enc, ServerPlayer puller, LivingEntity target) {
        RodPullEvent event = NeoForge.EVENT_BUS.post(new RodPullEvent(enc, puller, target, BLOCKS));
        if (event.isCanceled() || target.isPassenger()) return;
        Vec3 way = puller.position().subtract(target.position()).multiply(1, 0, 1);
        double gap = way.length() - (puller.getBbWidth() + target.getBbWidth()) / 2;
        double blocks = Math.min(event.getBlocks(), gap);
        if (blocks <= 0) return;
        Vec3 from = target.position();
        target.move(MoverType.SELF, way.normalize().scale(blocks)); // stops at walls
        ActionAnimPayload.sendNearby(target, new LeapPayload(target.getId(), from, target.position(), 0, 0, ActionTiming.PULL_TICKS));
        if (target instanceof ServerPlayer player) {
            ServerMovementGate.INSTANCE.onExemptTeleport(player);
            player.teleportTo(player.getX(), player.getY(), player.getZ());
        }
    }
}
