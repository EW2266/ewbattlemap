package io.github.ew2266.battlemap.rules.path;

/**
 * The Jump action's geometry on the grid (pure Java, JUnit-tested). Used by the client preview and the server, so both
 * always agree.
 * <p>
 * A leap goes straight from cell centre to cell centre: up by {@link #MAX_RISE} (or flat when there is no headroom),
 * across, and down onto the landing cell. Every column the body passes over must be free at that height, so a leap
 * crosses holes, fluids and blocks up to 1 high, but not fences or walls.
 */
public final class Leap {
    /** Highest obstacle crossed and highest step up, in blocks. */
    public static final int MAX_RISE = 1;
    /** Furthest landing below the start, in blocks (vanilla takes no fall damage up to 3). */
    public static final int MAX_DROP = 3;
    /** Half the width of a player. */
    private static final double HALF_WIDTH = 0.3;
    private static final double EPS = 1.0E-6;

    public enum Status { OK, SAME_CELL, TOO_FAR, TOO_HIGH, TOO_DEEP, NO_FOOTING, BLOCKED }

    /** @param rise blocks gained before crossing (only meaningful when OK) */
    public record Result(Status status, int rise) {
        public boolean ok() { return status == Status.OK; }
    }

    private Leap() { }

    /** Can a creature on {@code from} leap to {@code to} (both feet cells) when it jumps {@code range} blocks far? */
    public static Result check(GridWorld world, Cell from, Cell to, double range) {
        if (from.x() == to.x() && from.z() == to.z()) return fail(Status.SAME_CELL);
        if (Math.hypot(to.x() - from.x(), to.z() - from.z()) > range + EPS) return fail(Status.TOO_FAR);
        int up = to.y() - from.y();
        if (up > MAX_RISE) return fail(Status.TOO_HIGH);
        if (up < -MAX_DROP) return fail(Status.TOO_DEEP);
        if (!world.canStandAt(to.x(), to.y(), to.z()) || world.isWater(to.x(), to.y(), to.z())) return fail(Status.NO_FOOTING);
        for (int rise = MAX_RISE; rise >= Math.max(0, up); rise--) {
            if (clear(world, from, to, rise)) return new Result(Status.OK, rise);
        }
        return fail(Status.BLOCKED);
    }

    private static Result fail(Status status) {
        return new Result(status, 0);
    }

    private static boolean clear(GridWorld world, Cell from, Cell to, int rise) {
        int y = from.y() + rise;
        for (int h = from.y() + 1; h <= y; h++) {
            if (!world.isPassable(from.x(), h, from.z())) return false;
        }
        for (int h = y; h >= to.y(); h--) {
            if (!world.isPassable(to.x(), h, to.z())) return false;
        }
        double dx = to.x() - from.x(), dz = to.z() - from.z();
        int steps = (int) Math.ceil(Math.hypot(dx, dz) * 10);
        for (int i = 1; i < steps; i++) {
            double x = from.x() + 0.5 + dx * i / steps, z = from.z() + 0.5 + dz * i / steps;
            for (int corner = 0; corner < 4; corner++) {
                int cx = (int) Math.floor(x + ((corner & 1) == 0 ? -HALF_WIDTH : HALF_WIDTH));
                int cz = (int) Math.floor(z + ((corner & 2) == 0 ? -HALF_WIDTH : HALF_WIDTH));
                if (cx == from.x() && cz == from.z()) continue;
                if (!world.isPassable(cx, y, cz)) return false;
            }
        }
        return true;
    }

    /** Height of the drawn arc's middle above the straight line from start to landing. */
    public static double arcHeight(int rise) {
        return rise > 0 ? 1.4 : 0.4;
    }

    /** Extra height at {@code t} (0 = start, 1 = landing) of an arc {@code height} high. */
    public static double arcLift(double t, double height) {
        return 4 * height * t * (1 - t);
    }
}
