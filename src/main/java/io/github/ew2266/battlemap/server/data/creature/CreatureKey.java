package io.github.ew2266.battlemap.server.data.creature;

import java.util.Objects;

/**
 * Lookup key of a stat block definition: the entity type registry id (e.g. {@code "minecraft:zombie"}) and the variant
 * name, {@code null} for the base file. Plain Java (no Minecraft types) so the parser stays JUnit-testable.
 */
public record CreatureKey(String entityId, String variant) {
    public CreatureKey {
        Objects.requireNonNull(entityId, "entityId");
    }

    public static CreatureKey base(String entityId) {
        return new CreatureKey(entityId, null);
    }

    @Override
    public String toString() {
        return variant == null ? entityId : entityId + "__" + variant;
    }
}
