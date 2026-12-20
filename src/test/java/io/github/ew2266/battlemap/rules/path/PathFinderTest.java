package io.github.ew2266.battlemap.rules.path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.ew2266.battlemap.rules.turn.MovementLedger;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PathFinderTest {
    private static final double E = 1e-9;
    private static final double R2 = Math.sqrt(2.0);
    private static final PathOptions OPTS = new PathOptions(100.0, 100_000, 1.0, 3);

    private static Cell c(int x, int y, int z) {
        return new Cell(x, y, z);
    }

    private static PathResult path(GridWorld w, Cell s, Cell g, PathOptions o) {
        Optional<PathResult> r = PathFinder.find(w, s, g, o);
        assertTrue(r.isPresent(), "expected a path");
        PathResult p = r.get();
        assertEquals(s, p.cells().get(0));
        assertEquals(g, p.cells().get(p.cells().size() - 1));
        if (o.swimCost() == 1) assertEquals(p.horizontalBlocks() + p.jumps() * o.jumpCost(), p.cost(), E);
        for (Cell cell : p.cells()) {
            assertTrue(w.canStandAt(cell.x(), cell.y(), cell.z()), "path cell not standable: " + cell);
        }
        return p;
    }

    private static TestWorld open(int size) {
        String[] rows = new String[size];
        Arrays.fill(rows, ".".repeat(size));
        return TestWorld.ascii(rows);
    }

    @Test
    void straightLine() {
        TestWorld w = TestWorld.ascii("......");
        PathResult p = path(w, c(0, 1, 0), c(5, 1, 0), OPTS);
        assertEquals(6, p.cells().size());
        assertEquals(5.0, p.cost(), E);
        assertEquals(5.0, p.horizontalBlocks(), E);
        assertEquals(0, p.jumps());
    }

    @Test
    void diagonalCostsSqrt2() {
        PathResult p = path(open(5), c(0, 1, 0), c(3, 1, 3), OPTS);
        assertEquals(4, p.cells().size());
        assertEquals(3 * R2, p.cost(), E);
    }

    @Test
    void knightMoveMixesDiagonalAndStraight() {
        PathResult p = path(open(6), c(0, 1, 0), c(4, 1, 2), OPTS);
        assertEquals(2 + 2 * R2, p.cost(), E);
    }

    @Test
    void noCornerCuttingAroundPillar() {
        TestWorld w = TestWorld.ascii(
                ".#.",
                "...",
                "...");
        PathResult p = path(w, c(0, 1, 0), c(1, 1, 1), OPTS);
        assertEquals(2.0, p.cost(), E);
        assertEquals(List.of(c(0, 1, 0), c(0, 1, 1), c(1, 1, 1)), p.cells());
    }

    @Test
    void wallDetour() {
        TestWorld w = TestWorld.ascii(
                ".....",
                "..#..",
                "..#..",
                "..#..",
                ".....");
        PathResult p = path(w, c(0, 1, 2), c(4, 1, 2), OPTS);
        assertEquals(4 + 2 * R2, p.cost(), E);
    }

    @Test
    void stepUpCostsAJump() {
        TestWorld w = TestWorld.ascii("..s");
        PathOptions o = new PathOptions(100.0, 1000, 1.5, 3);
        PathResult p = path(w, c(0, 1, 0), c(2, 2, 0), o);
        assertEquals(List.of(c(0, 1, 0), c(1, 1, 0), c(2, 2, 0)), p.cells());
        assertEquals(1, p.jumps());
        assertEquals(2.0, p.horizontalBlocks(), E);
        assertEquals(3.5, p.cost(), E);
    }

    @Test
    void stepUpTwoBlocksIsNotAStep() {
        TestWorld w = TestWorld.ascii("..#"); // 2-high block: standing on it means feet at y=3
        assertFalse(PathFinder.find(w, c(0, 1, 0), c(2, 3, 0), OPTS).isPresent());
    }

    @Test
    void stepUpBlockedByLowCeiling() {
        TestWorld w = TestWorld.ascii("..s");
        w.set(1, 3, 0); // ceiling over the take-off cell: no room to jump
        assertTrue(w.canStandAt(1, 1, 0));
        assertFalse(PathFinder.find(w, c(0, 1, 0), c(2, 2, 0), OPTS).isPresent());
    }

    @Test
    void diagonalStepUpNotAllowed() {
        // open floor, a lone step diagonal to the start: must go straight then step up orthogonally
        TestWorld w = TestWorld.ascii(
                "...",
                ".s.",
                "...");
        PathResult p = path(w, c(0, 1, 0), c(1, 2, 1), OPTS);
        assertEquals(3, p.cells().size());
        assertEquals(1, p.jumps());
        assertEquals(2.0 + OPTS.jumpCost(), p.cost(), E);
    }

    @Test
    void stepDownIsADropAndFree() {
        TestWorld w = TestWorld.ascii("s..");
        PathResult p = path(w, c(0, 2, 0), c(2, 1, 0), OPTS);
        assertEquals(0, p.jumps());
        assertEquals(2.0, p.cost(), E);
    }

    /** Platform x=0..1 whose top block is at y=top (feet at top+1), ground at y=0 for x=2..4. */
    private static TestWorld ledge(int top) {
        TestWorld w = new TestWorld();
        w.fill(0, 0, 0, 1, top, 0);
        w.fill(2, 0, 0, 4, 0, 0);
        return w;
    }

    @Test
    void dropOfThreeAllowed() {
        PathResult p = path(ledge(3), c(0, 4, 0), c(3, 1, 0), OPTS);
        assertEquals(List.of(c(0, 4, 0), c(1, 4, 0), c(2, 1, 0), c(3, 1, 0)), p.cells());
        assertEquals(3.0, p.cost(), E);
        assertEquals(0, p.jumps());
    }

    @Test
    void dropOfFourRefused() {
        assertFalse(PathFinder.find(ledge(4), c(0, 5, 0), c(3, 1, 0), OPTS).isPresent());
        PathOptions deeper = new PathOptions(100.0, 1000, 1.0, 4);
        assertTrue(PathFinder.find(ledge(4), c(0, 5, 0), c(3, 1, 0), deeper).isPresent());
    }

    @Test
    void dropBlockedByOverhang() {
        TestWorld w = ledge(3);
        w.set(2, 2, 0); // a block in the fall column: land on it instead (feet y=3)
        PathResult p = path(w, c(0, 4, 0), c(2, 3, 0), OPTS);
        assertEquals(2.0, p.cost(), E);
    }

    @Test
    void costMatchesMovementLedger() {
        // forced mixed path: straight, diagonal, step up, drop, straight
        TestWorld w = TestWorld.ascii(
                "...###",
                "#..s..",
                "######");
        PathOptions o = new PathOptions(100.0, 10_000, 1.5, 3);
        PathResult p = path(w, c(0, 1, 0), c(5, 1, 1), o);
        assertEquals(List.of(c(0, 1, 0), c(1, 1, 0), c(2, 1, 1), c(3, 2, 1), c(4, 1, 1), c(5, 1, 1)), p.cells());
        assertEquals(1, p.jumps());
        assertEquals(4 + R2 + 1.5, p.cost(), E);
        MovementLedger ledger = new MovementLedger(100.0, o.jumpCost());
        Cell prev = null;
        for (Cell cell : p.cells()) {
            if (prev != null && cell.y() > prev.y()) {
                ledger.recordJump();
            }
            ledger.moveTo(cell.x() + 0.5, cell.z() + 0.5);
            prev = cell;
        }
        assertEquals(p.cost(), ledger.spent(), E);
    }

    @Test
    void maxCostCutsOff() {
        TestWorld w = TestWorld.ascii("......");
        assertFalse(PathFinder.find(w, c(0, 1, 0), c(5, 1, 0), new PathOptions(4.9, 1000, 1.0, 3)).isPresent());
        assertTrue(PathFinder.find(w, c(0, 1, 0), c(5, 1, 0), new PathOptions(5.0, 1000, 1.0, 3)).isPresent());
    }

    @Test
    void maxCostCountsJumps() {
        TestWorld w = TestWorld.ascii("..s");
        assertFalse(PathFinder.find(w, c(0, 1, 0), c(2, 2, 0), new PathOptions(2.9, 1000, 1.0, 3)).isPresent());
        assertTrue(PathFinder.find(w, c(0, 1, 0), c(2, 2, 0), new PathOptions(3.0, 1000, 1.0, 3)).isPresent());
    }

    @Test
    void maxNodesCutsOff() {
        TestWorld w = open(64);
        assertFalse(PathFinder.find(w, c(0, 1, 0), c(63, 1, 40), new PathOptions(1000, 10, 1.0, 3)).isPresent());
        assertTrue(PathFinder.find(w, c(0, 1, 0), c(63, 1, 40), new PathOptions(1000, 10_000, 1.0, 3)).isPresent());
    }

    @Test
    void unreachableGoal() {
        TestWorld w = TestWorld.ascii(
                ".....",
                ".###.",
                ".#.#.",
                ".###.",
                ".....");
        assertFalse(PathFinder.find(w, c(0, 1, 0), c(2, 1, 2), OPTS).isPresent());
    }

    @Test
    void goalNotStandable() {
        TestWorld w = TestWorld.ascii(".. ..");
        assertFalse(PathFinder.find(w, c(0, 1, 0), c(2, 1, 0), OPTS).isPresent()); // over a hole
        assertFalse(PathFinder.find(w, c(0, 1, 0), c(1, 2, 0), OPTS).isPresent()); // in mid-air
    }

    @Test
    void hopsOverAOneWideHole() {
        PathResult p = path(TestWorld.ascii(".. .."), c(0, 1, 0), c(4, 1, 0), OPTS);
        assertEquals(List.of(c(0, 1, 0), c(1, 1, 0), c(3, 1, 0), c(4, 1, 0)), p.cells());
        assertEquals(1, p.jumps());
        assertEquals(4.0, p.horizontalBlocks(), E);
        assertEquals(4.0 + OPTS.jumpCost(), p.cost(), E);
    }

    @Test
    void noHopOverTwoHolesOrUnderALowCeiling() {
        assertFalse(PathFinder.find(TestWorld.ascii(".  ."), c(0, 1, 0), c(3, 1, 0), OPTS).isPresent());
        TestWorld low = TestWorld.ascii(". .").fill(0, 3, 0, 2, 3, 0);
        assertFalse(PathFinder.find(low, c(0, 1, 0), c(2, 1, 0), OPTS).isPresent());
    }

    @Test
    void walksAroundAHoleWhenThatIsCheaper() {
        TestWorld w = TestWorld.ascii(
                ". .",
                "...");
        assertEquals(0, path(w, c(0, 1, 0), c(2, 1, 1), OPTS).jumps());
    }

    @Test
    void swimsAcrossAndClimbsOut() {
        PathResult p = path(TestWorld.ascii(".www."), c(0, 1, 0), c(4, 1, 0), OPTS);
        assertEquals(List.of(c(0, 1, 0), c(1, 0, 0), c(2, 0, 0), c(3, 0, 0), c(4, 1, 0)), p.cells());
        assertEquals(4.0, p.horizontalBlocks(), E);
        // One block of water: straight over it. No hop from water over a hole.
        assertEquals(List.of(c(0, 1, 0), c(2, 1, 0)), path(TestWorld.ascii(".w."), c(0, 1, 0), c(2, 1, 0), OPTS).cells());
        assertFalse(PathFinder.find(TestWorld.ascii("w w"), c(0, 0, 0), c(2, 0, 0), OPTS).isPresent());
    }

    @Test
    void swimmingCostsMoreAndIsAvoided() {
        PathOptions o = new PathOptions(100.0, 10_000, 1.0, 3, 2.0);
        PathResult p = path(TestWorld.ascii(".www."), c(0, 1, 0), c(4, 1, 0), o);
        assertEquals(4.0, p.horizontalBlocks(), E);
        assertEquals(1.5 + 2 + 2 + 1.5 + 1, p.cost(), E); // half of the first and last step is on land; 1 step up
        PathResult around = path(TestWorld.ascii(".www.", "....."), c(0, 1, 0), c(4, 1, 0), o);
        assertTrue(around.cells().stream().allMatch(cell -> cell.y() == 1));
    }

    @Test
    void startEqualsGoal() {
        PathResult p = path(open(3), c(1, 1, 1), c(1, 1, 1), OPTS);
        assertEquals(List.of(c(1, 1, 1)), p.cells());
        assertEquals(0.0, p.cost(), E);
        assertEquals(0, p.jumps());
    }

    @Test
    void deterministic() {
        TestWorld w = TestWorld.ascii(
                "..........",
                "...#......",
                "...#..#...",
                "......#...",
                "..........");
        PathResult first = path(w, c(0, 1, 2), c(9, 1, 3), OPTS);
        for (int i = 0; i < 20; i++) {
            assertEquals(first, PathFinder.find(w, c(0, 1, 2), c(9, 1, 3), OPTS).orElseThrow());
        }
    }

    @Test
    void negativeCoordinates() {
        TestWorld w = new TestWorld();
        w.fill(-40, -61, -40, -30, -61, -30);
        PathResult p = path(w, c(-40, -60, -40), c(-30, -60, -35), OPTS);
        assertEquals(5 + 5 * R2, p.cost(), E);
    }

    @Test
    void timing64x64() {
        TestWorld w = open(64);
        PathOptions o = new PathOptions(1000, 100_000, 1.0, 3);
        // warm up
        for (int i = 0; i < 200; i++) {
            PathFinder.find(w, c(0, 1, 0), c(63, 1, 63 - (i % 30)), o);
        }
        int runs = 200;
        long t0 = System.nanoTime();
        for (int i = 0; i < runs; i++) {
            PathFinder.find(w, c(0, 1, 0), c(63, 1, 63 - (i % 30)), o);
        }
        double direct = (System.nanoTime() - t0) / 1e6 / runs;
        // worst case: goal walled off, whole 64x64 area explored
        TestWorld boxed = open(64);
        boxed.fill(61, 1, 61, 63, 2, 61).fill(61, 1, 61, 61, 2, 63);
        t0 = System.nanoTime();
        for (int i = 0; i < runs; i++) {
            assertFalse(PathFinder.find(boxed, c(0, 1, 0), c(63, 1, 63), o).isPresent());
        }
        double full = (System.nanoTime() - t0) / 1e6 / runs;
        // same worst case on a cheap world, to separate the search's own cost from the HashSet-backed test world
        GridWorld flat = new GridWorld() {
            @Override
            public boolean isPassable(int x, int y, int z) {
                return y == 1 && x >= 0 && z >= 0 && x < 64 && z < 64 && !(x >= 61 && z >= 61 && (x == 61 || z == 61));
            }

            @Override
            public boolean canStandAt(int x, int y, int z) {
                return isPassable(x, y, z);
            }
        };
        t0 = System.nanoTime();
        for (int i = 0; i < runs; i++) {
            assertFalse(PathFinder.find(flat, c(0, 1, 0), c(63, 1, 63), o).isPresent());
        }
        double search = (System.nanoTime() - t0) / 1e6 / runs;
        System.out.printf("PathFinder 64x64: corner-to-corner %.3f ms, full exploration %.3f ms"
                + " (%.3f ms with a cheap world)%n", direct, full, search);
        assertTrue(full < 50, "full exploration took " + full + " ms");
    }
}
