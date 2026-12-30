package io.github.ew2266.battlemap.client.tactical;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.client.config.BattleMapClientConfig;
import io.github.ew2266.battlemap.rules.path.Cell;
import io.github.ew2266.battlemap.rules.path.Leap;
import io.github.ew2266.battlemap.server.action.ActionKind;
import io.github.ew2266.battlemap.server.action.LeapAction;
import io.github.ew2266.battlemap.server.action.RocketBlast;
import io.github.ew2266.battlemap.server.action.SyncedActions;
import io.github.ew2266.battlemap.rules.path.PathFinder;
import io.github.ew2266.battlemap.rules.path.PathResult;
import io.github.ew2266.battlemap.server.movement.SyncedMovementState;
import io.github.ew2266.battlemap.server.sync.SyncedTurnState;
import io.github.ew2266.battlemap.tactical.LevelGridWorld;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Draws the tactical hover highlight and the dotted path preview at {@link RenderLevelStageEvent.Stage#AFTER_PARTICLES}
 * (LevelRenderer passes its PoseStack there and the model-view rotation is still applied, LevelRenderer L1192/L1210,
 * popped only at L1242). Lines use {@link RenderType#lines()} in camera-relative coordinates.
 */
@EventBusSubscriber(modid = BattleMapMod.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class TacticalRenderer {
    private static final double DASH = 0.22;
    private static final double GAP = 0.18;
    private static final double PATH_LIFT = 0.08;
    private static final double SQUARE_LIFT = 0.03;
    private static final double SQUARE_INSET = 0.06;

    /** Camera position this frame: coordinates are made camera-relative in double precision before going to floats. */
    private static double camX, camY, camZ;

    private TacticalRenderer() { }

    /** Hide vanilla's block outline in tactical mode (it follows the player's look, not the cursor). */
    @SubscribeEvent
    public static void onHighlight(RenderHighlightEvent.Block event) {
        if (TacticalState.cameraActive) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onRenderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        // No marks over my own action while it plays.
        if (!TacticalState.cameraActive || mc.player != null && SyncedActions.of(mc.player.getId()) != null) {
            TacticalHover.clear();
            return;
        }
        TacticalHover.update(mc);
        HoverTarget target = TacticalHover.current();
        ActionSelection.Selected selected = ActionSelection.selected();
        if (mc.level == null || mc.player == null) return;
        if (target == null && (selected == null || !(selected.takesBlock() || selected.takesCell()))) return;
        try {
            Vec3 cam = event.getCamera().getPosition();
            camX = cam.x;
            camY = cam.y;
            camZ = cam.z;
            PoseStack pose = new PoseStack();
            MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
            VertexConsumer lines = buffers.getBuffer(RenderType.lines());
            if (selected != null && selected.kind() != ActionKind.ATTACK) drawTargeting(mc, pose, lines, target, selected);
            else if (selected == null || target.kind() == HoverTarget.Kind.ENTITY) draw(mc, pose, lines, target);
            buffers.endBatch(RenderType.lines());
        } catch (RuntimeException e) {
            TacticalHover.logOnce("render", e);
            TacticalHover.clear();
        }
    }

    private static void draw(Minecraft mc, PoseStack pose, VertexConsumer lines, HoverTarget target) {
        double budget = TacticalHover.budget();
        boolean waiting = SyncedTurnState.inCombat() && !SyncedTurnState.current().myTurn();
        PathResult path = target.path();
        boolean showPath = BattleMapClientConfig.SHOW_PATH_PREVIEW.get();
        LevelGridWorld world = new LevelGridWorld(mc.level);
        switch (target.kind()) {
            case ENTITY -> {
                LivingEntity e = target.entity();
                boolean hostile = e instanceof Enemy || (e instanceof Mob mob && mob.isAggressive());
                float[] c = hostile ? Colors.RED : Colors.ORANGE;
                AABB box = e.getBoundingBox().inflate(0.05);
                LevelRenderer.renderLineBox(pose, lines, box.move(-camX, -camY, -camZ), c[0], c[1], c[2], 1.0F);
            }
            case BLOCK -> {
                BlockPos pos = target.blockHit().getBlockPos();
                BlockState state = mc.level.getBlockState(pos);
                VoxelShape shape = state.getShape(mc.level, pos);
                AABB box = shape.isEmpty() ? new AABB(pos) : shape.bounds().move(pos);
                LevelRenderer.renderLineBox(pose, lines, box.inflate(0.01).move(-camX, -camY, -camZ), Colors.YELLOW[0], Colors.YELLOW[1],
                    Colors.YELLOW[2], 1.0F);
            }
            case CELL -> {
                if (path == null) return; // unreachable: no highlight
                float[] c = waiting ? Colors.GREY : path.cost() > budget + 1.0E-6 ? Colors.ORANGE : Colors.WHITE;
                Cell cell = target.cell();
                drawSquare(pose, lines, cell, world.markHeight(cell.x(), cell.y(), cell.z()), c);
            }
        }
        if (showPath && path != null && path.cells().size() > 1) {
            drawPath(pose, lines, world, path.cells(), budget, waiting);
            if (target.kind() != HoverTarget.Kind.CELL && target.cell() != null) {
                Cell cell = target.cell();
                float[] c = waiting ? Colors.GREY : path.cost() > budget + 1.0E-6 ? Colors.ORANGE : Colors.GREEN;
                drawSquare(pose, lines, cell, world.markHeight(cell.x(), cell.y(), cell.z()), c);
            }
        }
    }

    /**
     * A bar action other than ATTACK waits for its target: only valid targets are highlighted (magenta), and no walk
     * path is drawn since clicking does not walk (the server checks range and line of sight).
     */
    private static void drawTargeting(Minecraft mc, PoseStack pose, VertexConsumer lines, HoverTarget target,
                                      ActionSelection.Selected selected) {
        if (selected.takesCell()) {
            drawLeap(mc, pose, lines);
            return;
        }
        float[] c = Colors.TARGET;
        if (selected.takesCreature() && target != null && target.kind() == HoverTarget.Kind.ENTITY) {
            AABB box = target.entity().getBoundingBox().inflate(0.08);
            LevelRenderer.renderLineBox(pose, lines, box.move(-camX, -camY, -camZ), c[0], c[1], c[2], 1.0F);
            if (selected.rocketBlast()) drawBlast(mc, pose, lines, RocketBlast.aimPoint(target.entity()), target.entity());
            return;
        }
        if (!selected.takesBlock()) return;
        BlockPos pos = TacticalHover.blockUnderCursor(mc);
        if (pos == null) return;
        LevelRenderer.renderLineBox(pose, lines, new AABB(pos).inflate(0.01).move(-camX, -camY, -camZ), c[0], c[1], c[2], 1.0F);
        if (selected.rocketBlast()) drawBlast(mc, pose, lines, RocketBlast.aimPoint(pos), null);
    }

    /** Jump: a circle for the range, and an arc to a green landing square, or a red square when I can't land there. */
    private static void drawLeap(Minecraft mc, PoseStack pose, VertexConsumer lines) {
        Vec3 feet = mc.player.getPosition(mc.getTimer().getGameTimeDeltaPartialTick(true));
        double range = ActionSelection.jumpRange();
        int steps = 48;
        for (int i = 0; i < steps; i++) {
            double a = 2 * Math.PI * i / steps, b = 2 * Math.PI * (i + 1) / steps;
            segment(pose, lines, feet.x + range * Math.cos(a), feet.y + SQUARE_LIFT, feet.z + range * Math.sin(a),
                feet.x + range * Math.cos(b), feet.y + SQUARE_LIFT, feet.z + range * Math.sin(b), Colors.TARGET);
        }
        BlockPos pos = TacticalHover.landingCell(mc);
        if (pos == null) return;
        LeapAction.Plan plan = LeapAction.plan(mc.level, mc.player, pos, range);
        Cell cell = new Cell(pos.getX(), pos.getY(), pos.getZ());
        drawSquare(pose, lines, cell, plan.ok() ? plan.landing().y - pos.getY() : 0, plan.ok() ? Colors.GREEN : Colors.RED);
        if (plan.ok()) drawArc(pose, lines, feet, plan.landing(), Leap.arcHeight(plan.rise()), Colors.GREEN);
    }

    private static void drawArc(PoseStack pose, VertexConsumer lines, Vec3 from, Vec3 to, double height, float[] c) {
        int steps = 16;
        Vec3 last = from;
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps;
            Vec3 next = from.lerp(to, t).add(0, Leap.arcLift(t, height), 0);
            segment(pose, lines, last.x, last.y + PATH_LIFT, last.z, next.x, next.y + PATH_LIFT, next.z, c);
            last = next;
        }
    }

    /**
     * Firework rocket blast around the aim point: the circle, and a box on everyone it would hurt — red for the player
     * and other players, orange for the rest. A preview: the real rocket is slightly inaccurate.
     */
    private static void drawBlast(Minecraft mc, PoseStack pose, VertexConsumer lines, Vec3 center, LivingEntity target) {
        double y = center.y + SQUARE_LIFT;
        int steps = 48;
        for (int i = 0; i < steps; i++) {
            double a = 2 * Math.PI * i / steps, b = 2 * Math.PI * (i + 1) / steps;
            segment(pose, lines, center.x + RocketBlast.RADIUS * Math.cos(a), y, center.z + RocketBlast.RADIUS * Math.sin(a),
                center.x + RocketBlast.RADIUS * Math.cos(b), y, center.z + RocketBlast.RADIUS * Math.sin(b), Colors.ORANGE);
        }
        for (LivingEntity e : RocketBlast.affected(mc.level, center, mc.player)) {
            if (e == target) continue; // already has the target box
            float[] c = e instanceof Player ? Colors.RED : Colors.ORANGE;
            LevelRenderer.renderLineBox(pose, lines, e.getBoundingBox().inflate(0.05).move(-camX, -camY, -camZ), c[0], c[1], c[2], 1.0F);
        }
    }

    private static void drawSquare(PoseStack pose, VertexConsumer lines, Cell cell, double floor, float[] c) {
        double y = cell.y() + floor + SQUARE_LIFT;
        double x0 = cell.x() + SQUARE_INSET, x1 = cell.x() + 1 - SQUARE_INSET;
        double z0 = cell.z() + SQUARE_INSET, z1 = cell.z() + 1 - SQUARE_INSET;
        segment(pose, lines, x0, y, z0, x1, y, z0, c);
        segment(pose, lines, x1, y, z0, x1, y, z1, c);
        segment(pose, lines, x1, y, z1, x0, y, z1, c);
        segment(pose, lines, x0, y, z1, x0, y, z0, c);
    }

    /** Dashed line through the cell centres; within budget green, beyond it orange (grey while waiting for my turn). */
    private static void drawPath(PoseStack pose, VertexConsumer lines, LevelGridWorld world, List<Cell> cells,
                                 double budget, boolean waiting) {
        double jumpCost = SyncedMovementState.jumpCost();
        double spent = 0;
        double arc = 0; // path length drawn so far; dashes sit at [k*period, k*period + DASH) along the whole path
        double period = DASH + GAP;
        for (int i = 1; i < cells.size(); i++) {
            Cell a = cells.get(i - 1), b = cells.get(i);
            double hx = b.x() - a.x(), hz = b.z() - a.z();
            spent += Math.sqrt(hx * hx + hz * hz) * PathFinder.swimFactor(world, a, b, SyncedMovementState.swimCost()) + (b.y() > a.y() ? jumpCost * (b.y() - a.y()) : PathFinder.isHop(a, b) ? jumpCost : 0);
            float[] c = waiting ? Colors.GREY : spent > budget + 1.0E-6 ? Colors.ORANGE : Colors.GREEN;
            Vec3 p = centre(world, a), q = centre(world, b);
            if (PathFinder.isHop(a, b)) {
                drawArc(pose, lines, p.subtract(0, PATH_LIFT, 0), q.subtract(0, PATH_LIFT, 0), 0.8, c);
                continue;
            }
            double len = p.distanceTo(q);
            if (len < 1.0E-6) continue;
            // Integer period counter: always terminates (a floating-point "advance by the remainder" loop can stall
            // when the remainder rounds to ~1e-17 — that froze the game in playtest 2).
            for (long k = (long) Math.floor(arc / period); k * period < arc + len; k++) {
                double from = Math.max(arc, k * period) - arc;
                double to = Math.min(arc + len, k * period + DASH) - arc;
                if (to <= from) continue;
                Vec3 s0 = p.lerp(q, from / len), e0 = p.lerp(q, to / len);
                segment(pose, lines, s0.x, s0.y, s0.z, e0.x, e0.y, e0.z, c);
            }
            arc += len;
        }
    }

    private static Vec3 centre(LevelGridWorld world, Cell c) {
        return new Vec3(c.x() + 0.5, c.y() + world.markHeight(c.x(), c.y(), c.z()) + PATH_LIFT, c.z() + 0.5);
    }

    private static void segment(PoseStack pose, VertexConsumer lines, double x0, double y0, double z0,
                                double x1, double y1, double z1, float[] c) {
        float dx = (float) (x1 - x0), dy = (float) (y1 - y0), dz = (float) (z1 - z0);
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1.0E-6F) return;
        dx /= len;
        dy /= len;
        dz /= len;
        PoseStack.Pose last = pose.last();
        lines.addVertex(last, (float) (x0 - camX), (float) (y0 - camY), (float) (z0 - camZ)).setColor(c[0], c[1], c[2], 1.0F).setNormal(last, dx, dy, dz);
        lines.addVertex(last, (float) (x1 - camX), (float) (y1 - camY), (float) (z1 - camZ)).setColor(c[0], c[1], c[2], 1.0F).setNormal(last, dx, dy, dz);
    }

    private static final class Colors {
        static final float[] WHITE = {1.0F, 1.0F, 1.0F};
        static final float[] GREEN = {0.45F, 1.0F, 0.45F};
        static final float[] ORANGE = {1.0F, 0.6F, 0.1F};
        static final float[] RED = {1.0F, 0.2F, 0.2F};
        static final float[] YELLOW = {1.0F, 0.95F, 0.25F};
        static final float[] GREY = {0.65F, 0.65F, 0.65F};
        static final float[] TARGET = {1.0F, 0.35F, 1.0F};
    }
}
