package io.github.ew2266.battlemap.server.data.equipment;

import com.google.gson.JsonElement;
import io.github.ew2266.battlemap.rules.data.equipment.ArmorClassRule;
import io.github.ew2266.battlemap.rules.data.equipment.ArmorDefinition;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;

/**
 * Immutable snapshot of all loaded armor files (body armor and shields), indexed by vanilla item id, plus the
 * {@link ArmorClassRule} built from them. No Minecraft imports. Files are processed in sorted id order.
 */
public final class ArmorIndex {
    public static final ArmorIndex EMPTY = new ArmorIndex(Map.of(), Map.of(), new ArmorClassRule(List.of()),
            List.of(), List.of());

    private final Map<String, ArmorDefinition> byId;
    private final Map<String, ArmorDefinition> byItem;
    private final ArmorClassRule rule;
    private final List<String> errors;
    private final List<String> warnings;

    private ArmorIndex(Map<String, ArmorDefinition> byId, Map<String, ArmorDefinition> byItem, ArmorClassRule rule,
                       List<String> errors, List<String> warnings) {
        this.byId = byId;
        this.byItem = byItem;
        this.rule = rule;
        this.errors = errors;
        this.warnings = warnings;
    }

    /**
     * Two body-armor files with the same rank: the second is an error and skipped (the elytra rule needs one
     * armor per rank).
     */
    public static ArmorIndex build(Map<String, JsonElement> files, Predicate<String> itemExists) {
        Map<String, ArmorDefinition> byId = new LinkedHashMap<>();
        Map<String, ArmorDefinition> byItem = new HashMap<>();
        Map<Integer, String> rankOwner = new HashMap<>();
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        for (Map.Entry<String, JsonElement> e : new TreeMap<>(files).entrySet()) {
            String id = e.getKey();
            ArmorDefinition def;
            try {
                def = EquipmentParser.parseArmor(id, e.getValue());
            } catch (EquipmentDataException ex) {
                errors.add("armor " + id + ": " + ex.getMessage());
                continue;
            }
            if (!def.isShield()) {
                String owner = rankOwner.putIfAbsent(def.rank(), id);
                if (owner != null) {
                    errors.add("armor " + id + ": rank " + def.rank() + " is already used by armor " + owner
                            + " (keeping " + owner + ")");
                    continue;
                }
            }
            if (def.source() == null) warnings.add("armor " + id + ": no source");
            byId.put(id, def);
            for (String item : def.items()) {
                ArmorDefinition prev = byItem.putIfAbsent(item, def);
                if (prev != null) {
                    errors.add("armor " + id + ": item " + item + " is already listed in armor " + prev.id()
                            + " (keeping " + prev.id() + ")");
                    continue;
                }
                if (!itemExists.test(item)) warnings.add("armor " + id + ": unknown item " + item);
            }
        }
        if (!rankOwner.containsKey(0)) warnings.add("armor: no rank-0 (unarmored) file, using built-in 10 + DEX");
        return new ArmorIndex(Collections.unmodifiableMap(byId), Map.copyOf(byItem),
                new ArmorClassRule(byId.values()), List.copyOf(errors), List.copyOf(warnings));
    }

    public Map<String, ArmorDefinition> armors() { return byId; }
    public ArmorDefinition armor(String id) { return byId.get(id); }
    /** Body armor or shield for an item id, or null. */
    public ArmorDefinition forItem(String itemId) { return byItem.get(itemId); }
    public Map<String, ArmorDefinition> items() { return byItem; }
    public ArmorClassRule rule() { return rule; }
    public List<String> errors() { return errors; }
    public List<String> warnings() { return warnings; }
}
