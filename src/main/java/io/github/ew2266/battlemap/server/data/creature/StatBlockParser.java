package io.github.ew2266.battlemap.server.data.creature;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import io.github.ew2266.battlemap.rules.dice.DiceExpression;
import io.github.ew2266.battlemap.rules.sheet.Ability;
import io.github.ew2266.battlemap.rules.sheet.AbilityScores;
import io.github.ew2266.battlemap.rules.sheet.DamageModifiers;
import io.github.ew2266.battlemap.rules.sheet.ProficiencyBonus;
import io.github.ew2266.battlemap.rules.sheet.Skill;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Parses one stat block JSON file (docs/data-format.md, stat_block + v1/v1.1) into a {@link StatBlockDef}. Pure Java
 * plus Gson, no Minecraft imports, so JUnit can run it. Every problem becomes a {@link StatBlockParseException}, never
 * an unchecked exception. {@code extra}, {@code summary}, {@code notes} and {@code source} are kept as text, not parsed.
 */
public final class StatBlockParser {
    /** Resource location syntax: {@code namespace:path} (namespace defaults to {@code minecraft}). */
    private static final Pattern NAMESPACE = Pattern.compile("[a-z0-9_.-]+");
    private static final Pattern PATH = Pattern.compile("[a-z0-9_./-]+");

    private StatBlockParser() { }

    public static StatBlockDef parse(JsonElement json) throws StatBlockParseException {
        try {
            if (json == null || !json.isJsonObject()) throw new StatBlockParseException("top level must be a JSON object");
            return parseObject(json.getAsJsonObject());
        } catch (StatBlockParseException e) {
            throw e;
        } catch (RuntimeException e) {
            // Gson accessors throw IllegalStateException / UnsupportedOperationException / NumberFormatException etc.;
            // rules/ constructors throw IllegalArgumentException on out-of-range values.
            throw new StatBlockParseException(e.getClass().getSimpleName() + ": " + e.getMessage(), e);
        }
    }

    private static StatBlockDef parseObject(JsonObject o) throws StatBlockParseException {
        String entity = normalizeEntityId(reqString(o, "entity"));
        String variant = optString(o, "variant");
        if (variant != null && (variant.isEmpty() || !PATH.matcher(variant).matches())) {
            throw new StatBlockParseException("variant: invalid name '" + variant + "'");
        }
        String maxHp = reqString(o, "max_hp_level1");
        if (!StatBlockDef.MAX_HP_VANILLA.equals(maxHp)) {
            throw new StatBlockParseException("max_hp_level1: only \"vanilla\" is supported, got '" + maxHp + "'");
        }
        int speedFeet = reqInt(o, "speed_ft");
        if (speedFeet <= 0) throw new StatBlockParseException("speed_ft must be > 0, got " + speedFeet);

        Map<Ability, Integer> mods = abilityMods(reqObject(o, "ability_mods"));
        AbilityScores scores = AbilityScores.of(
            score(mods, Ability.STR), score(mods, Ability.DEX), score(mods, Ability.CON),
            score(mods, Ability.INT), score(mods, Ability.WIS), score(mods, Ability.CHA));

        String crText = reqString(o, "challenge_rating");
        double cr = challengeRating(crText);

        StatBlockDef def = new StatBlockDef(
            entity,
            variant,
            optString(o, "srd_creature"),
            reqInt(o, "level"),
            maxHp,
            reqString(o, "creature_type"),
            stringList(o, "tags"),
            reqInt(o, "ac"),
            speedFeet,
            speedByHeld(o),
            mods,
            scores,
            reqInt(o, "proficiency_bonus"),
            crText,
            cr,
            reqInt(o, "initiative_bonus"),
            saveProficiencies(o),
            skills(o),
            reqInt(o, "passive_perception"),
            new DamageModifiers(new LinkedHashSet<>(stringList(o, "resistances")),
                new LinkedHashSet<>(stringList(o, "vulnerabilities")), new LinkedHashSet<>(stringList(o, "immunities"))),
            stringList(o, "condition_immunities"),
            reqInt(o, "attacks_per_action"),
            attacks(o),
            traits(o),
            legendary(o),
            optString(o, "notes"),
            optString(o, "source"));
        // Trial build: StatBlock's own range checks (level, AC, speed, PB, multiattack, ...) fail the file at load time.
        def.toStatBlock(1);
        return def;
    }

    /** {@code "zombie"} → {@code "minecraft:zombie"}; checks resource location syntax. */
    static String normalizeEntityId(String id) throws StatBlockParseException {
        int colon = id.indexOf(':');
        String ns = colon < 0 ? "minecraft" : id.substring(0, colon);
        String path = colon < 0 ? id : id.substring(colon + 1);
        if (!NAMESPACE.matcher(ns).matches() || !PATH.matcher(path).matches()) {
            throw new StatBlockParseException("entity: invalid id '" + id + "'");
        }
        return ns + ":" + path;
    }

