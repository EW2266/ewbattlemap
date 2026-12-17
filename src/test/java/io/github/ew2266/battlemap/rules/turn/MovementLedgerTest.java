package io.github.ew2266.battlemap.rules.turn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MovementLedgerTest {
    private static final double EPS = 1e-9;

    @Test
    void accumulatesHorizontalPathLength() {
        MovementLedger ledger = new MovementLedger(6, 1);
        ledger.start(0, 0);
        assertEquals(5, ledger.moveTo(3, 4), EPS);
        assertEquals(3, ledger.moveTo(3, 1), EPS); // walking back still costs
        assertEquals(8, ledger.spent(), EPS);
        assertEquals(0, ledger.remaining(), EPS); // clamped, never negative
    }

    @Test
    void firstPositionOnlySetsBaseline() {
        MovementLedger ledger = new MovementLedger(6, 1);
        assertEquals(0, ledger.moveTo(100, 100), EPS);
        assertEquals(1, ledger.moveTo(101, 100), EPS);
    }

    @Test
    void smallStepsAreNotLostWhenCreeping() {
        MovementLedger ledger = new MovementLedger(6, 1);
        ledger.start(0, 0);
        for (int i = 1; i <= 10; i++) ledger.moveTo(i * 0.005, 0);
        // each sample is 0.005 from the previous one, but the baseline only moves after 0.01 accumulates
        assertEquals(0.05, ledger.spent(), 1e-6);
    }

    @Test
    void jumpChargesFlatCost() {
        MovementLedger ledger = new MovementLedger(6, 1.5);
        ledger.start(0, 0);
        ledger.recordJump();
        ledger.moveTo(2, 0);
        assertEquals(3.5, ledger.spent(), EPS);
        assertEquals(2.5, ledger.remaining(), EPS);
    }

    @Test
    void toleranceBoundary() {
        MovementLedger ledger = new MovementLedger(6, 1);
        ledger.start(0, 0);
        ledger.moveTo(6.4, 0);
        assertFalse(ledger.isOverBudget());
        assertTrue(ledger.isOverBudget(0.3));
        ledger.moveTo(6.6, 0);
        assertTrue(ledger.isOverBudget());
        assertFalse(ledger.isOverBudget(1.0));
    }

    @Test
    void exemptMovementIsFreeAndRebaselines() {
        MovementLedger ledger = new MovementLedger(6, 1);
        ledger.start(0, 0);
        ledger.moveTo(1, 0);
        ledger.recordExempt(10, 0); // knockback
        assertEquals(1, ledger.spent(), EPS);
        ledger.moveTo(11, 0);
        assertEquals(2, ledger.spent(), EPS);
    }

    @Test
    void verticalIsIgnoredBecauseOnlyXZAreTaken() {
        MovementLedger ledger = new MovementLedger(6, 1);
        ledger.start(5, 5);
        ledger.moveTo(5, 5);
        assertEquals(0, ledger.spent(), EPS);
    }

    @Test
    void budgetChanges() {
        MovementLedger ledger = new MovementLedger(6, 1);
        ledger.addBudget(6);
        assertEquals(12, ledger.remaining(), EPS);
        assertTrue(ledger.tryCharge(3));
        assertFalse(ledger.tryCharge(10));
        assertEquals(9, ledger.remaining(), EPS);
    }

    @Test
    void validation() {
        assertThrows(IllegalArgumentException.class, () -> new MovementLedger(-1, 1));
        assertThrows(IllegalArgumentException.class, () -> new MovementLedger(6, Double.NaN));
        MovementLedger ledger = new MovementLedger(6, 1);
        assertThrows(IllegalArgumentException.class, () -> ledger.moveTo(Double.POSITIVE_INFINITY, 0));
        assertThrows(IllegalArgumentException.class, () -> ledger.isOverBudget(-0.1));
        assertThrows(IllegalArgumentException.class, () -> ledger.charge(-1));
    }
}
