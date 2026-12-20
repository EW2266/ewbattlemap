package io.github.ew2266.battlemap.server.action;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.server.encounter.CombatEncounter;
import io.github.ew2266.battlemap.server.encounter.EncounterManager;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Sends each player their {@link ActionBarPayload} whenever it changes (lead decision 5: a cheap rebuild each
 * tick, send only on change): the bar on their turn, {@link ActionBarPayload#EMPTY} off their turn, and the
 * free actions outside combat. Runs after the encounter tick (LOWEST on ServerTickEvent.Post), like TurnHudSync. Server thread.
 */
@EventBusSubscriber(modid = BattleMapMod.MODID)
public final class ActionBarSync {
    private static final Map<UUID, ActionBarPayload> SENT = new HashMap<>();

    private ActionBarSync() { }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Set<UUID> seen = new HashSet<>();
        for (CombatEncounter enc : EncounterManager.encounters()) {
            if (enc.isEnded()) continue;
            for (Entity member : enc.members()) {
                if (!(member instanceof ServerPlayer sp) || sp.hasDisconnected() || !seen.add(sp.getUUID())) continue;
                sync(sp, ActionBar.build(enc, sp));
            }
        }
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) { // outside encounters: the free actions
            if (sp.hasDisconnected() || !seen.add(sp.getUUID())) continue;
            sync(sp, ActionBar.build(null, sp));
        }
        var it = SENT.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            if (seen.contains(e.getKey())) continue;
            it.remove();
            ServerPlayer sp = server.getPlayerList().getPlayer(e.getKey());
            if (sp != null && !sp.hasDisconnected() && !e.getValue().entries().isEmpty()) send(sp, ActionBarPayload.EMPTY);
        }
    }

    private static void sync(ServerPlayer sp, ActionBarPayload payload) {
        ActionBarPayload last = SENT.get(sp.getUUID());
        if (last == null ? !payload.entries().isEmpty() : !ActionBar.same(last, payload)) send(sp, payload);
        SENT.put(sp.getUUID(), payload);
    }

    private static void send(ServerPlayer player, ActionBarPayload payload) {
        // Mock GameTest players and clients without the mod have no channel; sending would throw.
        if (player.connection != null && player.connection.hasChannel(ActionBarPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SENT.remove(event.getEntity().getUUID());
        FreeActions.forget(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        SENT.clear();
    }
}
