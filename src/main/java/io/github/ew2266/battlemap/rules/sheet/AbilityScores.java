package io.github.ew2266.battlemap.rules.sheet;

import java.util.Arrays;
import java.util.Objects;

/**
 * Immutable set of the six ability scores. Each score must be in {@code [MIN_SCORE, MAX_SCORE]}.
 * The modifier of a score is floor((score - 10) / 2), so 1 gives -5, 10 and 11 give 0, 30 gives +10
 * (SRD 5.2.1 "The Six Abilities").
 */
public final class AbilityScores {
    /** Lowest legal score. */
    public static final int MIN_SCORE = 1;
    /** Highest legal score (monsters can reach 30; player characters normally stop at 20). */
    public static final int MAX_SCORE = 30;
    /** All scores 10 (every modifier 0). */
    public static final AbilityScores AVERAGE = new AbilityScores(new int[] {10, 10, 10, 10, 10, 10});

    private final int[] scores; // indexed by Ability.ordinal()

    private AbilityScores(int[] scores) {
        for (Ability a : Ability.values()) {
            validate(a, scores[a.ordinal()]);
        }
        this.scores = scores;
    }

    /** Creates scores in the order STR, DEX, CON, INT, WIS, CHA. */
    public static AbilityScores of(int str, int dex, int con, int intel, int wis, int cha) {
        return new AbilityScores(new int[] {str, dex, con, intel, wis, cha});
    }

    /** Modifier for any legal score: floor((score - 10) / 2). */
    public static int modifierFor(int score) {
        if (score < MIN_SCORE || score > MAX_SCORE) {
            throw new IllegalArgumentException("ability score must be " + MIN_SCORE + "-" + MAX_SCORE + ", got " + score);
        }
        return Math.floorDiv(score - 10, 2);
    }

    public int score(Ability ability) {
        return scores[Objects.requireNonNull(ability, "ability").ordinal()];
    }

    public int modifier(Ability ability) {
        return modifierFor(score(ability));
    }

    /** Returns a copy with one score replaced. */
    public AbilityScores with(Ability ability, int score) {
        int[] copy = scores.clone();
        copy[Objects.requireNonNull(ability, "ability").ordinal()] = score;
        return new AbilityScores(copy);
    }

    private static void validate(Ability ability, int score) {
        if (score < MIN_SCORE || score > MAX_SCORE) {
            throw new IllegalArgumentException(
                ability + " score must be " + MIN_SCORE + "-" + MAX_SCORE + ", got " + score);
        }
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof AbilityScores other && Arrays.equals(scores, other.scores);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(scores);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("AbilityScores[");
        for (Ability a : Ability.values()) {
            if (a.ordinal() > 0) sb.append(", ");
            sb.append(a).append('=').append(scores[a.ordinal()]);
        }
        return sb.append(']').toString();
    }
}
