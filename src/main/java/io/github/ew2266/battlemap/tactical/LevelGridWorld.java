package io.github.ew2266.battlemap.tactical;

import io.github.ew2266.battlemap.rules.path.GridWorld;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * {@link GridWorld} over a Minecraft {@link BlockGetter} (common code: no client classes, usable from GameTests).
 * <p>
 * A cell is the block the feet occupy. Rules (v1 approximations, see the class constants):
 * <ul>
 *   <li><b>Floor height</b> of a cell: the collision top of the feet block inside the body footprint when it is low
 *       (&le; 0.5: carpet, bottom slab, low snow layers, closed bottom trapdoor), else 0 (the block below).</li>
 *   <li><b>Passable</b>: the feet block is empty or low, no closed door in the feet/head cell, and a 0.6×1.8 body box
 *       centred in the cell at the floor height hits no collision shape (blocks y-1..y+2). Fences, walls and fence
 *       gates (1.5 high) poke into the cell above them, so that cell is not passable either.</li>
 *   <li><b>Standable</b>: passable, no hazard (lava, fire, magma, cobweb, powder snow, berry bush, ...) in the feet,
 *       head or support block, and support: a low block in the feet cell, or a block below whose footprint top is
 *       exactly 1.0 (full blocks, top slabs, stairs, chests are close enough: 0.875 counts as 1.0, see below).</li>
 *   <li><b>Water</b>: the top water block of a column is standable whatever is below it: you wade or swim there.</li>
 * </ul>
 * Results are memoized per instance: create a new one per path search (the world changes).
 */
public final class LevelGridWorld implements GridWorld {
    /** Player body: 0.6 wide, 1.8 high (EntityType.PLAYER dimensions). */
    public static final double HALF_WIDTH = 0.3;
    public static final double BODY_HEIGHT = 1.8;
    /** A feet-cell block at most this high is a floor you stand on (vanilla step height is 0.6). */
    public static final double MAX_LOW_FLOOR = 0.5;
    /** A block below whose top is at least this high supports the cell above (chests 0.875, soul sand/mud 0.875...). */
    public static final double MIN_SUPPORT_TOP = 0.85;
    private static final double EPS = 1.0E-4;

    /** The body footprint column, centred in the cell, tall enough to cover fence tops (1.5). */
    private static final VoxelShape FOOTPRINT = Shapes.create(0.5 - HALF_WIDTH, -1.0, 0.5 - HALF_WIDTH,
        0.5 + HALF_WIDTH, 3.0, 0.5 + HALF_WIDTH);

    private static final byte PASSABLE = 1;
    private static final byte STANDABLE = 2;
    private static final byte COMPUTED = 4;

    private final BlockGetter level;
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
    private final Long2ByteOpenHashMap cache = new Long2ByteOpenHashMap();

    public LevelGridWorld(BlockGetter level) {
        this.level = level;
    }

    @Override
    public boolean isPassable(int x, int y, int z) {
        return (flags(x, y, z) & PASSABLE) != 0;
    }

    @Override
    public boolean canStandAt(int x, int y, int z) {
        return (flags(x, y, z) & STANDABLE) != 0;
    }

    @Override
    public boolean isWater(int x, int y, int z) {
        return state(x, y, z).getFluidState().is(FluidTags.WATER);
    }

    @Override
    public boolean isSwimming(int x, int y, int z) {
        return isWater(x, y, z) && (isWater(x, y + 1, z) || footprintTop(x, y, z) <= 0 && footprintTop(x, y - 1, z) <= 0);
    }

    /** The entity is in water too deep to wade through. Same on the client and the server. */
    public static boolean isSwimming(Entity entity) {
        return entity.isInWater() && new LevelGridWorld(entity.level()).isSwimming(entity.getBlockX(), entity.getBlockY(), entity.getBlockZ());
    }

    /** Where to draw a mark on this cell: its floor, or the water's surface. */
    public double markHeight(int x, int y, int z) {
        return Math.max(floorHeight(x, y, z), state(x, y, z).getFluidState().getOwnHeight());
    }

    /** Height of the floor inside this cell, relative to the cell's bottom (0 = on the block below, 0.5 = on a slab). */
    public double floorHeight(int x, int y, int z) {
        double low = footprintTop(x, y, z);
        return low > 0 && low <= MAX_LOW_FLOOR + EPS ? low : 0.0;
    }

