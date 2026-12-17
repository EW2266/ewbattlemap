package io.github.ew2266.battlemap.gametest.encounter;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.server.encounter.CombatEncounter;
import io.github.ew2266.battlemap.server.encounter.EncounterManager;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Surprise detection at encounter start (design.md "Surprise"): the creature that starts the fight is aware; others
 * are surprised unless they notice an opponent (line of sight, 120° field of view, not Invisible). Yaw: -90 faces +x,
 * 90 faces -x.
 */
@GameTestHolder(BattleMapMod.MODID)
@PrefixGameTestTemplate(false)
public final class SurpriseGameTests {
    private SurpriseGameTests() { }

    /** A player attacks a zombie from behind: the zombie is surprised, the player is not. */
    @GameTest(template = "arena_9x5x9")
    public static void attackFromBehindSurprisesTheMob(GameTestHelper helper) {
        run(helper, "surprise.behind", -90, -90, false, (player, zombie, enc) -> {
            helper.assertTrue(enc.wasSurprised(zombie), "zombie attacked from behind should be surprised");
            helper.assertFalse(enc.wasSurprised(player), "the attacker is never surprised");
        });
    }

    /** A player attacks a zombie that is looking at them: nobody is surprised. */
    @GameTest(template = "arena_9x5x9")
    public static void attackSeenComingIsNoSurprise(GameTestHelper helper) {
        run(helper, "surprise.seen", -90, 90, false, (player, zombie, enc) -> {
            helper.assertFalse(enc.wasSurprised(zombie), "zombie facing the player noticed them");
            helper.assertFalse(enc.wasSurprised(player), "the attacker is never surprised");
        });
    }

    /** A zombie targets a player who is looking away: the player is surprised, the zombie is not. */
    @GameTest(template = "arena_9x5x9")
    public static void ambushFromBehindSurprisesThePlayer(GameTestHelper helper) {
        run(helper, "surprise.ambush", 90, 90, true, (player, zombie, enc) -> {
            helper.assertTrue(enc.wasSurprised(player), "player looking away should be surprised");
            helper.assertFalse(enc.wasSurprised(zombie), "the ambusher is never surprised");
        });
    }

    /** A zombie targets a player who is looking at it: nobody is surprised. */
    @GameTest(template = "arena_9x5x9")
    public static void faceToFaceIsNoSurprise(GameTestHelper helper) {
        run(helper, "surprise.face", -90, 90, true, (player, zombie, enc) -> {
            helper.assertFalse(enc.wasSurprised(player), "player looking at the zombie noticed it");
            helper.assertFalse(enc.wasSurprised(zombie), "the zombie targeting the player is aware");
        });
    }

    private interface Checks { void run(ServerPlayer player, Zombie zombie, CombatEncounter enc); }

    /**
     * Player at x=2, zombie at x=5 (same row). {@code zombieStarts}: the zombie targets the player; otherwise the
     * player attacks the zombie (moved next to it first).
     */
    @SuppressWarnings("removal")
    private static void run(GameTestHelper helper, String name, float playerYaw, float zombieYaw, boolean zombieStarts,
                            Checks checks) {
        String group = EncounterManager.TEST_TAG_PREFIX + name;
        ServerPlayer player = io.github.ew2266.battlemap.gametest.TestPlayers.survival(helper);
        player.addTag(group);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(5, 2, 4));
        zombie.targetSelector.removeAllGoals(g -> true); // keep the target the test sets (or none)
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET)); // no sun burning
        zombie.addTag(group);
        face(zombie, zombieYaw);
        int playerX = zombieStarts ? 2 : 4;
        Vec3 pos = helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(playerX, 2, 4)));
        player.moveTo(pos.x, pos.y, pos.z, playerYaw, 0);
        face(player, playerYaw);
        if (zombieStarts) zombie.setTarget(player);
        else player.attack(zombie);
        helper.runAfterDelay(3, () -> {
            try {
                CombatEncounter enc = EncounterManager.find(player).orElse(null);
                helper.assertTrue(enc != null && enc.contains(zombie), "player and zombie should be in an encounter");
                checks.run(player, zombie, enc);
                helper.succeed();
            } finally {
                EncounterManager.find(player).ifPresent(e -> e.end("test cleanup"));
                var players = player.getServer().getPlayerList();
                if (players.getPlayer(player.getUUID()) == player) players.remove(player);
                zombie.discard();
            }
        });
    }

    private static void face(LivingEntity e, float yaw) {
        e.setYRot(yaw);
        e.setYHeadRot(yaw);
        e.setYBodyRot(yaw);
        e.yRotO = yaw;
        e.yHeadRotO = yaw;
    }
}
