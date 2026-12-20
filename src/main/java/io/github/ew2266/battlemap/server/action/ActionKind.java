package io.github.ew2266.battlemap.server.action;

/**
 * The built-in actions of the action bar (docs/proposals/action-bar.md). Shared by server and client (plain enum, no
 * client classes). Wire id = ordinal: only append new values. Lead-owned contract.
 */
public enum ActionKind {
    /** Melee attack with the main hand (empty = unarmed). Action. Target: creature (walk there first). */
    ATTACK(Cost.ACTION, Target.CREATURE),
    /** Bow or crossbow in a hand, with ammo: auto-aimed full-strength shot. Action. Target: creature. */
    SHOOT(Cost.ACTION, Target.CREATURE),
    /** Trident, snowball, egg, wind charge, splash/lingering potion in a hand: auto-aimed throw. Action. */
    THROW(Cost.ACTION, Target.CREATURE_OR_BLOCK),
    /** Food, drinkable potion, other usable item in a hand (vanilla use). Action. Target: self (ender pearl: block). */
    USE(Cost.ACTION, Target.SELF),
    /** Shield in a hand: Dodge until your next turn. Action. */
    DODGE(Cost.ACTION, Target.SELF),
    /** Melee weapon in the off hand, after ATTACK this turn. Bonus Action. Target: creature within reach. */
    OFFHAND_ATTACK(Cost.BONUS_ACTION, Target.CREATURE),
    /** Mace in the main hand, creature 2+ blocks below within a leap: leap down onto it and smash. Action + movement. */
    MACE_SMASH(Cost.ACTION, Target.CREATURE),
    /** Extra movement equal to your speed. Action. */
    DASH(Cost.ACTION, Target.NONE),
    /** End your turn. */
    END_TURN(Cost.NONE, Target.NONE),
    /** Block, bucket, flint and steel, fire charge or end crystal in a hand: place it on / empty it onto a block. Action. */
    PLACE(Cost.ACTION, Target.BLOCK),
    /** Fishing rod in a hand: pull a creature 2 blocks towards you. Action. */
    PULL(Cost.ACTION, Target.CREATURE),
    /** Big leap to a chosen cell ({@link LeapAction}). Bonus Action + movement. Target: the feet cell to land in. */
    JUMP(Cost.BONUS_ACTION, Target.CELL);

    /** What the action spends. */
    public enum Cost { ACTION, BONUS_ACTION, NONE }

    /** What the player picks after selecting the action. SELF/NONE run at once. */
    public enum Target { CREATURE, CREATURE_OR_BLOCK, BLOCK, CELL, SELF, NONE }

    private final Cost cost;
    private final Target target;

    ActionKind(Cost cost, Target target) {
        this.cost = cost;
        this.target = target;
    }

    public Cost cost() { return cost; }
    public Target target() { return target; }

    public static ActionKind byId(int id) {
        ActionKind[] all = values();
        if (id < 0 || id >= all.length) throw new IllegalArgumentException("unknown action " + id);
        return all[id];
    }
}
