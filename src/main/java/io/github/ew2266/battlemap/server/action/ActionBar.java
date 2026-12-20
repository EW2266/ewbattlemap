package io.github.ew2266.battlemap.server.action;

import io.github.ew2266.battlemap.api.event.ItemCostEvent;
import io.github.ew2266.battlemap.rules.turn.Encounter;
import io.github.ew2266.battlemap.rules.turn.TurnBudget;
import io.github.ew2266.battlemap.server.encounter.CombatEncounter;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;

/**
 * Builds a player's action bar from the two hands and the turn budget (docs/proposals/action-bar.md "Actions").
 * Order: Attack, Off-hand attack, Mace smash, Shoot, Throw, Use, Place, Pull (main hand before off hand), Dodge, Jump, Dash,
 * End turn.
 * Entries that apply but cannot be used now are sent disabled with the reason. Pure query; server thread.
 */
public final class ActionBar {
    private ActionBar() { }

    /**
     * The bar for {@code player}: empty unless it is their turn in {@code enc}. Without an encounter ({@code null}) the
     * actions that make sense in real time, all free (shown in the tactical view only). Public for GameTests.
     */
    public static ActionBarPayload build(@Nullable CombatEncounter enc, ServerPlayer player) {
        boolean free = enc == null;
        if (free ? player.isSpectator() || !player.isAlive() : enc.isEnded() || !enc.isActing(player)) return ActionBarPayload.EMPTY;
        TurnBudget budget = free ? null : enc.currentBudget().orElse(null);
        if (!free && budget == null) return ActionBarPayload.EMPTY;
        boolean action = free || budget.hasAction();
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        List<ActionBarPayload.Entry> list = new ArrayList<>();

        list.add(entry(ActionKind.ATTACK, false, main, action ? null : Reasons.noAction()));

        if (!free && !off.isEmpty() && ActionItems.offHandAttackAllowed(player)) {
            Component reason = null;
            if (!enc.hasAttackedThisTurn(player)) reason = Reasons.attackFirst();
            else if (enc.offHandAttackUsed(player)) reason = Reasons.offHandUsed();
            else if (!enc.hasBonusActionLeft(player)) reason = Reasons.noBonusAction();
            list.add(entry(ActionKind.OFFHAND_ATTACK, true, off, reason));
        }

        if (!free && ActionItems.isMace(main)) {
            Component reason = !action ? Reasons.noAction()
                : MeleeActions.anySmashTarget(enc, player) ? null : Reasons.noSmashTarget();
            list.add(entry(ActionKind.MACE_SMASH, false, main, reason));
        }

        for (boolean offHand : new boolean[] {false, true}) {
            ItemStack stack = offHand ? off : main;
            if (ActionItems.isShooter(stack)) {
                Component reason = !action ? Reasons.noAction()
                    : player.getCooldowns().isOnCooldown(stack.getItem()) ? Reasons.cooldown()
                    : !ActionItems.hasAmmo(player, stack) ? Reasons.noAmmo() : null;
                list.add(entry(ActionKind.SHOOT, offHand, stack, reason));
            }
        }
        for (boolean offHand : new boolean[] {false, true}) {
            ItemStack stack = offHand ? off : main;
            if (ActionItems.isThrowable(stack)) {
                Component reason = !action ? Reasons.noAction()
                    : player.getCooldowns().isOnCooldown(stack.getItem()) ? Reasons.cooldown()
                    : ActionItems.isRiptide(player, stack) ? Reasons.riptide() : null;
                list.add(entry(ActionKind.THROW, offHand, stack, reason));
            }
        }
        for (boolean offHand : new boolean[] {false, true}) {
            ItemStack stack = offHand ? off : main;
            if (ActionItems.isUsable(stack)) {
                ItemCostEvent.Cost cost = free ? ItemCostEvent.Cost.NONE : ItemCosts.cost(enc, player, stack, ItemCostEvent.Use.CONSUME);
                Component reason = free ? null : ItemCosts.refusal(enc, player, cost, ItemCostEvent.Use.CONSUME);
                if (reason == null) {
                    reason = player.getCooldowns().isOnCooldown(stack.getItem()) ? Reasons.cooldown()
                        : ActionItems.cannotEat(player, stack) ? Reasons.notHungry() : null;
                }
                list.add(entry(ActionKind.USE, offHand, stack, switch (cost) {
                    case ACTION -> ActionKind.Cost.ACTION;
                    case BONUS_ACTION -> ActionKind.Cost.BONUS_ACTION;
                    default -> ActionKind.Cost.NONE;
                }, reason));
            }
        }
        for (boolean offHand : new boolean[] {false, true}) {
            ItemStack stack = offHand ? off : main;
            if (ItemCosts.isPlaceAction(stack)) {
                list.add(entry(ActionKind.PLACE, offHand, stack, action ? null : Reasons.noAction()));
            } else if (stack.getItem() instanceof FishingRodItem) {
                list.add(entry(ActionKind.PULL, offHand, stack, action ? null : Reasons.noAction()));
            }
        }

        boolean shieldOff = ActionItems.isShield(off);
        if (!free && (shieldOff || ActionItems.isShield(main))) {
            list.add(entry(ActionKind.DODGE, shieldOff, shieldOff ? off : main, action ? null : Reasons.noAction()));
        }

        list.add(new ActionBarPayload.Entry(ActionKind.JUMP, false, ItemStack.EMPTY, ActionKind.JUMP.cost(),
            jumpRefusal(enc, player) == null, orEmpty(jumpRefusal(enc, player)), (float) LeapAction.range(enc, player)));
        if (free) {
            list.replaceAll(e -> new ActionBarPayload.Entry(e.kind(), e.offHand(), e.icon(), ActionKind.Cost.NONE, e.enabled(), e.reason(), e.range()));
        } else {
            list.add(entry(ActionKind.DASH, false, ItemStack.EMPTY, action ? null : Reasons.noAction()));
            list.add(entry(ActionKind.END_TURN, false, ItemStack.EMPTY,
                enc.phase() == Encounter.Phase.RESOLVING ? Reasons.pending() : null));
        }
        if (list.size() > ActionBarPayload.MAX_ENTRIES) list = list.subList(0, ActionBarPayload.MAX_ENTRIES);
        return new ActionBarPayload(list);
    }

