package io.github.ew2266.battlemap.client.camera;

import io.github.ew2266.battlemap.client.config.BattleMapClientConfig;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Looking through ceilings in the tactical view (user decision 2026-12-19). When something is above the player or between
 * them and the camera, every block from about 4 blocks above their floor (or from the ceiling, if lower) upwards is left
 * out of the chunk meshes around the view, like a doll's house. The blocks are only not drawn: collision, line of sight and
 * the server don't change. The cursor ray starts below the cut.
 * <p>
 * The region is read by the chunk mesh threads ({@code RenderChunkRegionMixin}); everything else is client thread only.
 * Renderers that don't use vanilla's chunk region (Sodium) simply show no cut.
 */
public final class Cutaway {
    /** The hidden box, block coordinates, inclusive. */
    record Box(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        boolean contains(int x, int y, int z) {
            return y >= minY && x >= minX && x <= maxX && z >= minZ && z <= maxZ && y <= maxY;
        }
    }

    private static final int RADIUS = 32;
    private static final int HEIGHT = 64;
    /** Walls stay visible up to this height above the player's floor. */
    private static final int WALL = 4;
    /** The view has to be free this long before the roof comes back (walking under trees). */
    private static final int HOLD_TICKS = 20;

    @Nullable private static volatile Box box;
    private static int centerX;
    private static int centerZ;
    private static int floorY;
    private static int freeTicks;

    private Cutaway() { }

    /** Any thread. */
    public static boolean hides(BlockPos pos) {
        Box b = box;
        return b != null && b.contains(pos.getX(), pos.getY(), pos.getZ());
    }

    /** Once per client tick; {@code active} = the tactical camera is on. */
    static void tick(boolean active) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (mc.level == null || player == null) {
            box = null;
            return;
        }
        if (!active || !enabled()) {
            set(mc, null);
            return;
        }
        Vec3 eye = player.getEyePosition();
        Vec3 focus = eye.add(TacticalCamera.pan());
        Vec3 back = Vec3.directionFromRotation(TacticalCamera.pitch(), TacticalCamera.yaw()).scale(-TacticalCamera.distance());
        int ceiling = ceilingAbove(mc, player, eye, Math.max(4, back.y));
        boolean covered = ceiling != Integer.MAX_VALUE || blocked(mc, player, eye, eye.add(back))
            || focus.distanceToSqr(eye) > 1 && blocked(mc, player, focus, focus.add(back));
        Box old = box;
        if (!covered) {
            if (old != null && ++freeTicks >= HOLD_TICKS) set(mc, null);
            return;
        }
        freeTicks = 0;
        int feet = Mth.floor(player.getY() + 0.01);
        if (old == null || player.onGround() || feet < floorY) floorY = feet; // jumping doesn't move the cut
        int y = Math.min(ceiling, floorY + WALL);
        // Steps and slabs: keep the cut while it still fits, each change rebuilds the chunks around.
        if (old != null && old.minY() <= ceiling && Math.abs(old.minY() - (floorY + WALL)) <= 1) y = old.minY();
        if (old == null || Math.abs(focus.x - centerX) > 12) centerX = Math.round((float) focus.x / 16) * 16;
        if (old == null || Math.abs(focus.z - centerZ) > 12) centerZ = Math.round((float) focus.z / 16) * 16;
        set(mc, new Box(centerX - RADIUS, y, centerZ - RADIUS, centerX + RADIUS - 1, y + HEIGHT, centerZ + RADIUS - 1));
    }

    private static int ceilingAbove(Minecraft mc, LocalPlayer player, Vec3 eye, double height) {
        BlockHitResult hit = clip(mc, player, eye, eye.add(0, height, 0));
        return hit.getType() == HitResult.Type.MISS ? Integer.MAX_VALUE
            : Math.max(hit.getBlockPos().getY(), Mth.floor(eye.y) + 1);
    }

    private static boolean blocked(Minecraft mc, LocalPlayer player, Vec3 from, Vec3 to) {
        return clip(mc, player, from, to).getType() != HitResult.Type.MISS;
    }

    private static BlockHitResult clip(Minecraft mc, LocalPlayer player, Vec3 from, Vec3 to) {
        return mc.level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
    }

    /** Where a ray from the camera leaves the hidden blocks (unchanged if it starts outside them). */
    static Vec3 leave(Vec3 origin, Vec3 dir) {
        Box b = box;
        if (b == null || !b.contains(Mth.floor(origin.x), Mth.floor(origin.y), Mth.floor(origin.z))) return origin;
        double t = Math.min(exit(origin.y, dir.y, b.minY(), b.maxY() + 1),
            Math.min(exit(origin.x, dir.x, b.minX(), b.maxX() + 1), exit(origin.z, dir.z, b.minZ(), b.maxZ() + 1)));
        return Double.isInfinite(t) ? origin : origin.add(dir.scale(t + 1.0E-4));
    }

    private static double exit(double from, double dir, double min, double max) {
        if (Math.abs(dir) < 1.0E-9) return Double.POSITIVE_INFINITY;
        return ((dir < 0 ? min : max) - from) / dir;
    }

    /** Changes the box and rebuilds the chunk sections that look different with it. */
    private static void set(Minecraft mc, @Nullable Box next) {
        Box old = box;
        if (java.util.Objects.equals(old, next)) return;
        box = next; // before marking: the mesh threads read it
        freeTicks = 0;
        Box a = old == null ? next : old, b = next == null ? old : next;
        int minY = Math.max(mc.level.getMinSection(), Math.min(a.minY(), b.minY()) - 1 >> 4);
        int maxY = Math.min(mc.level.getMaxSection() - 1, Math.max(a.maxY(), b.maxY()) + 1 >> 4);
        for (int x = Math.min(a.minX(), b.minX()) - 1 >> 4; x <= Math.max(a.maxX(), b.maxX()) + 1 >> 4; x++) {
            for (int z = Math.min(a.minZ(), b.minZ()) - 1 >> 4; z <= Math.max(a.maxZ(), b.maxZ()) + 1 >> 4; z++) {
                for (int y = minY; y <= maxY; y++) {
                    if (!java.util.Objects.equals(within(old, x, y, z), within(next, x, y, z))) mc.levelRenderer.setSectionDirty(x, y, z);
                }
            }
        }
    }

    /** The part of the box in a section and the blocks around it (their faces depend on it), or null. */
    @Nullable
    private static Box within(@Nullable Box b, int sx, int sy, int sz) {
        if (b == null) return null;
        int x = sx << 4, y = sy << 4, z = sz << 4;
        Box part = new Box(Math.max(b.minX(), x - 1), Math.max(b.minY(), y - 1), Math.max(b.minZ(), z - 1),
            Math.min(b.maxX(), x + 16), Math.min(b.maxY(), y + 16), Math.min(b.maxZ(), z + 16));
        return part.minX() > part.maxX() || part.minY() > part.maxY() || part.minZ() > part.maxZ() ? null : part;
    }

    private static boolean enabled() {
        try {
            return BattleMapClientConfig.CAMERA_CUTAWAY.get();
        } catch (IllegalStateException notLoaded) {
            return true;
        }
    }
}
