package io.github.ew2266.battlemap.server.data.creature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.ew2266.battlemap.rules.sheet.Ability;
import io.github.ew2266.battlemap.rules.sheet.Skill;
import io.github.ew2266.battlemap.rules.sheet.StatBlock;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Parses the shipped stat block files and checks the parser's error handling. Pure Java + Gson. */
class StatBlockParserTest {
    private static final Path DIR = Path.of("src/main/resources/data/ewbattlemap/ewbattlemap/stat_block");

    private static Map<String, JsonElement> shippedFiles() throws IOException {
        Map<String, JsonElement> files = new TreeMap<>();
        try (Stream<Path> paths = Files.list(DIR)) {
            for (Path p : paths.filter(f -> f.toString().endsWith(".json")).toList()) {
                files.put(p.getFileName().toString(), JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)));
            }
        }
        return files;
    }

    private static CreatureDefinitions shipped() throws IOException {
        return CreatureDefinitions.load(shippedFiles(), id -> true);
    }

    private static JsonObject file(String name) throws IOException {
        return JsonParser.parseString(Files.readString(DIR.resolve(name), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test
    void allShippedFilesParseWithoutErrors() throws IOException {
        Map<String, JsonElement> files = shippedFiles();
        assertEquals(97, files.size(), "shipped file count");
        CreatureDefinitions defs = CreatureDefinitions.load(files, id -> true);
        assertEquals(List.of(), defs.errors());
        assertEquals(List.of(), defs.warnings());
        assertEquals(97, defs.size());
        long variants = defs.byKey().keySet().stream().filter(k -> k.variant() != null).count();
        assertEquals(15, variants);
        for (StatBlockDef def : defs.byKey().values()) {
            StatBlock a = def.toStatBlock(20);
            assertEquals(def.armorClass(), a.armorClass(), def.key().toString());
            assertNotSame(a, def.toStatBlock(20));
        }
    }

    @Test
    void variantFileNameMatchesItsContent() throws IOException {
        for (Map.Entry<String, JsonElement> e : shippedFiles().entrySet()) {
            StatBlockDef def = assertDoesNotThrowParse(e.getValue());
            String path = def.entityId().substring(def.entityId().indexOf(':') + 1);
            String expected = def.variant() == null ? path + ".json" : path + "__" + def.variant() + ".json";
            assertEquals(expected, e.getKey());
        }
    }

    private static StatBlockDef assertDoesNotThrowParse(JsonElement json) {
        try {
            return StatBlockParser.parse(json);
        } catch (StatBlockParseException ex) {
            throw new AssertionError(ex.getMessage(), ex);
        }
    }

    @Test
    void skeletonSpotCheck() throws IOException {
        StatBlockDef skel = shipped().find("minecraft:skeleton", null);
        assertNotNull(skel);
        assertEquals(14, skel.armorClass());
        assertEquals(20, skel.speedFeet());
        assertEquals(new SpeedByHeld(20, 25), skel.speedByHeld());
        assertEquals(20, skel.speedFeetFor(true));
        assertEquals(25, skel.speedFeetFor(false));
        assertEquals(0.25, skel.challengeRating());
        StatBlock sb = skel.toStatBlock(20);
        assertEquals(20, sb.maxHitPoints());
        assertEquals(16, sb.abilities().score(Ability.DEX)); // mod +3 → 10 + 2x3
        assertEquals(3, sb.abilityModifier(Ability.DEX));
        assertEquals(2, sb.abilities().score(Ability.INT)); // mod -4 → 2
        assertEquals(3, sb.initiativeBonus());
        assertEquals(11, sb.passivePerception());
        assertTrue(sb.damageModifiers().isVulnerable("bludgeoning"));
        assertTrue(sb.damageModifiers().isImmune("poison"));
        assertEquals(List.of("exhaustion", "poisoned"), skel.conditionImmunities());
        assertEquals("undead", skel.creatureType());
        assertEquals(1, skel.attacks().size());
        assertEquals(1, skel.attacks().get(0).damage().modifier()); // constant "1"
        assertTrue(skel.attacks().get(0).damage().dice().isEmpty());
        assertEquals(0, sb.legendaryActionsPerRound());
    }

    @Test
    void witherLegendaryAndRiderSave() throws IOException {
        StatBlockDef wither = shipped().find("minecraft:wither", null);
        assertEquals(new LegendaryDef(3, 3), wither.legendary());
        StatBlock sb = wither.toStatBlock(300);
        assertEquals(3, sb.legendaryActionsPerRound());
        assertEquals(3, sb.legendaryResistancesPerDay());
        assertEquals(5, sb.proficiencyBonus());
        assertEquals(3, sb.attacksPerAction());
        AttackDef skull = wither.attacks().get(1);
        assertEquals(AttackDef.Kind.RANGED, skull.kind());
        assertEquals(new AttackDef.Range(100, 100), skull.range());
        assertEquals(new RiderSave(Ability.CON, 18, "max_hp_drain", 2), skull.riderSave());
        assertEquals(List.of("titan"), wither.tags());
    }

    @Test
    void challengeRatings() throws Exception {
        assertEquals(0.0, StatBlockParser.challengeRating("0"));
        assertEquals(0.125, StatBlockParser.challengeRating("1/8"));
        assertEquals(0.25, StatBlockParser.challengeRating("1/4"));
        assertEquals(0.5, StatBlockParser.challengeRating("1/2"));
        assertEquals(15.0, StatBlockParser.challengeRating("15"));
        assertThrows(StatBlockParseException.class, () -> StatBlockParser.challengeRating("1/3"));
        assertThrows(StatBlockParseException.class, () -> StatBlockParser.challengeRating("abc"));
        assertThrows(StatBlockParseException.class, () -> StatBlockParser.challengeRating("31"));
        assertThrows(StatBlockParseException.class, () -> StatBlockParser.challengeRating("1/0"));
        boolean anEighth = shipped().byKey().values().stream().anyMatch(d -> d.challengeRatingText().equals("1/8")
            && d.challengeRating() == 0.125);
        assertTrue(anEighth, "a shipped CR 1/8 file maps to 0.125");
    }

    @Test
    void zeroDamageConstantParses() throws IOException {
        StatBlockDef tiny = shipped().find("minecraft:slime", "size_1");
        assertEquals("size_1", tiny.variant());
        assertEquals(0, tiny.attacks().get(0).damage().max());
        assertNull(tiny.attacks().get(0).ability());
    }

    @Test
    void variantFallsBackToBase() throws IOException {
        CreatureDefinitions defs = shipped();
        assertNull(defs.find("minecraft:zombie", "size_9").variant());
        assertEquals("killer", defs.find("minecraft:rabbit", "killer").variant());
        assertNull(defs.find("minecraft:not_a_mob", null));
    }

    @Test
    void brokenJsonIsAnErrorNotAnException() throws IOException {
        Map<String, JsonElement> files = new LinkedHashMap<>();
        files.put("a_not_object", JsonParser.parseString("[1, 2]"));
        JsonObject badAc = file("zombie.json");
        badAc.addProperty("ac", "eight");
        files.put("b_bad_ac", badAc);
        JsonObject missing = file("zombie.json");
        missing.remove("ability_mods");
        files.put("c_missing", missing);
        JsonObject badDice = file("zombie.json");
        badDice.getAsJsonArray("attacks").get(0).getAsJsonObject().addProperty("damage", "1d4 + STR");
        files.put("d_bad_dice", badDice);
        JsonObject badSkill = file("zombie.json");
        badSkill.getAsJsonObject("skills").addProperty("juggling", 3);
        files.put("e_bad_skill", badSkill);
        JsonObject outOfRange = file("zombie.json");
        outOfRange.getAsJsonObject("ability_mods").addProperty("str", 11); // score 32 > 30
        files.put("f_range", outOfRange);
        JsonObject nullAc = file("zombie.json");
        nullAc.add("ac", com.google.gson.JsonNull.INSTANCE);
        files.put("g_null_ac", nullAc);
        JsonObject nested = file("zombie.json");
        nested.add("attacks", JsonParser.parseString("[\"oops\"]"));
        files.put("h_nested", nested);
        JsonObject badHp = file("zombie.json");
        badHp.addProperty("max_hp_level1", "20");
        files.put("i_hp", badHp);
        files.put("z_good", file("zombie.json"));

        CreatureDefinitions defs = CreatureDefinitions.load(files, id -> true);
        assertEquals(9, defs.errors().size(), String.join("\n", defs.errors()));
        assertEquals(1, defs.size());
        assertTrue(defs.errors().get(0).startsWith("a_not_object:"));
        assertTrue(defs.errors().get(3).contains("damage"), defs.errors().get(3));
        assertTrue(defs.errors().get(4).contains("juggling"), defs.errors().get(4));
    }

    @Test
    void duplicateKeepsFirstAndUnknownEntityWarns() throws IOException {
        Map<String, JsonElement> files = new LinkedHashMap<>();
        JsonObject first = file("zombie.json");
        first.addProperty("ac", 9);
        files.put("first", first);
        files.put("second", file("zombie.json"));
        JsonObject modded = file("zombie.json");
        modded.addProperty("entity", "othermod:ghoul");
        files.put("third", modded);
        CreatureDefinitions defs = CreatureDefinitions.load(files, id -> id.startsWith("minecraft:"));
        assertEquals(1, defs.errors().size());
        assertTrue(defs.errors().get(0).startsWith("second:"));
        assertEquals(9, defs.find("minecraft:zombie", null).armorClass());
        assertEquals(1, defs.warnings().size());
        assertNotNull(defs.find("othermod:ghoul", null), "unknown entity is kept");
    }

    @Test
    void skillKeysMapToEnum() throws Exception {
        assertEquals(Skill.PERCEPTION, StatBlockParser.skill("perception"));
        assertEquals(Skill.SLEIGHT_OF_HAND, StatBlockParser.skill("sleight_of_hand"));
        JsonObject z = file("zombie.json");
        z.getAsJsonObject("skills").addProperty("stealth", 4);
        StatBlockDef def = StatBlockParser.parse(z);
        assertEquals(4, def.toStatBlock(20).skillBonus(Skill.STEALTH));
        assertFalse(def.skills().isEmpty());
    }

    @Test
    void noAttackCreatureKeepsZeroOnDefinition() throws IOException {
        StatBlockDef villager = shipped().find("minecraft:villager", null);
        assertEquals(0, villager.attacksPerAction());
        assertTrue(villager.attacks().isEmpty());
        assertEquals(1, villager.toStatBlock(20).attacksPerAction(), "StatBlock needs >= 1");
    }

    @Test
    void entityIdNormalized() throws Exception {
        assertEquals("minecraft:zombie", StatBlockParser.normalizeEntityId("zombie"));
        assertThrows(StatBlockParseException.class, () -> StatBlockParser.normalizeEntityId("Bad Id"));
    }
}
