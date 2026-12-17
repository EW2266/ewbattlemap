package io.github.ew2266.battlemap.server.data.creature;

import io.github.ew2266.battlemap.rules.sheet.StatBlock;
import io.github.ew2266.battlemap.server.service.CreatureData;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;

/**
 * {@link CreatureData} backed by the stat block datapack files. The reload listener swaps in a new immutable
 * {@link CreatureDefinitions} on each (re)load; lookups read the current one.
 */
public final class CreatureRegistry implements CreatureData {
    public static final CreatureRegistry INSTANCE = new CreatureRegistry();

    private volatile CreatureDefinitions definitions = CreatureDefinitions.EMPTY;

    private CreatureRegistry() { }

    /** The currently loaded definitions (immutable snapshot). */
    public CreatureDefinitions definitions() {
        return definitions;
    }

    void replace(CreatureDefinitions loaded) {
        this.definitions = Objects.requireNonNull(loaded);
    }

    /** The definition used for this entity right now: its variant file, else the base file, else {@code null}. */
    public StatBlockDef definitionFor(LivingEntity entity) {
        // getKey never returns null for a registered type; DefaultedMappedRegistry.java:44 falls back to the default key
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
        return definitions.find(id, VariantResolver.variantOf(entity));
    }

    @Override
    public Optional<StatBlock> createStatBlock(LivingEntity entity) {
        StatBlockDef def = definitionFor(entity);
        if (def == null) return Optional.empty();
        // LivingEntity#getMaxHealth (LivingEntity.java:1822); max_hp_level1 "vanilla": ceil, at least 1
        int maxHp = Math.max(1, (int) Math.ceil(entity.getMaxHealth()));
        // Speed resolved like speedFeet() so the two can't disagree (open question for the lead).
        return Optional.of(def.toStatBlock(maxHp, def.speedFeetFor(VariantResolver.holdsRangedWeapon(entity))));
    }

    @Override
    public OptionalInt speedFeet(LivingEntity entity) {
        StatBlockDef def = definitionFor(entity);
        return def == null ? OptionalInt.empty() : OptionalInt.of(def.speedFeetFor(VariantResolver.holdsRangedWeapon(entity)));
    }

    @Override
    public int loadedCount() {
        return definitions.size();
    }
}
