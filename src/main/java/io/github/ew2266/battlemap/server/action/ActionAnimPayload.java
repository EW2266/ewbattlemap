package io.github.ew2266.battlemap.server.action;

import io.github.ew2266.battlemap.BattleMapMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server → clients nearby: a player starts a bar action (or, with {@code total} 0, breaks it off). Only for drawing.
 *
 * @param target the creature aimed at, or {@link UseActionPayload#NO_ENTITY}
 */
public record ActionAnimPayload(int entityId, ActionKind kind, boolean offHand, int target, int impact, int total)
        implements CustomPacketPayload {
    public static final Type<ActionAnimPayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(BattleMapMod.MODID, "action_anim"));

    public static final StreamCodec<FriendlyByteBuf, ActionAnimPayload> STREAM_CODEC = StreamCodec.of(
        (buf, p) -> {
            buf.writeVarInt(p.entityId());
            buf.writeVarInt(p.kind().ordinal());
            buf.writeBoolean(p.offHand());
            buf.writeInt(p.target());
            buf.writeVarInt(p.impact());
            buf.writeVarInt(p.total());
        },
        buf -> new ActionAnimPayload(buf.readVarInt(), ActionKind.byId(buf.readVarInt()), buf.readBoolean(), buf.readInt(),
            buf.readVarInt(), buf.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** To every player who can see {@code from}, themselves included. */
    static void sendNearby(net.minecraft.world.entity.Entity from, CustomPacketPayload payload) {
        if (!(from.level() instanceof net.minecraft.server.level.ServerLevel level)) return;
        for (ServerPlayer viewer : level.players()) {
            if (viewer.distanceToSqr(from) < 128 * 128 && viewer.connection != null && viewer.connection.hasChannel(payload.type())) {
                PacketDistributor.sendToPlayer(viewer, payload);
            }
        }
    }
}
