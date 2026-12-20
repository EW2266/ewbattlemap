package io.github.ew2266.battlemap.api.event;

import io.github.ew2266.battlemap.api.EncounterView;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A player in an encounter is about to shoot or throw an item at a creature from the action bar. Cancel = the target is
 * out of range: the player is told, nothing leaves the hand and no action is spent.
 */
public final class RangedActionEvent extends EncounterEvent implements ICancellableEvent {
    private final ServerPlayer player;
    private final LivingEntity target;
    private final ItemStack stack;

    public RangedActionEvent(EncounterView encounter, ServerPlayer player, LivingEntity target, ItemStack stack) {
        super(encounter);
        this.player = player;
        this.target = target;
        this.stack = stack;
    }

    public ServerPlayer getPlayer() { return player; }
    public LivingEntity getTarget() { return target; }

    /** The bow, crossbow or thrown item. Don't change it. */
    public ItemStack getStack() { return stack; }
}
