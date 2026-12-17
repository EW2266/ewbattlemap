package io.github.ew2266.battlemap.rules.dice;

import java.util.List;

/**
 * Outcome of rolling a {@link DiceExpression}.
 *
 * @param dice     every die rolled, in expression order (doubled dice follow their group on a crit)
 * @param modifier the flat modifier, added once
 * @param total    sum of all faces plus {@code modifier}; may be negative (callers clamp damage at 0)
 * @param critical whether the dice were doubled for a Critical Hit
 */
public record DiceRollResult(List<DieRoll> dice, int modifier, int total, boolean critical) {
    public DiceRollResult {
        dice = List.copyOf(dice);
    }

    /** Sum of the dice faces only, without the modifier. */
    public int diceTotal() {
        return total - modifier;
    }
}
