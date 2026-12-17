package io.github.ew2266.battlemap.rules.data.equipment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Armor rule cases, with the values of the shipped armor files. */
class ArmorClassRuleTest {
    static ArmorDefinition body(String id, ArmorCategory c, int rank, int ac, Integer cap, Integer str, boolean stealth) {
        return new ArmorDefinition("ewbattlemap:" + id, id, c, rank, ac, cap, str, stealth, null, null, List.of(), "test");
    }

    static final ArmorDefinition UNARMORED = body("unarmored", ArmorCategory.NONE, 0, 10, null, null, false);
    static final ArmorDefinition LEATHER = body("leather", ArmorCategory.LIGHT, 1, 11, null, null, false);
    static final ArmorDefinition HIDE = body("hide", ArmorCategory.MEDIUM, 2, 12, 2, null, false);
    static final ArmorDefinition GOLD = body("gold", ArmorCategory.HEAVY, 3, 14, 0, null, true);
    static final ArmorDefinition CHAIN = body("chainmail", ArmorCategory.MEDIUM, 4, 14, 2, null, true);
    static final ArmorDefinition IRON = body("iron", ArmorCategory.HEAVY, 5, 16, 0, 13, true);
    static final ArmorDefinition DIAMOND = body("diamond", ArmorCategory.HEAVY, 6, 17, 0, 15, true);
    static final ArmorDefinition NETHERITE = body("netherite", ArmorCategory.HEAVY, 7, 18, 0, 15, true);
    static final ArmorDefinition SHIELD = new ArmorDefinition("ewbattlemap:shield", "Shield", ArmorCategory.SHIELD,
            null, null, null, null, false, 2, null, List.of(), "test");

    final ArmorClassRule rule = new ArmorClassRule(
            List.of(UNARMORED, LEATHER, HIDE, GOLD, CHAIN, IRON, DIAMOND, NETHERITE, SHIELD));

    static Map<ArmorSlot, ArmorDefinition> full(ArmorDefinition d) {
        Map<ArmorSlot, ArmorDefinition> m = new EnumMap<>(ArmorSlot.class);
        for (ArmorSlot s : ArmorSlot.values()) m.put(s, d);
        return m;
    }

    @Test
    void allEmptyIsUnarmoredTenPlusDex() {
        ArmorResult r = rule.compute(Map.of(), false, null, false, 3, 10);
        assertEquals(13, r.armorClass());
        assertSame(UNARMORED, r.armorUsed());
        assertEquals(0, r.speedPenaltyFt());
        assertEquals(8, rule.compute(Map.of(), false, null, false, -2, 10).armorClass());
    }

    @Test
    void builtInUnarmoredWhenNoRankZeroFile() {
        ArmorClassRule noUnarmored = new ArmorClassRule(List.of(IRON));
        ArmorResult r = noUnarmored.compute(Map.of(), false, null, false, 1, 10);
        assertEquals(11, r.armorClass());
        assertSame(ArmorDefinition.BUILT_IN_UNARMORED, r.armorUsed());
    }

    @Test
    void lowestRankDecides_fullIronPlusOneLeather() {
        Map<ArmorSlot, ArmorDefinition> worn = full(IRON);
        worn.put(ArmorSlot.FEET, LEATHER);
        ArmorResult r = rule.compute(worn, false, null, false, 2, 8);
        assertSame(LEATHER, r.armorUsed());
        assertEquals(13, r.armorClass());
        // STR requirement and stealth come from the armor used (leather), not from the iron pieces
        assertEquals(0, r.speedPenaltyFt());
        assertFalse(r.stealthDisadvantage());
    }

    @Test
    void onlyWornSlotsCount() {
        ArmorResult r = rule.compute(Map.of(ArmorSlot.HEAD, DIAMOND), false, null, false, 4, 15);
        assertSame(DIAMOND, r.armorUsed());
        assertEquals(17, r.armorClass());
    }

    @Test
    void elytraPlusIronLegsIsOneRankBelowIron() {
        ArmorResult r = rule.compute(Map.of(ArmorSlot.LEGS, IRON), true, null, false, 3, 10);
        assertSame(CHAIN, r.armorUsed());
        assertEquals(16, r.armorClass()); // 14 + dex capped at 2
        assertTrue(r.stealthDisadvantage());
    }

    @Test
    void elytraIgnoresChestEntryAndHasMinimumUnarmored() {
        ArmorResult alone = rule.compute(Map.of(ArmorSlot.CHEST, NETHERITE), true, null, false, 1, 10);
        assertSame(UNARMORED, alone.armorUsed());
        assertEquals(11, alone.armorClass());
        ArmorResult leather = rule.compute(Map.of(ArmorSlot.HEAD, LEATHER), true, null, false, 1, 10);
        assertSame(UNARMORED, leather.armorUsed());
    }

    @Test
    void missingRankFallsToNextLowerDefined() {
        ArmorClassRule gappy = new ArmorClassRule(List.of(UNARMORED, LEATHER, IRON));
        ArmorResult r = gappy.compute(Map.of(ArmorSlot.LEGS, IRON), true, null, false, 0, 10);
        assertSame(LEATHER, r.armorUsed());
    }

    @Test
    void shieldAddsTwoAndIsLostWhileDrawing() {
        ArmorResult held = rule.compute(full(IRON), false, SHIELD, false, 0, 13);
        assertEquals(18, held.armorClass());
        assertEquals(2, held.shieldBonus());
        assertTrue(held.shieldHeld());
        ArmorResult drawing = rule.compute(full(IRON), false, SHIELD, true, 0, 13);
        assertEquals(16, drawing.armorClass());
        assertEquals(0, drawing.shieldBonus());
        assertTrue(drawing.shieldHeld());
        assertEquals(12, rule.compute(Map.of(), false, SHIELD, false, 0, 10).armorClass());
    }

    @Test
    void shieldInArmorSlotIsIgnored() {
        assertSame(UNARMORED, rule.compute(Map.of(ArmorSlot.HEAD, SHIELD), false, null, false, 0, 10).armorUsed());
    }

    @Test
    void heavyArmorBelowStrengthCostsTenFeet() {
        assertEquals(10, rule.compute(full(DIAMOND), false, null, false, 0, 14).speedPenaltyFt());
        assertEquals(0, rule.compute(full(DIAMOND), false, null, false, 0, 15).speedPenaltyFt());
        assertEquals(10, rule.compute(full(NETHERITE), false, null, false, 0, 10).speedPenaltyFt());
        assertEquals(10, rule.compute(full(IRON), false, null, false, 0, 12).speedPenaltyFt());
        assertEquals(0, rule.compute(full(GOLD), false, null, false, 0, 3).speedPenaltyFt());
    }

    @Test
    void mediumDexCapTwo() {
        assertEquals(16, rule.compute(full(CHAIN), false, null, false, 4, 10).armorClass());
        assertEquals(13, rule.compute(full(CHAIN), false, null, false, -1, 10).armorClass());
        assertEquals(14, rule.compute(full(HIDE), false, null, false, 5, 10).armorClass());
    }

    @Test
    void heavyIgnoresDexEvenNegative() {
        assertEquals(16, rule.compute(full(IRON), false, null, false, 4, 13).armorClass());
        assertEquals(16, rule.compute(full(IRON), false, null, false, -1, 13).armorClass());
    }

    @Test
    void lightFullDex() {
        assertEquals(16, rule.compute(full(LEATHER), false, null, false, 5, 10).armorClass());
    }
}
