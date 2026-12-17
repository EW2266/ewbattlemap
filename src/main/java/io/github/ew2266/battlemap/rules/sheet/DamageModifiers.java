package io.github.ew2266.battlemap.rules.sheet;

import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A creature's Resistances, Vulnerabilities and Immunities, keyed by damage type id (for example
 * {@code "fire"}). Ids are compared case-insensitively. Immutable.
 * <p>
 * Order (SRD 5.2.1 "Damage and Healing"): Immunity means no damage; otherwise Resistance halves the
 * damage (rounded down), then Vulnerability doubles it. Neither stacks with itself.
 */
public record DamageModifiers(Set<String> resistances, Set<String> vulnerabilities, Set<String> immunities) {
    /** No resistances, vulnerabilities or immunities. */
    public static final DamageModifiers NONE = new DamageModifiers(Set.of(), Set.of(), Set.of());

    public DamageModifiers {
        resistances = normalize(resistances, "resistances");
        vulnerabilities = normalize(vulnerabilities, "vulnerabilities");
        immunities = normalize(immunities, "immunities");
    }

    /** Applies immunity, resistance and vulnerability to a non-negative damage amount. */
    public int adjust(int amount, String damageType) {
        if (amount < 0) {
            throw new IllegalArgumentException("damage amount must be >= 0, got " + amount);
        }
        String type = normalizeId(damageType);
        if (immunities.contains(type)) {
            return 0;
        }
        int result = amount;
        if (resistances.contains(type)) {
            result = result / 2; // non-negative, so truncation = round down
        }
        if (vulnerabilities.contains(type)) {
            result = Math.multiplyExact(result, 2);
        }
        return result;
    }

    public boolean isResistant(String damageType) {
        return resistances.contains(normalizeId(damageType));
    }

    public boolean isVulnerable(String damageType) {
        return vulnerabilities.contains(normalizeId(damageType));
    }

    public boolean isImmune(String damageType) {
        return immunities.contains(normalizeId(damageType));
    }

    static String normalizeId(String damageType) {
        Objects.requireNonNull(damageType, "damageType");
        String id = damageType.strip().toLowerCase(Locale.ROOT);
        if (id.isEmpty()) {
            throw new IllegalArgumentException("damage type id must not be blank");
        }
        return id;
    }

    private static Set<String> normalize(Set<String> ids, String what) {
        Objects.requireNonNull(ids, what);
        return ids.stream().map(DamageModifiers::normalizeId).collect(Collectors.toUnmodifiableSet());
    }
}
