package io.github.ew2266.battlemap.server.action;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * How long a bar action plays and when in it the action happens, in ticks (user decision 2026-12-29: every action shows
 * at least 2 seconds of what it does; eating and drinking take vanilla's time if that is longer). Shared by the server,
 * which acts at {@link #impact}, and the client, which draws the poses.
 */
public final class ActionTiming {
    /** The whole animation: 2 seconds. */
    public static final int MIN_TICKS = 40;
    /** A leap leaves the ground at this tick. */
    public static final int TAKE_OFF = 7;
    /** A bow, crossbow, trident or shield is raised at this tick. */
    public static final int RAISE = 4;
    /** Being pulled by a fishing rod takes this long, from the impact on. */
    public static final int PULL_TICKS = 14;

    private ActionTiming() { }

    public static int total(ActionKind kind, ItemStack stack, LivingEntity user) {
        return switch (kind) {
            case USE -> Math.max(MIN_TICKS, stack.getUseDuration(user));
            case SHOOT -> Math.max(MIN_TICKS, impact(kind, stack, user) + 12); // loading, aiming and lowering it again
            default -> MIN_TICKS;
        };
    }

    /** The tick at which the hit lands, the arrow flies, the food is eaten... */
    public static int impact(ActionKind kind, ItemStack stack, LivingEntity user) {
        return switch (kind) {
            case ATTACK, OFFHAND_ATTACK, PLACE -> 24;
            case MACE_SMASH -> 28;
            case JUMP -> 32;
            case SHOOT -> !(stack.getItem() instanceof CrossbowItem) ? 28 : CrossbowItem.isCharged(stack) ? 24 : 35;
            case THROW -> stack.is(Items.TRIDENT) ? 28 : 24;
            case PULL -> 22;
            case DODGE, DASH -> 12;
            case USE -> total(kind, stack, user);
            case END_TURN -> 0;
        };
    }

    /** When an unloaded crossbow is loaded. */
    public static int loaded(ItemStack crossbow, LivingEntity user) {
        return RAISE + Math.min(CrossbowItem.getChargeDuration(crossbow, user), 25);
    }
}
