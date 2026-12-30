package io.github.ew2266.battlemap.server.action;

import io.github.ew2266.battlemap.BattleMapMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * Server → clients nearby: draw a creature moving from one place to another. The server itself moves it at once: a leaping
 * player when the leap lands, a pulled creature when the pull starts.
 *
 * @param height height of the arc's middle above the straight line
 * @param delay ticks until it starts moving
 * @param ticks how long it moves
 */
public record LeapPayload(int entityId, Vec3 from, Vec3 to, float height, int delay, int ticks) implements CustomPacketPayload {
    public static final Type<LeapPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(BattleMapMod.MODID, "leap"));

    public static final StreamCodec<FriendlyByteBuf, LeapPayload> STREAM_CODEC = StreamCodec.of(
        (buf, p) -> {
            buf.writeVarInt(p.entityId());
            buf.writeVec3(p.from());
            buf.writeVec3(p.to());
            buf.writeFloat(p.height());
            buf.writeVarInt(p.delay());
            buf.writeVarInt(p.ticks());
        },
        buf -> new LeapPayload(buf.readVarInt(), buf.readVec3(), buf.readVec3(), buf.readFloat(), buf.readVarInt(), buf.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
