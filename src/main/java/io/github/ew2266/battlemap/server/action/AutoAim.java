package io.github.ew2266.battlemap.server.action;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Auto-aim for the action bar's SHOOT / THROW: the pitch that makes a vanilla projectile, shot from the player's
 * rotation at full strength, pass through the aim point. Simulates the vanilla flight (no randomness): each tick the
 * projectile moves by its velocity, then the velocity is scaled by the drag and gravity is subtracted
 * (AbstractArrow.tick L272-300, ThrowableProjectile.tick L52-72). The launch direction is built as in
 * Projectile.shootFromRotation (L168-172), including the -20° pitch offset of thrown potions
 * (ThrowablePotionItem L27). Vanilla inaccuracy (1.0) still applies to the real shot.
 */
public final class AutoAim {
    /** Farthest target accepted, in blocks (sanity cap; the flight simulation decides real reach). */
    public static final double MAX_RANGE = 64.0;

    /**
     * Vanilla flight of one projectile kind.
     *
     * @param speed       launch speed (blocks/tick)
     * @param gravity     per tick (AbstractArrow / ThrownPotion 0.05, ThrowableProjectile 0.03)
     * @param drag        velocity factor per tick in air (0.99)
     * @param pitchOffset added to the vertical launch angle only (thrown potions: -20)
     * @param straight    flies straight (wind charge, firework rocket): aim directly
     */
    public record Ballistics(double speed, double gravity, double drag, float pitchOffset, boolean straight) {
        /** The same projectile launched with only a part of its speed. */
        Ballistics slowed(double factor) { return new Ballistics(speed * factor, gravity, drag, pitchOffset, straight); }

        static Ballistics arc(double speed, double gravity) { return new Ballistics(speed, gravity, 0.99, 0, false); }
    }

    private AutoAim() { }

