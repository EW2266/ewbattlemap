package io.github.ew2266.battlemap.rules.path;

/**
 * Search limits and costs. Costs match what the server movement ledger charges (rules.turn.MovementLedger):
 * horizontal distance walked (a diagonal step costs sqrt 2) plus {@code jumpCost} per step up.
 *
 * @param maxCost   stop expanding paths that cost more than this (blocks); use the remaining movement budget, or a
 *                  free-roam cap outside combat
 * @param maxNodes  hard cap on expanded nodes (keeps a frame-rate path preview cheap)
 * @param jumpCost  cost of one step up (one jump), in blocks
 * @param maxDrop   highest drop allowed in one step, in blocks (vanilla takes no fall damage up to 3)
 * @param swimCost  cost of swimming one block, in blocks (at least 1)
 */
public record PathOptions(double maxCost, int maxNodes, double jumpCost, int maxDrop, double swimCost) {
    public PathOptions(double maxCost, int maxNodes, double jumpCost, int maxDrop) {
        this(maxCost, maxNodes, jumpCost, maxDrop, 1);
    }

    public static final PathOptions DEFAULT = new PathOptions(32.0, 4000, 1.0, 3);
}