    /** {@code "0"}, {@code "1/8"}, {@code "1/4"}, {@code "1/2"} or a whole number; checked against the legal CR set. */
    static double challengeRating(String text) throws StatBlockParseException {
        double value;
        try {
            int slash = text.indexOf('/');
            if (slash < 0) {
                value = Integer.parseInt(text.strip());
            } else {
                int num = Integer.parseInt(text.substring(0, slash).strip());
                int den = Integer.parseInt(text.substring(slash + 1).strip());
                if (den == 0) throw new NumberFormatException("zero denominator");
                value = (double) num / den;
            }
            ProficiencyBonus.forChallengeRating(value); // validates: 0, 1/8, 1/4, 1/2 or 1-30
        } catch (IllegalArgumentException e) {
            throw new StatBlockParseException("challenge_rating: invalid '" + text + "' (" + e.getMessage() + ")");
        }
        return value;
    }

    private static Map<Ability, Integer> abilityMods(JsonObject o) throws StatBlockParseException {
        Map<Ability, Integer> mods = new EnumMap<>(Ability.class);
        for (Map.Entry<String, JsonElement> e : o.entrySet()) {
            Ability a = ability(e.getKey(), "ability_mods");
            mods.put(a, intValue(e.getValue(), "ability_mods." + e.getKey()));
        }
        for (Ability a : Ability.values()) {
            if (!mods.containsKey(a)) {
                throw new StatBlockParseException("ability_mods: missing '" + a.name().toLowerCase(Locale.ROOT) + "'");
            }
        }
        return mods;
    }

    /** Score from a modifier: 10 + 2 x mod (lead decision); AbilityScores checks the 1-30 range. */
    private static int score(Map<Ability, Integer> mods, Ability a) {
        return 10 + 2 * mods.get(a);
    }

    private static Set<Ability> saveProficiencies(JsonObject o) throws StatBlockParseException {
        Set<Ability> set = EnumSet.noneOf(Ability.class);
        for (String s : stringList(o, "saving_throw_proficiencies")) set.add(ability(s, "saving_throw_proficiencies"));
        return set;
    }

    private static Map<Skill, Integer> skills(JsonObject o) throws StatBlockParseException {
        Map<Skill, Integer> map = new EnumMap<>(Skill.class);
        JsonObject skills = optObject(o, "skills");
        if (skills == null) return map;
        for (Map.Entry<String, JsonElement> e : skills.entrySet()) {
            Skill skill = skill(e.getKey());
            map.put(skill, intValue(e.getValue(), "skills." + e.getKey()));
        }
        return map;
    }

    /** {@code "perception"}, {@code "sleight_of_hand"}, {@code "animal_handling"}, ... (enum name, lower case). */
    static Skill skill(String key) throws StatBlockParseException {
        String upper = key.strip().toUpperCase(Locale.ROOT).replace(' ', '_');
        for (Skill s : Skill.values()) {
            if (s.name().equals(upper)) return s;
        }
        throw new StatBlockParseException("skills: unknown skill '" + key + "'");
    }

    static Ability ability(String key, String field) throws StatBlockParseException {
        String upper = key.strip().toUpperCase(Locale.ROOT);
        for (Ability a : Ability.values()) {
            if (a.name().equals(upper)) return a;
        }
        throw new StatBlockParseException(field + ": unknown ability '" + key + "'");
    }

    private static SpeedByHeld speedByHeld(JsonObject o) throws StatBlockParseException {
        JsonObject s = optObject(o, "speed_by_held");
        if (s == null) return null;
        for (String k : s.keySet()) {
            if (!k.equals("ranged") && !k.equals("melee")) {
                throw new StatBlockParseException("speed_by_held: unknown key '" + k + "' (expected ranged, melee)");
            }
        }
        return new SpeedByHeld(reqInt(s, "ranged"), reqInt(s, "melee"));
    }

    private static LegendaryDef legendary(JsonObject o) throws StatBlockParseException {
        JsonObject l = optObject(o, "legendary");
        if (l == null) return null;
        return new LegendaryDef(reqInt(l, "actions_per_round"), reqInt(l, "resistances_per_day"));
    }

    private static List<TraitDef> traits(JsonObject o) throws StatBlockParseException {
        List<TraitDef> out = new ArrayList<>();
        JsonArray arr = optArray(o, "traits");
        if (arr == null) return out;
        for (int i = 0; i < arr.size(); i++) {
            JsonObject t = asObject(arr.get(i), "traits[" + i + "]");
            out.add(new TraitDef(reqString(t, "id"), optString(t, "summary")));
        }
        return out;
    }

