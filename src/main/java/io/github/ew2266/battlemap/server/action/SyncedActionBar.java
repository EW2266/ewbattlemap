package io.github.ew2266.battlemap.server.action;

/**
 * Client-side holder of the last {@link ActionBarPayload} (plain values, so it is safe to load on a dedicated server;
 * same pattern as SyncedTurnState). Written on the client main thread by the payload handler. Lead-owned contract.
 */
public final class SyncedActionBar {
    private static volatile ActionBarPayload current = ActionBarPayload.EMPTY;

    private SyncedActionBar() { }

    public static void accept(ActionBarPayload payload) {
        current = payload;
    }

    public static ActionBarPayload current() {
        return current;
    }
}
