package io.github.ew2266.battlemap.rules.sheet;

/**
 * Proficiency Bonus tables (SRD 5.2.1 "Proficiency"). PB starts at +2 and rises by 1 every four
 * character levels or challenge ratings: up to 4 = +2, 5-8 = +3, ..., 25-28 = +8, 29-30 = +9.
 */
public final class ProficiencyBonus {
    /** Highest supported challenge rating. */
    public static final int MAX_CHALLENGE_RATING = 30;

    private ProficiencyBonus() {
    }

    /** PB for a character level from 1 to 20. */
    public static int forLevel(int level) {
        if (level < 1 || level > 20) {
            throw new IllegalArgumentException("level must be 1-20, got " + level);
        }
        return 2 + (level - 1) / 4;
    }

    /**
     * PB for a challenge rating. Legal values are 0, 1/8, 1/4, 1/2 (pass 0.125, 0.25, 0.5) and the
     * whole numbers 1 to 30. All ratings below 1 use +2.
     */
    public static int forChallengeRating(double challengeRating) {
        if (challengeRating == 0 || challengeRating == 0.125 || challengeRating == 0.25 || challengeRating == 0.5) {
            return 2;
        }
        if (challengeRating < 1 || challengeRating > MAX_CHALLENGE_RATING || challengeRating != Math.rint(challengeRating)) {
            throw new IllegalArgumentException(
                "challenge rating must be 0, 1/8, 1/4, 1/2 or a whole number 1-30, got " + challengeRating);
        }
        return 2 + ((int) challengeRating - 1) / 4;
    }
}
