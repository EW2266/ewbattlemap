package io.github.ew2266.battlemap.rules.data.equipment;

import java.util.Locale;

/** Weapon properties allowed in {@code properties} (docs/data-format.md). Data only; effects come later. */
public enum WeaponProperty {
    FINESSE, LIGHT, HEAVY, TWO_HANDED, VERSATILE, THROWN, REACH, AMMUNITION, LOADING;

    public static WeaponProperty fromKey(String key) {
        for (WeaponProperty p : values()) {
            if (p.key().equals(key)) return p;
        }
        throw new IllegalArgumentException("unknown weapon property: " + key);
    }

    public String key() { return name().toLowerCase(Locale.ROOT); }
}
