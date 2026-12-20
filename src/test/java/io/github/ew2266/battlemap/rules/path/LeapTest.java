package io.github.ew2266.battlemap.rules.path;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class LeapTest {
    private static Cell c(int x, int y, int z) {
        return new Cell(x, y, z);
    }

    private static Leap.Status status(TestWorld w, Cell from, Cell to, double range) {
        return Leap.check(w, from, to, range).status();
    }

    @Test
    void crossesAHole() {
        TestWorld w = TestWorld.ascii(".   .");
        assertEquals(new Leap.Result(Leap.Status.OK, 1), Leap.check(w, c(0, 1, 0), c(4, 1, 0), 4));
        assertEquals(Leap.Status.TOO_FAR, status(w, c(0, 1, 0), c(4, 1, 0), 3.9));
        assertEquals(Leap.Status.NO_FOOTING, status(w, c(0, 1, 0), c(2, 1, 0), 4));
        assertEquals(Leap.Status.SAME_CELL, status(w, c(0, 1, 0), c(0, 1, 0), 4));
    }

    @Test
    void crossesAOneHighBlockButNotAWall() {
        assertEquals(Leap.Status.OK, status(TestWorld.ascii(".s."), c(0, 1, 0), c(2, 1, 0), 4));
        assertEquals(Leap.Status.BLOCKED, status(TestWorld.ascii(".#."), c(0, 1, 0), c(2, 1, 0), 4));
    }

    @Test
    void lowCeilingAllowsAFlatLeap() {
        TestWorld w = TestWorld.ascii(". .").fill(0, 3, 0, 2, 3, 0);
        assertEquals(new Leap.Result(Leap.Status.OK, 0), Leap.check(w, c(0, 1, 0), c(2, 1, 0), 4));
        TestWorld step = TestWorld.ascii(".s.").fill(0, 3, 0, 2, 3, 0);
        assertEquals(Leap.Status.BLOCKED, status(step, c(0, 1, 0), c(2, 1, 0), 4));
    }

    @Test
    void upOneDownThree() {
        TestWorld w = TestWorld.ascii(". s");
        assertEquals(Leap.Status.OK, status(w, c(0, 1, 0), c(2, 2, 0), 4));
        assertEquals(Leap.Status.TOO_HIGH, status(new TestWorld().set(0, 0, 0).set(2, 2, 0), c(0, 1, 0), c(2, 3, 0), 4));
        TestWorld cliff = new TestWorld().set(0, 3, 0).set(2, 0, 0).set(2, -1, 1);
        assertEquals(Leap.Status.OK, status(cliff, c(0, 4, 0), c(2, 1, 0), 4));
        assertEquals(Leap.Status.TOO_DEEP, status(cliff, c(0, 4, 0), c(2, 0, 1), 4));
    }

    @Test
    void diagonalsNeedTheNeighboursFree() {
        TestWorld w = TestWorld.ascii(
                ".#.",
                ". .",
                "...");
        assertEquals(Leap.Status.BLOCKED, status(w, c(0, 1, 0), c(2, 1, 2), 4));
        assertEquals(Leap.Status.OK, status(w, c(0, 1, 1), c(2, 1, 2), 4));
    }
}