    /** The flight of what this held item launches (a crossbow: {@code rocket} or arrow), or null if nothing the bar knows. */
    public static Ballistics of(ItemStack stack, boolean rocket) {
        if (stack.is(Items.BOW)) return Ballistics.arc(3.0, 0.05);               // BowItem L40: power 1 * 3.0
        if (stack.getItem() instanceof CrossbowItem) {                           // CrossbowItem L94-96
            if (rocket) return new Ballistics(1.6, 0, 1, 0, true);
            return Ballistics.arc(3.15, 0.05);
        }
        if (stack.is(Items.TRIDENT)) return Ballistics.arc(2.5, 0.05);           // TridentItem L92, ThrownTrident drag 0.99
        if (stack.is(Items.SNOWBALL) || stack.is(Items.EGG) || stack.is(Items.ENDER_PEARL)) {
            return Ballistics.arc(1.5, 0.03);                                     // SnowballItem L39, EggItem L39, EnderpearlItem L39
        }
        if (stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION)) {
            return new Ballistics(0.5, 0.05, 0.99, -20.0F, false);                // ThrowablePotionItem L27, ThrownPotion L57
        }
        if (stack.is(Items.WIND_CHARGE)) return new Ballistics(1.5, 0, 1, 0, true); // WindChargeItem L30, no gravity
        return null;
    }

    /** Yaw (degrees, Minecraft convention) from {@code from} toward {@code to}. */
    public static float yaw(Vec3 from, Vec3 to) {
        double dx = to.x - from.x, dz = to.z - from.z;
        return (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
    }

    /**
     * Minecraft xRot (positive = down) that makes the projectile pass through {@code to}, choosing the flattest
     * arc; empty if it cannot reach.
     */
    public static OptionalDouble pitch(Vec3 from, Vec3 to, Ballistics b) {
        double dist = Math.hypot(to.x - from.x, to.z - from.z);
        double rise = to.y - from.y;
        if (dist > MAX_RANGE) return OptionalDouble.empty();
        if (b.straight() || dist < 1.0E-3) {
            return OptionalDouble.of(-Math.toDegrees(Math.atan2(rise, Math.max(dist, 1.0E-6))));
        }
        // Scan from steep down to steep up; the first angle whose arc reaches the target height is the flattest hit.
        double prev = Double.NaN;
        for (double x = 80; x >= -85; x -= 1.0) {
            double h = heightAt(dist, x, b);
            if (!Double.isNaN(h) && h >= rise) {
                if (Double.isNaN(prev)) return OptionalDouble.of(x);
                double lo = prev, hi = x; // heightAt(lo) < rise <= heightAt(hi)
                for (int i = 0; i < 30; i++) {
                    double mid = (lo + hi) / 2;
                    double hm = heightAt(dist, mid, b);
                    if (!Double.isNaN(hm) && hm >= rise) hi = mid; else lo = mid;
                }
                return OptionalDouble.of(hi);
            }
            prev = x;
        }
        return OptionalDouble.empty();
    }

    /** Like {@link #pitch}, but the steepest arc: up and down onto the target. Empty if it cannot reach. */
    static OptionalDouble highPitch(Vec3 from, Vec3 to, Ballistics b) {
        double dist = Math.hypot(to.x - from.x, to.z - from.z);
        double rise = to.y - from.y;
        if (dist > MAX_RANGE || dist < 1.0E-3) return OptionalDouble.empty();
        for (double x = -88; x <= 0; x += 1.0) {
            double h = heightAt(dist, x, b);
            if (Double.isNaN(h) || h < rise) continue;
            if (x == -88) return OptionalDouble.empty(); // even straight up goes too far
            double lo = x - 1, hi = x; // heightAt(lo) < rise <= heightAt(hi)
            for (int i = 0; i < 30; i++) {
                double mid = (lo + hi) / 2;
                double hm = heightAt(dist, mid, b);
                if (!Double.isNaN(hm) && hm >= rise) hi = mid; else lo = mid;
            }
            return OptionalDouble.of(hi);
        }
        return OptionalDouble.empty();
    }

    /** The points the projectile passes each tick, from {@code from} until it is level with {@code to}, which it ends at. */
    static List<Vec3> path(Vec3 from, Vec3 to, double xRot, Ballistics b) {
        List<Vec3> points = new ArrayList<>();
        points.add(from);
        Vec3 way = to.subtract(from).multiply(1, 0, 1);
        double dist = way.length();
        if (!b.straight() && dist > 1.0E-3) {
            way = way.scale(1 / dist);
            double horiz = Math.cos(Math.toRadians(xRot));
            double vert = -Math.sin(Math.toRadians(xRot + b.pitchOffset()));
            double len = Math.sqrt(horiz * horiz + vert * vert);
            double h = horiz / len * b.speed(), v = vert / len * b.speed();
            double px = h, py = v;
            for (int t = 0; t < 600 && px < dist; t++) {
                points.add(from.add(way.x * px, py, way.z * px));
                h *= b.drag();
                v = v * b.drag() - b.gravity();
                px += h;
                py += v;
            }
        }
        points.add(to);
        return points;
    }

    /** Height (relative to the launch point) at horizontal distance {@code dist}, or NaN if it never gets there. */
    static double heightAt(double dist, double xRot, Ballistics b) {
        double horiz = Math.cos(Math.toRadians(xRot));
        double vert = -Math.sin(Math.toRadians(xRot + b.pitchOffset()));
        double len = Math.sqrt(horiz * horiz + vert * vert);
        double h = horiz / len * b.speed(), v = vert / len * b.speed();
        double px = 0, py = 0;
        for (int t = 0; t < 600; t++) {
            double nx = px + h, ny = py + v;
            if (nx >= dist) {
                double f = (dist - px) / (nx - px);
                return py + (ny - py) * f;
            }
            px = nx;
            py = ny;
            h *= b.drag();
            v = v * b.drag() - b.gravity();
            if (h < 1.0E-4 || py < -256) break;
        }
        return Double.NaN;
    }
}
