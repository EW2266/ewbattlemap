package io.github.ew2266.battlemap.server.sheet;

/**
 * The receiving side's copy of the latest {@link SheetViewPayload}. Written by the payload handler (main client
 * thread), read by {@code client.sheet}. No client-only imports (see {@code server.sync.SyncedTurnState}). Lead-owned.
 */
public final class SyncedSheetState {
    private static volatile SheetViewPayload current = SheetViewPayload.NOT_LOADED;
    private static volatile int version;

    private SyncedSheetState() { }

    static void accept(SheetViewPayload payload) {
        current = payload == null ? SheetViewPayload.NOT_LOADED : payload;
        version++;
    }

    /** Latest sheet; never null. */
    public static SheetViewPayload current() { return current; }
    /** Incremented on every received payload (lets an open screen refresh). */
    public static int version() { return version; }

    /** Back to "not loaded" (client disconnect). */
    public static void reset() { accept(SheetViewPayload.NOT_LOADED); }
}
