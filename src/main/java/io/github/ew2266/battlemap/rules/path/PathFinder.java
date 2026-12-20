package io.github.ew2266.battlemap.rules.path;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Grid path finding for click-to-move and the path preview (pure Java, JUnit-tested). Lead-owned signature; the
 * implementation is owned by the path worker.
 *
 * <p>A* over feet cells. Node data lives in primitive arrays, cells are packed into {@code long} keys and looked up in
 * an open-addressing map, so a search allocates a handful of arrays and no per-node objects. The heuristic is the
 * octile horizontal distance plus {@code jumpCost} per block the goal is higher (each step up climbs one block and
 * costs {@code 1 + jumpCost}; a hop costs {@code 2 + jumpCost}); it is admissible and consistent, so a node is final once expanded. Ties in the open list
 * are broken by lower heuristic, then by insertion order, so results are deterministic.
 */
public final class PathFinder {
    private PathFinder() { }

    static final double SQRT2 = Math.sqrt(2.0);
    private static final double EPS = 1e-9;

    /** Orthogonal directions first, then diagonals; fixed order keeps results deterministic. */
    private static final int[] DX = {1, -1, 0, 0, 1, 1, -1, -1};
    private static final int[] DZ = {0, 0, 1, -1, 1, -1, 1, -1};

    /**
     * Cheapest path from {@code start} to {@code goal} (both feet cells), or empty if there is none within the options'
     * limits. Moves: the 8 horizontal neighbours at the same height (a diagonal only if both orthogonal neighbours are
     * passable: no corner cutting), one step up (a jump, needs headroom), a drop of 1..maxDrop blocks, or a
     * hop: a jump straight over a 1-wide hole (also water or lava) to the same height.
     */
    public static Optional<PathResult> find(GridWorld world, Cell start, Cell goal, PathOptions options) {
        if (!world.canStandAt(goal.x(), goal.y(), goal.z())) {
            return Optional.empty();
        }
        if (start.equals(goal)) {
            return Optional.of(new PathResult(List.of(start), 0.0, 0, 0.0));
        }
        return new Search(world, start, goal, options).run();
    }

    /** True if going from {@code a} to the next path cell {@code b} is a hop over a hole. */
    public static boolean isHop(Cell a, Cell b) {
        return Math.abs(a.x() - b.x()) + Math.abs(a.z() - b.z()) == 2 && (a.x() == b.x() || a.z() == b.z());
    }

    /** What a step costs per block: half of it is in the first cell, half in the second. */
    public static double swimFactor(GridWorld world, Cell a, Cell b, double swimCost) {
        return swimFactor(world, a.x(), a.y(), a.z(), b.x(), b.y(), b.z(), swimCost);
    }

    private static double swimFactor(GridWorld world, int ax, int ay, int az, int bx, int by, int bz, double swimCost) {
        if (swimCost == 1) return 1;
        return ((world.isSwimming(ax, ay, az) ? swimCost : 1) + (world.isSwimming(bx, by, bz) ? swimCost : 1)) / 2;
    }

    /** One search's state: primitive node arrays, a long-keyed index map and a binary heap with lazy deletion. */
    private static final class Search {
        private final GridWorld world;
        private final Cell start;
        private final int gx;
        private final int gy;
        private final int gz;
        private final double maxCost;
        private final int maxNodes;
        private final double jumpCost;
        private final int maxDrop;
        private final double swimCost;

        // nodes
        private int nodeCount;
        private int[] nx = new int[256];
        private int[] ny = new int[256];
        private int[] nz = new int[256];
        private double[] g = new double[256];
        private int[] parent = new int[256];
        private boolean[] closed = new boolean[256];

        // open-addressing map: packed cell -> node index + 1 (0 = empty)
        private long[] mapKeys = new long[1024];
        private int[] mapVals = new int[1024];
        private int mapSize;

        // heap of (f, h, seq, node)
        private int heapSize;
        private double[] hf = new double[256];
        private double[] hh = new double[256];
        private long[] hseq = new long[256];
        private int[] hnode = new int[256];
        private long seqCounter;

        Search(GridWorld world, Cell start, Cell goal, PathOptions o) {
            this.world = world;
            this.start = start;
            this.gx = goal.x();
            this.gy = goal.y();
            this.gz = goal.z();
            this.maxCost = o.maxCost();
            this.maxNodes = o.maxNodes();
            this.jumpCost = o.jumpCost();
            this.maxDrop = o.maxDrop();
            this.swimCost = o.swimCost();
        }

