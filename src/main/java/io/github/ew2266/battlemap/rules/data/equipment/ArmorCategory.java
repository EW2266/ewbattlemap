package io.github.ew2266.battlemap.rules.data.equipment;

import java.util.Locale;

/** Armor file {@code category} (docs/data-format.md, armor section). */
public enum ArmorCategory {
    LIGHT, MEDIUM, HEAVY, SHIELD, NONE;

    /** Parses the lowercase JSON key; throws IllegalArgumentException for unknown values. */
    public static ArmorCategory fromKey(String key) {
        for (ArmorCategory c : values()) {
            if (c.key().equals(key)) return c;
        }
        throw new IllegalArgumentException("unknown armor category: " + key);
    }

    public String key() { return name().toLowerCase(Locale.ROOT); }
}
