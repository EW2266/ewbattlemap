package io.github.ew2266.battlemap.server.effect;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.mixin.LivingEntityAccessor;
import io.github.ew2266.battlemap.server.encounter.EncounterManager;
import java.util.AbstractSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Effects count per round, not per real second (user decision 2026-12-19). While a creature or player is in an encounter,
 * its potion effects, burning and (players) hunger healing are paused. At the start of each of its turns one round, 6
 * seconds, passes for them at once ({@link #advanceRound}). Everyone gets the same clock, however long turns take.
 * <p>
 * Levitation stays in real time: it moves the target all the time, so pausing it would lift someone for a whole round of
 * waiting. Contact hazards (standing in lava or fire, drowning) are not effects and stay in real time too.
 * <p>
 * Pausing: effects and food through the two mixins, burning by restoring the fire ticks around the entity's tick. Server
 * thread only.
 */
@EventBusSubscriber(modid = BattleMapMod.MODID)
public final class RoundClock {
    /** One round: 6 seconds. */
    public static final int ROUND_TICKS = 120;

    /** The entity whose round is being played through right now (its effects tick). */
    @Nullable private static LivingEntity advancing;
    /** Burning entities inside their own tick: {real fire ticks, the value put in for this tick}. */
    private static final Map<Entity, int[]> FIRE = new IdentityHashMap<>();

    private RoundClock() { }

    public static boolean isPaused(Entity entity) {
        return entity != advancing && !entity.level().isClientSide && EncounterManager.find(entity).isPresent();
    }

    private static boolean realTime(Holder<MobEffect> effect) {
        return effect.equals(MobEffects.LEVITATION);
    }

    /** The effects {@code LivingEntity.tickEffects} may tick now: all; only real-time ones (paused); or only the others. */
    public static Set<Holder<MobEffect>> tickable(LivingEntity entity, Set<Holder<MobEffect>> all) {
        if (all.isEmpty() || entity.level().isClientSide) return all;
        if (entity == advancing) return new Filtered(all, false);
        return isPaused(entity) ? new Filtered(all, true) : all;
    }

    // ---------------------------------------------------------------- one round

    /** Plays one round of burning, effects and hunger healing for the entity. It may die from it. */
    public static void advanceRound(LivingEntity entity) {
        if (entity.level().isClientSide || !entity.isAlive()) return;
        int tickCount = entity.tickCount;
        LivingEntity previous = advancing;
        advancing = entity;
        try {
            burn(entity);
            for (int i = 0; i < ROUND_TICKS && entity.isAlive() && !entity.getActiveEffects().isEmpty(); i++) {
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
        // Any other value: put out (water) or set on fire again during the tick, which stands.
        if (f != null && entity.getRemainingFireTicks() == f[1] - 1) entity.setRemainingFireTicks(f[0]);
    }

    // ---------------------------------------------------------------- effect filter

    /** View of the effect keys, with removal (tickEffects removes expired effects through the iterator). */
    private static final class Filtered extends AbstractSet<Holder<MobEffect>> {
        private final Set<Holder<MobEffect>> all;
        private final boolean realTime;

        Filtered(Set<Holder<MobEffect>> all, boolean realTime) {
            this.all = all;
            this.realTime = realTime;
        }

        @Override
        public Iterator<Holder<MobEffect>> iterator() {
            // remove() must hit the element last returned, so no look-ahead on the live iterator: pick from a copy.
            Iterator<Holder<MobEffect>> picked = all.stream().filter(e -> realTime(e) == realTime).toList().iterator();
            return new Iterator<>() {
                @Nullable private Holder<MobEffect> last;

                @Override public boolean hasNext() { return picked.hasNext(); }

                @Override public Holder<MobEffect> next() {
                    // An effect's own tick may have removed a later one: tickEffects can't take a missing key.
                    last = picked.next();
                    if (!all.contains(last)) throw new java.util.ConcurrentModificationException(); // caught there, as vanilla
                    return last;
                }

                @Override public void remove() {
                    if (last == null) throw new IllegalStateException();
                    all.remove(last);
                    last = null;
                }
            };
        }

        @Override
        public int size() {
            int n = 0;
            for (Holder<MobEffect> e : all) if (realTime(e) == realTime) n++;
            return n;
        }
    }
}
