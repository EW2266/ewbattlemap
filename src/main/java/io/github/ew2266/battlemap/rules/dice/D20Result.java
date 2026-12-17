package io.github.ew2266.battlemap.rules.dice;

import java.util.List;

/**
 * Outcome of a {@link D20Roller}.
 *
 * @param naturals every d20 face rolled (one for NORMAL, two for ADVANTAGE/DISADVANTAGE)
 * @param natural  the face that counts (higher with advantage, lower with disadvantage)
 * @param modifier total bonus/penalty added to {@code natural}
 * @param mode     how the test was rolled
 * @param total    {@code natural + modifier}
 */
public record D20Result(List<Integer> naturals, int natural, int modifier, RollMode mode, int total) {
    public D20Result {
        naturals = List.copyOf(naturals);
        if (naturals.isEmpty() || !naturals.contains(natural)) {
            throw new IllegalArgumentException("natural " + natural + " not among rolled " + naturals);
        }
        if (natural < 1 || natural > 20) throw new IllegalArgumentException("natural out of range: " + natural);
        if (total != natural + modifier) throw new IllegalArgumentException("total must equal natural + modifier");
    }

    public boolean natural20() {
        return natural == 20;
    }

    public boolean natural1() {
        return natural == 1;
    }
}
