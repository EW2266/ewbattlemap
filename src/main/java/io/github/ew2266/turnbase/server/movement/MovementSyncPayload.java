package io.github.ew2266.turnbase.server.movement;

import io.github.ew2266.turnbase.TurnbaseEngine;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server → client: the player's movement gate state. Sent on turn start, lock, release, budget changes,
 * corrections and periodically while the remaining budget changes.
 *
 * @param mode {@link #MODE_FREE}, {@link #MODE_TURN} or {@link #MODE_LOCKED}
 * @param remaining remaining budget in blocks (0 when locked, ignored when free)
 * @param jumpCost flat jump cost in blocks
 */
public record MovementSyncPayload(int mode, double remaining, double jumpCost) implements CustomPacketPayload {
    public static final int MODE_FREE = 0;
    public static final int MODE_TURN = 1;
    public static final int MODE_LOCKED = 2;

    public static final Type<MovementSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(TurnbaseEngine.MODID, "movement_sync"));

    public static final StreamCodec<ByteBuf, MovementSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MovementSyncPayload::mode,
            ByteBufCodecs.DOUBLE, MovementSyncPayload::remaining,
            ByteBufCodecs.DOUBLE, MovementSyncPayload::jumpCost,
            MovementSyncPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
