package io.github.ew2266.battlemap.server.action;

import io.github.ew2266.battlemap.api.event.OffHandAttackEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Which held items give which action-bar actions (docs/proposals/action-bar.md "Actions"). Vanilla items only.
 * Server thread (the bar builder, the action handler and the encounter hooks share these checks).
 */
public final class ActionItems {
    private ActionItems() { }

    /** Bow or crossbow (SHOOT). */
    public static boolean isShooter(ItemStack stack) {
        return stack.getItem() instanceof ProjectileWeaponItem;
    }

    /** Trident, snowball, egg, wind charge, splash or lingering potion (THROW). */
    public static boolean isThrowable(ItemStack stack) {
        return stack.is(Items.TRIDENT) || stack.is(Items.SNOWBALL) || stack.is(Items.EGG) || stack.is(Items.WIND_CHARGE)
            || stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION);
    }

    /**
     * Food or a drink (USE): vanilla items whose use animation is eating or drinking (food, potions, milk, honey,
     * ominous bottle). Ender pearls are not offered: the movement gate cancels pearl teleports in combat
     * (server.movement.MovementEvents#onEnderPearl).
     */
    public static boolean isUsable(ItemStack stack) {
        if (stack.isEmpty()) return false;
        UseAnim anim = stack.getUseAnimation();
        return anim == UseAnim.EAT || anim == UseAnim.DRINK;
    }

    /** A shield (DODGE): anything that can block like a shield. */
    public static boolean isShield(ItemStack stack) {
        return !stack.isEmpty() && stack.canPerformAction(ItemAbilities.SHIELD_BLOCK);
    }

    public static boolean isMace(ItemStack stack) {
        return stack.is(Items.MACE);
    }

    /** Vanilla default of {@link OffHandAttackEvent}: the off hand holds a sword, axe, mace or trident. */
    public static boolean isMeleeWeapon(ItemStack stack) {
        return stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES) || stack.is(Items.MACE) || stack.is(Items.TRIDENT);
    }

    /** Posts {@link OffHandAttackEvent} (vanilla default {@link #isMeleeWeapon}) for what the entity holds now. */
    public static boolean offHandAttackAllowed(LivingEntity entity) {
        ItemStack off = entity.getOffhandItem();
        if (off.isEmpty()) return false;
        return NeoForge.EVENT_BUS.post(new OffHandAttackEvent(entity, entity.getMainHandItem(), off, isMeleeWeapon(off)))
            .isAllowed();
    }

    /** The bow / crossbow can fire now: a loaded crossbow, or ammo to draw (creative: always). */
    public static boolean hasAmmo(Player player, ItemStack shooter) {
        if (shooter.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(shooter)) return true;
        return !player.getProjectile(shooter).isEmpty();
    }

    /** A Riptide trident launches its thrower instead of being thrown (TridentItem.releaseUsing L83-84). */
    public static boolean isRiptide(Player player, ItemStack stack) {
        return stack.is(Items.TRIDENT) && EnchantmentHelper.getTridentSpinAttackStrength(stack, player) > 0.0F;
    }

    /** Food the player cannot eat now (vanilla Item.use refuses it when not hungry). */
    public static boolean cannotEat(Player player, ItemStack stack) {
        FoodProperties food = stack.get(DataComponents.FOOD);
        return food != null && !player.canEat(food.canAlwaysEat());
    }
}
