package io.github.ew2266.turnbase.server.freeze;

import io.github.ew2266.turnbase.TurnbaseEngine;
import io.github.ew2266.turnbase.client.freeze.ClientFreezeState;
import io.github.ew2266.turnbase.server.service.TurnbaseServices;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Mod-bus wiring for the freeze service: service registration and the sync payload. */
@EventBusSubscriber(modid = TurnbaseEngine.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class FreezeModEvents {
    private FreezeModEvents() { }

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        TurnbaseServices.registerFreeze(EncounterFreezeService.INSTANCE);
    }

    @SubscribeEvent
    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        // Clientbound only. The handler body references the client class lazily: on a dedicated server the
        // handler is never invoked, so ClientFreezeState (and net.minecraft.client.*) is never loaded there.
        event.registrar("1").playToClient(FreezeSyncPayload.TYPE, FreezeSyncPayload.STREAM_CODEC,
                (payload, context) -> ClientFreezeState.handle(payload));
    }
}