        Optional<PathResult> run() {
            int s = addNode(start.x(), start.y(), start.z(), 0.0, -1);
            push(s, heuristic(start.x(), start.y(), start.z()));
            int expanded = 0;
            while (heapSize > 0) {
                int n = pop();
                if (closed[n]) {
                    continue;
                }
                closed[n] = true;
                int x = nx[n];
                int y = ny[n];
                int z = nz[n];
                if (x == gx && y == gy && z == gz) {
                    return Optional.of(build(n));
                }
                if (++expanded > maxNodes) {
                    return Optional.empty();
                }
                expand(n, x, y, z);
            }
            return Optional.empty();
        }

        private void expand(int n, int x, int y, int z) {
            double base = g[n];
            boolean headroom = world.isPassable(x, y + 1, z);
            for (int d = 0; d < 8; d++) {
                int dx = DX[d];
                int dz = DZ[d];
                int tx = x + dx;
                int tz = z + dz;
                boolean diagonal = dx != 0 && dz != 0;
                double step = diagonal ? SQRT2 : 1.0;
                if (diagonal && !(world.isPassable(x + dx, y, z) && world.isPassable(x, y, z + dz))) {
                    continue; // no corner cutting (walk or drop)
                }
                if (world.isPassable(tx, y, tz)) {
                    if (world.canStandAt(tx, y, tz)) {
                        relax(n, tx, y, tz, base + step * swimFactor(world, x, y, z, tx, y, tz, swimCost));
                    } else {
                        // drop: fall straight down to the first standable cell within maxDrop
                        for (int dy = 1; dy <= maxDrop; dy++) {
                            int ty = y - dy;
                            if (!world.isPassable(tx, ty, tz)) {
                                break;
                            }
                            if (world.canStandAt(tx, ty, tz)) {
                                relax(n, tx, ty, tz, base + step * swimFactor(world, x, y, z, tx, ty, tz, swimCost));
                                break;
                            }
                        }
                        if (!diagonal && headroom && canHop(x, y, z, dx, dz)) {
                            relax(n, x + 2 * dx, y, z + 2 * dz, base + 2.0 + jumpCost);
                        }
                    }
                } else if (!diagonal && headroom && world.canStandAt(tx, y + 1, tz)) {
                    relax(n, tx, y + 1, tz, base + swimFactor(world, x, y, z, tx, y + 1, tz, swimCost) + jumpCost); // step up: one jump
                }
            }
        }

        /** The next cell is open with nothing to stand on: is it a hole (not e.g. fire on the floor) with a landing behind it? */
        private boolean canHop(int x, int y, int z, int dx, int dz) {
            int mx = x + dx, mz = z + dz, tx = mx + dx, tz = mz + dz;
            return !world.isWater(x, y, z) && !world.isWater(tx, y, tz) && world.isPassable(mx, y - 1, mz) && world.isPassable(mx, y + 1, mz)
                && world.canStandAt(tx, y, tz) && world.isPassable(tx, y + 1, tz);
        }

        private void relax(int from, int x, int y, int z, double cost) {
            if (cost > maxCost + EPS) {
                return;
            }
            long key = pack(x, y, z);
            int idx = mapGet(key);
            if (idx >= 0) {
                if (closed[idx] || cost >= g[idx] - EPS) {
                    return;
                }
                g[idx] = cost;
                parent[idx] = from;
            } else {
                idx = addNode(x, y, z, cost, from);
            }
            double h = heuristic(x, y, z);
            push(idx, h);
        }

        private double heuristic(int x, int y, int z) {
            int adx = Math.abs(gx - x);
            int adz = Math.abs(gz - z);
            int mn = Math.min(adx, adz);
            int mx = Math.max(adx, adz);
            double h = (mx - mn) + mn * SQRT2;
            int up = gy - y;
            if (up > 0) {
                h += up * jumpCost;
            }
            return h;
        }

        private PathResult build(int goalNode) {
            List<Cell> cells = new ArrayList<>();
            for (int n = goalNode; n >= 0; n = parent[n]) {
                cells.add(new Cell(nx[n], ny[n], nz[n]));
            }
            Collections.reverse(cells);
            double horizontal = 0.0;
            double cost = 0.0;
            int jumps = 0;
            for (int i = 1; i < cells.size(); i++) {
                Cell a = cells.get(i - 1);
                Cell b = cells.get(i);
                boolean diagonal = a.x() != b.x() && a.z() != b.z();
                boolean hop = isHop(a, b);
                double length = diagonal ? SQRT2 : hop ? 2.0 : 1.0;
                horizontal += length;
                cost += length * swimFactor(world, a, b, swimCost);
                if (b.y() > a.y() || hop) {
                    jumps++;
                }
            }
            return new PathResult(cells, horizontal, jumps, cost + jumps * jumpCost);
        }

