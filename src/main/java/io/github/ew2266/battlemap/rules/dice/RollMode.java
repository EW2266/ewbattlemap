package io.github.ew2266.battlemap.rules.dice;

/** How a d20 test is rolled. Advantage and disadvantage cancel out to NORMAL (see {@link #combine}). Lead-owned. */
public enum RollMode {
    NORMAL, ADVANTAGE, DISADVANTAGE;

    /** Combines sources: any advantage plus any disadvantage = NORMAL, regardless of counts. */
    public static RollMode combine(boolean anyAdvantage, boolean anyDisadvantage) {
        if (anyAdvantage == anyDisadvantage) return NORMAL;
        return anyAdvantage ? ADVANTAGE : DISADVANTAGE;
    }
}