    private static List<AttackDef> attacks(JsonObject o) throws StatBlockParseException {
        List<AttackDef> out = new ArrayList<>();
        JsonArray arr = optArray(o, "attacks");
        if (arr == null) return out;
        for (int i = 0; i < arr.size(); i++) {
            String at = "attacks[" + i + "]";
            JsonObject a = asObject(arr.get(i), at);
            try {
                out.add(attack(a));
            } catch (StatBlockParseException e) {
                throw new StatBlockParseException(at + "." + e.getMessage(), e);
            }
        }
        return out;
    }

    private static AttackDef attack(JsonObject a) throws StatBlockParseException {
        String kindText = reqString(a, "kind");
        AttackDef.Kind kind;
        try {
            kind = AttackDef.Kind.valueOf(kindText.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new StatBlockParseException("kind: unknown '" + kindText + "' (expected melee, ranged, save)");
        }
        String abilityText = optString(a, "ability");
        Ability ability = abilityText == null ? null : ability(abilityText, "ability");
        String damageText = reqString(a, "damage");
        DiceExpression damage;
        try {
            damage = DiceExpression.parse(damageText);
        } catch (IllegalArgumentException e) {
            throw new StatBlockParseException("damage: " + e.getMessage());
        }
        AttackDef.Range range = null;
        JsonObject r = optObject(a, "range_ft");
        if (r != null) range = new AttackDef.Range(reqInt(r, "normal"), optInt(r, "long"));
        RiderSave rider = null;
        JsonObject rs = optObject(a, "rider_save");
        if (rs != null) {
            rider = new RiderSave(ability(reqString(rs, "ability"), "rider_save.ability"), reqInt(rs, "dc"),
                reqString(rs, "effect"), optInt(rs, "rounds"));
        }
        return new AttackDef(reqString(a, "name"), kind, ability, optInt(a, "to_hit"), optInt(a, "reach_ft"), range,
            damage, damageText, optString(a, "damage_type"), optString(a, "extra"), rider);
    }

    // ---- JSON helpers ----

    private static JsonElement get(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e == null || e.isJsonNull() ? null : e;
    }

    private static JsonElement req(JsonObject o, String key) throws StatBlockParseException {
        JsonElement e = get(o, key);
        if (e == null) throw new StatBlockParseException(key + ": required");
        return e;
    }

    private static String reqString(JsonObject o, String key) throws StatBlockParseException {
        return stringValue(req(o, key), key);
    }

    private static String optString(JsonObject o, String key) throws StatBlockParseException {
        JsonElement e = get(o, key);
        return e == null ? null : stringValue(e, key);
    }

    private static int reqInt(JsonObject o, String key) throws StatBlockParseException {
        return intValue(req(o, key), key);
    }

    private static Integer optInt(JsonObject o, String key) throws StatBlockParseException {
        JsonElement e = get(o, key);
        return e == null ? null : intValue(e, key);
    }

    private static JsonObject reqObject(JsonObject o, String key) throws StatBlockParseException {
        return asObject(req(o, key), key);
    }

    private static JsonObject optObject(JsonObject o, String key) throws StatBlockParseException {
        JsonElement e = get(o, key);
        return e == null ? null : asObject(e, key);
    }

    private static JsonArray optArray(JsonObject o, String key) throws StatBlockParseException {
        JsonElement e = get(o, key);
        if (e == null) return null;
        if (!e.isJsonArray()) throw new StatBlockParseException(key + ": expected an array");
        return e.getAsJsonArray();
    }

    /** Missing or null list fields are empty; elements must be non-blank strings. */
    private static List<String> stringList(JsonObject o, String key) throws StatBlockParseException {
        List<String> out = new ArrayList<>();
        JsonArray arr = optArray(o, key);
        if (arr == null) return out;
        for (int i = 0; i < arr.size(); i++) {
            String s = stringValue(arr.get(i), key + "[" + i + "]");
            if (s.isBlank()) throw new StatBlockParseException(key + "[" + i + "]: blank");
            out.add(s);
        }
        return out;
    }

    private static JsonObject asObject(JsonElement e, String what) throws StatBlockParseException {
        if (e == null || !e.isJsonObject()) throw new StatBlockParseException(what + ": expected an object");
        return e.getAsJsonObject();
    }

    private static String stringValue(JsonElement e, String what) throws StatBlockParseException {
        if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) {
            throw new StatBlockParseException(what + ": expected a string");
        }
        return e.getAsString();
    }

    private static int intValue(JsonElement e, String what) throws StatBlockParseException {
        if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) {
            throw new StatBlockParseException(what + ": expected a whole number");
        }
        JsonPrimitive p = e.getAsJsonPrimitive();
        double d = p.getAsDouble();
        if (d != Math.rint(d) || Math.abs(d) > Integer.MAX_VALUE) {
            throw new StatBlockParseException(what + ": expected a whole number, got " + p.getAsString());
        }
        return (int) d;
    }
}
