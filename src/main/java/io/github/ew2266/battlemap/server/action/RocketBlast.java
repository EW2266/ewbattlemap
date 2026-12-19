package io.github.ew2266.battlemap.server.action;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Firework rockets shot from a crossbow (user decision 2026-12-19): a rocket with stars explodes, so it can also be aimed
 * at a block, and the client previews the blast. The damage itself is vanilla's. Both sides (no client classes).
 */
public final class RocketBlast {
    /** Blast radius in blocks (FireworkRocketEntity.dealExplosionDamage L235-239). */
    public static final double RADIUS = 5.0;
    /** Launch speed in blocks per tick (CrossbowItem.FIREWORK_POWER L54; rockets have no drag or gravity). */
    private static final double SPEED = 1.6;

    private RocketBlast() { }

    /** The rocket {@code shooter} fires next: the loaded one, or the one it would load. Empty if not a rocket. */
    public static ItemStack rocket(Player player, ItemStack shooter) {
        if (!(shooter.getItem() instanceof CrossbowItem)) return ItemStack.EMPTY;
        ChargedProjectiles charged = shooter.getOrDefault(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY);
        ItemStack ammo = charged.isEmpty() ? player.getProjectile(shooter) : charged.getItems().get(0);
        return ammo.is(Items.FIREWORK_ROCKET) ? ammo : ItemStack.EMPTY;
    }

    /** The next shot is a rocket with at least one star (without stars it does not explode: L219-228). */
    public static boolean explodes(Player player, ItemStack shooter) {
        Fireworks fireworks = rocket(player, shooter).get(DataComponents.FIREWORKS);
        return fireworks != null && !fireworks.explosions().isEmpty();
    }

    /** Blocks a rocket surely flies before it burns out (lifetime L49-62: at least 10 ticks per flight level + 10). */
    public static double reach(ItemStack rocket) {
        Fireworks fireworks = rocket.get(DataComponents.FIREWORKS);
        return SPEED * 10 * (1 + (fireworks == null ? 0 : fireworks.flightDuration()));
    }

    /** Where the bar aims at a block: the middle of its top face. */
    public static Vec3 aimPoint(BlockPos block) {
        return new Vec3(block.getX() + 0.5, block.getY() + 1.0, block.getZ() + 0.5);
    }

    /** Where the bar aims at a creature: its middle. */
    public static Vec3 aimPoint(LivingEntity target) {
        return new Vec3(target.getX(), target.getY(0.5), target.getZ());
    }

    /** Creatures a blast at {@code center} hurts, the shooter included: vanilla's distance and cover test (L238-249). */
    public static List<LivingEntity> affected(Level level, Vec3 center, Entity context) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(RADIUS + 1),
            e -> e.isAlive() && !e.isSpectator() && e.distanceToSqr(center) <= RADIUS * RADIUS && exposed(level, center, e, context));
    }

    private static boolean exposed(Level level, Vec3 center, LivingEntity e, Entity context) {
        // Start just off the surface, or a blast on the ground would be covered by the ground itself.
        Vec3 from = center.add(0, 0.05, 0);
        for (int i = 0; i < 2; i++) {
            Vec3 to = new Vec3(e.getX(), e.getY(0.5 * i), e.getZ());
            if (level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, context))
                .getType() == HitResult.Type.MISS) return true;
        }
        return false;
    }
}
