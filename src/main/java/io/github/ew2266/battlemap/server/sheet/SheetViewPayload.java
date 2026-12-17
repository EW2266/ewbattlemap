package io.github.ew2266.battlemap.server.sheet;

import io.github.ew2266.battlemap.BattleMapMod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server → client: the receiving player's own character sheet, already computed (the client does no rules maths).
 * Lead-owned contract.
 *
 * @param scores          ability scores in {@code Ability} order (STR, DEX, CON, INT, WIS, CHA), 6 entries
 * @param chosen          the player has assigned their scores (false = still the defaults)
 * @param canEdit         the server would accept a new assignment now (false in combat)
 * @param level           character level
 * @param proficiencyBonus proficiency bonus
 * @param armorClass      current Armor Class
 * @param armorText       what the AC comes from, e.g. "Chain Mail + Shield" or "No armor"
 * @param speedFeet       walking speed in feet
 * @param hp              current hit points (= vanilla health, rounded up)
 * @param maxHp           max hit points (= vanilla max health)
 * @param initiativeBonus initiative bonus (DEX modifier)
 * @param attacks         attacks with what the player holds now (main hand, plus unarmed strike)
 */
public record SheetViewPayload(List<Integer> scores, boolean chosen, boolean canEdit, int level, int proficiencyBonus,
                               int armorClass, Component armorText, int speedFeet, int hp, int maxHp,
                               int initiativeBonus, List<AttackLine> attacks) implements CustomPacketPayload {
    public static final int MAX_ATTACKS = 8;
    public static final Type<SheetViewPayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(BattleMapMod.MODID, "sheet_view"));

    /** Before the first payload arrives. */
    public static final SheetViewPayload NOT_LOADED = new SheetViewPayload(List.of(10, 10, 10, 10, 10, 10), false,
        false, 1, 2, 10, Component.empty(), 30, 20, 20, 0, List.of());

    /**
     * One attack line.
     *
     * @param damageText dice and bonus as shown, e.g. "1d8+3" or "1+2"
     */
    public record AttackLine(Component name, int attackBonus, String damageText, String damageType, boolean ranged) {
        static final StreamCodec<RegistryFriendlyByteBuf, AttackLine> STREAM_CODEC = StreamCodec.of(
            (buf, a) -> {
                ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, a.name());
                ByteBufCodecs.VAR_INT.encode(buf, a.attackBonus());
                ByteBufCodecs.STRING_UTF8.encode(buf, a.damageText());
                ByteBufCodecs.STRING_UTF8.encode(buf, a.damageType());
                ByteBufCodecs.BOOL.encode(buf, a.ranged());
            },
            buf -> new AttackLine(ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.BOOL.decode(buf)));
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, SheetViewPayload> STREAM_CODEC = StreamCodec.of(
        (buf, p) -> {
            for (int i = 0; i < 6; i++) ByteBufCodecs.VAR_INT.encode(buf, p.scores().get(i));
            ByteBufCodecs.BOOL.encode(buf, p.chosen());
            ByteBufCodecs.BOOL.encode(buf, p.canEdit());
            ByteBufCodecs.VAR_INT.encode(buf, p.level());
            ByteBufCodecs.VAR_INT.encode(buf, p.proficiencyBonus());
            ByteBufCodecs.VAR_INT.encode(buf, p.armorClass());
            ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, p.armorText());
            ByteBufCodecs.VAR_INT.encode(buf, p.speedFeet());
            ByteBufCodecs.VAR_INT.encode(buf, p.hp());
            ByteBufCodecs.VAR_INT.encode(buf, p.maxHp());
            ByteBufCodecs.VAR_INT.encode(buf, p.initiativeBonus());
            ByteBufCodecs.VAR_INT.encode(buf, p.attacks().size());
            for (AttackLine a : p.attacks()) AttackLine.STREAM_CODEC.encode(buf, a);
        },
        buf -> {
            List<Integer> scores = new ArrayList<>(6);
            for (int i = 0; i < 6; i++) scores.add(ByteBufCodecs.VAR_INT.decode(buf));
            boolean chosen = ByteBufCodecs.BOOL.decode(buf);
            boolean canEdit = ByteBufCodecs.BOOL.decode(buf);
            int level = ByteBufCodecs.VAR_INT.decode(buf);
            int pb = ByteBufCodecs.VAR_INT.decode(buf);
            int ac = ByteBufCodecs.VAR_INT.decode(buf);
            Component armorText = ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf);
            int speed = ByteBufCodecs.VAR_INT.decode(buf);
            int hp = ByteBufCodecs.VAR_INT.decode(buf);
            int maxHp = ByteBufCodecs.VAR_INT.decode(buf);
            int init = ByteBufCodecs.VAR_INT.decode(buf);
            int n = ByteBufCodecs.VAR_INT.decode(buf);
            if (n < 0 || n > MAX_ATTACKS) throw new IllegalArgumentException("sheet_view: bad attack count " + n);
            List<AttackLine> attacks = new ArrayList<>(n);
            for (int i = 0; i < n; i++) attacks.add(AttackLine.STREAM_CODEC.decode(buf));
            return new SheetViewPayload(scores, chosen, canEdit, level, pb, ac, armorText, speed, hp, maxHp, init, attacks);
        });

    public SheetViewPayload {
        if (scores.size() != 6) throw new IllegalArgumentException("need 6 scores, got " + scores.size());
        scores = List.copyOf(scores);
        attacks = List.copyOf(attacks.size() > MAX_ATTACKS ? attacks.subList(0, MAX_ATTACKS) : attacks);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
