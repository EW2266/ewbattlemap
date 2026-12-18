package io.github.ew2266.battlemap.server.action;

import net.minecraft.server.level.ServerPlayer;

/**
 * Server side of {@link UseActionPayload}. STUB (lead): W1 implements it (docs/proposals/action-bar.md,
 * docs/proposals/action-bar-plan.md). Server thread.
 */
public final class ActionHandler {
    private ActionHandler() { }

    /** Runs the action for the player; failures go to the player's action bar text. Returns true on success. */
    public static boolean handle(ServerPlayer player, UseActionPayload payload) {
        return false; // TODO W1
    }
}
