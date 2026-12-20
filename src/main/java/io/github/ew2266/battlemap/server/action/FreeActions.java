package io.github.ew2266.battlemap.server.action;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;

/**
 * Bar actions outside an encounter (tactical view; user decision 2026-12-19): they cost nothing, but happen at once
 * instead of taking vanilla's time (drawing a bow, eating), so each is followed by about as long a wait.
 */
final class FreeActions {
    private static final Map<UUID, Integer> READY_AT = new ConcurrentHashMap<>();

    private FreeActions() { }

    /** Available without an encounter. */
    static boolean allowed(ActionKind kind) {
        return switch (kind) {
            case ATTACK, SHOOT, THROW, USE, PLACE, PULL, JUMP -> true;
            case DODGE, OFFHAND_ATTACK, MACE_SMASH, DASH, END_TURN -> false;
        };
    }

    static boolean ready(ServerPlayer player) {
        // The second check: server ticks start again at 0 when another world is opened.
        int wait = READY_AT.getOrDefault(player.getUUID(), 0) - player.server.getTickCount();
        return wait <= 0 || wait > 32;
    }

    static void used(ServerPlayer player, ActionKind kind) {
        int ticks = switch (kind) {
            case USE -> 32; // eating and drinking
            case PLACE -> 4; // Minecraft.startUseItem
            case ATTACK -> 0; // vanilla's attack strength covers it
            default -> 20; // a full bow draw
        };
        READY_AT.put(player.getUUID(), player.server.getTickCount() + ticks);
    }

    static void forget(UUID player) {
        READY_AT.remove(player);
    }
}
