package io.github.ew2266.battlemap.rules.turn;

import io.github.ew2266.battlemap.rules.dice.RollMode;

/**
 * How being surprised at the start of an encounter is handled. The default is SRD 5.2.1
 * ({@link #DISADVANTAGE_ON_INITIATIVE}); see docs/design.md and docs/reference/srd-5.2.1.txt ("Initiative", "Surprise").
 * <p>
 * In both rules, a participant with initiative advantage (e.g. hidden, so Invisible) rolls with Advantage;
 * advantage and disadvantage cancel out.
 */
public enum SurpriseRule {
    /**
     * Opt-in variant from the older SRD 5.1: a surprised creature rolls initiative normally, but during its
     * first turn it cannot move, take actions or bonus actions, and it cannot react until that turn is over.
     */
    CLASSIC,
    /**
     * SRD 5.2.1 (default): a surprised creature has Disadvantage on its initiative roll; its turns are normal.
     */
    DISADVANTAGE_ON_INITIATIVE;

    /** The rule used unless configured otherwise. */
    public static final SurpriseRule DEFAULT = DISADVANTAGE_ON_INITIATIVE;

    /** The roll mode for this participant's initiative roll under this rule. */
    public RollMode initiativeMode(Participant p) {
        boolean disadvantage = this == DISADVANTAGE_ON_INITIATIVE && p.surprised();
        return RollMode.combine(p.initiativeAdvantage(), disadvantage);
    }

    /** Whether this participant's first turn is restricted (no movement, actions or reaction) under this rule. */
    public boolean restrictsFirstTurn(Participant p) {
        return this == CLASSIC && p.surprised();
    }
}
