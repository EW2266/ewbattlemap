package io.github.ew2266.battlemap.server.movement;

/**
 * The receiving side's copy of {@link MovementSyncPayload}. Written by the payload handler (main client thread),
 * read by {@code client.movement}. Kept free of client-only imports so the handler can be registered from common
 * code without loading client classes on a dedicated server.
 * <p>
 * {@code predictedRemaining} is reset to the server's value on every sync and decremented locally by the client
 * between syncs (smooth HUD and input gating).
 */
public final class SyncedMovementState {
    private static volatile int mode = MovementSyncPayload.MODE_FREE;
    private static volatile double predictedRemaining = Double.POSITIVE_INFINITY;
    private static volatile double jumpCost = ServerMovementGate.JUMP_COST;
    private static volatile double swimCost = 1;
    private static volatile int version;

    private SyncedMovementState() { }

    static void accept(MovementSyncPayload payload) {
        mode = payload.mode();
        predictedRemaining = payload.mode() == MovementSyncPayload.MODE_FREE ? Double.POSITIVE_INFINITY : payload.remaining();
        jumpCost = payload.jumpCost();
        swimCost = payload.swimCost();
        version++;
    }

    public static int mode() { return mode; }
    public static boolean isLocked() { return mode == MovementSyncPayload.MODE_LOCKED; }
    public static boolean isInTurn() { return mode == MovementSyncPayload.MODE_TURN; }
    public static double predictedRemaining() { return predictedRemaining; }
    public static double jumpCost() { return jumpCost; }
    /** What swimming one block costs; 1 outside my turn. */
    public static double swimCost() { return isInTurn() ? swimCost : 1; }
    /** Incremented on every server sync, so the client can re-baseline its local prediction. */
    public static int version() { return version; }

    /** Client-side prediction: subtract locally observed movement. */
    public static void spend(double blocks) {
        if (mode == MovementSyncPayload.MODE_TURN) predictedRemaining = Math.max(0, predictedRemaining - blocks);
    }

    /** Back to the free state (client disconnect). */
    public static void reset() {
        accept(new MovementSyncPayload(MovementSyncPayload.MODE_FREE, 0, ServerMovementGate.JUMP_COST, 1));
    }
}
