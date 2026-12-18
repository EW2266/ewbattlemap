package io.github.ew2266.battlemap.server.action;

import io.github.ew2266.battlemap.BattleMapMod;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client → server: run an action from the action bar. The server checks everything again (turn, hands, cost,
 * range, line of sight). Lead-owned contract.
 *
 * @param kind         the action
 * @param offHand      use the off-hand item (as the bar entry said)
 * @param targetEntity network id of the target creature, or {@link #NO_ENTITY}
 * @param targetBlock  target block (THROW at a block, ender pearl), if any
 */
public record UseActionPayload(ActionKind kind, boolean offHand, int targetEntity, Optional<BlockPos> targetBlock)
    implements CustomPacketPayload {
    public static final int NO_ENTITY = -1;

    public static final Type<UseActionPayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(BattleMapMod.MODID, "use_action"));

    public static final StreamCodec<FriendlyByteBuf, UseActionPayload> STREAM_CODEC = StreamCodec.of(
        (buf, p) -> {
            ByteBufCodecs.VAR_INT.encode(buf, p.kind().ordinal());
            ByteBufCodecs.BOOL.encode(buf, p.offHand());
            ByteBufCodecs.VAR_INT.encode(buf, p.targetEntity());
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC).encode(buf, p.targetBlock());
        },
        buf -> new UseActionPayload(ActionKind.byId(ByteBufCodecs.VAR_INT.decode(buf)), ByteBufCodecs.BOOL.decode(buf),
            ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.optional(BlockPos.STREAM_CODEC).decode(buf)));

    public UseActionPayload {
        java.util.Objects.requireNonNull(kind, "kind");
        java.util.Objects.requireNonNull(targetBlock, "targetBlock");
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
