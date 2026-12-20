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
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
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

    /** Eating / drinking (the action bar's Use) is refused off-turn and without an action left. */
    @SubscribeEvent
    public static void onItemUseStart(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity().level().isClientSide()) return;
        if (EncounterManager.onItemUseStart(event.getEntity(), event.getItem())) event.setCanceled(true);
    }

    /** A finished eat / drink spends the action. LOWEST: after other listeners changed the result. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onItemUseFinish(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity().level().isClientSide()) return;
        EncounterManager.onItemUseFinish(event.getEntity(), event.getItem());
    }

    /** The swap-hands key with a shield in either hand (ItemCosts). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onSwapHands(net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent.Hands event) {
        if (event.getEntity() instanceof ServerPlayer player
            && io.github.ew2266.battlemap.server.action.ItemCosts.onSwapHands(player)) event.setCanceled(true);
    }

    /** First-person shots and throws in combat need the player's turn and action (before ammo is used). */
    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (EncounterManager.onRightClickItem(player, event.getItemStack())) {
            event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
            event.setCanceled(true);
        }
    }

    /** Dropped items near a fight don't disappear; after it they have a minute left. */
    @SubscribeEvent
    public static void onItemExpire(net.neoforged.neoforge.event.entity.item.ItemExpireEvent event) {
        if (event.getEntity().level() instanceof net.minecraft.server.level.ServerLevel level
            && EncounterManager.nearestTo(level, event.getEntity().blockPosition()) != null) {
            event.setExtraLife(Math.max(event.getExtraLife(), 1200));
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
