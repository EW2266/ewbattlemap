package io.github.ew2266.battlemap.rules.combat;

import io.github.ew2266.battlemap.rules.sheet.AbilityScores;
import java.util.OptionalInt;

/**
 * Generating a player's ability scores (SRD 5.2.1 "Generate Your Scores", L2798-2812; the point cost table is only in
 * the PDF's layout text: 8→0, 9→1, 10→2, 11→3, 12→4, 13→5, 14→7, 15→9). Random generation is not offered in v1.
 * Lead-owned signatures.
 */
public final class AbilityScoreRules {
    public enum Method { STANDARD_ARRAY, POINT_BUY }

    /** SRD L2802-2803. */
    public static final int[] STANDARD_ARRAY = {15, 14, 13, 12, 10, 8};
    public static final int POINT_BUY_BUDGET = 27;
    public static final int POINT_BUY_MIN = 8;
    public static final int POINT_BUY_MAX = 15;

    /**
     * Scores a player has before choosing (provisional lead decision 2026-12-16, to confirm with the user): the standard
     * array as STR 15, DEX 14, CON 13, INT 10, WIS 12, CHA 8.
     */
    public static final AbilityScores DEFAULT = AbilityScores.of(15, 14, 13, 10, 12, 8);

    private AbilityScoreRules() { }

    /** Point cost of one score, 8..15; throws outside that range. */
    public static int pointCost(int score) {
        throw new UnsupportedOperationException("TODO rules worker");
    }

    /** Total point cost if every score is within 8..15, else empty. */
    public static OptionalInt pointBuyTotal(AbilityScores scores) {
        throw new UnsupportedOperationException("TODO rules worker");
    }

    /** Valid under the method: STANDARD_ARRAY = a permutation of the array; POINT_BUY = all 8..15, total ≤ 27. */
    public static boolean isValid(Method method, AbilityScores scores) {
        throw new UnsupportedOperationException("TODO rules worker");
    }
}
