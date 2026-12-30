package io.github.ew2266.battlemap.server.sync;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.rules.turn.InitiativeOrder;
import io.github.ew2266.battlemap.rules.turn.TurnBudget;
import io.github.ew2266.battlemap.server.effect.RoundClock;
import io.github.ew2266.battlemap.server.encounter.CombatEncounter;
import io.github.ew2266.battlemap.server.encounter.EncounterManager;
import io.github.ew2266.battlemap.server.encounter.EncounterSettings;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Polls the running encounters every server tick and sends each player member a {@link TurnHudPayload} when its
 * state changed (ignoring the countdown) or at least every {@link #RESEND_TICKS} ticks. A player who leaves combat
 * gets one "not in combat" payload. Server thread only.
 * <p>
 * Runs after the encounter tick ({@link EventPriority#LOWEST} on {@link ServerTickEvent.Post}) so it sees the
 * state after this tick's turn transition.
 */
@EventBusSubscriber(modid = BattleMapMod.MODID)
public final class TurnHudSync {
    /** Resend interval for an unchanged state (keeps the client countdown honest). */
    public static final int RESEND_TICKS = 20;

    private record Sent(TurnHudPayload payload, long tick) { }
    /** Identifies one turn: who acts in which round. */
    private record TurnKey(UUID actor, int round) { }
    private record TurnStart(TurnKey key, long tick) { }

    private static final Map<UUID, Sent> SENT = new HashMap<>();
    private static final Map<Integer, TurnStart> TURN_STARTS = new HashMap<>();

    private TurnHudSync() { }

    // ---------------------------------------------------------------- payload building

    /**
     * The payload for one receiving player of a running encounter. Pure query, public for GameTests.
     *
     * @param turnStartTick server tick the current turn started (for the timeout countdown)
     * @param now current server tick
     */
    public static TurnHudPayload build(CombatEncounter enc, ServerPlayer receiver, long turnStartTick, long now) {
        if (enc.isEnded() || !enc.contains(receiver)) return TurnHudPayload.NOT_IN_COMBAT;
        Map<String, Entity> byId = new HashMap<>();
        for (Entity e : enc.members()) byId.put(e.getUUID().toString(), e);
        Optional<Entity> actor = enc.currentActor();
        List<TurnHudPayload.Entry> entries = new ArrayList<>();
        for (InitiativeOrder.Entry entry : enc.initiative()) {
            Entity e = byId.get(entry.id());
            if (e == null) continue;
            int hp = 0;
            int maxHp = 0;
            List<TurnHudPayload.Effect> effects = List.of();
            if (e instanceof LivingEntity living) {
                hp = Math.max(0, Mth.ceil(living.getHealth()));
                maxHp = Math.max(0, Mth.ceil(living.getMaxHealth()));
                effects = living.getActiveEffects().stream().filter(MobEffectInstance::showIcon).sorted()
                    .map(i -> new TurnHudPayload.Effect(i.getEffect(), i.getAmplifier(),
                        i.isInfiniteDuration() ? -1 : Mth.ceil((float) i.getDuration() / RoundClock.ROUND_TICKS))).toList();
            }
            boolean current = actor.isPresent() && actor.get().getUUID().equals(e.getUUID());
            entries.add(new TurnHudPayload.Entry(e.getId(), PlayerTeam.formatNameForTeam(e.getTeam(), e.getName()),
                entry.total(), entry.participant().isPlayer(), current, hp, maxHp, effects, enc.isDodging(e)));
        }
        boolean myTurn = enc.isActing(receiver);
        Optional<TurnBudget> budget = myTurn ? enc.currentBudget() : Optional.empty();
        boolean action = budget.map(TurnBudget::hasAction).orElse(false);
        boolean bonus = budget.map(TurnBudget::canTakeBonusAction).orElse(false);
        return new TurnHudPayload(enc.id(), enc.round(), entries, myTurn, action, bonus,
            myTurn ? ticksLeft(turnStartTick, now) : TurnHudPayload.NO_TIMEOUT);
    }

    private static int ticksLeft(long turnStartTick, long now) {
        int timeout = EncounterSettings.playerTurnTimeoutTicks;
        if (timeout == Integer.MAX_VALUE || timeout < 0) return TurnHudPayload.NO_TIMEOUT;
        long left = (long) timeout - Math.max(0, now - turnStartTick);
        return (int) Math.max(0, Math.min(left, Integer.MAX_VALUE - 1L));
    }

    /** Tick the encounter's current turn started, as observed by this poller ({@code now} if not seen yet). */
    public static long turnStartTick(CombatEncounter enc, long now) {
        TurnStart start = TURN_STARTS.get(enc.id());
        return start == null ? now : start.tick();
    }

    // ---------------------------------------------------------------- polling

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        long now = server.getTickCount();
        Set<UUID> seen = new HashSet<>();
        Set<Integer> running = new HashSet<>();
        for (CombatEncounter enc : EncounterManager.encounters()) {
            if (enc.isEnded()) continue;
            running.add(enc.id());
            long turnStart = trackTurnStart(enc, now);
            for (Entity member : enc.members()) {
                if (!(member instanceof ServerPlayer sp) || sp.hasDisconnected() || !seen.add(sp.getUUID())) continue;
                TurnHudPayload payload = build(enc, sp, turnStart, now);
                Sent last = SENT.get(sp.getUUID());
                // Between turns there is no actor for one tick (Encounter.endTurn, then beginTurn on the next tick):
                // don't send that transient state, or the HUD would flicker to "waiting for the next turn".
                boolean transientGap = enc.currentActor().isEmpty() && last != null
                    && last.payload().encounterId() == enc.id() && now - last.tick() < RESEND_TICKS;
                if (transientGap) continue;
                if (last == null || !payload.sameStateAs(last.payload()) || now - last.tick() >= RESEND_TICKS) {
                    send(sp, payload);
                    SENT.put(sp.getUUID(), new Sent(payload, now));
                }
            }
        }
        TURN_STARTS.keySet().retainAll(running);
        var it = SENT.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            if (seen.contains(e.getKey())) continue;
            it.remove();
            ServerPlayer sp = server.getPlayerList().getPlayer(e.getKey());
            if (sp != null && !sp.hasDisconnected() && e.getValue().payload().inCombat()) {
                send(sp, TurnHudPayload.NOT_IN_COMBAT);
            }
        }
    }

    private static long trackTurnStart(CombatEncounter enc, long now) {
        TurnKey key = enc.currentActor().map(a -> new TurnKey(a.getUUID(), enc.round())).orElse(null);
        TurnStart start = TURN_STARTS.get(enc.id());
        if (start == null || !java.util.Objects.equals(start.key(), key)) {
            start = new TurnStart(key, now);
            TURN_STARTS.put(enc.id(), start);
        }
        return start.tick();
    }

    private static void send(ServerPlayer player, TurnHudPayload payload) {
        // Mock GameTest players and clients without the mod have no channel; sending would throw.
        if (player.connection != null && player.connection.hasChannel(TurnHudPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SENT.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        SENT.clear();
        TURN_STARTS.clear();
    }
}
