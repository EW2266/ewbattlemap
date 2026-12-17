package io.github.ew2266.battlemap.gametest.encounter;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.rules.turn.Participant;
import io.github.ew2266.battlemap.server.encounter.CombatEncounter;
import io.github.ew2266.battlemap.server.encounter.EncounterSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Encounter participants take initiative bonus, DEX tie-breaker and speed from the stat block files
 * (skeleton.json: initiative 3, DEX +3, speed_by_held ranged 20 ft / melee 25 ft). No encounter is started.
 */
@GameTestHolder(BattleMapMod.MODID)
@PrefixGameTestTemplate(false)
public final class StatBlockWiringGameTests {
    private StatBlockWiringGameTests() { }

    @GameTest(template = "arena_9x5x9")
    public static void skeletonParticipantUsesStatBlock(GameTestHelper helper) {
        Skeleton skeleton = helper.spawnWithNoFreeWill(EntityType.SKELETON, new BlockPos(4, 2, 4));

        skeleton.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        Participant bow = CombatEncounter.participantOf(skeleton);
        helper.assertTrue(bow.initiativeBonus() == 3, "initiative bonus should be 3, got " + bow.initiativeBonus());
        helper.assertTrue(bow.dexModifier() == 3, "DEX modifier should be 3, got " + bow.dexModifier());
        helper.assertTrue(!bow.isPlayer(), "a skeleton is not a player");
        assertSpeed(helper, bow, 4.0, "bow in main hand");

        skeleton.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        assertSpeed(helper, CombatEncounter.participantOf(skeleton), 5.0, "sword in main hand");

        skeleton.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        skeleton.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.BOW));
        assertSpeed(helper, CombatEncounter.participantOf(skeleton), 4.0, "bow in off hand (vanilla skeleton rule)");

        skeleton.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        skeleton.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CROSSBOW));
        assertSpeed(helper, CombatEncounter.participantOf(skeleton), 5.0, "crossbow counts as melee for skeletons");

        helper.succeed();
    }

    @GameTest(template = "arena_9x5x9")
    public static void entityWithoutStatBlockUsesDefaults(GameTestHelper helper) {
        ArmorStand stand = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(4, 2, 4));
        Participant p = CombatEncounter.participantOf(stand);
        helper.assertTrue(p.initiativeBonus() == 0 && p.dexModifier() == 0, "no stat block: bonus and DEX 0");
        assertSpeed(helper, p, EncounterSettings.mobSpeedBlocks, "no stat block: config mob speed");
        helper.succeed();
    }

    private static void assertSpeed(GameTestHelper helper, Participant p, double expected, String what) {
        helper.assertTrue(p.speedBlocks() == expected, what + ": speed should be " + expected + " blocks, got " + p.speedBlocks());
    }
}
