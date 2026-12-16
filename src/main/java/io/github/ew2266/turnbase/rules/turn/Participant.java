package io.github.ew2266.turnbase.rules.turn;

import java.util.Objects;

/**
 * Immutable description of one combatant, as plain values. Integration with character sheets comes later.
 *
 * @param id               unique id within an encounter (e.g. an entity UUID string); not blank
 * @param initiativeBonus  added to the d20 initiative roll (usually the Dexterity modifier plus other bonuses)
 * @param dexModifier      Dexterity modifier, used as the first initiative tie-break
 * @param isPlayer         players win ties against non-players with equal total and Dexterity modifier
 * @param speedBlocks      movement per turn in blocks (1 block = 5 ft); finite and >= 0
 * @param surprised        whether this creature is surprised when it enters the encounter
 */
public record Participant(String id, int initiativeBonus, int dexModifier, boolean isPlayer,
                          double speedBlocks, boolean surprised) {

    public Participant {
        Objects.requireNonNull(id, "id");
        if (id.isBlank()) throw new IllegalArgumentException("participant id must not be blank");
        if (!Double.isFinite(speedBlocks) || speedBlocks < 0) {
            throw new IllegalArgumentException("speedBlocks must be finite and >= 0, got " + speedBlocks);
        }
    }

    /** Returns a copy with the given surprised flag. */
    public Participant withSurprised(boolean value) {
        return new Participant(id, initiativeBonus, dexModifier, isPlayer, speedBlocks, value);
    }
}
