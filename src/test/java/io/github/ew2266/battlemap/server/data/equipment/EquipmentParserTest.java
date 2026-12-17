package io.github.ew2266.battlemap.server.data.equipment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import io.github.ew2266.battlemap.rules.data.equipment.ArmorCategory;
import io.github.ew2266.battlemap.rules.data.equipment.ArmorDefinition;
import io.github.ew2266.battlemap.rules.data.equipment.ArmorResult;
import io.github.ew2266.battlemap.rules.data.equipment.ArmorSlot;
import io.github.ew2266.battlemap.rules.data.equipment.WeaponCategory;
import io.github.ew2266.battlemap.rules.data.equipment.WeaponDefinition;
import io.github.ew2266.battlemap.rules.data.equipment.WeaponMastery;
import io.github.ew2266.battlemap.rules.data.equipment.WeaponProperty;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Parses the shipped weapon/armor files and checks error handling. */
class EquipmentParserTest {
    static final Path DATA = Path.of("src/main/resources/data/ewbattlemap/ewbattlemap");

    static Map<String, JsonElement> load(String kind) throws IOException {
        Map<String, JsonElement> out = new HashMap<>();
        try (Stream<Path> files = Files.list(DATA.resolve(kind))) {
            for (Path p : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                String name = p.getFileName().toString().replace(".json", "");
                out.put("ewbattlemap:" + name, JsonParser.parseString(Files.readString(p)));
            }
        }
        return out;
    }

    static JsonElement json(String s) { return JsonParser.parseString(s); }

    @Test
    void allShippedWeaponsParse() throws IOException {
        WeaponIndex w = WeaponIndex.build(load("weapon"), id -> true);
        assertEquals(List.of(), w.errors());
        assertEquals(List.of(), w.warnings());
        assertEquals(11, w.weapons().size());
        assertEquals(2, w.forItem("minecraft:iron_sword").tier());
        assertEquals("ewbattlemap:longsword", w.forItem("minecraft:iron_sword").weapon().id());
        assertEquals("ewbattlemap:war_pick", w.forItem("minecraft:netherite_pickaxe").weapon().id());
        assertEquals(4, w.forItem("minecraft:netherite_pickaxe").tier());
        WeaponDefinition unarmed = w.weapon("ewbattlemap:unarmed_strike");
        assertEquals(1, unarmed.damage().min());
        assertEquals(1, unarmed.damage().max());
        WeaponDefinition xbow = w.weapon("ewbattlemap:heavy_crossbow");
        assertEquals(WeaponCategory.MARTIAL_RANGED, xbow.category());
        assertTrue(xbow.has(WeaponProperty.LOADING));
        assertEquals(100, xbow.range().normalFt());
        assertEquals(WeaponMastery.PUSH, xbow.mastery());
        assertNull(w.weapon("ewbattlemap:improvised_other").mastery());
        assertEquals(List.of("+1d6 bludgeoning per 5 ft fallen"), w.weapon("ewbattlemap:warhammer").riders());
        assertEquals(10, w.weapon("ewbattlemap:longsword").versatileDamage().max());
    }

    @Test
    void allShippedArmorParse() throws IOException {
        ArmorIndex a = ArmorIndex.build(load("armor"), id -> true);
        assertEquals(List.of(), a.errors());
        assertEquals(List.of(), a.warnings());
        assertEquals(9, a.armors().size());
        assertEquals(5, a.forItem("minecraft:turtle_helmet").rank());
        assertEquals(ArmorCategory.SHIELD, a.forItem("minecraft:shield").category());
        assertEquals(2, a.forItem("minecraft:carved_pumpkin").rank());
        // full diamond with the real files: 17, no Dex; below STR 15 -> -10 ft
        Map<ArmorSlot, ArmorDefinition> worn = new HashMap<>();
        for (ArmorSlot s : ArmorSlot.values()) worn.put(s, a.forItem("minecraft:diamond_chestplate"));
        ArmorResult r = a.rule().compute(worn, false, null, false, 3, 10);
        assertEquals(17, r.armorClass());
        assertEquals(10, r.speedPenaltyFt());
        // elytra + iron legs -> chainmail (rank 4)
        ArmorResult el = a.rule().compute(Map.of(ArmorSlot.LEGS, a.forItem("minecraft:iron_leggings")), true,
                null, false, 3, 10);
        assertSame(a.armor("ewbattlemap:chainmail"), el.armorUsed());
        assertEquals(16, el.armorClass());
    }