    private static ActionBarPayload.Entry entry(ActionKind kind, boolean offHand, ItemStack icon, @Nullable Component reason) {
        return entry(kind, offHand, icon, kind.cost(), reason);
    }

    private static ActionBarPayload.Entry entry(ActionKind kind, boolean offHand, ItemStack icon, ActionKind.Cost cost,
                                                @Nullable Component reason) {
        return new ActionBarPayload.Entry(kind, offHand, icon.copy(), cost, reason == null, orEmpty(reason), 0);
    }

    private static Component orEmpty(@Nullable Component reason) {
        return reason == null ? Component.empty() : reason;
    }

    /** Why the player can't take the Jump action now, or null. */
    @Nullable
    static Component jumpRefusal(@Nullable CombatEncounter enc, ServerPlayer player) {
        return enc == null ? null : !enc.hasBonusActionLeft(player) ? Reasons.noBonusAction() : !LeapAction.hasMovement(player) ? Reasons.noMovement() : null;
    }

    /** Same buttons (ItemStack has no value equality, so icons are compared with ItemStack.matches). */
    public static boolean same(ActionBarPayload a, ActionBarPayload b) {
        if (a.entries().size() != b.entries().size()) return false;
        for (int i = 0; i < a.entries().size(); i++) {
            ActionBarPayload.Entry x = a.entries().get(i), y = b.entries().get(i);
            if (x.kind() != y.kind() || x.offHand() != y.offHand() || x.enabled() != y.enabled() || x.cost() != y.cost() || x.range() != y.range()
                || !ItemStack.matches(x.icon(), y.icon()) || !x.reason().equals(y.reason())) {
                return false;
            }
        }
        return true;
    }

