package io.github.ew2266.battlemap.server.movement;

import io.github.ew2266.battlemap.BattleMapMod;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Game-bus listeners of the movement gate (S2). */
@EventBusSubscriber(modid = BattleMapMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class MovementEvents {
    private MovementEvents() { }

    private static ServerMovementGate gate() {
        return ServerMovementGate.INSTANCE;
    }

    /** After the connection ticks (S2 §1), so corrections are not reverted by resetPosition/absMoveTo. */
    @SubscribeEvent
    public static void onServerTickPost(ServerTickEvent.Post event) {
        gate().tickAll(event.getServer());
    }

    @SubscribeEvent
    public static void onJump(LivingEvent.LivingJumpEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) gate().onJump(player);
    }

    /** Lowest priority + not receiving cancelled: only knockback that really happens opens an exempt window. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onKnockback(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getStrength() > 0) gate().onExemptImpulse(player);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onExplosionKnockback(ExplosionKnockbackEvent event) {
        if (event.getAffectedEntity() instanceof ServerPlayer player && event.getKnockbackVelocity().lengthSqr() > 1.0E-6) {
            gate().onExemptImpulse(player);
        }
    }

    @SubscribeEvent
    public static void onMount(EntityMountEvent event) {
        if (event.isMounting() && event.getEntityMounting() instanceof ServerPlayer player && gate().isGated(player)) {
            event.setCanceled(true);
        }
    }

    /** On your turn a pearl teleports you (the throw cost the action, not movement); off-turn you stay where you are. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onEnderPearl(EntityTeleportEvent.EnderPearl event) {
        acceptOnOwnTurn(event, event.getPlayer());
    }

    private static void acceptOnOwnTurn(EntityTeleportEvent event, ServerPlayer player) {
        if (gate().isLocked(player)) event.setCanceled(true);
        else gate().onExemptTeleport(player);
    }

    /** Wind charges are blocked in combat until the actions system makes them an action (user decision 2026-12-16). */
    @SubscribeEvent
    public static void onWindCharge(PlayerInteractEvent.RightClickItem event) {
        if (event.getEntity() instanceof ServerPlayer player && gate().isGated(player)
            && event.getItemStack().is(Items.WIND_CHARGE)) {
            event.setCanceled(true);
        }
    }

    /** Chorus fruit: as an ender pearl (eating it cost the action). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onChorusFruit(EntityTeleportEvent.ChorusFruit event) {
        if (event.getEntityLiving() instanceof ServerPlayer player) acceptOnOwnTurn(event, player);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onTeleportCommand(EntityTeleportEvent.TeleportCommand event) {
        if (event.getEntity() instanceof ServerPlayer player) gate().onExemptTeleport(player);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onSpreadPlayers(EntityTeleportEvent.SpreadPlayersCommand event) {
        if (event.getEntity() instanceof ServerPlayer player) gate().onExemptTeleport(player);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) gate().onLogin(player);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) gate().forget(player);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) gate().forget(player);
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) gate().forget(player);
    }
}
