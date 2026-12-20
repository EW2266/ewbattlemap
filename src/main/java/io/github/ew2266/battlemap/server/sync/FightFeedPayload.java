package io.github.ew2266.battlemap.server.sync;

import io.github.ew2266.battlemap.BattleMapMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server → client: one line for the fight feed on the right side of the screen (instead of chat). */
public record FightFeedPayload(Component message) implements CustomPacketPayload {
    public static final Type<FightFeedPayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(BattleMapMod.MODID, "fight_feed"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FightFeedPayload> STREAM_CODEC =
        ComponentSerialization.TRUSTED_STREAM_CODEC.map(FightFeedPayload::new, FightFeedPayload::message);

    /** Shows {@code message} in the player's feed. */
    public static void send(ServerPlayer player, Component message) {
        // Mock GameTest players have no channel; sending would throw.
        if (player.connection != null && player.connection.hasChannel(TYPE)) {
            PacketDistributor.sendToPlayer(player, new FightFeedPayload(message));
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
