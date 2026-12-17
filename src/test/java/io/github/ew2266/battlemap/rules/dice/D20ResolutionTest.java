package io.github.ew2266.battlemap.rules.dice;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class D20ResolutionTest {

    private static D20Result d20(int natural, int modifier) {
        return D20Roller.roll(new QueueRng(natural), modifier, RollMode.NORMAL);
    }

    @Test
    void hitWhenTotalMeetsAc() {
        assertEquals(AttackOutcome.HIT, D20Resolution.attack(d20(10, 5), 15));
        assertEquals(AttackOutcome.MISS, D20Resolution.attack(d20(10, 4), 15));
        assertEquals(AttackOutcome.HIT, D20Resolution.attack(d20(19, 0), 19));
    }

    @Test
    void natural20AlwaysCritsEvenAgainstHugeAc() {
        assertEquals(AttackOutcome.CRITICAL_HIT, D20Resolution.attack(d20(20, -5), 40));
        assertTrue(AttackOutcome.CRITICAL_HIT.isHit());
    }

    @Test
    void natural1AlwaysMisses() {
        assertEquals(AttackOutcome.MISS, D20Resolution.attack(d20(1, 30), 5));
        assertFalse(AttackOutcome.MISS.isHit());
    }

    @Test
    void widenedCritThresholdCritsAndAlwaysHits() {
        assertEquals(AttackOutcome.CRITICAL_HIT, D20Resolution.attack(d20(19, 0), 30, 19));
        assertEquals(AttackOutcome.HIT, D20Resolution.attack(d20(19, 0), 19, 20));
        assertEquals(AttackOutcome.MISS, D20Resolution.attack(d20(18, 0), 30, 19));
        assertEquals(AttackOutcome.CRITICAL_HIT, D20Resolution.attack(d20(20, 0), 30, 19));
    }

    @Test
    void natural1MissesEvenWithExtremeThreshold() {
        assertEquals(AttackOutcome.MISS, D20Resolution.attack(d20(1, 0), 1, 2));
        assertEquals(AttackOutcome.CRITICAL_HIT, D20Resolution.attack(d20(2, 0), 30, 2));
    }

    @Test
    void invalidCritThreshold() {
        assertThrows(IllegalArgumentException.class, () -> D20Resolution.attack(d20(10, 0), 10, 1));
        assertThrows(IllegalArgumentException.class, () -> D20Resolution.attack(d20(10, 0), 10, 21));
    }

    @Test
    void advantageResolvesOnChosenDie() {
        D20Result r = D20Roller.roll(new QueueRng(1, 20), 0, RollMode.ADVANTAGE);
        assertEquals(AttackOutcome.CRITICAL_HIT, D20Resolution.attack(r, 25));
    }

    @Test
    void checksAndSavesUseTotalOnlyWithoutNaturalAutoResults() {
        assertTrue(D20Resolution.meetsDc(d20(10, 5), 15));
        assertFalse(D20Resolution.meetsDc(d20(10, 4), 15));
        // natural 20 is not an automatic success on a check/save
        assertFalse(D20Resolution.meetsDc(d20(20, 0), 25));
        // natural 1 is not an automatic failure on a check/save
        assertTrue(D20Resolution.meetsDc(d20(1, 10), 10));
    }
}
