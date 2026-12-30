package io.github.ew2266.battlemap.server.sync;

import io.github.ew2266.battlemap.BattleMapMod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;

/**
 * Server → client: the encounter state as seen by ONE receiving player (turn HUD).
 *
 * @param encounterId encounter id, {@code 0} = not in combat
 * @param round current round (1-based; 0 before the first turn)
 * @param entries initiative order, highest first
 * @param myTurn whether it is the receiver's turn right now
 * @param actionAvailable the receiver's action is unspent (false when it is not their turn)
 * @param bonusActionAvailable the receiver's bonus action is unspent (false when it is not their turn)
 * @param ticksLeft ticks before the receiver's turn times out, or {@link #NO_TIMEOUT} (no timeout / not their turn)
 */
public record TurnHudPayload(int encounterId, int round, List<Entry> entries, boolean myTurn, boolean actionAvailable,
                             boolean bonusActionAvailable, int ticksLeft) implements CustomPacketPayload {
    /** {@link #ticksLeft} value: no timeout applies. */
    public static final int NO_TIMEOUT = -1;
    /** Most entries sent; the HUD shows a capped list anyway and this bounds the packet size. */
    public static final int MAX_ENTRIES = 64;

    public static final TurnHudPayload NOT_IN_COMBAT = new TurnHudPayload(0, 0, List.of(), false, false, false, NO_TIMEOUT);

    public static final Type<TurnHudPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(BattleMapMod.MODID, "turn_hud"));

    /** Most effects sent per entry. */
    public static final int MAX_EFFECTS = 16;

    /**
     * A potion effect on a participant.
     *
     * @param amplifier 0 = level I
     * @param rounds    rounds left (6 s each, rounded up), or -1 without an end
     */
    public record Effect(Holder<MobEffect> effect, int amplifier, int rounds) {
        static final StreamCodec<RegistryFriendlyByteBuf, Effect> STREAM_CODEC = StreamCodec.composite(
            MobEffect.STREAM_CODEC, Effect::effect,
            ByteBufCodecs.VAR_INT, Effect::amplifier,
            ByteBufCodecs.VAR_INT, Effect::rounds,
            Effect::new);
    }

    private static final StreamCodec<RegistryFriendlyByteBuf, List<Effect>> EFFECTS_CODEC =
        Effect.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_EFFECTS));

    /**
     * One initiative line.
     *
     * @param entityId network entity id ({@code Entity#getId}); the client may not know it (out of tracking range)
     * @param name display name
     * @param initiative initiative total
     * @param player whether the participant is a player
     * @param current whether it is this participant's turn
     * @param hp current health, rounded up
     * @param maxHp maximum health, rounded up
     * @param effects potion effects with an icon, at most {@link #MAX_EFFECTS}
     * @param dodging it took the Dodge action and its next turn has not started yet
     */
    public record Entry(int entityId, Component name, int initiative, boolean player, boolean current, int hp, int maxHp,
                        List<Effect> effects, boolean dodging) {
        public Entry {
            effects = List.copyOf(effects.size() > MAX_EFFECTS ? effects.subList(0, MAX_EFFECTS) : effects);
        }

        static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM_CODEC = StreamCodec.of(
            (buf, e) -> {
                ByteBufCodecs.VAR_INT.encode(buf, e.entityId());
                ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, e.name());
                ByteBufCodecs.VAR_INT.encode(buf, e.initiative());
                ByteBufCodecs.BOOL.encode(buf, e.player());
                ByteBufCodecs.BOOL.encode(buf, e.current());
                ByteBufCodecs.VAR_INT.encode(buf, e.hp());
                ByteBufCodecs.VAR_INT.encode(buf, e.maxHp());
                EFFECTS_CODEC.encode(buf, e.effects());
                ByteBufCodecs.BOOL.encode(buf, e.dodging());
            },
            buf -> new Entry(
                ByteBufCodecs.VAR_INT.decode(buf),
                ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.BOOL.decode(buf),
                ByteBufCodecs.BOOL.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf),
                EFFECTS_CODEC.decode(buf),
                ByteBufCodecs.BOOL.decode(buf)));
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, TurnHudPayload> STREAM_CODEC = StreamCodec.of(
        (buf, p) -> {
            ByteBufCodecs.VAR_INT.encode(buf, p.encounterId());
            ByteBufCodecs.VAR_INT.encode(buf, p.round());
            ByteBufCodecs.VAR_INT.encode(buf, p.entries().size());
            for (Entry e : p.entries()) Entry.STREAM_CODEC.encode(buf, e);
            ByteBufCodecs.BOOL.encode(buf, p.myTurn());
            ByteBufCodecs.BOOL.encode(buf, p.actionAvailable());
            ByteBufCodecs.BOOL.encode(buf, p.bonusActionAvailable());
            ByteBufCodecs.VAR_INT.encode(buf, p.ticksLeft());
        },
        buf -> {
            int id = ByteBufCodecs.VAR_INT.decode(buf);
            int round = ByteBufCodecs.VAR_INT.decode(buf);
            int n = ByteBufCodecs.VAR_INT.decode(buf);
            if (n < 0 || n > MAX_ENTRIES) throw new IllegalArgumentException("turn_hud: bad entry count " + n);
            List<Entry> entries = new ArrayList<>(n);
            for (int i = 0; i < n; i++) entries.add(Entry.STREAM_CODEC.decode(buf));
            return new TurnHudPayload(id, round, entries,
                ByteBufCodecs.BOOL.decode(buf), ByteBufCodecs.BOOL.decode(buf), ByteBufCodecs.BOOL.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf));
        });

    public TurnHudPayload {
        entries = List.copyOf(entries.size() > MAX_ENTRIES ? entries.subList(0, MAX_ENTRIES) : entries);
    }

    public boolean inCombat() {
        return encounterId != 0;
    }

    /** Whether this participant is dodging. */
    public boolean isDodging(int entityId) {
        for (Entry e : entries) if (e.entityId() == entityId) return e.dodging();
        return false;
    }

    /** Copy with another ticks-left value (used to compare payloads while ignoring the countdown). */
    public TurnHudPayload withTicksLeft(int ticks) {
        return ticks == ticksLeft ? this
            : new TurnHudPayload(encounterId, round, entries, myTurn, actionAvailable, bonusActionAvailable, ticks);
    }

    /** True if both describe the same state, ignoring {@link #ticksLeft}. */
    public boolean sameStateAs(TurnHudPayload other) {
        return other != null && withTicksLeft(0).equals(other.withTicksLeft(0));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
