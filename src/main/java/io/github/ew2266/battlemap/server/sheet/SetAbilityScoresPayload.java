package io.github.ew2266.battlemap.server.sheet;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.rules.combat.AbilityScoreRules;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client → server: "assign my ability scores". The server validates everything (method rules, not in combat) and
 * answers with a fresh {@link SheetViewPayload} either way. Lead-owned contract.
 *
 * @param scores 6 scores in {@code Ability} order
 */
public record SetAbilityScoresPayload(AbilityScoreRules.Method method, List<Integer> scores) implements CustomPacketPayload {
    public static final Type<SetAbilityScoresPayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(BattleMapMod.MODID, "set_ability_scores"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SetAbilityScoresPayload> STREAM_CODEC = StreamCodec.of(
        (buf, p) -> {
            ByteBufCodecs.VAR_INT.encode(buf, p.method().ordinal());
            for (int i = 0; i < 6; i++) ByteBufCodecs.VAR_INT.encode(buf, p.scores().get(i));
        },
        buf -> {
            int m = ByteBufCodecs.VAR_INT.decode(buf);
            AbilityScoreRules.Method[] methods = AbilityScoreRules.Method.values();
            if (m < 0 || m >= methods.length) throw new IllegalArgumentException("set_ability_scores: bad method " + m);
            List<Integer> scores = new ArrayList<>(6);
            for (int i = 0; i < 6; i++) scores.add(ByteBufCodecs.VAR_INT.decode(buf));
            return new SetAbilityScoresPayload(methods[m], scores);
        });

    public SetAbilityScoresPayload {
        if (scores.size() != 6) throw new IllegalArgumentException("need 6 scores, got " + scores.size());
        scores = List.copyOf(scores);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
