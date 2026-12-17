package io.github.ew2266.battlemap.server.movement;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.server.service.BattleMapServices;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Mod-bus setup: registers the movement gate service and its sync payload. */
@EventBusSubscriber(modid = BattleMapMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class MovementSetup {
    private MovementSetup() { }

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        BattleMapServices.registerMovement(ServerMovementGate.INSTANCE);
    }

    @SubscribeEvent
    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        // Handler runs on the main (client) thread by default (HandlerThread.MAIN) and only stores plain values,
        // so no client class is loaded here.
        registrar.playToClient(MovementSyncPayload.TYPE, MovementSyncPayload.STREAM_CODEC,
                (payload, context) -> SyncedMovementState.accept(payload));
    }
}
