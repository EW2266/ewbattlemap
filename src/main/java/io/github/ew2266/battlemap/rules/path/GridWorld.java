package io.github.ew2266.battlemap.rules.path;

/**
 * What the path finder needs to know about the world, so {@code rules/} stays free of Minecraft. Lead-owned contract;
 * the Minecraft adapter lives in {@code client/tactical} (it reads the client level).
 */
public interface GridWorld {
    /** The body can occupy this cell: feet cell and the cell above are free to walk through (no collision). */
    boolean isPassable(int x, int y, int z);

    /** A creature can stand here: {@link #isPassable} and the block below gives support (a floor to walk on). */
    boolean canStandAt(int x, int y, int z);
}
