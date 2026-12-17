package io.github.ew2266.battlemap.rules.combat;

import io.github.ew2266.battlemap.rules.dice.AttackOutcome;
import io.github.ew2266.battlemap.rules.dice.D20Result;
import io.github.ew2266.battlemap.rules.dice.DiceRollResult;

/**
 * Outcome of one attack roll. Lead-owned contract.
 *
 * @param profile        the attack that was made
 * @param roll           the d20 roll (naturals, mode, modifier = attack bonus, total)
 * @param targetArmorClass the AC rolled against
 * @param outcome        miss / hit / critical hit (natural 1 always misses, natural 20 always hits critically)
 * @param damageRoll     the damage dice (critical: dice rolled twice) plus {@link AttackProfile#damageBonus()};
 *                       null on a miss
 * @param damageBeforeModifiers damage before the target's resistance/vulnerability/immunity, at least 0 (0 on a miss)
 * @param damageDealt    damage after the target's damage modifiers, at least 0 (0 on a miss)
 */
public record AttackResult(AttackProfile profile, D20Result roll, int targetArmorClass, AttackOutcome outcome,
                           DiceRollResult damageRoll, int damageBeforeModifiers, int damageDealt) {
    public boolean isHit() { return outcome.isHit(); }
}
