package io.github.ew2266.battlemap.rules.data.equipment;

import io.github.ew2266.battlemap.rules.dice.DiceExpression;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * One weapon file (docs/data-format.md, weapon section).
 *
 * @param id              file id, e.g. {@code ewbattlemap:longsword}
 * @param versatileDamage null unless the weapon is versatile
 * @param range           null for melee-only weapons
 * @param mastery         null for unarmed/improvised
 * @param tiers           vanilla item id -> tier bonus
 */
public record WeaponDefinition(String id, String srdName, WeaponCategory category, DiceExpression damage,
                               String damageType, Set<WeaponProperty> properties, DiceExpression versatileDamage,
                               Range range, WeaponMastery mastery, Map<String, Integer> tiers, List<String> riders,
                               String source) {
    public WeaponDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(damage, "damage");
        Objects.requireNonNull(damageType, "damage_type");
        properties = Set.copyOf(properties == null ? Set.of() : properties);
        tiers = Map.copyOf(tiers == null ? Map.of() : tiers);
        riders = List.copyOf(riders == null ? List.of() : riders);
    }

    public boolean has(WeaponProperty p) { return properties.contains(p); }

    /** Normal and long range in feet. */
    public record Range(int normalFt, int longFt) {
        public Range {
            if (normalFt <= 0 || longFt < normalFt) throw new IllegalArgumentException("bad range " + normalFt + "/" + longFt);
        }
    }
}
