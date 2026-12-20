package io.github.ew2266.battlemap.rules.path;

import java.util.HashSet;
import java.util.Set;

/** In-memory block world for path tests: a set of solid blocks. Bodies are 2 blocks high. */
final class TestWorld implements GridWorld {
    private final Set<Long> solid = new HashSet<>();
    private final Set<Long> water = new HashSet<>();

    private static long key(int x, int y, int z) {
        return ((long) (x & 0xFFFFFF) << 40) | ((long) (z & 0xFFFFFF) << 16) | (y & 0xFFFF);
    }

    boolean isSolid(int x, int y, int z) {
        return solid.contains(key(x, y, z));
    }

    TestWorld set(int x, int y, int z) {
        solid.add(key(x, y, z));
        return this;
    }

    TestWorld clear(int x, int y, int z) {
        solid.remove(key(x, y, z));
        return this;
    }

    TestWorld fill(int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    set(x, y, z);
                }
            }
        }
        return this;
    }

    /**
     * ASCII plan on a stone floor at y=0 (feet at y=1). Row index = z, column = x. {@code .} floor, {@code #} wall
     * (solid at y=1 and 2), {@code ' '} hole (no floor), {@code s} step (solid at y=1 only: stand on it at y=2),
     * {@code w} water with its surface at y=0 and nothing below.
     */
    static TestWorld ascii(String... rows) {
        TestWorld w = new TestWorld();
        for (int z = 0; z < rows.length; z++) {
            String row = rows[z];
            for (int x = 0; x < row.length(); x++) {
                char c = row.charAt(x);
                if (c == 'w') {
                    w.water.add(key(x, 0, z));
                } else if (c != ' ') {
                    w.set(x, 0, z);
                }
                if (c == '#') {
                    w.set(x, 1, z).set(x, 2, z);
                } else if (c == 's') {
                    w.set(x, 1, z);
                }
            }
        }
        return w;
    }

    @Override
    public boolean isPassable(int x, int y, int z) {
        return !isSolid(x, y, z) && !isSolid(x, y + 1, z);
    }

    @Override
    public boolean canStandAt(int x, int y, int z) {
        return isPassable(x, y, z) && (isSolid(x, y - 1, z) || isWater(x, y, z));
    }

    @Override
    public boolean isSwimming(int x, int y, int z) {
        return isWater(x, y, z) && !isSolid(x, y - 1, z);
    }

    @Override
    public boolean isWater(int x, int y, int z) {
        return water.contains(key(x, y, z));
    }
}
