package io.github.ew2266.turnbase.rules.turn;

import io.github.ew2266.turnbase.rules.dice.RollMode;

/**
 * How being surprised at the start of an encounter is handled (config option, see docs/design.md).
 */
public enum SurpriseRule {
    /**
     * Default (older fifth-edition style): a surprised creature rolls initiative normally, but during its
     * first turn it cannot move, take actions or bonus actions, and it cannot react until that turn is over.
     */
    CLASSIC,
    /**
     * SRD 5.2.1 style: a surprised creature only rolls initiative with disadvantage; its turns are normal.
     */
    DISADVANTAGE_ON_INITIATIVE;

    /** The roll mode for this participant's initiative roll under this rule. */
    public RollMode initiativeMode(Participant p) {
        return this == DISADVANTAGE_ON_INITIATIVE && p.surprised() ? RollMode.DISADVANTAGE : RollMode.NORMAL;
    }

    /** Whether this participant's first turn is restricted (no movement, actions or reaction) under this rule. */
    public boolean restrictsFirstTurn(Participant p) {
        return this == CLASSIC && p.surprised();
    }
}
