package io.github.ew2266.battlemap.rules.data.equipment;

import java.util.Locale;

/** Weapon mastery keys (docs/data-format.md). Data only. */
public enum WeaponMastery {
    CLEAVE, GRAZE, NICK, PUSH, SAP, SLOW, TOPPLE, VEX;

    public static WeaponMastery fromKey(String key) {
        for (WeaponMastery m : values()) {
            if (m.key().equals(key)) return m;
        }
        throw new IllegalArgumentException("unknown weapon mastery: " + key);
    }

    public String key() { return name().toLowerCase(Locale.ROOT); }
}
