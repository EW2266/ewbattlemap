package io.github.ew2266.battlemap.rules.path;

import java.util.List;

/**
 * A found path: cells from start (first) to goal (last), inclusive.
 *
 * @param cells          the cells to walk through, in order
 * @param horizontalBlocks horizontal length (sum of step lengths; diagonal = sqrt 2)
 * @param jumps          number of steps up
 * @param cost           horizontalBlocks (swimming counted at its cost) + jumps * jumpCost: what the movement budget will be charged
 */
public record PathResult(List<Cell> cells, double horizontalBlocks, int jumps, double cost) {
    public PathResult {
        cells = List.copyOf(cells);
    }
}
