package io.github.ew2266.battlemap.gametest.integration;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.server.encounter.CombatEncounter;
import io.github.ew2266.battlemap.server.encounter.CombatEncounter.MoveMode;
import io.github.ew2266.battlemap.server.encounter.EncounterManager;
import io.github.ew2266.battlemap.server.encounter.EncounterSettings;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Flying and swimming mobs are held to their fly / swim speed on their turn (3D distance). */
@GameTestHolder(BattleMapMod.MODID)
@PrefixGameTestTemplate(false)
public final class FlyingMovementGameTests {
    private FlyingMovementGameTests() { }

    /** Which speed each kind of mob uses, and the vanilla default speeds from the public API event. */
    @GameTest(template = "arena_9x5x9")
    public static void moveModesAndDefaultSpeeds(GameTestHelper helper) {
        for (int x = 1; x <= 3; x++) for (int y = 1; y <= 3; y++) helper.setBlock(new BlockPos(x, y, 2), Blocks.WATER);
        Mob vex = helper.spawnWithNoFreeWill(EntityType.VEX, new BlockPos(6, 2, 6));
        Mob bat = helper.spawnWithNoFreeWill(EntityType.BAT, new BlockPos(6, 3, 2));
        Mob zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(6, 2, 4));
        Mob cod = helper.spawnWithNoFreeWill(EntityType.COD, new BlockPos(2, 2, 2));
        helper.runAfterDelay(2, () -> {
            helper.assertValueEqual(CombatEncounter.moveMode(vex), MoveMode.FLY, "vex flies");
            helper.assertValueEqual(CombatEncounter.moveMode(bat), MoveMode.FLY, "bat flies");
            helper.assertValueEqual(CombatEncounter.moveMode(zombie), MoveMode.WALK, "zombie walks");
            helper.assertValueEqual(CombatEncounter.moveMode(cod), MoveMode.SWIM, "cod swims");
            var stats = CombatEncounter.statsOf(vex, false, false);
            helper.assertValueEqual(stats.getFlySpeedFeet(), EncounterSettings.mobFlySpeedFeet, "default fly speed");
            helper.assertValueEqual(stats.getSwimSpeedFeet(), EncounterSettings.mobSwimSpeedFeet, "default swim speed");
            helper.succeed();
        });
    }

    /** A vex charging a far player flies at most its fly speed (default 60 ft = 12 blocks) on its turn. */
    @GameTest(template = "arena_33x6x33", timeoutTicks = 400)
    @SuppressWarnings("removal")
    public static void vexFliesOnlyItsFlySpeed(GameTestHelper helper) {
        String group = EncounterManager.TEST_TAG_PREFIX + "flyspeed";
        ServerPlayer player = io.github.ew2266.battlemap.gametest.TestPlayers.survival(helper);
        player.addTag(group);
        Vec3 p = helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(3, 2, 16)));
        player.moveTo(p.x, p.y, p.z, -90, 0);
        Vex vex = helper.spawn(EntityType.VEX, new BlockPos(17, 3, 16));
        vex.addTag(group);
        // Only charge, never wander (Vex.VexRandomMoveGoal): a vex that drifts beyond its 16-block follow range forgets
        // the player (TargetGoal.canContinueToUse) and the fight rightly ends, which made this test flaky.
        vex.goalSelector.removeAllGoals(goal -> goal.getClass().getSimpleName().equals("VexRandomMoveGoal"));
        helper.assertTrue(vex.goalSelector.getAvailableGoals().stream()
            .noneMatch(g -> g.getGoal().getClass().getSimpleName().equals("VexRandomMoveGoal")), "no wandering");
        vex.setTarget(player);
        double budget = EncounterSettings.mobFlySpeedFeet / 5.0;

        Vec3[] start = {null};
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (done[0]) return;
            try {
                Optional<CombatEncounter> found = EncounterManager.find(player);
                if (found.isEmpty()) throw new IllegalStateException("survival player should be in an encounter");
                CombatEncounter enc = found.get();
                if (enc.isActing(player)) {
                    if (start[0] != null) {
                        double flown = vex.position().distanceTo(start[0]);
                        helper.assertTrue(flown <= budget + 0.5, "vex flew " + flown + " blocks, fly budget " + budget);
                        helper.assertTrue(flown >= 1.0, "vex should have flown toward the player, flew " + flown);
                        done[0] = true;
                        cleanup(player, vex);
                        helper.succeed();
                        return;
                    }
                    enc.requestEndTurn(player);
                } else if (enc.isActing(vex) && start[0] == null) {
                    start[0] = vex.position();
                }
            } catch (RuntimeException e) {
                done[0] = true;
                cleanup(player, vex);
                throw e;
            }
        });
    }

    private static void cleanup(ServerPlayer player, Vex vex) {
        EncounterManager.find(player).ifPresent(enc -> enc.end("test cleanup"));
        var players = player.getServer().getPlayerList();
        if (players.getPlayer(player.getUUID()) == player) players.remove(player);
        vex.discard();
    }
}
