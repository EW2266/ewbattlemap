package io.github.ew2266.battlemap.server.sync;

/**
 * The receiving side's copy of the latest {@link TurnHudPayload}. Written by the payload handler (main client thread),
 * read by {@code client.hud}. Kept free of client-only imports so the handler can be registered from common code
 * without loading client classes on a dedicated server.
 */
public final class SyncedTurnState {
    private static volatile TurnHudPayload current = TurnHudPayload.NOT_IN_COMBAT;
    private static volatile int version;

    private SyncedTurnState() { }

    static void accept(TurnHudPayload payload) {
        current = payload == null ? TurnHudPayload.NOT_IN_COMBAT : payload;
        version++;
    }

    /** Latest state; never null. */
    public static TurnHudPayload current() { return current; }
    public static boolean inCombat() { return current.inCombat(); }
    /** Incremented on every received payload, so the client can re-baseline its countdown. */
    public static int version() { return version; }

    /** Back to "not in combat" (client disconnect). */
    public static void reset() {
        accept(TurnHudPayload.NOT_IN_COMBAT);
    }
}
