package io.github.ew2266.turnbase.server.sync;

import io.github.ew2266.turnbase.TurnbaseEngine;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client → server: a turn action requested by key binding. Handled by {@link TurnActionHandler}. */
public record TurnActionPayload(Action action) implements CustomPacketPayload {
    /** Wire ids are the ordinals: only append new values. */
    public enum Action {
        END_TURN, DASH;

        static Action byId(int id) {
            Action[] all = values();
            if (id < 0 || id >= all.length) throw new IllegalArgumentException("turn_action: unknown action " + id);
            return all[id];
        }
    }

    public static final Type<TurnActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(TurnbaseEngine.MODID, "turn_action"));

    public static final StreamCodec<ByteBuf, TurnActionPayload> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(id -> new TurnActionPayload(Action.byId(id)), p -> p.action().ordinal());

    public TurnActionPayload {
        java.util.Objects.requireNonNull(action, "action");
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
