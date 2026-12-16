package io.github.ew2266.turnbase.server.sync;

import io.github.ew2266.turnbase.TurnbaseEngine;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Mod-bus setup: registers the turn HUD sync payload and the turn action payload. */
@EventBusSubscriber(modid = TurnbaseEngine.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class SyncSetup {
    private SyncSetup() { }

    @SubscribeEvent
    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        // Both handlers run on the main thread (HandlerThread.MAIN, the registrar default). The clientbound one only
        // stores plain values (no client class is loaded on a dedicated server).
        registrar.playToClient(TurnHudPayload.TYPE, TurnHudPayload.STREAM_CODEC,
                (payload, context) -> SyncedTurnState.accept(payload));
        registrar.playToServer(TurnActionPayload.TYPE, TurnActionPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer sp) TurnActionHandler.handle(sp, payload.action());
        });
    }
}
