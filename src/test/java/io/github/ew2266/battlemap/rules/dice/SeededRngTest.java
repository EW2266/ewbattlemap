package io.github.ew2266.battlemap.rules.dice;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SeededRngTest {

    @Test
    void sameSeedSameSequence() {
        SeededRng a = new SeededRng(42L);
        SeededRng b = new SeededRng(42L);
        for (int i = 0; i < 200; i++) assertEquals(a.roll(20), b.roll(20));
    }

    @Test
    void seededExpressionRollsAreReproducible() {
        DiceExpression e = DiceExpression.parse("4d6+1d8+2");
        assertEquals(e.rollCritical(new SeededRng(7L)), e.rollCritical(new SeededRng(7L)));
        assertEquals(D20Roller.roll(new SeededRng(9L), 3, RollMode.ADVANTAGE),
            D20Roller.roll(new SeededRng(9L), 3, RollMode.ADVANTAGE));
    }

    @Test
    void differentSeedsDiverge() {
        SeededRng a = new SeededRng(1L);
        SeededRng b = new SeededRng(2L);
        boolean differs = false;
        for (int i = 0; i < 50 && !differs; i++) differs = a.roll(1000) != b.roll(1000);
        assertTrue(differs);
    }

    @Test
    void staysInBoundsAndCoversAllFaces() {
        SeededRng rng = new SeededRng(123L);
        Set<Integer> seen = new HashSet<>();
        for (int i = 0; i < 2000; i++) {
            int f = rng.roll(6);
            assertTrue(f >= 1 && f <= 6, "face " + f);
            seen.add(f);
        }
        assertEquals(6, seen.size());
        assertEquals(1, rng.roll(1));
    }

    @Test
    void rejectsNonPositiveSides() {
        SeededRng rng = new SeededRng(0L);
        assertThrows(IllegalArgumentException.class, () -> rng.roll(0));
        assertThrows(IllegalArgumentException.class, () -> rng.roll(-4));
    }
}
