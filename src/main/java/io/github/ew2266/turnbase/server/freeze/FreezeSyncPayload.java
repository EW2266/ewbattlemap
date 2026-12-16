package io.github.ew2266.turnbase.server.freeze;

import io.github.ew2266.turnbase.TurnbaseEngine;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server → client: these entity ids are now frozen ({@code frozen = true}) or unfrozen ({@code false}).
 * Entity ids are unique per server across dimensions, so the client keeps a flat id set.
 */
public record FreezeSyncPayload(boolean frozen, List<Integer> entityIds) implements CustomPacketPayload {
    public static final Type<FreezeSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(TurnbaseEngine.MODID, "freeze_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FreezeSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, FreezeSyncPayload::frozen,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), FreezeSyncPayload::entityIds,
            FreezeSyncPayload::new);

    public FreezeSyncPayload {
        entityIds = List.copyOf(entityIds);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
