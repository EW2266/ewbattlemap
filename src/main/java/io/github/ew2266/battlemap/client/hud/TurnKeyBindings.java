package io.github.ew2266.battlemap.client.hud;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.server.sync.SyncedFightFeed;
import io.github.ew2266.battlemap.server.sync.SyncedTurnState;
import io.github.ew2266.battlemap.server.sync.TurnActionPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Turn key bindings outside the tactical view ({@link ActionKeys} has the ones in it): End turn (default R) and Dash (default G); vanilla binds neither key (Options.java key list).
 * Presses are only sent while in combat; the server decides and answers failures on the action bar.
 */
public final class TurnKeyBindings {
    public static final String CATEGORY = "key.categories.ewbattlemap";

    public static final KeyMapping END_TURN = new KeyMapping("key.ewbattlemap.end_turn", KeyConflictContext.IN_GAME,
        InputConstants.Type.KEYSYM, InputConstants.KEY_R, CATEGORY);
    public static final KeyMapping DASH = new KeyMapping("key.ewbattlemap.dash", KeyConflictContext.IN_GAME,
        InputConstants.Type.KEYSYM, InputConstants.KEY_G, CATEGORY);

    private TurnKeyBindings() { }

    @EventBusSubscriber(modid = BattleMapMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModEvents {
        private ModEvents() { }

        @SubscribeEvent
        public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
            event.register(END_TURN);
            event.register(DASH);
        }
    }

    @EventBusSubscriber(modid = BattleMapMod.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
    public static final class GameEvents {
        private GameEvents() { }

        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            // Always drain the click queues so presses made outside combat don't fire later.
            while (END_TURN.consumeClick()) send(TurnActionPayload.Action.END_TURN);
            while (DASH.consumeClick()) send(TurnActionPayload.Action.DASH);
        }

        @SubscribeEvent
        public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
            SyncedTurnState.reset();
            SyncedFightFeed.clear();
        }

        private static void send(TurnActionPayload.Action action) {
            Minecraft mc = Minecraft.getInstance();
            ClientPacketListener connection = mc.getConnection();
            if (mc.player == null || connection == null || !SyncedTurnState.inCombat()) return;
            if (!connection.hasChannel(TurnActionPayload.TYPE)) return; // server without the mod
            PacketDistributor.sendToServer(new TurnActionPayload(action));
        }
    }
}
