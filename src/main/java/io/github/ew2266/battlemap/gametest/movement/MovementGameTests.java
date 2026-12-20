package io.github.ew2266.battlemap.gametest.movement;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.server.movement.ServerMovementGate;
import io.github.ew2266.battlemap.server.service.BattleMapServices;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Movement gate GameTests. Mock players send no packets, so each test moves the player server-side
 * ({@code setPos}, as handleMovePlayer's absMoveTo would) and runs the tick check directly, all within one game tick.
 */
@GameTestHolder(BattleMapMod.MODID)
@PrefixGameTestTemplate(false)
public final class MovementGameTests {
    private static final String ARENA = "arena_33x6x33";
    private static final double EPS = 1.0E-3;

    private static ServerMovementGate gate() {
        return ServerMovementGate.INSTANCE;
    }

    /** Spawns a mock server player at the arena centre, runs the body, then always releases and removes it. */
    @SuppressWarnings("removal")
    private static void withPlayer(GameTestHelper helper, Consumer<ServerPlayer> body) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            Vec3 start = helper.absoluteVec(new Vec3(16.5, 1, 16.5));
            player.teleportTo(start.x, start.y, start.z);
            body.accept(player);
            helper.succeed();
        } finally {
            gate().release(player);
            player.getServer().getPlayerList().remove(player);
        }
    }

    private static void moveBy(ServerPlayer player, double dx, double dz) {
        player.setPos(player.getX() + dx, player.getY(), player.getZ() + dz);
        gate().checkPlayer(player);
    }

    private static void assertNear(GameTestHelper helper, double expected, double actual, String what) {
        helper.assertTrue(Math.abs(expected - actual) < EPS, what + ": expected " + expected + ", got " + actual);
    }

    @GameTest(template = ARENA)
    public static void serviceIsRegistered(GameTestHelper helper) {
        helper.assertTrue(BattleMapServices.movement() == gate(), "BattleMapServices.movement() is not ServerMovementGate");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void overBudgetIsCorrectedBack(GameTestHelper helper) {
        withPlayer(helper, player -> {
            double x0 = player.getX();
            gate().startTurn(player, 6);
            moveBy(player, 4, 0);
            assertNear(helper, 2, gate().remaining(player), "remaining after 4 blocks");
            assertNear(helper, x0 + 4, player.getX(), "x after 4 blocks");
            moveBy(player, 3, 0); // 7 > 6 + 0.5 tolerance
            assertNear(helper, x0 + 4, player.getX(), "x after correction");
            assertNear(helper, 2, gate().remaining(player), "remaining after correction");
            helper.assertTrue(gate().isCorrectionPending(player), "correction should be pending");
            // While pending and still at the target, no second teleport and no charge.
            gate().checkPlayer(player);
            assertNear(helper, x0 + 4, player.getX(), "x while pending");
        });
    }

    @GameTest(template = ARENA)
    public static void withinToleranceIsAccepted(GameTestHelper helper) {
        withPlayer(helper, player -> {
            double x0 = player.getX();
            gate().startTurn(player, 6);
            moveBy(player, 6.4, 0);
            assertNear(helper, x0 + 6.4, player.getX(), "x within tolerance");
            assertNear(helper, 0, gate().remaining(player), "remaining");
            helper.assertFalse(gate().isCorrectionPending(player), "no correction within tolerance");
        });
    }

    /** Swimming at a cost of 2: deep water counts double, wading and land don't. */
    @GameTest(template = ARENA)
    public static void swimmingCostsItsFactor(GameTestHelper helper) {
        withPlayer(helper, player -> {
            var level = helper.getLevel();
            var feet = player.blockPosition();
            var water = net.minecraft.world.level.block.Blocks.WATER.defaultBlockState();
            for (int x = 1; x <= 2; x++) level.setBlock(feet.offset(x, 0, 0), water, 2);
            level.setBlock(feet.offset(2, 1, 0), water, 2);
            gate().startTurn(player, 6, 2);
            moveBy(player, 1, 0);
            player.baseTick(); // notices the water
            gate().checkPlayer(player);
            assertNear(helper, 5, gate().remaining(player), "wading 1 block");
            player.setPos(player.getX() + 1, player.getY(), player.getZ());
            player.baseTick();
            gate().checkPlayer(player);
            assertNear(helper, 3, gate().remaining(player), "swimming 1 block costs 2");
            for (int x = 1; x <= 2; x++) for (int y = 0; y <= 1; y++) {
                level.setBlock(feet.offset(x, y, 0), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
        });
    }

    @GameTest(template = ARENA)
    public static void jumpCostsBudget(GameTestHelper helper) {
        withPlayer(helper, player -> {
            gate().startTurn(player, 6);
            player.jumpFromGround(); // fires LivingJumpEvent server-side
            assertNear(helper, 6 - ServerMovementGate.JUMP_COST, gate().remaining(player), "remaining after jump");
        });
    }

    @GameTest(template = ARENA)
    public static void jumpWithoutBudgetIsPulledBack(GameTestHelper helper) {
        withPlayer(helper, player -> {
            double y0 = player.getY();
            gate().startTurn(player, 0.2); // jump cost 1 > 0.2 + 0.5
            player.jumpFromGround();
            assertNear(helper, 0.2, gate().remaining(player), "denied jump is not charged");
            player.setPos(player.getX(), y0 + 1, player.getZ());
            gate().checkPlayer(player);
            assertNear(helper, y0, player.getY(), "y after denied jump");
        });
    }

    @GameTest(template = ARENA)
    public static void lockedPlayerHasModifiersAndIsPulledBack(GameTestHelper helper) {
        withPlayer(helper, player -> {
            double x0 = player.getX();
            double z0 = player.getZ();
            gate().lock(player);
            AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
            AttributeInstance jump = player.getAttribute(Attributes.JUMP_STRENGTH);
            helper.assertTrue(speed.hasModifier(ServerMovementGate.SPEED_MODIFIER_ID), "speed modifier missing");
            helper.assertTrue(jump.hasModifier(ServerMovementGate.JUMP_MODIFIER_ID), "jump modifier missing");
            assertNear(helper, 0, speed.getValue(), "movement speed while locked");
            assertNear(helper, 0, jump.getValue(), "jump strength while locked");
            assertNear(helper, 0, gate().remaining(player), "remaining while locked");
            moveBy(player, 0.3, 0); // within tolerance: no correction
            assertNear(helper, x0 + 0.3, player.getX(), "small drift tolerated");
            moveBy(player, 1.5, 1.0); // drift > 0.5 → pulled back to the anchor
            assertNear(helper, x0, player.getX(), "x after drift correction");
            assertNear(helper, z0, player.getZ(), "z after drift correction");
        });
    }

    @GameTest(template = ARENA)
    public static void releaseRemovesModifiers(GameTestHelper helper) {
        withPlayer(helper, player -> {
            gate().lock(player);
            gate().release(player);
            AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
            AttributeInstance jump = player.getAttribute(Attributes.JUMP_STRENGTH);
            helper.assertFalse(speed.hasModifier(ServerMovementGate.SPEED_MODIFIER_ID), "speed modifier left over");
            helper.assertFalse(jump.hasModifier(ServerMovementGate.JUMP_MODIFIER_ID), "jump modifier left over");
            helper.assertTrue(speed.getValue() > 0, "movement speed restored");
            helper.assertTrue(gate().remaining(player) == Double.POSITIVE_INFINITY, "free player has infinite remaining");
            helper.assertFalse(gate().isGated(player), "player still gated after release");
        });
    }

    @GameTest(template = ARENA)
    public static void startTurnRemovesLockModifiers(GameTestHelper helper) {
        withPlayer(helper, player -> {
            gate().lock(player);
            gate().startTurn(player, 6);
            helper.assertFalse(player.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(ServerMovementGate.SPEED_MODIFIER_ID),
                    "speed modifier left over at turn start");
            assertNear(helper, 6, gate().remaining(player), "remaining at turn start");
        });
    }

    @GameTest(template = ARENA)
    public static void knockbackIsExempt(GameTestHelper helper) {
        withPlayer(helper, player -> {
            double x0 = player.getX();
            gate().startTurn(player, 6);
            player.knockback(1.0, -1.0, 0.0); // fires LivingKnockBackEvent → exempt window
            moveBy(player, 3, 0);
            assertNear(helper, 6, gate().remaining(player), "knockback must not consume budget");
            assertNear(helper, x0 + 3, player.getX(), "knockback displacement kept");
        });
    }

    @GameTest(template = ARENA)
    public static void addBudgetExtendsTurn(GameTestHelper helper) {
        withPlayer(helper, player -> {
            double x0 = player.getX();
            gate().startTurn(player, 6);
            moveBy(player, 5, 0);
            gate().addBudget(player, 6); // Dash
            moveBy(player, 5, 0);
            assertNear(helper, x0 + 10, player.getX(), "x after dash move");
            assertNear(helper, 2, gate().remaining(player), "remaining after dash");
        });
    }
}
