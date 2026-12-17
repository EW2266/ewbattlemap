package io.github.ew2266.battlemap.server.freeze;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.client.freeze.ClientFreezeState;
import io.github.ew2266.battlemap.server.service.BattleMapServices;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Mod-bus wiring for the freeze service: service registration and the sync payload. */
@EventBusSubscriber(modid = BattleMapMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class FreezeModEvents {
    private FreezeModEvents() { }

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        BattleMapServices.registerFreeze(EncounterFreezeService.INSTANCE);
    }

    @SubscribeEvent
    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        // Clientbound only. The handler body references the client class lazily: on a dedicated server the
        // handler is never invoked, so ClientFreezeState (and net.minecraft.client.*) is never loaded there.
        event.registrar("1").playToClient(FreezeSyncPayload.TYPE, FreezeSyncPayload.STREAM_CODEC,
                (payload, context) -> ClientFreezeState.handle(payload));
    }
}
