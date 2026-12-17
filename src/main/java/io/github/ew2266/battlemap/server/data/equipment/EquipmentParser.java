package io.github.ew2266.battlemap.server.data.equipment;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import io.github.ew2266.battlemap.rules.data.equipment.ArmorCategory;
import io.github.ew2266.battlemap.rules.data.equipment.ArmorDefinition;
import io.github.ew2266.battlemap.rules.data.equipment.WeaponCategory;
import io.github.ew2266.battlemap.rules.data.equipment.WeaponDefinition;
import io.github.ew2266.battlemap.rules.data.equipment.WeaponMastery;
import io.github.ew2266.battlemap.rules.data.equipment.WeaponProperty;
import io.github.ew2266.battlemap.rules.dice.DiceExpression;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Gson parser for weapon/armor files (docs/data-format.md). No Minecraft imports, so JUnit can test it.
 * Every problem is an {@link EquipmentDataException}; the caller logs it and skips the file.
 */
public final class EquipmentParser {
    private static final Pattern ITEM_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    private EquipmentParser() { }

    public static WeaponDefinition parseWeapon(String id, JsonElement json) throws EquipmentDataException {
        JsonObject o = object(json);
        WeaponCategory category = enumValue(o, "category", WeaponCategory::fromKey);
        DiceExpression damage = dice(o, "damage", true);
        String damageType = string(o, "damage_type", true);
        Set<WeaponProperty> props = EnumSet.noneOf(WeaponProperty.class);
        for (String key : stringList(o, "properties")) {
            try {
                props.add(WeaponProperty.fromKey(key));
            } catch (IllegalArgumentException e) {
                throw new EquipmentDataException("properties: " + e.getMessage());
            }
        }
        DiceExpression versatile = dice(o, "versatile_damage", false);
        if (props.contains(WeaponProperty.VERSATILE) && versatile == null) {
            throw new EquipmentDataException("versatile weapon needs versatile_damage");
        }
        if (!props.contains(WeaponProperty.VERSATILE) && versatile != null) {
            throw new EquipmentDataException("versatile_damage given but the weapon is not versatile");
        }
        WeaponDefinition.Range range = null;
        JsonElement r = o.get("range_ft");
        if (r != null && !r.isJsonNull()) {
            JsonObject ro = r.isJsonObject() ? r.getAsJsonObject() : null;
            if (ro == null) throw new EquipmentDataException("range_ft must be an object or null");
            try {
                range = new WeaponDefinition.Range(integer(ro, "normal", true), integer(ro, "long", true));
            } catch (IllegalArgumentException e) {
                throw new EquipmentDataException("range_ft: " + e.getMessage());
            }
        }
        if (range == null && (props.contains(WeaponProperty.THROWN) || props.contains(WeaponProperty.AMMUNITION))) {
            throw new EquipmentDataException("thrown/ammunition weapon needs range_ft");
        }
        WeaponMastery mastery = o.has("mastery") && !o.get("mastery").isJsonNull()
                ? enumValue(o, "mastery", WeaponMastery::fromKey) : null;
        Map<String, Integer> tiers = new LinkedHashMap<>();
        JsonElement t = o.get("tiers");
        if (t == null || !t.isJsonObject()) throw new EquipmentDataException("tiers must be an object");
        for (Map.Entry<String, JsonElement> e : t.getAsJsonObject().entrySet()) {
            String item = itemId(e.getKey());
            if (!isInt(e.getValue()) || e.getValue().getAsInt() < 0) {
                throw new EquipmentDataException("tier of " + item + " must be an integer >= 0");
            }
            tiers.put(item, e.getValue().getAsInt());
        }
        try {
            return new WeaponDefinition(id, string(o, "srd_name", false), category, damage, damageType, props,
                    versatile, range, mastery, tiers, stringList(o, "riders"), string(o, "source", false));
        } catch (RuntimeException e) {
            throw new EquipmentDataException(e.getMessage());
        }
    }

