package io.github.ew2266.battlemap.rules.turn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import io.github.ew2266.battlemap.rules.dice.RollMode;
import org.junit.jupiter.api.Test;

/** SRD 5.2.1 surprise and the Invisible "Surprise" benefit (docs/reference/srd-5.2.1.txt). */
class SurpriseRuleTest {
    private static Participant p(boolean surprised, boolean advantage) {
        return new Participant("a", 0, 0, true, 6, surprised, advantage);
    }

    @Test
    void defaultIsSrd521() {
        assertEquals(SurpriseRule.DISADVANTAGE_ON_INITIATIVE, SurpriseRule.DEFAULT);
    }

    @Test
    void surprisedRollsWithDisadvantageAndKeepsFullTurn() {
        assertEquals(RollMode.DISADVANTAGE, SurpriseRule.DEFAULT.initiativeMode(p(true, false)));
        assertFalse(SurpriseRule.DEFAULT.restrictsFirstTurn(p(true, false)));
    }

    @Test
    void hiddenAmbusherRollsWithAdvantage() {
        assertEquals(RollMode.ADVANTAGE, SurpriseRule.DEFAULT.initiativeMode(p(false, true)));
        assertEquals(RollMode.ADVANTAGE, SurpriseRule.CLASSIC.initiativeMode(p(false, true)));
    }

    @Test
    void advantageAndSurpriseCancel() {
        assertEquals(RollMode.NORMAL, SurpriseRule.DEFAULT.initiativeMode(p(true, true)));
    }
}
