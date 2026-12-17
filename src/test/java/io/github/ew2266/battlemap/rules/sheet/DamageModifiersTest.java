package io.github.ew2266.battlemap.rules.sheet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.junit.jupiter.api.Test;

class DamageModifiersTest {
    private final DamageModifiers mods = new DamageModifiers(
        Set.of("fire", "cold"), Set.of("cold", "Radiant"), Set.of("poison"));

    @Test
    void resistanceHalvesRoundingDown() {
        assertEquals(3, mods.adjust(7, "fire"));
        assertEquals(0, mods.adjust(1, "fire"));
    }

    @Test
    void vulnerabilityDoubles() {
        assertEquals(14, mods.adjust(7, "radiant"));
    }

    @Test
    void resistanceThenVulnerability() {
        assertEquals(24, mods.adjust(25, "cold"));
    }

    @Test
    void immunityZeroes() {
        assertEquals(0, mods.adjust(50, "poison"));
    }

    @Test
    void unaffectedTypeAndCaseInsensitivity() {
        assertEquals(9, mods.adjust(9, "slashing"));
        assertEquals(3, mods.adjust(7, " FIRE "));
        assertTrue(mods.isVulnerable("radiant"));
    }

    @Test
    void validation() {
        assertThrows(IllegalArgumentException.class, () -> mods.adjust(-1, "fire"));
        assertThrows(IllegalArgumentException.class, () -> mods.adjust(1, " "));
        assertThrows(NullPointerException.class, () -> mods.adjust(1, null));
    }
}
