package io.github.ew2266.battlemap.server.action;

import io.github.ew2266.battlemap.BattleMapMod;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;

/**
 * A shot in an arc leaves slower than vanilla's. Arrow damage is speed times base damage (AbstractArrow.onHitEntity L355-377),
 * so the arrow gets its speed back when it hits a creature: an arced shot hurts as much as a straight one. Server thread.
 */
@EventBusSubscriber(modid = BattleMapMod.MODID)
final class LobbedShot {
    private static final Map<Projectile, Double> SLOWED = new WeakHashMap<>();
    @Nullable private static ServerPlayer shooter;
    private static double speed = 1;

    private LobbedShot() { }

    /** Runs {@code fire}; what {@code player} launches in it leaves with {@code factor} of its speed. */
    static void run(ServerPlayer player, double factor, Runnable fire) {
        shooter = player;
        speed = factor;
        try {
            fire.run();
        } finally {
            shooter = null;
        }
    }

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || shooter == null || speed == 1) return;
        if (!(event.getEntity() instanceof Projectile projectile) || projectile.getOwner() != shooter) return;
        projectile.setDeltaMovement(projectile.getDeltaMovement().scale(speed));
        if (projectile instanceof AbstractArrow) SLOWED.put(projectile, speed);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onImpact(ProjectileImpactEvent event) {
        Projectile projectile = event.getProjectile();
        if (projectile.level().isClientSide() || !(event.getRayTraceResult() instanceof EntityHitResult)) return;
        Double factor = SLOWED.remove(projectile);
        if (factor != null) projectile.setDeltaMovement(projectile.getDeltaMovement().scale(1 / factor));
    }
}
