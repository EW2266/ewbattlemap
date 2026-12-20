package io.github.ew2266.battlemap.api.event;

import io.github.ew2266.battlemap.api.EncounterView;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Asks what using or equipping an item costs a player in an encounter. Posted when the action bar is built, before the
 * item is used and when the cost is paid, so listeners must only answer ({@link #setCost}), not act. Anything but
 * {@link Cost#NONE} is possible only on the player's own turn.
 */
public final class ItemCostEvent extends EncounterEvent {
    public enum Use {
        /** Eating or drinking. Default: the action. */
        CONSUME,
        /** Putting on, taking off or swapping something in an armor slot. Default: free. */
        ARMOR,
        /** Putting a shield into the off hand or taking it out. Default: free. */
        SHIELD
    }

    public enum Cost { NONE, ACTION, BONUS_ACTION, FORBIDDEN }

    private final ServerPlayer player;
    private final ItemStack stack;
    private final Use use;
    private Cost cost;

    public ItemCostEvent(EncounterView encounter, ServerPlayer player, ItemStack stack, Use use) {
        super(encounter);
        this.player = player;
        this.stack = stack;
        this.use = use;
        this.cost = use == Use.CONSUME ? Cost.ACTION : Cost.NONE;
    }

    public ServerPlayer getPlayer() { return player; }
    /** The item used, put on or taken off (do not modify). */
    public ItemStack getStack() { return stack; }
    public Use getUse() { return use; }

    public Cost getCost() { return cost; }
    public void setCost(Cost value) { this.cost = java.util.Objects.requireNonNull(value); }
}