    /**
     * The grid cell of an entity standing at feet height {@code feetY} (0.2 up, so soul sand / chest tops, which sit a
     * little below the cell boundary, count as the cell above them).
     */
    public static int feetCellY(double feetY) {
        return (int) Math.floor(feetY + 0.2);
    }

    private byte flags(int x, int y, int z) {
        long key = BlockPos.asLong(x, y, z);
        byte cached = cache.getOrDefault(key, (byte) 0);
        if (cached != 0) return cached;
        byte f = COMPUTED;
        if (computePassable(x, y, z)) {
            f |= PASSABLE;
            if (computeStandable(x, y, z)) f |= STANDABLE;
        }
        cache.put(key, f);
        return f;
    }

    private boolean computePassable(int x, int y, int z) {
        if (isClosedDoor(state(x, y, z)) || isClosedDoor(state(x, y + 1, z))) return false;
        double low = footprintTop(x, y, z);
        if (low > MAX_LOW_FLOOR + EPS) return false;
        double floor = Math.max(0.0, low);
        VoxelShape body = Shapes.create(0.5 - HALF_WIDTH, floor + EPS, 0.5 - HALF_WIDTH,
            0.5 + HALF_WIDTH, floor + BODY_HEIGHT, 0.5 + HALF_WIDTH);
        for (int dy = -1; dy <= 2; dy++) {
            VoxelShape shape = collision(x, y + dy, z);
            if (!shape.isEmpty() && Shapes.joinIsNotEmpty(shape.move(0, dy, 0), body, BooleanOp.AND)) return false;
        }
        return true;
    }

    private boolean computeStandable(int x, int y, int z) {
        BlockState feet = state(x, y, z);
        BlockState head = state(x, y + 1, z);
        BlockState below = state(x, y - 1, z);
        if (!head.getFluidState().isEmpty()) return false;
        if (isHazard(feet) || isHazard(head) || isHazard(below)) return false;
        if (!feet.getFluidState().isEmpty()) return feet.getFluidState().is(FluidTags.WATER);
        double low = footprintTop(x, y, z);
        if (low > 0) return true; // passable already guarantees low <= MAX_LOW_FLOOR
        double belowTop = footprintTop(x, y - 1, z);
        return belowTop >= MIN_SUPPORT_TOP && belowTop <= 1.0 + EPS;
    }

    /** Collision top of the block at (x,y,z) within the body footprint, relative to that block; -1 if none. */
    private double footprintTop(int x, int y, int z) {
        VoxelShape shape = collision(x, y, z);
        if (shape.isEmpty()) return -1;
        VoxelShape inFootprint = Shapes.joinUnoptimized(shape, FOOTPRINT, BooleanOp.AND);
        return inFootprint.isEmpty() ? -1 : inFootprint.max(Direction.Axis.Y);
    }

    private VoxelShape collision(int x, int y, int z) {
        cursor.set(x, y, z);
        return level.getBlockState(cursor).getCollisionShape(level, cursor);
    }

    private BlockState state(int x, int y, int z) {
        cursor.set(x, y, z);
        return level.getBlockState(cursor);
    }

    private static boolean isClosedDoor(BlockState state) {
        return state.getBlock() instanceof DoorBlock && !state.getValue(DoorBlock.OPEN);
    }

    /** Blocks you should not stand in or on in v1 (damage, slow-down, or no reliable collision). */
    public static boolean isHazard(BlockState state) {
        if (state.is(BlockTags.FIRE)) return true;
        if (state.is(BlockTags.CAMPFIRES) && state.getValue(CampfireBlock.LIT)) return true;
        return state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.COBWEB) || state.is(Blocks.POWDER_SNOW)
            || state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.WITHER_ROSE) || state.is(Blocks.CACTUS)
            || state.is(Blocks.LAVA) || state.is(Blocks.BUBBLE_COLUMN) || state.is(Blocks.POINTED_DRIPSTONE) || state.is(Blocks.SCAFFOLDING)
            || state.is(Blocks.BIG_DRIPLEAF) || state.is(Blocks.HONEY_BLOCK);
    }
}
