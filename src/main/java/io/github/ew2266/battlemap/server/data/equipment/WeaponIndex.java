package io.github.ew2266.battlemap.server.data.equipment;

import com.google.gson.JsonElement;
import io.github.ew2266.battlemap.rules.data.equipment.WeaponDefinition;
import io.github.ew2266.battlemap.rules.data.equipment.WeaponMatch;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;

/**
 * Immutable snapshot of all loaded weapon files, indexed by vanilla item id. No Minecraft imports.
 * Files are processed in sorted id order, so "keep the first" on duplicates is deterministic.
 */
public final class WeaponIndex {
    public static final WeaponIndex EMPTY = new WeaponIndex(Map.of(), Map.of(), List.of(), List.of());

    private final Map<String, WeaponDefinition> byId;
    private final Map<String, WeaponMatch> byItem;
    private final List<String> errors;
    private final List<String> warnings;

    private WeaponIndex(Map<String, WeaponDefinition> byId, Map<String, WeaponMatch> byItem, List<String> errors,
                        List<String> warnings) {
        this.byId = byId;
        this.byItem = byItem;
        this.errors = errors;
        this.warnings = warnings;
    }

    /**
     * @param files      file id (e.g. "ewbattlemap:longsword") -> JSON
     * @param itemExists whether an item id exists in the item registry (no air fallback)
     */
    public static WeaponIndex build(Map<String, JsonElement> files, Predicate<String> itemExists) {
        Map<String, WeaponDefinition> byId = new LinkedHashMap<>();
        Map<String, WeaponMatch> byItem = new HashMap<>();
        Map<String, String> itemOwner = new HashMap<>();
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        for (Map.Entry<String, JsonElement> e : new TreeMap<>(files).entrySet()) {
            String id = e.getKey();
            WeaponDefinition def;
            try {
                def = EquipmentParser.parseWeapon(id, e.getValue());
            } catch (EquipmentDataException ex) {
                errors.add("weapon " + id + ": " + ex.getMessage());
                continue;
            }
            if (def.source() == null) warnings.add("weapon " + id + ": no source");
            byId.put(id, def);
            for (Map.Entry<String, Integer> t : def.tiers().entrySet()) {
                String item = t.getKey();
                String owner = itemOwner.putIfAbsent(item, id);
                if (owner != null) {
                    errors.add("weapon " + id + ": item " + item + " is already listed in weapon " + owner
                            + " (keeping " + owner + ")");
                    continue;
                }
                byItem.put(item, new WeaponMatch(def, t.getValue()));
                if (!itemExists.test(item)) warnings.add("weapon " + id + ": unknown item " + item);
            }
        }
        return new WeaponIndex(Collections.unmodifiableMap(byId), Map.copyOf(byItem), List.copyOf(errors),
                List.copyOf(warnings));
    }

    public Map<String, WeaponDefinition> weapons() { return byId; }
    public WeaponDefinition weapon(String id) { return byId.get(id); }
    /** Weapon and tier for an item id listed in some file's {@code tiers}, or null. */
    public WeaponMatch forItem(String itemId) { return byItem.get(itemId); }
    public Map<String, WeaponMatch> items() { return byItem; }
    public List<String> errors() { return errors; }
    public List<String> warnings() { return warnings; }
}
