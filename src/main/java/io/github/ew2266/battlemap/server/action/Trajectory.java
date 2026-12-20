package io.github.ew2266.battlemap.server.action;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalDouble;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Finds a flight that no block is in the way of (user decision 2026-12-19): straight at the target if that is free, else the
 * lowest arc over what is in front, shot with less speed so that it stays low and accurate ({@link LobbedShot}).
 */
public final class Trajectory {
    /** Launch: where to look, and which part of the full launch speed to use. */
    public record Shot(Vec3 aim, double pitch, double speed) { }

    private record Arc(Shot shot, List<Vec3> path, double top) { }

    private static final double[] SPEEDS = {1, 0.85, 0.7, 0.6, 0.5, 0.42, 0.35, 0.3, 0.25};
    /** Room kept around the flight, because vanilla shots scatter a little; not at its very start and end. */
    private static final double MARGIN = 0.3;
    private static final double MARGIN_ENDS = 0.8;

    private Trajectory() { }

    /** The parts of a creature the bar aims at: its middle, else its upper body. */
    public static List<Vec3> aimPoints(LivingEntity target) {
        return List.of(RocketBlast.aimPoint(target), new Vec3(target.getX(), target.getY(0.85), target.getZ()));
    }

    /** No part of the target can be seen: not its eyes, middle or feet. */
    public static boolean hidden(LivingEntity viewer, LivingEntity target) {
        if (viewer.hasLineOfSight(target)) return false;
        Vec3 eye = viewer.getEyePosition();
        return !clear(viewer.level(), viewer, eye, RocketBlast.aimPoint(target), null)
            && !clear(viewer.level(), viewer, eye, target.position().add(0, 0.1, 0), null);
    }

    /** The shot to take from {@code from}, or null if blocks are in every way. {@code block}: the block aimed at, if any. */
    @Nullable
    public static Shot find(Level level, Entity shooter, Vec3 from, List<Vec3> aims, @Nullable BlockPos block, AutoAim.Ballistics flight) {
        List<Arc> flat = new ArrayList<>(), lobs = new ArrayList<>();
        for (Vec3 aim : aims) {
            for (double speed : flight.straight() ? new double[] {1} : SPEEDS) {
                AutoAim.Ballistics b = flight.slowed(speed);
                OptionalDouble low = AutoAim.pitch(from, aim, b);
                if (low.isPresent()) (speed == 1 ? flat : lobs).add(arc(from, aim, low.getAsDouble(), speed, b));
                OptionalDouble high = flight.straight() ? OptionalDouble.empty() : AutoAim.highPitch(from, aim, b);
                if (high.isPresent()) lobs.add(arc(from, aim, high.getAsDouble(), speed, b));
            }
        }
        lobs.sort(Comparator.comparingDouble(Arc::top));
        for (double margin : new double[] {MARGIN, 0}) {
            for (List<Arc> arcs : List.of(flat, lobs)) {
                for (Arc arc : arcs) if (clear(level, shooter, arc.path(), block, margin)) return arc.shot();
            }
        }
        return null;
    }

    private static Arc arc(Vec3 from, Vec3 aim, double pitch, double speed, AutoAim.Ballistics b) {
        List<Vec3> path = AutoAim.path(from, aim, pitch, b);
        return new Arc(new Shot(aim, pitch, speed), path, path.stream().mapToDouble(Vec3::y).max().orElse(from.y));
    }

    private static boolean clear(Level level, Entity shooter, List<Vec3> path, @Nullable BlockPos block, double margin) {
        Vec3 start = path.get(0), end = path.get(path.size() - 1);
        Vec3 side = end.subtract(start).multiply(1, 0, 1).normalize().yRot((float) (Math.PI / 2)).scale(margin);
        for (int i = 1; i < path.size(); i++) {
            Vec3 a = path.get(i - 1), b = path.get(i);
            if (!clear(level, shooter, a, b, block)) return false;
            if (margin == 0 || a.distanceTo(start) < MARGIN_ENDS || b.distanceTo(end) < MARGIN_ENDS) continue;
            for (Vec3 off : List.of(new Vec3(0, -margin, 0), new Vec3(0, margin, 0), side, side.scale(-1))) {
                if (!clear(level, shooter, a.add(off), b.add(off), block)) return false;
            }
        }
        return true;
    }

    private static boolean clear(Level level, Entity shooter, Vec3 a, Vec3 b, @Nullable BlockPos block) {
        BlockHitResult hit = level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(block);
    }
}
