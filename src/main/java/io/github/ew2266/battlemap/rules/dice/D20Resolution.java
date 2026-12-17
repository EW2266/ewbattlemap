package io.github.ew2266.battlemap.rules.dice;

/**
 * Resolves {@link D20Result}s against a target number.
 * <ul>
 *   <li><b>Attack rolls</b> (SRD 5.2.1 "Attack Rolls", "Critical Hits"): hit if total &gt;= AC. A
 *   natural 1 always misses. A natural roll at or above the crit threshold (20 by default; e.g. 19
 *   for features that widen the crit range) is a Critical Hit and therefore always hits.</li>
 *   <li><b>Ability checks and saving throws</b> (SRD 5.2.1 "Ability Checks", "Saving Throws"):
 *   success if total &gt;= DC. Per spike S4 (§2.5, §2.7) the automatic natural-20/natural-1
 *   rule belongs to attack rolls only, so checks and saves have no automatic success or failure
 *   here. Death saving throws have their own natural 1/20 effects and are handled elsewhere.</li>
 * </ul>
 */
public final class D20Resolution {
    public static final int DEFAULT_CRIT_THRESHOLD = 20;

    private D20Resolution() {}

    /** Attack with the default crit threshold (natural 20 only). */
    public static AttackOutcome attack(D20Result roll, int armorClass) {
        return attack(roll, armorClass, DEFAULT_CRIT_THRESHOLD);
    }

    /**
     * @param critThreshold lowest natural that crits, in {@code 2..20}
     * @throws IllegalArgumentException if {@code critThreshold} is out of range
     */
    public static AttackOutcome attack(D20Result roll, int armorClass, int critThreshold) {
        if (critThreshold < 2 || critThreshold > 20) {
            throw new IllegalArgumentException("crit threshold must be 2..20, got " + critThreshold);
        }
        if (roll.natural1()) return AttackOutcome.MISS;
        if (roll.natural() >= critThreshold) return AttackOutcome.CRITICAL_HIT;
        return roll.total() >= armorClass ? AttackOutcome.HIT : AttackOutcome.MISS;
    }

    /** Ability check or saving throw: success iff total &gt;= DC (no natural 20/1 auto-results). */
    public static boolean meetsDc(D20Result roll, int dc) {
        return roll.total() >= dc;
    }
}
