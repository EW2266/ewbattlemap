package io.github.ew2266.battlemap.rules.sheet;

/**
 * Result of one death saving throw.
 *
 * @param outcome   what happened
 * @param successes successes after this roll (0 once the counters reset on STABILIZED/REVIVED)
 * @param failures  failures after this roll, capped at 3
 */
public record DeathSaveResult(Outcome outcome, int successes, int failures) {
    public enum Outcome {
        /** Roll of 10 or more; fewer than 3 successes so far. */
        SUCCESS,
        /** Roll below 10 (a natural 1 counts twice); fewer than 3 failures so far. */
        FAILURE,
        /** Third success: the character is Stable. */
        STABILIZED,
        /** Third failure: the character is dead. */
        DIED,
        /** Natural 20: the character regains 1 HP and is conscious. */
        REVIVED
    }
}
