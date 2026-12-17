package io.github.ew2266.battlemap.rules.dice;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class D20RollerTest {

    @Test
    void normalRollsOneD20() {
        QueueRng rng = new QueueRng(12);
        D20Result r = D20Roller.roll(rng, 5, RollMode.NORMAL);
        assertEquals(List.of(20), rng.sidesAsked);
        assertEquals(List.of(12), r.naturals());
        assertEquals(12, r.natural());
        assertEquals(17, r.total());
        assertEquals(5, r.modifier());
        assertEquals(RollMode.NORMAL, r.mode());
    }

    @Test
    void advantageTakesHigher() {
        D20Result r = D20Roller.roll(new QueueRng(4, 15), 2, RollMode.ADVANTAGE);
        assertEquals(List.of(4, 15), r.naturals());
        assertEquals(15, r.natural());
        assertEquals(17, r.total());
    }

    @Test
    void disadvantageTakesLower() {
        D20Result r = D20Roller.roll(new QueueRng(18, 3), -1, RollMode.DISADVANTAGE);
        assertEquals(List.of(18, 3), r.naturals());
        assertEquals(3, r.natural());
        assertEquals(2, r.total());
    }

    @Test
    void naturalFlags() {
        assertTrue(D20Roller.roll(new QueueRng(20), 0, RollMode.NORMAL).natural20());
        assertTrue(D20Roller.roll(new QueueRng(1), 0, RollMode.NORMAL).natural1());
        // disadvantage with a 20 and a 1 uses the 1
        D20Result r = D20Roller.roll(new QueueRng(20, 1), 0, RollMode.DISADVANTAGE);
        assertTrue(r.natural1());
        assertFalse(r.natural20());
    }

    @Test
    void badRngFaceIsRejected() {
        assertThrows(IllegalStateException.class, () -> D20Roller.roll(new QueueRng(21), 0, RollMode.NORMAL));
        assertThrows(IllegalStateException.class, () -> D20Roller.roll(new QueueRng(5, 0), 0, RollMode.ADVANTAGE));
    }
}