    @Test
    void badDiceIsAFileErrorAndOthersAreKept() {
        Map<String, JsonElement> files = new HashMap<>();
        files.put("x:bad", json("{\"category\":\"simple_melee\",\"damage\":\"1dx\",\"damage_type\":\"piercing\",\"tiers\":{}}"));
        files.put("x:good", json("{\"category\":\"simple_melee\",\"damage\":\"1d4\",\"damage_type\":\"piercing\",\"tiers\":{\"minecraft:stick\":0}}"));
        WeaponIndex w = WeaponIndex.build(files, id -> true);
        assertEquals(1, w.errors().size());
        assertTrue(w.errors().get(0).contains("x:bad"), w.errors().toString());
        assertTrue(w.errors().get(0).contains("damage"), w.errors().toString());
        assertNotNull(w.weapon("x:good"));
    }

    @Test
    void duplicateItemNamesBothFilesAndKeepsFirst() {
        String body = "{\"category\":\"simple_melee\",\"damage\":\"1d4\",\"damage_type\":\"piercing\",\"tiers\":{\"minecraft:stick\":%d}}";
        WeaponIndex w = WeaponIndex.build(Map.of("x:a", json(body.formatted(1)), "x:b", json(body.formatted(2))),
                id -> true);
        assertEquals(1, w.errors().size());
        assertTrue(w.errors().get(0).contains("x:a") && w.errors().get(0).contains("x:b"));
        assertEquals("x:a", w.forItem("minecraft:stick").weapon().id());

        String armor = "{\"category\":\"light\",\"rank\":%d,\"base_ac\":11,\"items\":[\"minecraft:leather_boots\"]}";
        ArmorIndex a = ArmorIndex.build(Map.of("x:a", json(armor.formatted(1)), "x:b", json(armor.formatted(2))),
                id -> true);
        assertTrue(a.errors().get(0).contains("x:a") && a.errors().get(0).contains("x:b"), a.errors().toString());
        assertEquals("x:a", a.forItem("minecraft:leather_boots").id());
    }

    @Test
    void unknownItemIsAWarning() {
        WeaponIndex w = WeaponIndex.build(Map.of("x:a", json(
                "{\"category\":\"simple_melee\",\"damage\":\"1d4\",\"damage_type\":\"piercing\",\"tiers\":{\"minecraft:nope\":0}}")),
                id -> !id.equals("minecraft:nope"));
        assertEquals(List.of(), w.errors());
        assertEquals(1, w.warnings().stream().filter(s -> s.contains("minecraft:nope")).count());
    }

    @Test
    void validationErrors() {
        assertThrows(EquipmentDataException.class, () -> EquipmentParser.parseWeapon("x:a", json(
                "{\"category\":\"simple_melee\",\"damage\":\"1d4\",\"damage_type\":\"piercing\",\"properties\":[\"versatile\"],\"tiers\":{}}")));
        assertThrows(EquipmentDataException.class, () -> EquipmentParser.parseWeapon("x:a", json(
                "{\"category\":\"simple_melee\",\"damage\":\"1d4\",\"damage_type\":\"piercing\",\"properties\":[\"sharp\"],\"tiers\":{}}")));
        assertThrows(EquipmentDataException.class, () -> EquipmentParser.parseWeapon("x:a", json(
                "{\"category\":\"simple_ranged\",\"damage\":\"1d4\",\"damage_type\":\"piercing\",\"properties\":[\"ammunition\"],\"tiers\":{}}")));
        assertThrows(EquipmentDataException.class, () -> EquipmentParser.parseWeapon("x:a", json("[]")));
        assertThrows(EquipmentDataException.class, () -> EquipmentParser.parseArmor("x:a", json(
                "{\"category\":\"shield\",\"items\":[]}")));
        assertThrows(EquipmentDataException.class, () -> EquipmentParser.parseArmor("x:a", json(
                "{\"category\":\"heavy\",\"base_ac\":16,\"items\":[]}")));
        assertThrows(EquipmentDataException.class, () -> EquipmentParser.parseArmor("x:a", json(
                "{\"category\":\"heavy\",\"rank\":5,\"base_ac\":16,\"items\":[\"Bad Id\"]}")));
    }

    @Test
    void duplicateRankIsAnError() {
        String armor = "{\"category\":\"light\",\"rank\":1,\"base_ac\":11,\"items\":[\"minecraft:%s\"]}";
        ArmorIndex a = ArmorIndex.build(Map.of("x:a", json(armor.formatted("leather_boots")),
                "x:b", json(armor.formatted("leather_helmet"))), id -> true);
        assertEquals(1, a.errors().size());
        assertNull(a.armor("x:b"));
    }
}
