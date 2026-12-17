package io.github.ew2266.battlemap.rules.data.equipment;

/**
 * Outcome of the Armor rule.
 *
 * @param armorClass          final AC including a counted shield
 * @param speedPenaltyFt      10 if below the used armor's Strength requirement, else 0
 * @param stealthDisadvantage from the used armor only
 * @param armorUsed           the body armor definition that decided the AC (never null)
 * @param shieldBonus         AC added by a shield (0 if none held or lost while drawing/loading)
 * @param shieldHeld          a shield was held, whether or not its bonus counted
 */
public record ArmorResult(int armorClass, int speedPenaltyFt, boolean stealthDisadvantage,
                          ArmorDefinition armorUsed, int shieldBonus, boolean shieldHeld) { }
