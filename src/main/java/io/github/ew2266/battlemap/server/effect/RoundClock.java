package io.github.ew2266.battlemap.server.effect;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.mixin.EntityAccessor;
import io.github.ew2266.battlemap.mixin.LivingEntityAccessor;
import io.github.ew2266.battlemap.server.encounter.EncounterManager;
import io.github.ew2266.battlemap.server.sync.SyncedTurnState;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Effects and hazards count per round, not per real second (user decisions 2026-12-19). While a creature or player is in
 * an encounter they are paused, and one round, 6 seconds, passes for them at once, however long turns take:
 * <ul>
 *   <li><b>Start of its turn</b> ({@link #advanceRound}): potion effects, burning, hunger healing. Levitation lifts it by
 *   one round's height; between rounds it hovers ({@link #hovers}).</li>
 *   <li><b>End of its turn</b> ({@link #endTurn}): what it is still standing in (lava, fire, the void...) and breathing.
 *   So a creature pushed into lava always gets a turn to climb out. Touching a hazard still deals one normal hit, at most
 *   one per kind and round, so walking through it is not free.</li>
 * </ul>
 * Pausing: effects, food and levitation through mixins, burning by restoring the fire ticks around the entity's tick,
 * contact damage and air through events. Server thread only, except {@link #hovers} and the breathing event.
 */
@EventBusSubscriber(modid = BattleMapMod.MODID)
public final class RoundClock {
    /** One round: 6 seconds. */
    public static final int ROUND_TICKS = 120;

    /** The entity whose round is being played through right now (its effects tick). */
    @Nullable private static LivingEntity advancing;
    /** Vanilla's hurt cooldown lets a hazard hit every 10 ticks. */
    private static final int CONTACT_HITS = ROUND_TICKS / 10;
    /** Blocks per tick and level at the steady speed of Levitation (LivingEntity.travel): v = 0.98 (0.8 v + 0.01). */
    private static final double LIFT_PER_TICK = 0.0098 / (1 - 0.98 * 0.8);
    /** Damage for being somewhere, dealt again and again while the entity is there. */
    private static final List<ResourceKey<DamageType>> CONTACT = List.of(DamageTypes.LAVA, DamageTypes.IN_FIRE,
        DamageTypes.CAMPFIRE, DamageTypes.HOT_FLOOR, DamageTypes.CACTUS, DamageTypes.IN_WALL,
        DamageTypes.FELL_OUT_OF_WORLD);

    /** The kinds of contact damage that already hit an entity this round. */
    private static final Map<Entity, Set<DamageType>> TOUCHED = new WeakHashMap<>();
    /** While set, contact damage to the advancing entity is only reported here. */
    @Nullable private static BiConsumer<DamageSource, Float> probe;
    /** Burning entities inside their own tick: {real fire ticks, the value put in for this tick}. */
    private static final Map<Entity, int[]> FIRE = new IdentityHashMap<>();

    private RoundClock() { }

    public static boolean isPaused(Entity entity) {
        return entity != advancing && !entity.level().isClientSide && EncounterManager.find(entity).isPresent();
    }

    /** {@link #isPaused} for either side: on the client only its own player is simulated there. */
    private static boolean stopped(Entity entity) {
        if (!entity.level().isClientSide) return isPaused(entity);
        return entity instanceof Player p && p.isLocalPlayer() && SyncedTurnState.inCombat();
    }

    /** The effects {@code LivingEntity.tickEffects} may tick now: none while paused. */
    public static Set<Holder<MobEffect>> tickable(LivingEntity entity, Set<Holder<MobEffect>> all) {
        return !all.isEmpty() && isPaused(entity) ? Set.of() : all;
    }

    /** Levitation holds the entity at its height instead of lifting it (both sides: players move on the client). */
    public static boolean hovers(LivingEntity entity) {
        return stopped(entity);
    }

    // ---------------------------------------------------------------- one round

    /** Plays one round of burning, effects and hunger healing for the entity. It may die from it. */
    public static void advanceRound(LivingEntity entity) {
        if (entity.level().isClientSide || !entity.isAlive()) return;
        int tickCount = entity.tickCount;
        LivingEntity previous = advancing;
        advancing = entity;
        TOUCHED.remove(entity);
        double lift = 0;
        try {
            burn(entity);
            for (int i = 0; i < ROUND_TICKS && entity.isAlive() && !entity.getActiveEffects().isEmpty(); i++) {
                MobEffectInstance levitation = entity.getEffect(MobEffects.LEVITATION);
                if (levitation != null) lift += LIFT_PER_TICK * (levitation.getAmplifier() + 1);
                entity.tickCount++; // effects without end are timed by tickCount (MobEffectInstance.tick)
                entity.invulnerableTime = 0; // each tick of damage counts, as it would spread over 6 seconds
                ((LivingEntityAccessor) entity).ewbattlemap$tickEffects();
            }
            if (entity instanceof Player player) {
                for (int i = 0; i < ROUND_TICKS && player.isAlive(); i++) {
                    player.invulnerableTime = 0;
                    player.getFoodData().tick(player);
                }
            }
        } finally {
            advancing = previous;
            entity.tickCount = tickCount;
            entity.invulnerableTime = 0; // must not protect from the next attack
        }
        if (lift > 0 && entity.isAlive()) lift(entity, lift);
        if (entity instanceof ServerPlayer player && player.connection != null) {
            for (MobEffectInstance effect : player.getActiveEffects()) { // the client's timers stood still
                player.connection.send(new ClientboundUpdateMobEffectPacket(player.getId(), effect, false));
            }
        }
    }

    /** Entity.baseTick's burning: 1 damage every 20 fire ticks, here as one hit. */
    private static void burn(LivingEntity entity) {
        int fire = entity.getRemainingFireTicks();
        if (fire <= 0 || entity.isInWaterRainOrBubble()) return; // water puts it out in the next normal tick
        int left = Math.max(0, fire - ROUND_TICKS);
        entity.setRemainingFireTicks(left);
        int damage = fire / 20 - left / 20;
        if (damage <= 0 || entity.fireImmune() || entity.isInLava()) return;
        entity.invulnerableTime = 0;
        entity.hurt(entity.damageSources().onFire(), damage);
    }

    /** Raises the entity by {@code height}, or until it hits a ceiling. */
    private static void lift(LivingEntity entity, double height) {
        if (entity.isPassenger()) return;
        double up = 0;
        while (up < height) {
            double next = Math.min(height, up + 0.1);
            if (!entity.level().noCollision(entity, entity.getBoundingBox().move(0, next, 0).deflate(1.0E-5))) break;
            up = next;
        }
        if (up > 0) entity.teleportTo(entity.getX(), entity.getY() + up, entity.getZ());
        entity.resetFallDistance();
    }

    // ---------------------------------------------------------------- hazards: contact damage and air

    /** Ends the entity's turn: one round of breathing and of whatever it is still standing in. It may die from it. */
    public static void endTurn(LivingEntity entity) {
        if (entity.level().isClientSide || !entity.isAlive()) return;
        LivingEntity previous = advancing;
        advancing = entity;
        try {
            LivingEntityAccessor access = (LivingEntityAccessor) entity;
            for (int i = 0; i < ROUND_TICKS && entity.isAlive(); i++) {
                int air = entity.getAirSupply();
                entity.invulnerableTime = 0;
                CommonHooks.onLivingBreathe(entity, air - access.ewbattlemap$decreaseAirSupply(air),
                    access.ewbattlemap$increaseAirSupply(air) - air);
            }
            DamageSource[] source = {null};
            float[] amount = {0};
            probe = (s, a) -> {
                if (a <= amount[0]) return; // like vanilla's hurt cooldown: only the worst one counts
                source[0] = s;
                amount[0] = a;
            };
            try {
                touchHazards(entity);
            } finally {
                probe = null;
            }
            // The hit on contact was the first of the round.
            int hits = source[0] == null ? 0 : CONTACT_HITS - (touched(entity, source[0]) ? 1 : 0);
            for (int i = 0; i < hits && entity.isAlive(); i++) {
                entity.invulnerableTime = 0;
                entity.hurt(source[0], amount[0]);
            }
        } finally {
            advancing = previous;
            entity.invulnerableTime = 0;
        }
    }

    /** Runs the vanilla code that hurts an entity for where it is, as one tick would. */
    private static void touchHazards(LivingEntity entity) {
        if (entity.isInLava()) entity.lavaHurt();
        entity.checkBelowWorld();
        ((EntityAccessor) entity).ewbattlemap$checkInsideBlocks(); // fire, campfire, cactus
        if (entity.onGround()) { // magma
            BlockPos below = entity.getOnPos();
            BlockState state = entity.level().getBlockState(below);
            state.getBlock().stepOn(entity.level(), below, state, entity);
        }
        if (entity.isInWall()) entity.hurt(entity.damageSources().inWall(), 1.0F);
    }

    private static boolean isContact(DamageSource source) {
        if (source.getEntity() != null || source.getDirectEntity() != null) return false;
        for (ResourceKey<DamageType> type : CONTACT) if (source.is(type)) return true;
        return false;
    }

    private static boolean touched(LivingEntity entity, DamageSource source) {
        Set<DamageType> types = TOUCHED.get(entity);
        return types != null && types.contains(source.type());
    }

    /** Forgets an entity that left its encounter. */
    public static void forget(Entity entity) {
        TOUCHED.remove(entity);
    }

    /** Contact damage in an encounter: the first hit of each kind per round counts, the rest waits for {@link #endTurn}. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || !isContact(event.getSource())) return;
        if (entity == advancing) {
            if (probe != null) {
                probe.accept(event.getSource(), event.getAmount());
                event.setCanceled(true);
            }
            return;
        }
        if (!isPaused(entity)) return;
        if (TOUCHED.computeIfAbsent(entity, e -> new HashSet<>()).add(event.getSource().type())) entity.invulnerableTime = 0;
        else event.setCanceled(true);
    }

    /** Nobody uses up or gains air between rounds (both sides, or the bubbles on screen would drift). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreathe(LivingBreatheEvent event) {
        if (!stopped(event.getEntity())) return;
        event.setCanBreathe(true);
        event.setRefillAirAmount(0);
    }

    /** Nobody falls through the void while waiting: they sink slowly (slower would count as flying for the server). */
    private static void holdInVoid(Player player) {
        if (player.getY() >= player.level().getMinBuildHeight() - 64 || !stopped(player)) return;
        Vec3 v = player.getDeltaMovement();
        player.setDeltaMovement(v.x, Math.max(v.y, -0.05), v.z);
    }

    // ---------------------------------------------------------------- burning is paused around the tick

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onEntityTickPre(EntityTickEvent.Pre event) {
        if (!event.isCanceled() && !(event.getEntity() instanceof Player)) holdFire(event.getEntity());
    }

    @SubscribeEvent
    public static void onEntityTickPost(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Player)) restoreFire(event.getEntity());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlayerTickPre(PlayerTickEvent.Pre event) {
        holdFire(event.getEntity());
        holdInVoid(event.getEntity());
    }

    @SubscribeEvent
    public static void onPlayerTickPost(PlayerTickEvent.Post event) {
        restoreFire(event.getEntity());
    }

    private static void holdFire(Entity entity) {
        if (entity.level().isClientSide) return;
        int fire = entity.getRemainingFireTicks();
        if (fire <= 0 || !(entity instanceof LivingEntity) || entity.fireImmune() || !isPaused(entity)) return;
        // A value that deals no damage this tick (Entity.baseTick hurts when fire % 20 == 0) and can't run out.
        int held = (fire + 1) % 20 == 0 ? fire + 2 : fire + 1;
        entity.setRemainingFireTicks(held);
        FIRE.put(entity, new int[] {fire, held});
    }

    private static void restoreFire(Entity entity) {
        if (FIRE.isEmpty() || entity.level().isClientSide) return;
        int[] f = FIRE.remove(entity);
        if (f == null) return;
        // Standing in fire blocks adds 1 per block and tick (BaseFireBlock.entityInside), which must not pile up while
        // waiting. Any other value: put out (water) or set on fire again during the tick, which stands.
        int added = entity.getRemainingFireTicks() - (f[1] - 1);
        if (added >= 0 && added <= 8) entity.setRemainingFireTicks(f[0]);
    }
}
