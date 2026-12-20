package io.github.ew2266.battlemap.gametest.tactical;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.rules.path.Cell;
import io.github.ew2266.battlemap.rules.path.PathFinder;
import io.github.ew2266.battlemap.rules.path.PathOptions;
import io.github.ew2266.battlemap.rules.path.PathResult;
import io.github.ew2266.battlemap.tactical.LevelGridWorld;
import io.github.ew2266.battlemap.tactical.TacticalBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import java.util.Optional;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * {@link LevelGridWorld} in a real level. Every test builds its own column at (4, y, 4): floor block at y=1,
 * feet cell y=2, head y=3, then queries the grid with absolute coordinates.
 */
@GameTestHolder(BattleMapMod.MODID)
@PrefixGameTestTemplate(false)
public final class LevelGridWorldGameTests {
    private static final String ARENA = "arena_9x5x9";
    private static final BlockPos FLOOR = new BlockPos(4, 1, 4);
    private static final BlockPos FEET = new BlockPos(4, 2, 4);
    private static final BlockPos HEAD = new BlockPos(4, 3, 4);
    private static final BlockPos ABOVE = new BlockPos(4, 4, 4);

    private LevelGridWorldGameTests() { }

    /** Stone floor, air at feet/head/above. */
    private static void clearColumn(GameTestHelper helper) {
        helper.setBlock(FLOOR, Blocks.STONE);
        helper.setBlock(FEET, Blocks.AIR);
        helper.setBlock(HEAD, Blocks.AIR);
        helper.setBlock(ABOVE, Blocks.AIR);
    }

    private static boolean passable(GameTestHelper helper, BlockPos rel) {
        BlockPos p = helper.absolutePos(rel);
        return new LevelGridWorld(helper.getLevel()).isPassable(p.getX(), p.getY(), p.getZ());
    }

    private static boolean standable(GameTestHelper helper, BlockPos rel) {
        BlockPos p = helper.absolutePos(rel);
        return new LevelGridWorld(helper.getLevel()).canStandAt(p.getX(), p.getY(), p.getZ());
    }

    private static double floorHeight(GameTestHelper helper, BlockPos rel) {
        BlockPos p = helper.absolutePos(rel);
        return new LevelGridWorld(helper.getLevel()).floorHeight(p.getX(), p.getY(), p.getZ());
    }

    private static void check(GameTestHelper helper, boolean condition, String what) {
        helper.assertTrue(condition, what);
    }

