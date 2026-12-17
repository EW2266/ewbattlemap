package io.github.ew2266.battlemap.server.sheet;

import net.minecraft.server.level.ServerPlayer;

/** Server side of {@link SetAbilityScoresPayload}. Owned by the sheet worker. */
public final class SheetRequests {
    private SheetRequests() { }

    /** Validate and store a score assignment, then send the player a fresh sheet (accepted or not). */
    public static void handleSetScores(ServerPlayer player, SetAbilityScoresPayload payload) {
        // TODO sheet worker
    }
}
