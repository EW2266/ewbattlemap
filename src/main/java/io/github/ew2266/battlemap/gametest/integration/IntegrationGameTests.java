package io.github.ew2266.battlemap.gametest.integration;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.server.encounter.CombatEncounter;
import io.github.ew2266.battlemap.server.encounter.EncounterManager;
import io.github.ew2266.battlemap.server.service.BattleMapServices;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Lead-owned end-to-end check: encounter manager + real freeze service + real movement gate together, with a
 * SURVIVAL mock player (the per-package tests use creative players or call services directly).
 */
@GameTestHolder(BattleMapMod.MODID)
@PrefixGameTestTemplate(false)
public final class IntegrationGameTests {
    private IntegrationGameTests() { }

    @GameTest(template = "arena_9x5x9", timeoutTicks = 400)
    @SuppressWarnings("removal")
    public static void survivalEncounterFreezesLocksAndHandsOffTurns(GameTestHelper helper) {
        String group = EncounterManager.TEST_TAG_PREFIX + "integration";
        ServerPlayer player = io.github.ew2266.battlemap.gametest.TestPlayers.survival(helper);
        player.addTag(group);
        Vec3 p = helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(2, 2, 4)));
        player.moveTo(p.x, p.y, p.z, 0, 0);
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(6, 2, 4));
        zombie.addTag(group);
        zombie.setTarget(player);

        var freeze = BattleMapServices.freeze();
        var movement = BattleMapServices.movement();
        boolean[] sawPlayerTurn = {false};
        boolean[] sawZombieTurn = {false};
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (done[0]) return;
            try {
                Optional<CombatEncounter> found = EncounterManager.find(player);
                if (found.isEmpty()) {
                    if (helper.getTick() < 3) return;
                    throw new IllegalStateException("survival player should be in an encounter");
                }
                CombatEncounter enc = found.get();
                helper.assertTrue(enc.contains(zombie), "zombie should be a participant");
                if (enc.isActing(player)) {
                    helper.assertTrue(freeze.isFrozen(zombie), "zombie must be frozen on the player's turn");
                    double rem = movement.remaining(player);
                    helper.assertTrue(rem > 0 && rem < Double.POSITIVE_INFINITY,
                        "player should have a finite movement budget on their turn, got " + rem);
                    if (!sawPlayerTurn[0]) {
                        sawPlayerTurn[0] = true;
                        if (!sawZombieTurn[0]) {
                            CombatEncounter.EndTurnResult r = enc.requestEndTurn(player);
                            helper.assertTrue(r == CombatEncounter.EndTurnResult.ENDED, "endTurn failed: " + r);
                        }
                    }
                } else if (enc.isActing(zombie)) {
                    sawZombieTurn[0] = true;
                    helper.assertTrue(!freeze.isFrozen(zombie), "zombie must be unfrozen on its own turn");
                    helper.assertTrue(movement.remaining(player) == 0, "player must be locked off-turn");
                }
                if (sawPlayerTurn[0] && sawZombieTurn[0]) {
                    done[0] = true;
                    enc.end("test cleanup");
                    helper.assertTrue(!freeze.isFrozen(zombie), "encounter end must unfreeze the zombie");
                    helper.assertTrue(Double.isInfinite(movement.remaining(player)), "encounter end must release the player");
                    cleanup(player);
                    helper.succeed();
                }
            } catch (RuntimeException e) {
                done[0] = true;
                cleanup(player);
                throw e;
            }
        });
    }

    @GameTest(template = "arena_9x5x9")
    @SuppressWarnings("removal")
    public static void passiveMobInRangeJoinsAsThirdParty(GameTestHelper helper) {
        String group = EncounterManager.TEST_TAG_PREFIX + "passive";
        ServerPlayer player = io.github.ew2266.battlemap.gametest.TestPlayers.survival(helper);
        player.addTag(group);
        Vec3 p = helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(2, 2, 4)));
        player.moveTo(p.x, p.y, p.z, 0, 0);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(6, 2, 4));
        zombie.addTag(group);
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(4, 2, 7));
        cow.addTag(group);
        zombie.setTarget(player);
        helper.runAfterDelay(2, () -> {
            try {
                CombatEncounter enc = EncounterManager.find(player).orElse(null);
                helper.assertTrue(enc != null, "encounter should start");
                helper.assertTrue(enc.contains(cow), "a passive cow in range should join");
                helper.assertTrue(!enc.isHostile(cow), "the cow must not count as hostile");
                helper.assertTrue(enc.initiativeOf(cow).isPresent(), "the cow should be in the initiative order");
            } finally {
                cleanup(player);
            }
            helper.succeed();
        });
    }

    @GameTest(template = "arena_9x5x9", timeoutTicks = 100)
    @SuppressWarnings("removal")
    public static void passiveMobWanderingInJoinsLater(GameTestHelper helper) {
        String group = EncounterManager.TEST_TAG_PREFIX + "latejoin";
        ServerPlayer player = io.github.ew2266.battlemap.gametest.TestPlayers.survival(helper);
        player.addTag(group);
        Vec3 p = helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(2, 2, 4)));
        player.moveTo(p.x, p.y, p.z, 0, 0);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(6, 2, 4));
        zombie.addTag(group);
        zombie.setTarget(player);
        Cow[] cow = {null};
        helper.runAfterDelay(2, () -> {
            if (EncounterManager.find(player).isEmpty()) {
                cleanup(player);
                helper.fail("encounter did not start");
            }
            cow[0] = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(4, 2, 7));
            cow[0].addTag(group);
        });
        helper.runAfterDelay(45, () -> {
            try {
                CombatEncounter enc = EncounterManager.find(player).orElse(null);
                helper.assertTrue(enc != null && enc.contains(cow[0]), "a cow arriving mid-combat should join");
                helper.assertTrue(!enc.isHostile(cow[0]), "the late cow must not be hostile");
            } finally {
                cleanup(player);
            }
            helper.succeed();
        });
    }

    /**
     * Mob movement limit: a zombie (vanilla default 25 ft = 5 blocks) chasing a player 12 blocks away walks at most 5 blocks
     * (plus a small tolerance) on its turn, and does move.
     */
    @GameTest(template = "arena_33x6x33", timeoutTicks = 400)
    @SuppressWarnings("removal")
    public static void zombieWalksOnlyItsSpeedOnItsTurn(GameTestHelper helper) {
        String group = EncounterManager.TEST_TAG_PREFIX + "mobspeed";
        ServerPlayer player = io.github.ew2266.battlemap.gametest.TestPlayers.survival(helper);
        player.addTag(group);
        Vec3 p = helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(3, 2, 16)));
        player.moveTo(p.x, p.y, p.z, 0, 0);
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(15, 2, 16));
        zombie.addTag(group);
        zombie.setTarget(player);

        Vec3[] start = {null};
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (done[0]) return;
            try {
                Optional<CombatEncounter> found = EncounterManager.find(player);
                if (found.isEmpty()) {
                    if (helper.getTick() < 3) return;
                    throw new IllegalStateException("survival player should be in an encounter");
                }
                CombatEncounter enc = found.get();
                if (enc.isActing(player)) {
                    if (start[0] != null) {
                        double walked = Math.hypot(zombie.getX() - start[0].x, zombie.getZ() - start[0].z);
                        // Budget from the public API (vanilla default without EW's D20: zombie 25 ft = 5 blocks).
                        double budget = CombatEncounter.participantOf(zombie).speedBlocks();
                        helper.assertTrue(budget == 5.0, "zombie budget should be 5 blocks (25 ft), got " + budget);
                        helper.assertTrue(walked <= budget + 0.3, "zombie walked " + walked + " blocks, budget is " + budget);
                        helper.assertTrue(walked >= 0.1, "zombie should have moved toward the player, walked " + walked);
                        var speed = zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                        helper.assertTrue(speed == null || !speed.hasModifier(CombatEncounter.MOB_HOLD_MODIFIER_ID),
                            "the hold modifier must be removed when the zombie's turn ends");
                        done[0] = true;
                        cleanup(player);
                        helper.succeed();
                        return;
                    }
                    enc.requestEndTurn(player);
                } else if (enc.isActing(zombie) && start[0] == null) {
                    start[0] = zombie.position();
                }
            } catch (RuntimeException e) {
                done[0] = true;
                cleanup(player);
                throw e;
            }
        });
    }

    private static void cleanup(ServerPlayer player) {
        EncounterManager.find(player).ifPresent(enc -> enc.end("test cleanup"));
        var players = player.getServer().getPlayerList();
        if (players.getPlayer(player.getUUID()) == player) players.remove(player);
    }
}