    @GameTest(template = ARENA)
    public static void floorIsStandable(GameTestHelper helper) {
        clearColumn(helper);
        check(helper, passable(helper, FEET), "air above stone should be passable");
        check(helper, standable(helper, FEET), "air above stone should be standable");
        check(helper, floorHeight(helper, FEET) == 0.0, "floor height on stone should be 0");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void airAboveAirIsNotStandable(GameTestHelper helper) {
        clearColumn(helper);
        check(helper, passable(helper, HEAD), "air above air should be passable");
        check(helper, !standable(helper, HEAD), "air above air should not be standable");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void wallIsNotPassable(GameTestHelper helper) {
        clearColumn(helper);
        helper.setBlock(FEET, Blocks.STONE);
        helper.setBlock(HEAD, Blocks.STONE);
        check(helper, !passable(helper, FEET), "stone wall should not be passable");
        check(helper, !standable(helper, FEET), "stone wall should not be standable");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void oneHighGapIsNotPassable(GameTestHelper helper) {
        clearColumn(helper);
        helper.setBlock(HEAD, Blocks.STONE);
        check(helper, !passable(helper, FEET), "1-high gap should not be passable");
        check(helper, !standable(helper, FEET), "1-high gap should not be standable");
        helper.succeed();
    }

    private static void placeDoor(GameTestHelper helper, boolean open) {
        BlockState lower = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.OPEN, open)
            .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
        helper.setBlock(FEET, lower);
        helper.setBlock(HEAD, lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    @GameTest(template = ARENA)
    public static void closedDoorBlocksOpenDoorPasses(GameTestHelper helper) {
        clearColumn(helper);
        placeDoor(helper, false);
        check(helper, helper.getBlockState(FEET).is(Blocks.OAK_DOOR), "door lower half should be placed");
        check(helper, !passable(helper, FEET), "closed door should not be passable");
        placeDoor(helper, true);
        check(helper, passable(helper, FEET), "open door should be passable");
        check(helper, standable(helper, FEET), "open door cell should be standable");
        check(helper, TacticalBlocks.isInteractable(helper.getLevel(), helper.absolutePos(FEET),
            helper.getBlockState(FEET)), "wooden door should be interactable");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void fenceBlocksItsCellAndTheOneAbove(GameTestHelper helper) {
        clearColumn(helper);
        helper.setBlock(FEET, Blocks.OAK_FENCE);
        check(helper, !passable(helper, FEET), "fence should not be passable");
        check(helper, !passable(helper, HEAD), "the cell above a fence (1.5 high) should not be passable");
        check(helper, !standable(helper, HEAD), "a fence top should not be standable");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void bottomSlabIsAFloorInItsOwnCell(GameTestHelper helper) {
        clearColumn(helper);
        helper.setBlock(FEET, Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        check(helper, standable(helper, FEET), "bottom slab cell should be standable");
        check(helper, floorHeight(helper, FEET) == 0.5, "bottom slab floor height should be 0.5");
        check(helper, !standable(helper, HEAD), "the cell above a bottom slab should not be standable");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void topSlabIsAnObstacleToStandOn(GameTestHelper helper) {
        clearColumn(helper);
        helper.setBlock(FEET, Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        check(helper, !passable(helper, FEET), "top slab cell should not be passable");
        check(helper, standable(helper, HEAD), "the cell above a top slab should be standable");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void stairsAreStoodOnTop(GameTestHelper helper) {
        clearColumn(helper);
        helper.setBlock(FEET, Blocks.OAK_STAIRS);
        check(helper, !passable(helper, FEET), "stairs cell should not be passable (counts as a full block)");
        check(helper, standable(helper, HEAD), "the cell above stairs should be standable");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void carpetIsAFloor(GameTestHelper helper) {
        clearColumn(helper);
        helper.setBlock(FEET, Blocks.WHITE_CARPET);
        check(helper, standable(helper, FEET), "carpet cell should be standable");
        double h = floorHeight(helper, FEET);
        check(helper, Math.abs(h - 1.0 / 16.0) < 1.0E-6, "carpet floor height should be 1/16, got " + h);
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void waterSurfaceIsStandable(GameTestHelper helper) {
        clearColumn(helper);
        helper.setBlock(FEET, Blocks.WATER);
        check(helper, passable(helper, FEET) && standable(helper, FEET), "shallow water can be waded through");
        helper.setBlock(FEET.above(), Blocks.WATER);
        check(helper, !standable(helper, FEET), "under water is not a place to stand");
        check(helper, standable(helper, FEET.above()), "the surface of deep water can be swum in");
        clearColumn(helper);
        helper.setBlock(FLOOR, Blocks.WATER);
        check(helper, !standable(helper, FEET), "air above water should not be standable");
        helper.setBlock(FLOOR, Blocks.LAVA);
        check(helper, !standable(helper, FLOOR), "lava is no place to stand");
        helper.setBlock(FLOOR, Blocks.STONE);
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void hazardsAreNotStandable(GameTestHelper helper) {
        clearColumn(helper);
        helper.setBlock(FLOOR, Blocks.MAGMA_BLOCK);
        check(helper, !standable(helper, FEET), "magma block should not be standable on");
        clearColumn(helper);
        helper.setBlock(FEET, Blocks.COBWEB);
        check(helper, !standable(helper, FEET), "cobweb should not be standable");
        clearColumn(helper);
        helper.setBlock(FLOOR, Blocks.GRASS_BLOCK);
        helper.setBlock(FEET, Blocks.SHORT_GRASS);
        check(helper, standable(helper, FEET), "short grass (no collision) should be standable");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void interactableBlocks(GameTestHelper helper) {
        clearColumn(helper);
        helper.setBlock(FEET, Blocks.CHEST);
        check(helper, TacticalBlocks.isInteractable(helper.getLevel(), helper.absolutePos(FEET),
            helper.getBlockState(FEET)), "chest should be interactable");
        helper.setBlock(FEET, Blocks.CRAFTING_TABLE);
        check(helper, TacticalBlocks.isInteractable(helper.getLevel(), helper.absolutePos(FEET),
            helper.getBlockState(FEET)), "crafting table should be interactable");
        helper.setBlock(FEET, Blocks.LEVER);
        check(helper, TacticalBlocks.isInteractable(helper.getLevel(), helper.absolutePos(FEET),
            helper.getBlockState(FEET)), "lever should be interactable");
        helper.setBlock(FEET, Blocks.STONE);
        check(helper, !TacticalBlocks.isInteractable(helper.getLevel(), helper.absolutePos(FEET),
            helper.getBlockState(FEET)), "stone should not be interactable");
        helper.setBlock(FEET, Blocks.AIR);
        helper.succeed();
    }

    // ---- PathFinder over LevelGridWorld ----------------------------------------------------------------------

    /** Whole arena: stone floor at y=1, air at y=2..3. */
    private static void flatArena(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, 2, z), Blocks.AIR);
                helper.setBlock(new BlockPos(x, 3, z), Blocks.AIR);
            }
        }
    }

    private static Cell cell(GameTestHelper helper, int x, int y, int z) {
        BlockPos p = helper.absolutePos(new BlockPos(x, y, z));
        return new Cell(p.getX(), p.getY(), p.getZ());
    }

    private static Optional<PathResult> find(GameTestHelper helper, Cell from, Cell to) {
        return PathFinder.find(new LevelGridWorld(helper.getLevel()), from, to, new PathOptions(32.0, 4000, 1.0, 3));
    }

    @GameTest(template = ARENA)
    public static void pathStraightLine(GameTestHelper helper) {
        flatArena(helper);
        Optional<PathResult> path = find(helper, cell(helper, 1, 2, 4), cell(helper, 7, 2, 4));
        check(helper, path.isPresent(), "a straight path over a flat floor should exist");
        check(helper, Math.abs(path.get().cost() - 6.0) < 1.0E-6, "straight path should cost 6, got " + path.get().cost());
        check(helper, path.get().cells().size() == 7, "straight path should have 7 cells, got " + path.get().cells().size());
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void pathGoesAroundAWall(GameTestHelper helper) {
        flatArena(helper);
        for (int z = 2; z <= 6; z++) {
            helper.setBlock(new BlockPos(4, 2, z), Blocks.STONE);
            helper.setBlock(new BlockPos(4, 3, z), Blocks.STONE);
        }
        Optional<PathResult> path = find(helper, cell(helper, 1, 2, 4), cell(helper, 7, 2, 4));
        check(helper, path.isPresent(), "a path around the wall should exist");
        check(helper, path.get().cost() > 6.0 + 1.0E-6, "detour should cost more than 6, got " + path.get().cost());
        Cell wallLow = cell(helper, 4, 2, 2);
        for (Cell c : path.get().cells()) {
            boolean inWall = c.x() == wallLow.x() && c.y() == wallLow.y() && c.z() >= wallLow.z() && c.z() <= wallLow.z() + 4;
            check(helper, !inWall, "path goes through the wall at " + c);
        }
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void pathStepsUpOntoABlock(GameTestHelper helper) {
        flatArena(helper);
        helper.setBlock(new BlockPos(5, 2, 4), Blocks.STONE);
        Optional<PathResult> path = find(helper, cell(helper, 3, 2, 4), cell(helper, 5, 3, 4));
        check(helper, path.isPresent(), "a path up one block should exist");
        check(helper, path.get().jumps() == 1, "stepping up one block should be one jump, got " + path.get().jumps());
        helper.succeed();
    }
}