    public static ArmorDefinition parseArmor(String id, JsonElement json) throws EquipmentDataException {
        JsonObject o = object(json);
        ArmorCategory category = enumValue(o, "category", ArmorCategory::fromKey);
        List<String> items = new ArrayList<>();
        for (String s : stringList(o, "items")) items.add(itemId(s));
        JsonElement stealth = o.get("stealth_disadvantage");
        boolean stealthDis = false;
        if (stealth != null && !stealth.isJsonNull()) {
            if (!(stealth.isJsonPrimitive() && stealth.getAsJsonPrimitive().isBoolean())) {
                throw new EquipmentDataException("stealth_disadvantage must be true/false");
            }
            stealthDis = stealth.getAsBoolean();
        }
        try {
            return new ArmorDefinition(id, string(o, "srd_name", false), category, integer(o, "rank", false),
                    integer(o, "base_ac", false), integer(o, "dex_cap", false),
                    integer(o, "strength_requirement", false), stealthDis, integer(o, "ac_bonus", false),
                    string(o, "notes", false), items, string(o, "source", false));
        } catch (IllegalArgumentException e) {
            throw new EquipmentDataException(e.getMessage());
        }
    }

    /** Normalizes an item id ("stick" -> "minecraft:stick") and checks its syntax. */
    static String itemId(String raw) throws EquipmentDataException {
        String s = raw.indexOf(':') < 0 ? "minecraft:" + raw : raw;
        if (!ITEM_ID.matcher(s).matches()) throw new EquipmentDataException("bad item id: " + raw);
        return s;
    }

    private static JsonObject object(JsonElement json) throws EquipmentDataException {
        if (json == null || !json.isJsonObject()) throw new EquipmentDataException("file is not a JSON object");
        return json.getAsJsonObject();
    }

    private interface KeyParser<T> { T parse(String key); }

    private static <T> T enumValue(JsonObject o, String field, KeyParser<T> parser) throws EquipmentDataException {
        String key = string(o, field, true);
        try {
            return parser.parse(key);
        } catch (IllegalArgumentException e) {
            throw new EquipmentDataException(field + ": " + e.getMessage());
        }
    }

    private static String string(JsonObject o, String field, boolean required) throws EquipmentDataException {
        JsonElement e = o.get(field);
        if (e == null || e.isJsonNull()) {
            if (required) throw new EquipmentDataException("missing " + field);
            return null;
        }
        if (!(e.isJsonPrimitive() && e.getAsJsonPrimitive().isString())) {
            throw new EquipmentDataException(field + " must be a string");
        }
        return e.getAsString();
    }

    private static Integer integer(JsonObject o, String field, boolean required) throws EquipmentDataException {
        JsonElement e = o.get(field);
        if (e == null || e.isJsonNull()) {
            if (required) throw new EquipmentDataException("missing " + field);
            return null;
        }
        if (!isInt(e)) throw new EquipmentDataException(field + " must be an integer");
        return e.getAsInt();
    }

    private static boolean isInt(JsonElement e) {
        if (!e.isJsonPrimitive()) return false;
        JsonPrimitive p = e.getAsJsonPrimitive();
        if (!p.isNumber()) return false;
        double d = p.getAsDouble();
        return d == Math.rint(d) && Math.abs(d) <= Integer.MAX_VALUE;
    }

    private static List<String> stringList(JsonObject o, String field) throws EquipmentDataException {
        JsonElement e = o.get(field);
        List<String> out = new ArrayList<>();
        if (e == null || e.isJsonNull()) return out;
        if (!e.isJsonArray()) throw new EquipmentDataException(field + " must be an array");
        JsonArray a = e.getAsJsonArray();
        for (JsonElement x : a) {
            if (!(x.isJsonPrimitive() && x.getAsJsonPrimitive().isString())) {
                throw new EquipmentDataException(field + " entries must be strings");
            }
            out.add(x.getAsString());
        }
        return out;
    }

    private static DiceExpression dice(JsonObject o, String field, boolean required) throws EquipmentDataException {
        String s = string(o, field, required);
        if (s == null) return null;
        try {
            return DiceExpression.parse(s);
        } catch (IllegalArgumentException e) {
            throw new EquipmentDataException(field + ": " + e.getMessage());
        }
    }
}