    /** Disabled-entry reasons and action failure messages ({@code ewbattlemap.action.*}, shared turn keys reused). */
    static final class Reasons {
        private Reasons() { }

        static Component noAction() { return msg("ewbattlemap.turn.no_action", "You have already used your action this turn."); }
        static Component notInCombat() { return msg("ewbattlemap.turn.not_in_combat", "You are not in combat."); }
        static Component notYourTurn() { return msg("ewbattlemap.turn.not_your_turn", "It is not your turn."); }
        static Component pending() { return msg("ewbattlemap.turn.pending", "Wait: a projectile from your turn has not landed yet."); }
        static Component attackFirst() { return msg("ewbattlemap.action.attack_first", "Take the Attack action first."); }
        static Component offHandUsed() { return msg("ewbattlemap.action.offhand_used", "You have already made your off-hand attack this turn."); }
        static Component offHandNotAllowed() { return msg("ewbattlemap.action.offhand_not_allowed", "Your off-hand item can't make an off-hand attack."); }
        static Component noBonusAction() { return msg("ewbattlemap.action.no_bonus_action", "You have no bonus action left this turn."); }
        static Component tooSoon() { return msg("ewbattlemap.action.too_soon", "Wait a moment."); }
        static Component noMovement() { return msg("ewbattlemap.action.no_movement", "You need 2 blocks of movement to jump."); }
        static Component noSmashTarget() { return msg("ewbattlemap.action.no_smash_target", "No creature 2+ blocks below you within a leap."); }
        static Component cooldown() { return msg("ewbattlemap.action.cooldown", "That item is cooling down."); }
        static Component noAmmo() { return msg("ewbattlemap.action.no_ammo", "You have no ammunition."); }
        static Component riptide() { return msg("ewbattlemap.action.riptide", "A Riptide trident can't be thrown."); }
        static Component notHungry() { return msg("ewbattlemap.action.not_hungry", "You are not hungry."); }
        static Component wrongItem() { return msg("ewbattlemap.action.wrong_item", "You don't hold the item for that action."); }
        static Component noTarget() { return msg("ewbattlemap.action.no_target", "Pick a target first."); }
        static Component badTarget() { return msg("ewbattlemap.action.bad_target", "That is not a valid target."); }
        static Component blocked() { return msg("ewbattlemap.action.blocked", "Blocks are in the way."); }
        static Component noLineOfSight() { return msg("ewbattlemap.action.no_line_of_sight", "You can't see the target."); }
        static Component outOfRange() { return msg("ewbattlemap.action.out_of_range", "The target is out of range."); }
        static Component outOfReach() { return msg("ewbattlemap.action.out_of_reach", "The target is out of reach."); }
        static Component nothingHappened() { return msg("ewbattlemap.action.nothing_happened", "Nothing happened."); }
        static Component noShield() { return msg("ewbattlemap.action.no_shield", "You need a shield in that hand."); }
        static Component dodging() { return msg("ewbattlemap.action.dodging", "Dodge: you are dodging until your next turn."); }
        static Component armorInCombat() { return msg("ewbattlemap.action.armor_in_combat", "You can't change armor during a fight."); }
        static Component forbidden() { return msg("ewbattlemap.action.forbidden", "You can't do that during a fight."); }
        static Component cannotPlace() { return msg("ewbattlemap.action.cannot_place", "You can't place that there."); }
        static Component cannotSmash() { return msg("ewbattlemap.action.cannot_smash", "You can't leap down onto that creature from here."); }

        private static Component msg(String key, String fallback) {
            return Component.translatableWithFallback(key, fallback);
        }
    }
}
