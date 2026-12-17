package io.github.ew2266.battlemap.rules.combat;

import io.github.ew2266.battlemap.rules.data.equipment.WeaponDefinition;
import io.github.ew2266.battlemap.rules.dice.DiceExpression;
import io.github.ew2266.battlemap.rules.sheet.AbilityScores;

/** Builds {@link AttackProfile}s (SRD 5.2.1 weapon properties, Unarmed Strike, Improvised Weapons). Lead-owned signatures. */
public final class WeaponAttacks {
    private WeaponAttacks() { }

    /**
     * A weapon attack. Ability: ranged weapons DEX, melee STR, finesse the higher of the two; a thrown melee weapon
     * uses its melee ability. Attack bonus = ability mod + (proficient ? pb : 0); damage bonus = ability mod.
     * Versatile weapons use their versatile die when {@code otherHandFree}. {@code thrown}: the attack is a throw
     * (ranged, weapon's range); a melee weapon without Thrown thrown, or a ranged weapon used in melee, is improvised.
     */
    public static AttackProfile forWeapon(String name, WeaponDefinition weapon, AbilityScores scores, int proficiencyBonus,
                                          boolean proficient, boolean otherHandFree, boolean thrown) {
        throw new UnsupportedOperationException("TODO rules worker");
    }

    /** Unarmed Strike (SRD L34496-34509): STR mod + pb to hit, damage 1 + STR mod bludgeoning (no dice). */
    public static AttackProfile unarmedStrike(AbilityScores scores, int proficiencyBonus) {
        throw new UnsupportedOperationException("TODO rules worker");
    }

    /**
     * Improvised weapon (SRD L33632-33650): no proficiency bonus, 1d4 of {@code damageType}, STR (throw: range 20/60).
     */
    public static AttackProfile improvised(String name, String damageType, AbilityScores scores, boolean thrown) {
        throw new UnsupportedOperationException("TODO rules worker");
    }

    /**
     * A stat block attack (docs/data-format.md L100-101): attack bonus = {@code toHit} if given, else pb + ability
     * modifier (0 without an ability); damage = {@code damage} + ability modifier (0 without an ability).
     *
     * @param abilityModifier the creature's modifier for the attack's ability, null if the attack has no ability
     */
    public static AttackProfile creatureAttack(String name, boolean ranged, Integer abilityModifier, Integer toHit,
                                               DiceExpression damage, String damageType, int proficiencyBonus,
                                               Integer normalRangeFeet, Integer longRangeFeet) {
        throw new UnsupportedOperationException("TODO rules worker");
    }
}
