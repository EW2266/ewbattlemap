package io.github.ew2266.battlemap.server.data.creature;

import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Immutable set of loaded stat block definitions keyed by (entity id, variant), plus the problems found while loading.
 * Plain Java: the reload listener passes the files in, and logs {@link #errors()} / {@link #warnings()}.
 * <ul>
 *   <li>A file that fails to parse is an error; it is skipped and loading continues.</li>
 *   <li>A second file with the same (entity, variant) is an error; the first one (in the given order) is kept.</li>
 *   <li>An entity id the game does not know is a warning; the definition is still kept.</li>
 * </ul>
 */
public record CreatureDefinitions(Map<CreatureKey, StatBlockDef> byKey, List<String> errors, List<String> warnings) {
    public static final CreatureDefinitions EMPTY = new CreatureDefinitions(Map.of(), List.of(), List.of());

    public CreatureDefinitions {
        byKey = Map.copyOf(byKey);
        errors = List.copyOf(errors);
        warnings = List.copyOf(warnings);
    }

    /**
     * Parses files in the given order.
     *
     * @param files        source name (e.g. the file's resource location) → its JSON; iteration order decides which
     *                     duplicate wins, so pass a sorted map
     * @param entityExists whether an entity type id (e.g. {@code "minecraft:zombie"}) is registered
     */
    public static CreatureDefinitions load(Map<String, JsonElement> files, Predicate<String> entityExists) {
        Objects.requireNonNull(entityExists, "entityExists");
        Map<CreatureKey, StatBlockDef> defs = new LinkedHashMap<>();
        Map<CreatureKey, String> sources = new LinkedHashMap<>();
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        for (Map.Entry<String, JsonElement> file : files.entrySet()) {
            String source = file.getKey();
            StatBlockDef def;
            try {
                def = StatBlockParser.parse(file.getValue());
            } catch (StatBlockParseException e) {
                errors.add(source + ": " + e.getMessage());
                continue;
            }
            CreatureKey key = def.key();
            String first = sources.get(key);
            if (first != null) {
                errors.add(source + ": duplicate stat block for " + key + " (already defined by " + first + "), ignored");
                continue;
            }
            if (!entityExists.test(def.entityId())) {
                warnings.add(source + ": unknown entity id '" + def.entityId() + "' (kept, unused until it exists)");
            }
            defs.put(key, def);
            sources.put(key, source);
        }
        return new CreatureDefinitions(defs, errors, warnings);
    }

    /** The variant definition if there is one, else the base definition, else {@code null}. */
    public StatBlockDef find(String entityId, String variant) {
        if (variant != null) {
            StatBlockDef def = byKey.get(new CreatureKey(entityId, variant));
            if (def != null) return def;
        }
        return byKey.get(CreatureKey.base(entityId));
    }

    public int size() {
        return byKey.size();
    }
}
