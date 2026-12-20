package io.github.ew2266.battlemap.rules.turn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.ew2266.battlemap.rules.turn.TurnBudget.Slot;
import org.junit.jupiter.api.Test;

class TurnBudgetTest {
    private static final double EPS = 1e-9;

    @Test
    void ownTurnGrantsActionMovementAndInteraction() {
        TurnBudget b = new TurnBudget(1, false);
        assertFalse(b.hasAction()); // not before own turn
        b.startTurn(6, false);
        assertEquals(6, b.remainingMovement(), EPS);
        assertTrue(b.spendAction());
        assertFalse(b.spendAction());
        assertFalse(b.hasBonusAction());
        assertFalse(b.spendBonusAction());
        assertTrue(b.useFreeInteraction());
        assertFalse(b.useFreeInteraction());
        b.endTurn();
        assertFalse(b.useFreeInteraction());
    }

    @Test
    void movementSpendingNeverGoesNegative() {
        TurnBudget b = new TurnBudget(1, false);
        assertFalse(b.spendMovement(1)); // not in turn
        b.startTurn(6, false);
        assertTrue(b.spendMovement(4));
        assertFalse(b.spendMovement(3));
        assertEquals(2, b.remainingMovement(), EPS);
    }

    @Test
    void dashAddsSpeedAgainAndCostsTheSlot() {
        TurnBudget b = new TurnBudget(1, false);
        b.startTurn(6, false);
        b.movement().start(0, 0);
        b.movement().moveTo(4, 0);
        assertTrue(b.dash(Slot.ACTION));
        assertEquals(8, b.remainingMovement(), EPS);
        assertFalse(b.dash(Slot.ACTION));
        assertFalse(b.dash(Slot.BONUS_ACTION)); // no bonus action granted
    }

    @Test
    void bonusActionOnlyWhenGranted() {
        TurnBudget b = new TurnBudget(1, false);
        assertFalse(b.grantBonusAction()); // not in turn
        b.startTurn(6, true);
        assertTrue(b.hasBonusAction());
        assertFalse(b.grantBonusAction()); // at most one per turn
        assertTrue(b.dash(Slot.BONUS_ACTION));
        assertEquals(12, b.remainingMovement(), EPS);
        assertTrue(b.hasAction());
        b.endTurn();
        b.startTurn(6, false);
        assertFalse(b.hasBonusAction());
        assertTrue(b.grantBonusAction());
        assertTrue(b.spendBonusAction());
        assertFalse(b.grantBonusAction()); // already used this turn
    }

    @Test
    void reactionRefreshesOnlyAtStartOfOwnTurn() {
        TurnBudget b = new TurnBudget(1, false);
        assertTrue(b.hasReaction()); // available before the first turn
        assertTrue(b.spendReaction()); // e.g. on someone else's turn
        assertFalse(b.spendReaction());
        assertFalse(b.hasReaction()); // still spent; new round alone doesn't refresh it
        b.startTurn(6, false);
        assertTrue(b.hasReaction());
        b.endTurn();
        assertTrue(b.spendReaction());
        assertFalse(b.hasReaction());
    }

    @Test
    void disengageAndDodgeLastUntilNextOwnTurn() {
        TurnBudget b = new TurnBudget(1, false);
        b.startTurn(6, false);
        assertTrue(b.dodge(Slot.ACTION));
        assertFalse(b.disengage(Slot.ACTION)); // action already used
        b.endTurn();
        assertTrue(b.isDodging());
        b.startTurn(6, false);
        assertFalse(b.isDodging());
        assertTrue(b.disengage(Slot.ACTION));
        assertTrue(b.isDisengaging());
        b.endTurn();
        assertTrue(b.isDisengaging());
        b.startTurn(6, false);
        assertFalse(b.isDisengaging());
    }

    @Test
    void classicSurpriseFirstTurnIsEmptyAndReactionComesAfterIt() {
        TurnBudget b = new TurnBudget(1, true);
        assertTrue(b.isSurprised());
        assertFalse(b.hasReaction()); // from encounter start
        assertFalse(b.spendReaction());
        b.startTurn(6, true);
        assertEquals(0, b.remainingMovement(), EPS);
        assertFalse(b.hasAction());
        assertFalse(b.hasBonusAction());
        assertFalse(b.grantBonusAction());
        assertFalse(b.useFreeInteraction());
        assertFalse(b.dash(Slot.ACTION));
        assertFalse(b.hasReaction()); // still none during the surprised turn
        b.endTurn();
        assertFalse(b.isSurprised());
        assertTrue(b.hasReaction()); // after that turn ends
        b.startTurn(6, false);
        assertTrue(b.hasAction());
        assertEquals(6, b.remainingMovement(), EPS);
    }

    @Test
    void turnLifecycleValidation() {
        TurnBudget b = new TurnBudget(1, false);
        assertThrows(IllegalStateException.class, b::endTurn);
        b.startTurn(6, false);
        assertThrows(IllegalStateException.class, () -> b.startTurn(6, false));
        b.endTurn();
        assertThrows(IllegalArgumentException.class, () -> b.startTurn(-1, false));
        assertThrows(IllegalArgumentException.class, () -> new TurnBudget(-1, false));
    }

    @org.junit.jupiter.api.Test
    void takesOneBonusActionPerTurn() {
        TurnBudget b = new TurnBudget(1, false);
        org.junit.jupiter.api.Assertions.assertFalse(b.canTakeBonusAction());
        b.startTurn(6, false);
        org.junit.jupiter.api.Assertions.assertTrue(b.canTakeBonusAction());
        org.junit.jupiter.api.Assertions.assertTrue(b.takeBonusAction());
        org.junit.jupiter.api.Assertions.assertFalse(b.canTakeBonusAction());
        org.junit.jupiter.api.Assertions.assertFalse(b.takeBonusAction());
        org.junit.jupiter.api.Assertions.assertTrue(b.hasAction());
    }
}
