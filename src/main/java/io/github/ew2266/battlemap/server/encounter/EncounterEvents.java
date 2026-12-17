package io.github.ew2266.battlemap.server.encounter;

import io.github.ew2266.battlemap.BattleMapMod;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Game-bus listeners that feed {@link EncounterManager}. All handlers are server-side only. */
@EventBusSubscriber(modid = BattleMapMod.MODID)
public final class EncounterEvents {
    private EncounterEvents() { }

    /** Mob.setTarget / StartAttacking fire this before the target is assigned; we run last and only observe. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        if (event.getEntity().level().isClientSide() || !(event.getEntity() instanceof Mob mob)) return;
        EncounterManager.onTargetChanged(mob, event.getNewAboutToBeSetTarget());
    }

    /** Player.attack fires this first (Player.java L1223); cancelling stops the hit entirely. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onPlayerAttack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (EncounterManager.onPlayerAttack(player, event.getTarget())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (EncounterManager.onDamage(event.getEntity(), event.getContainer())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || event.loadedFromDisk()) return;
        if (event.getEntity() instanceof Projectile projectile && EncounterManager.onProjectileSpawn(projectile)) {
            event.setCanceled(true);
        }
    }

    /** Pre-hit and cancellable: resolve only if nobody cancelled the impact. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onProjectileImpact(ProjectileImpactEvent event) {
        if (event.getProjectile().level().isClientSide()) return;
        EncounterManager.onProjectileImpact(event.getProjectile());
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) EncounterManager.onLogout(player);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        EncounterManager.tick(event.getServer());
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        EncounterManager.endAll("server stopping");
    }
}
