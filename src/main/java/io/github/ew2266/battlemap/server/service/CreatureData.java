package io.github.ew2266.battlemap.server.service;

import io.github.ew2266.battlemap.rules.sheet.StatBlock;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.world.entity.LivingEntity;

/**
 * Stat block lookup for live entities, backed by the datapack files {@code data/<ns>/ewbattlemap/stat_block/*.json}
 * (contract: docs/data-format.md). Lead-owned contract; implemented in {@code server.data.creature}.
 * <p>
 * The registry holds immutable definitions; every call to {@link #createStatBlock} builds a NEW mutable
 * {@link StatBlock} (HP and legendary counters are per entity, never shared per type).
 */
public interface CreatureData {
    /**
     * A fresh stat block for this entity: the variant file picked from the entity's vanilla state (slime size, panda
     * gene, killer rabbit, screaming goat), else the base file; level 1 max HP = the entity's vanilla max health
     * (rounded up, at least 1). Empty when no file covers the entity type.
     */
    Optional<StatBlock> createStatBlock(LivingEntity entity);

    /**
     * Walking speed in feet for this entity right now: {@code speed_by_held} picked by the held item when the file has
     * it, else {@code speed_ft}. Empty when no file covers the entity type.
     */
    OptionalInt speedFeet(LivingEntity entity);

    /** Number of stat block definitions currently loaded (base files and variants). */
    int loadedCount();

    CreatureData NO_OP = new CreatureData() {
        @Override public Optional<StatBlock> createStatBlock(LivingEntity entity) { return Optional.empty(); }
        @Override public OptionalInt speedFeet(LivingEntity entity) { return OptionalInt.empty(); }
        @Override public int loadedCount() { return 0; }
    };
}
