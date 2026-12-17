package io.github.ew2266.battlemap.rules.sheet;

/**
 * What one instance of damage did to a {@link CharacterSheet} or {@link StatBlock}.
 *
 * @param rawAmount              damage before immunity/resistance/vulnerability
 * @param adjustedAmount         damage after them (the amount actually dealt)
 * @param absorbedByTemporary    part of adjustedAmount soaked by temporary HP
 * @param hitPointsLost          current HP removed
 * @param droppedToZero          this damage took the creature from above 0 HP to 0 HP
 * @param instantDeath           massive damage: the creature died outright (players only)
 * @param deathSaveFailuresAdded death saving throw failures caused (players already at 0 HP)
 * @param dead                   the creature is dead after this damage
 */
public record DamageResult(int rawAmount, int adjustedAmount, int absorbedByTemporary, int hitPointsLost,
                           boolean droppedToZero, boolean instantDeath, int deathSaveFailuresAdded,
                           boolean dead) {
}
