package io.github.ew2266.battlemap.server.service;

import net.minecraft.server.level.ServerPlayer;

/**
 * Enforces player movement during encounters (spike S2). Lead-owned contract; implemented in {@code server.movement}.
 */
public interface MovementGate {
    /** The player's turn starts with this movement budget in blocks (1 block = 5 ft). */
    void startTurn(ServerPlayer player, double budgetBlocks);

    /** Like {@link #startTurn(ServerPlayer, double)}; each block swum costs {@code swimCost} blocks. */
    void startTurn(ServerPlayer player, double budgetBlocks, double swimCost);

    /** Add budget during the turn (e.g. Dash). */
    void addBudget(ServerPlayer player, double blocks);

    /** Change the budget during the turn, up or down (Speed or Slowness gained or lost). */
    void adjustBudget(ServerPlayer player, double delta);

    /** Off-turn: the player must stay where they are. */
    void lock(ServerPlayer player);

    /** Encounter over for this player: remove all restrictions. */
    void release(ServerPlayer player);

    /** Remaining movement this turn in blocks; 0 when locked, +infinity when not in an encounter. */
    double remaining(ServerPlayer player);

    /** Blocks the player walked this turn since their last leap (a running start). */
    double runUp(ServerPlayer player);

    /** Charges a leap's flat movement cost and starts the run-up again; the move itself must be exempt. */
    void chargeLeap(ServerPlayer player, double blocks);

    MovementGate NO_OP = new MovementGate() {
        @Override public void startTurn(ServerPlayer player, double budgetBlocks) { }
        @Override public void startTurn(ServerPlayer player, double budgetBlocks, double swimCost) { }
        @Override public void addBudget(ServerPlayer player, double blocks) { }
        @Override public void adjustBudget(ServerPlayer player, double delta) { }
        @Override public void lock(ServerPlayer player) { }
        @Override public void release(ServerPlayer player) { }
        @Override public double runUp(ServerPlayer player) { return 0; }
        @Override public void chargeLeap(ServerPlayer player, double blocks) { }
        @Override public double remaining(ServerPlayer player) { return Double.POSITIVE_INFINITY; }
    };
}
