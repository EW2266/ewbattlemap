package io.github.ew2266.battlemap.server.sync;

import io.github.ew2266.battlemap.BattleMapMod;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Mod-bus setup: registers the turn HUD sync payload and the turn action payload. */
@EventBusSubscriber(modid = BattleMapMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class SyncSetup {
    private SyncSetup() { }

    @SubscribeEvent
    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        // Both handlers run on the main thread (HandlerThread.MAIN, the registrar default). The clientbound one only
        // stores plain values (no client class is loaded on a dedicated server).
        registrar.playToClient(TurnHudPayload.TYPE, TurnHudPayload.STREAM_CODEC,
                (payload, context) -> SyncedTurnState.accept(payload));
        registrar.playToClient(FightFeedPayload.TYPE, FightFeedPayload.STREAM_CODEC,
                (payload, context) -> SyncedFightFeed.accept(payload));
        registrar.playToServer(TurnActionPayload.TYPE, TurnActionPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer sp) io.github.ew2266.battlemap.server.action.ActionWindup.turnAction(sp, payload.action());
        });
        // Action bar (docs/proposals/action-bar.md).
        registrar.playToClient(io.github.ew2266.battlemap.server.action.ActionBarPayload.TYPE,
                io.github.ew2266.battlemap.server.action.ActionBarPayload.STREAM_CODEC,
                (payload, context) -> io.github.ew2266.battlemap.server.action.SyncedActionBar.accept(payload));
        registrar.playToClient(io.github.ew2266.battlemap.server.action.LeapPayload.TYPE,
                io.github.ew2266.battlemap.server.action.LeapPayload.STREAM_CODEC,
                (payload, context) -> io.github.ew2266.battlemap.server.action.SyncedLeaps.accept(payload));
        registrar.playToClient(io.github.ew2266.battlemap.server.action.ActionAnimPayload.TYPE,
                io.github.ew2266.battlemap.server.action.ActionAnimPayload.STREAM_CODEC,
                (payload, context) -> io.github.ew2266.battlemap.server.action.SyncedActions.accept(payload));
        registrar.playToServer(io.github.ew2266.battlemap.server.action.UseActionPayload.TYPE,
                io.github.ew2266.battlemap.server.action.UseActionPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer sp) io.github.ew2266.battlemap.server.action.ActionWindup.request(sp, payload);
        });
    }
}
