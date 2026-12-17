package io.github.ew2266.battlemap.gametest.data.equipment;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.rules.data.equipment.ArmorDefinition;
import io.github.ew2266.battlemap.rules.data.equipment.ArmorResult;
import io.github.ew2266.battlemap.rules.data.equipment.WeaponDefinition;
import io.github.ew2266.battlemap.rules.data.equipment.WeaponMatch;
import io.github.ew2266.battlemap.server.data.equipment.ArmorIndex;
import io.github.ew2266.battlemap.server.data.equipment.EquipmentRegistry;
import io.github.ew2266.battlemap.server.data.equipment.WeaponIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Weapon/armor data loaded by the real reload listeners, item lookups and the armor rule on entities. */
@GameTestHolder(BattleMapMod.MODID)
@PrefixGameTestTemplate(false)
public final class EquipmentGameTests {
    private EquipmentGameTests() { }

    @GameTest(template = "empty")
    public static void equipmentFilesLoaded(GameTestHelper helper) {
        WeaponIndex w = EquipmentRegistry.weapons();
        ArmorIndex a = EquipmentRegistry.armor();
        helper.assertTrue(w.errors().isEmpty(), "weapon errors: " + w.errors());
        helper.assertTrue(a.errors().isEmpty(), "armor errors: " + a.errors());
        helper.assertTrue(w.weapons().size() == 11, "expected 11 weapons, got " + w.weapons().size());
        helper.assertTrue(a.armors().size() == 9, "expected 9 armors, got " + a.armors().size());
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void everyListedItemExists(GameTestHelper helper) {
        helper.assertTrue(EquipmentRegistry.weapons().warnings().isEmpty(),
                "weapon warnings: " + EquipmentRegistry.weapons().warnings());
        helper.assertTrue(EquipmentRegistry.armor().warnings().isEmpty(),
                "armor warnings: " + EquipmentRegistry.armor().warnings());
        for (WeaponDefinition def : EquipmentRegistry.weapons().weapons().values()) {
            for (String item : def.tiers().keySet()) {
                helper.assertTrue(EquipmentRegistry.itemExists(item), def.id() + ": unknown item " + item);
            }
        }
        for (ArmorDefinition def : EquipmentRegistry.armor().armors().values()) {
            for (String item : def.items()) {
                helper.assertTrue(EquipmentRegistry.itemExists(item), def.id() + ": unknown item " + item);
            }
        }
        helper.assertTrue(!EquipmentRegistry.itemExists("minecraft:no_such_item"), "unknown id must not resolve");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void weaponLookups(GameTestHelper helper) {
        expect(helper, new ItemStack(Items.IRON_SWORD), "ewbattlemap:longsword", 2);
        expect(helper, new ItemStack(Items.NETHERITE_PICKAXE), "ewbattlemap:war_pick", 4);
        expect(helper, new ItemStack(Items.STICK), "ewbattlemap:improvised_other", 0);
        expect(helper, ItemStack.EMPTY, "ewbattlemap:unarmed_strike", 0);
        expect(helper, new ItemStack(Items.IRON_SHOVEL), "ewbattlemap:improvised_shovel", 0);
        expect(helper, new ItemStack(Items.DIAMOND_HOE), "ewbattlemap:improvised_hoe", 0);
        expect(helper, new ItemStack(Items.MACE), "ewbattlemap:warhammer", 2);
        expect(helper, new ItemStack(Items.CROSSBOW), "ewbattlemap:heavy_crossbow", 0);
        helper.succeed();
    }

    private static void expect(GameTestHelper helper, ItemStack stack, String weapon, int tier) {
        WeaponMatch m = EquipmentRegistry.weaponFor(stack);
        helper.assertTrue(m != null && m.weapon().id().equals(weapon) && m.tier() == tier,
                stack + ": expected " + weapon + " tier " + tier + ", got "
                        + (m == null ? "null" : m.weapon().id() + " tier " + m.tier()));
    }

    private static void wearFull(LivingEntity e, ItemStack head, ItemStack chest, ItemStack legs, ItemStack feet) {
        e.setItemSlot(EquipmentSlot.HEAD, head);
        e.setItemSlot(EquipmentSlot.CHEST, chest);
        e.setItemSlot(EquipmentSlot.LEGS, legs);
        e.setItemSlot(EquipmentSlot.FEET, feet);
        e.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        e.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
    }

    private static void wearDiamond(LivingEntity e) {
        wearFull(e, new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.DIAMOND_CHESTPLATE),
                new ItemStack(Items.DIAMOND_LEGGINGS), new ItemStack(Items.DIAMOND_BOOTS));
    }

    @GameTest(template = "empty")
    public static void armorStandFullDiamond(GameTestHelper helper) {
        LivingEntity stand = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(1, 1, 1));
        wearDiamond(stand);
        // DEX +3 proves heavy armor adds no Dex: AC stays 17 (Splint)
        ArmorResult r = EquipmentRegistry.armorFor(stand, 3, 15);
        helper.assertTrue(r.armorClass() == 17, "diamond AC expected 17, got " + r.armorClass());
        helper.assertTrue(r.armorUsed().id().equals("ewbattlemap:diamond"), "used " + r.armorUsed().id());
        helper.assertTrue(r.speedPenaltyFt() == 0, "STR 15 meets diamond");
        helper.assertTrue(EquipmentRegistry.armorFor(stand, 3, 14).speedPenaltyFt() == 10, "STR 14 -> -10 ft");
        stand.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        helper.assertTrue(EquipmentRegistry.armorFor(stand, 3, 15).armorClass() == 19, "shield +2");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void zombieFullDiamond(GameTestHelper helper) {
        LivingEntity zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        wearDiamond(zombie);
        ArmorResult r = EquipmentRegistry.armorFor(zombie, 1, 15);
        helper.assertTrue(r.armorClass() == 17, "zombie diamond AC expected 17, got " + r.armorClass());
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void mixedElytraAndTurtle(GameTestHelper helper) {
        LivingEntity stand = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(1, 1, 1));
        // empty slots -> unarmored 10 + DEX
        wearFull(stand, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY);
        helper.assertTrue(EquipmentRegistry.armorFor(stand, 2, 10).armorClass() == 12, "unarmored 10 + 2");
        // elytra + iron legs -> chainmail rank 4: 14 + min(3, 2)
        wearFull(stand, ItemStack.EMPTY, new ItemStack(Items.ELYTRA), new ItemStack(Items.IRON_LEGGINGS),
                ItemStack.EMPTY);
        ArmorResult el = EquipmentRegistry.armorFor(stand, 3, 10);
        helper.assertTrue(el.armorUsed().id().equals("ewbattlemap:chainmail") && el.armorClass() == 16,
                "elytra + iron legs: " + el);
        // turtle shell ranks like iron
        wearFull(stand, new ItemStack(Items.TURTLE_HELMET), new ItemStack(Items.DIAMOND_CHESTPLATE),
                ItemStack.EMPTY, ItemStack.EMPTY);
        ArmorResult t = EquipmentRegistry.armorFor(stand, 0, 13);
        helper.assertTrue(t.armorUsed().id().equals("ewbattlemap:iron") && t.armorClass() == 16, "turtle: " + t);
        helper.succeed();
    }
}
