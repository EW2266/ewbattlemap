package io.github.ew2266.battlemap.rules.data.equipment;

import java.util.List;
import java.util.Objects;

/**
 * One armor file (docs/data-format.md, armor section). Body armor has {@code rank} and {@code baseAc};
 * shields have {@code acBonus} and a null rank.
 *
 * @param id                  file id, e.g. {@code ewbattlemap:iron}
 * @param dexCap              null = full Dex modifier; 0 = no Dex at all (SRD heavy armor); n = Dex capped at n
 * @param strengthRequirement null if none; below it the wearer loses 10 ft of speed
 */
public record ArmorDefinition(String id, String srdName, ArmorCategory category, Integer rank, Integer baseAc,
                              Integer dexCap, Integer strengthRequirement, boolean stealthDisadvantage,
                              Integer acBonus, String notes, List<String> items, String source) {
    public ArmorDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(category, "category");
        items = List.copyOf(items == null ? List.of() : items);
        if (category == ArmorCategory.SHIELD) {
            if (acBonus == null) throw new IllegalArgumentException("shield needs ac_bonus");
            if (rank != null) throw new IllegalArgumentException("shield must have rank null");
        } else {
            if (rank == null || rank < 0) throw new IllegalArgumentException("body armor needs rank >= 0");
            if (baseAc == null) throw new IllegalArgumentException("body armor needs base_ac");
            if (dexCap != null && dexCap < 0) throw new IllegalArgumentException("dex_cap must be >= 0 or null");
        }
    }

    public boolean isShield() { return category == ArmorCategory.SHIELD; }

    /** Built-in unarmored fallback (10 + full Dex, SRD 'Armor Class (AC)' glossary) if no rank-0 file is loaded. */
    public static final ArmorDefinition BUILT_IN_UNARMORED = new ArmorDefinition("ewbattlemap:unarmored", null,
            ArmorCategory.NONE, 0, 10, null, null, false, null, null, List.of(), "built-in fallback");
}
