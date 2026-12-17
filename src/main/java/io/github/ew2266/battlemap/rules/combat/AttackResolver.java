package io.github.ew2266.battlemap.rules.combat;

import io.github.ew2266.battlemap.rules.dice.Rng;
import io.github.ew2266.battlemap.rules.dice.RollMode;
import io.github.ew2266.battlemap.rules.sheet.DamageModifiers;
import java.util.Optional;

/** Rolls attacks (SRD 5.2.1 "Making an Attack", "Critical Hits"). Pure Java. Lead-owned signatures. */
public final class AttackResolver {
    private AttackResolver() { }

    /**
     * Roll {@code profile} against a target: d20 + attack bonus in {@code mode} vs {@code targetArmorClass}; on a hit
     * roll damage (critical: dice twice) + damage bonus, minimum 0, then apply {@code targetModifiers}.
     */
    public static AttackResult resolve(Rng rng, AttackProfile profile, RollMode mode, int targetArmorClass,
                                       DamageModifiers targetModifiers) {
        throw new UnsupportedOperationException("TODO rules worker");
    }

    /**
     * Roll mode from distance for a ranged attack: within normal range NORMAL, up to long range DISADVANTAGE,
     * beyond long range empty (the attack can't be made). Melee profiles always NORMAL.
     */
    public static Optional<RollMode> rangeMode(AttackProfile profile, double distanceFeet) {
        throw new UnsupportedOperationException("TODO rules worker");
    }
}
