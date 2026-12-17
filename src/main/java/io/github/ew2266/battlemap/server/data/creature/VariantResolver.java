package io.github.ew2266.battlemap.server.data.creature;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Panda;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.projectile.ProjectileUtil;

/**
 * Picks the stat block variant name and the held-weapon class from an entity's vanilla state. Sources (build/mcsrc):
 * <ul>
 *   <li>Slime and magma cube ({@code MagmaCube extends Slime}, monster/MagmaCube.java:22): {@code Slime#getSize()}
 *       (monster/Slime.java:102); sizes 1, 2, 4 → {@code size_1}, {@code size_2}, {@code size_4}, others → base.</li>
 *   <li>Rabbit: {@code Rabbit#getVariant() == Rabbit.Variant.EVIL} (animal/Rabbit.java:350, :622) → {@code killer}.</li>
 *   <li>Panda: {@code Panda#getVariant()} (animal/Panda.java:295-297), the gene vanilla uses for behaviour
 *       ({@code isLazy()}..{@code isAggressive()}, :299-322): the main gene, except a recessive main gene (brown, weak)
 *       whose hidden gene differs shows as normal (Gene#getVariantFromGenes, :763-769). Name = getSerializedName()
 *       (:757, names :731-737).</li>
 *   <li>Goat: {@code Goat#isScreamingGoat()} (animal/goat/Goat.java:363) → {@code screaming}.</li>
 * </ul>
 */
public final class VariantResolver {
    private VariantResolver() { }

    /** The variant name for this entity, or {@code null} for the base file. */
    public static String variantOf(LivingEntity entity) {
        if (entity instanceof Slime slime) {
            int size = slime.getSize();
            return size == 1 || size == 2 || size == 4 ? "size_" + size : null;
        }
        if (entity instanceof Rabbit rabbit) {
            return rabbit.getVariant() == Rabbit.Variant.EVIL ? "killer" : null;
        }
        if (entity instanceof Panda panda) {
            return panda.getVariant().getSerializedName();
        }
        if (entity instanceof Goat goat) {
            return goat.isScreamingGoat() ? "screaming" : null;
        }
        return null;
    }

    /**
     * True when the entity fights at range the way vanilla skeletons decide it (lead decision 2026-12-16, matching the
     * source of the {@code speed_by_held} values): a bow in the main hand, else in the off hand
     * (AbstractSkeleton#reassessWeaponGoal, monster/AbstractSkeleton.java:156-171; ProjectileUtil#getWeaponHoldingHand,
     * projectile/ProjectileUtil.java:170-172). A crossbow does not count: a skeleton holding one fights in melee.
     */
    public static boolean holdsRangedWeapon(LivingEntity entity) {
        ItemStack held = entity.getItemInHand(ProjectileUtil.getWeaponHoldingHand(entity, item -> item instanceof BowItem));
        return held.getItem() instanceof BowItem;
    }
}