        // ---- nodes ----

        private int addNode(int x, int y, int z, double cost, int par) {
            if (nodeCount == nx.length) {
                int cap = nodeCount * 2;
                nx = java.util.Arrays.copyOf(nx, cap);
                ny = java.util.Arrays.copyOf(ny, cap);
                nz = java.util.Arrays.copyOf(nz, cap);
                g = java.util.Arrays.copyOf(g, cap);
                parent = java.util.Arrays.copyOf(parent, cap);
                closed = java.util.Arrays.copyOf(closed, cap);
            }
            int i = nodeCount++;
            nx[i] = x;
            ny[i] = y;
            nz[i] = z;
            g[i] = cost;
            parent[i] = par;
            mapPut(pack(x, y, z), i);
            return i;
        }

        // ---- map ----

        static long pack(int x, int y, int z) {
            return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
        }

        private static int slot(long key, int mask) {
            long h = key * 0x9E3779B97F4A7C15L;
            return (int) (h ^ (h >>> 32)) & mask;
        }

        private int mapGet(long key) {
            int mask = mapKeys.length - 1;
            for (int i = slot(key, mask); ; i = (i + 1) & mask) {
                int v = mapVals[i];
                if (v == 0) {
                    return -1;
                }
                if (mapKeys[i] == key) {
                    return v - 1;
                }
            }
        }

        private void mapPut(long key, int value) {
            if ((mapSize + 1) * 2 > mapKeys.length) {
                long[] oldK = mapKeys;
                int[] oldV = mapVals;
                mapKeys = new long[oldK.length * 2];
                mapVals = new int[oldK.length * 2];
                mapSize = 0;
                for (int i = 0; i < oldK.length; i++) {
                    if (oldV[i] != 0) {
                        insert(oldK[i], oldV[i]);
                    }
                }
            }
            insert(key, value + 1);
        }

        private void insert(long key, int storedValue) {
            int mask = mapKeys.length - 1;
            int i = slot(key, mask);
            while (mapVals[i] != 0) {
                i = (i + 1) & mask;
            }
            mapKeys[i] = key;
            mapVals[i] = storedValue;
            mapSize++;
        }

        // ---- heap ----

        private void push(int node, double h) {
            if (heapSize == hnode.length) {
                int cap = heapSize * 2;
                hf = java.util.Arrays.copyOf(hf, cap);
                hh = java.util.Arrays.copyOf(hh, cap);
                hseq = java.util.Arrays.copyOf(hseq, cap);
                hnode = java.util.Arrays.copyOf(hnode, cap);
            }
            int i = heapSize++;
            double f = g[node] + h;
            long seq = seqCounter++;
            while (i > 0) {
                int p = (i - 1) >>> 1;
                if (!less(f, h, seq, hf[p], hh[p], hseq[p])) {
                    break;
                }
                set(i, p);
                i = p;
            }
            hf[i] = f;
            hh[i] = h;
            hseq[i] = seq;
            hnode[i] = node;
        }

        private int pop() {
            int top = hnode[0];
            int last = --heapSize;
            if (last > 0) {
                double f = hf[last];
                double h = hh[last];
                long seq = hseq[last];
                int node = hnode[last];
                int i = 0;
                while (true) {
                    int c = 2 * i + 1;
                    if (c >= last) {
                        break;
                    }
                    if (c + 1 < last && less(hf[c + 1], hh[c + 1], hseq[c + 1], hf[c], hh[c], hseq[c])) {
                        c++;
                    }
                    if (!less(hf[c], hh[c], hseq[c], f, h, seq)) {
                        break;
                    }
                    set(i, c);
                    i = c;
                }
                hf[i] = f;
                hh[i] = h;
                hseq[i] = seq;
                hnode[i] = node;
            }
            return top;
        }

        private void set(int to, int from) {
            hf[to] = hf[from];
            hh[to] = hh[from];
            hseq[to] = hseq[from];
            hnode[to] = hnode[from];
        }

        private static boolean less(double f1, double h1, long s1, double f2, double h2, long s2) {
            if (f1 != f2) {
                return f1 < f2;
            }
            if (h1 != h2) {
                return h1 < h2;
            }
            return s1 < s2;
        }
    }
}
