package io.github.ew2266.battlemap.client.tactical;

import io.github.ew2266.battlemap.client.hud.ActionBarHud;
import io.github.ew2266.battlemap.rules.path.Cell;
import io.github.ew2266.battlemap.rules.path.PathFinder;
import io.github.ew2266.battlemap.rules.path.PathOptions;
import io.github.ew2266.battlemap.rules.path.PathResult;
import io.github.ew2266.battlemap.server.movement.SyncedMovementState;
import io.github.ew2266.battlemap.tactical.LevelGridWorld;
import io.github.ew2266.battlemap.tactical.TacticalBlocks;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Hover picking and path preview (client thread only). {@link #update} runs once per frame while the tactical camera
 * is on; paths are cached per (start cell, goal cell, movement sync) so a still cursor costs no path search.
 */
final class TacticalHover {
    static final double MAX_RAY = 64.0;
    /** Path search cap outside a turn (exploring, or waiting for my turn). */
    static final double FREE_ROAM_CAP = 32.0;
    /** Searched beyond the remaining movement so the overshoot can be drawn in another colour. */
    static final double OVERSHOOT_EXTRA = 6.0;
    static final int MAX_NODES = 4000;
    static final int MAX_DROP = 3;
    /** Reach cells tried with a full path search for an out-of-reach target (nearest first). */
    static final int REACH_CANDIDATES = 8;
    /** Reach cells must be this much inside the interaction range (the target may move a little). */
    static final double REACH_MARGIN = 0.5;
    static final double EYE_HEIGHT = 1.62;

    /** Cached paths expire after this long (doors open, blocks change). */
    private static final long CACHE_NANOS = 500_000_000L;
    private static final long LOG_INTERVAL_NANOS = 10_000_000_000L;
    private static final Logger LOGGER = LogUtils.getLogger();

    private static HoverTarget current;
    private static Object currentKey;
    private static long cacheBorn;
    private static long lastLog;
    private static final Map<PathKey, Optional<PathResult>> PATHS = new HashMap<>();

    /** {@code costCap} is the search limit in quarter blocks, so a shrinking budget re-paths only when it matters. */
    private record PathKey(Cell start, Cell goal, long costCap) { }

    private record TargetKey(HoverTarget.Kind kind, Object what, Cell start, long costCap, BlockPos entityPos) { }

    private TacticalHover() { }

    /** Current hover, or null (nothing highlighted). */
    static HoverTarget current() {
        return current;
    }

    static void clear() {
        current = null;
        invalidate();
    }

    /** Forget cached paths and force the hover to be resolved again (after a click changed the world). */
    static void invalidate() {
        currentKey = null;
        PATHS.clear();
        cacheBorn = System.nanoTime();
    }

    /** Logs an unexpected exception at most once every 10 s (rendering must never break, but must leave a trace). */
    static void logOnce(String what, RuntimeException e) {
        long now = System.nanoTime();
        if (lastLog == 0 || now - lastLog > LOG_INTERVAL_NANOS) {
            lastLog = now;
            LOGGER.warn("Tactical {} failed", what, e);
        }
    }

    /** Per-frame update from the cursor ray. */
    static void update(Minecraft mc) {
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        Vec3 origin = TacticalState.cursorRayOrigin;
        Vec3 dir = TacticalState.cursorRayDirection;
        if (!TacticalState.cameraActive || player == null || level == null || mc.screen != null
            || origin == null || dir == null) {
            current = null;
            currentKey = null;
            return;
        }
        double[] mouse = ActionBarHud.mouseGui(mc);
        if (mouse != null && (ActionBarHud.overPanel(mouse[0], mouse[1]) || ActionBarHud.hotbarSlotAt(mouse[0], mouse[1]) >= 0)) {
            // The cursor is on the HUD (action bar panel, hotbar): a click there doesn't reach the world.
            current = null;
            currentKey = null;
            return;
        }
        try {
            if (System.nanoTime() - cacheBorn > CACHE_NANOS) invalidate();
            HoverTarget raw = pick(level, player, origin, dir);
            if (raw == null) {
                current = null;
                currentKey = null;
                return;
            }
            LevelGridWorld world = new LevelGridWorld(level);
            Cell start = startCell(world, player);
            Object what = switch (raw.kind()) {
                case ENTITY -> raw.entity();
                case BLOCK -> raw.blockHit().getBlockPos();
                case CELL -> raw.cell();
            };
            TargetKey key = new TargetKey(raw.kind(), what, start, costCap(),
                raw.entity() == null ? null : raw.entity().blockPosition());
            if (key.equals(currentKey) && current != null) {
                // Keep the computed path but refresh the hit (location on the block may differ).
                if (raw.kind() == HoverTarget.Kind.BLOCK) {
                    current = new HoverTarget(current.kind(), null, raw.blockHit(), current.cell(), current.path(),
                        current.inReach());
                }
                return;
            }
            currentKey = key;
            current = resolve(world, player, start, raw);
        } catch (RuntimeException e) {
            // Defensive: never break rendering because of a bad block or a path bug.
            logOnce("hover", e);
            current = null;
            currentKey = null;
        }
    }

    /** Fresh, fully resolved target under the cursor right now (used on click). */
    static HoverTarget resolveNow(Minecraft mc) {
        currentKey = null;
        update(mc);
        return current;
    }

    /** The block under the cursor (any solid outline, not only interactable ones), or null: a throw target. */
    static BlockPos blockUnderCursor(Minecraft mc) {
        Vec3 origin = TacticalState.cursorRayOrigin;
        Vec3 dir = TacticalState.cursorRayDirection;
        if (mc.level == null || mc.player == null || origin == null || dir == null) return null;
        double[] mouse = ActionBarHud.mouseGui(mc);
        if (mouse != null && (ActionBarHud.overPanel(mouse[0], mouse[1]) || ActionBarHud.hotbarSlotAt(mouse[0], mouse[1]) >= 0)) {
            return null;
        }
        BlockHitResult hit = mc.level.clip(new ClipContext(origin, origin.add(dir.normalize().scale(MAX_RAY)),
            ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null;
    }

    /** The feet cell a Jump would land in: the block under the cursor if it can be stood in (slab, carpet), else above it. */
    static BlockPos landingCell(Minecraft mc) {
        BlockPos pos = blockUnderCursor(mc);
        if (pos == null) return null;
        return new LevelGridWorld(mc.level).canStandAt(pos.getX(), pos.getY(), pos.getZ()) ? pos : pos.above();
    }

    // ---- picking ----------------------------------------------------------------------------------------------

    private static HoverTarget pick(ClientLevel level, LocalPlayer player, Vec3 origin, Vec3 dir) {
        Vec3 end = origin.add(dir.normalize().scale(MAX_RAY));
        BlockHitResult blockHit = level.clip(new ClipContext(origin, end, ClipContext.Block.OUTLINE,
            ClipContext.Fluid.NONE, player));
        boolean hitBlock = blockHit.getType() == HitResult.Type.BLOCK;
        Vec3 entityEnd = hitBlock ? blockHit.getLocation() : end;
        Vec3 camera = TacticalState.cameraRayOrigin == null ? origin : TacticalState.cameraRayOrigin;
        AABB sweep = new AABB(camera, entityEnd).inflate(1.0);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(level, player, camera, entityEnd, sweep,
            TacticalHover::isAttackable, 0.1F);
        if (entityHit != null && entityHit.getEntity() instanceof LivingEntity living) {
            return new HoverTarget(HoverTarget.Kind.ENTITY, living, null, null, null, false);
        }
        if (!hitBlock) return null;
        BlockPos pos = blockHit.getBlockPos();
        if (TacticalBlocks.isInteractable(level, pos, level.getBlockState(pos))) {
            return new HoverTarget(HoverTarget.Kind.BLOCK, null, blockHit, null, null, false);
        }
        LevelGridWorld world = new LevelGridWorld(level);
        BlockPos water = level.clip(new ClipContext(origin, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.WATER, player)).getBlockPos();
        if (world.isWater(water.getX(), water.getY(), water.getZ()) && world.canStandAt(water.getX(), water.getY(), water.getZ())) {
            return new HoverTarget(HoverTarget.Kind.CELL, null, null, new Cell(water.getX(), water.getY(), water.getZ()), null, false);
        }
        if (world.canStandAt(pos.getX(), pos.getY(), pos.getZ())) {
            return new HoverTarget(HoverTarget.Kind.CELL, null, null, new Cell(pos.getX(), pos.getY(), pos.getZ()),
                null, false);
        }
        if (world.canStandAt(pos.getX(), pos.getY() + 1, pos.getZ())) {
            return new HoverTarget(HoverTarget.Kind.CELL, null, null, new Cell(pos.getX(), pos.getY() + 1, pos.getZ()),
                null, false);
        }
        return null;
    }

    static boolean isAttackable(Entity e) {
        Minecraft mc = Minecraft.getInstance();
        return e instanceof LivingEntity living && e != mc.player && living.isAlive() && !e.isSpectator()
            && !e.isInvisibleTo(mc.player);
    }

    // ---- resolving paths --------------------------------------------------------------------------------------

    private static HoverTarget resolve(LevelGridWorld world, LocalPlayer player, Cell start, HoverTarget raw) {
        switch (raw.kind()) {
            case CELL -> {
                PathResult path = findPath(world, start, raw.cell()).orElse(null);
                return new HoverTarget(HoverTarget.Kind.CELL, null, null, raw.cell(), path, false);
            }
            case ENTITY -> {
                LivingEntity entity = raw.entity();
                if (player.canInteractWithEntity(entity, 0)
                    && hasLineOfSight(player, player.getEyePosition(), entity.getBoundingBox(), null)) {
                    return new HoverTarget(HoverTarget.Kind.ENTITY, entity, null, null, null, true);
                }
                ReachPath reach = findReachPath(world, start, player, entity.getBoundingBox(),
                    player.entityInteractionRange(), null);
                return new HoverTarget(HoverTarget.Kind.ENTITY, entity, null, reach == null ? null : reach.cell,
                    reach == null ? null : reach.path, false);
            }
            case BLOCK -> {
                BlockPos pos = raw.blockHit().getBlockPos();
                if (player.canInteractWithBlock(pos, 0)
                    && hasLineOfSight(player, player.getEyePosition(), new AABB(pos), pos)) {
                    return new HoverTarget(HoverTarget.Kind.BLOCK, null, raw.blockHit(), null, null, true);
                }
                ReachPath reach = findReachPath(world, start, player, new AABB(pos), player.blockInteractionRange(), pos);
                return new HoverTarget(HoverTarget.Kind.BLOCK, null, raw.blockHit(), reach == null ? null : reach.cell,
                    reach == null ? null : reach.path, false);
            }
            default -> {
                return null;
            }
        }
    }

    private record ReachPath(Cell cell, PathResult path) { }

    /** Cheapest path to a standable cell from which {@code target} is within {@code reach} of the eyes. */
    private static ReachPath findReachPath(LevelGridWorld world, Cell start, LocalPlayer player, AABB target, double reach,
                                           BlockPos targetBlock) {
        double r = Math.max(0.5, reach - REACH_MARGIN);
        int radius = (int) Math.ceil(r) + 1;
        int cx = (int) Math.floor((target.minX + target.maxX) / 2);
        int cz = (int) Math.floor((target.minZ + target.maxZ) / 2);
        int cy = (int) Math.floor(target.minY);
        List<Cell> candidates = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dy = -3; dy <= 2; dy++) {
                    int x = cx + dx, y = cy + dy, z = cz + dz;
                    Vec3 eye = new Vec3(x + 0.5, y + world.floorHeight(x, y, z) + EYE_HEIGHT, z + 0.5);
                    if (target.distanceToSqr(eye) >= r * r) continue;
                    if (target.intersects(new AABB(x + 0.2, y, z + 0.2, x + 0.8, y + 1.8, z + 0.8))) continue;
                    if (world.canStandAt(x, y, z) && hasLineOfSight(player, eye, target, targetBlock)) {
                        candidates.add(new Cell(x, y, z));
                    }
                }
            }
        }
        if (candidates.isEmpty()) return null;
        Vec3 from = player.position();
        candidates.sort(Comparator.comparingDouble(c -> from.distanceToSqr(c.x() + 0.5, c.y(), c.z() + 0.5)));
        ReachPath best = null;
        for (int i = 0; i < Math.min(REACH_CANDIDATES, candidates.size()); i++) {
            Cell c = candidates.get(i);
            Optional<PathResult> path = findPath(world, start, c);
            if (path.isPresent() && (best == null || path.get().cost() < best.path.cost())) {
                best = new ReachPath(c, path.get());
            }
        }
        return best;
    }

    /**
     * Line of sight from {@code eye} to the target (user decision 2026-12-16, playtest 2: no acting through walls).
     * Clear if a ray to the target's centre or to a point near its top hits no block first; for a block target, hitting
     * that block itself counts as clear.
     */
    static boolean hasLineOfSight(LocalPlayer player, Vec3 eye, AABB target, BlockPos targetBlock) {
        Vec3 centre = target.getCenter();
        Vec3[] points = {centre, new Vec3(centre.x, target.maxY - 0.1, centre.z)};
        for (Vec3 to : points) {
            BlockHitResult hit = player.level().clip(new ClipContext(eye, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
            if (hit.getType() == HitResult.Type.MISS) return true;
            if (targetBlock != null && hit.getBlockPos().equals(targetBlock)) return true;
        }
        return false;
    }

    static Optional<PathResult> findPath(LevelGridWorld world, Cell start, Cell goal) {
        PathKey key = new PathKey(start, goal, costCap());
        Optional<PathResult> cached = PATHS.get(key);
        if (cached != null) return cached;
        if (PATHS.size() > 512) PATHS.clear();
        Optional<PathResult> result;
        try {
            result = PathFinder.find(world, start, goal, options());
        } catch (RuntimeException e) {
            logOnce("path search", e);
            result = Optional.empty();
        }
        PATHS.put(key, result);
        return result;
    }

    /** Remaining movement this turn; infinite outside my turn (no budget colouring). */
    static double budget() {
        return SyncedMovementState.isInTurn() ? Math.max(0, SyncedMovementState.predictedRemaining())
            : Double.POSITIVE_INFINITY;
    }

    private static long costCap() {
        return (long) Math.ceil(options().maxCost() * 4.0);
    }

    static PathOptions options() {
        double budget = budget();
        double max = Double.isInfinite(budget) ? FREE_ROAM_CAP : Math.min(FREE_ROAM_CAP, budget + OVERSHOOT_EXTRA);
        return new PathOptions(max, MAX_NODES, SyncedMovementState.jumpCost(), MAX_DROP, SyncedMovementState.swimCost());
    }

    /** The player's feet cell (dropping down a little while airborne; under water: the surface above). */
    static Cell startCell(LevelGridWorld world, LocalPlayer player) {
        int x = (int) Math.floor(player.getX());
        int z = (int) Math.floor(player.getZ());
        int y = LevelGridWorld.feetCellY(player.getY());
        for (int up = 0; up < 32 && world.isWater(x, y, z) && world.isWater(x, y + 1, z) && world.isPassable(x, y + 1, z); up++) y++;
        for (int dy = 0; dy <= 2; dy++) {
            if (world.canStandAt(x, y - dy, z)) return new Cell(x, y - dy, z);
        }
        return new Cell(x, y, z);
    }
}
