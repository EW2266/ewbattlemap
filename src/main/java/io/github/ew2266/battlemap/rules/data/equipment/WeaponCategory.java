package io.github.ew2266.battlemap.rules.data.equipment;

import java.util.Locale;

/** Weapon file {@code category}. IMPROVISED = no proficiency. */
public enum WeaponCategory {
    SIMPLE_MELEE, SIMPLE_RANGED, MARTIAL_MELEE, MARTIAL_RANGED, UNARMED, IMPROVISED;

    public static WeaponCategory fromKey(String key) {
        for (WeaponCategory c : values()) {
            if (c.key().equals(key)) return c;
        }
        throw new IllegalArgumentException("unknown weapon category: " + key);
    }

    public String key() { return name().toLowerCase(Locale.ROOT); }
}
