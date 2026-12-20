package io.github.ew2266.battlemap.api.event;

import io.github.ew2266.battlemap.api.EncounterView;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A player is about to shoot or throw an item at a creature from the action bar. Cancel = the target
 * can't be attacked (out of range, or hidden): the player is told, nothing leaves the hand and no action is spent.
 */
public final class RangedActionEvent extends Event implements ICancellableEvent {
    @Nullable private final EncounterView encounter;
    private final ServerPlayer player;
    private final LivingEntity target;
    private final ItemStack stack;
    private final boolean targetHidden;

    public RangedActionEvent(@Nullable EncounterView encounter, ServerPlayer player, LivingEntity target, ItemStack stack,
                             boolean targetHidden) {
        this.encounter = encounter;
        this.player = player;
        this.target = target;
        this.stack = stack;
        this.targetHidden = targetHidden;
    }

    /** The encounter the player is in, or null when they act outside one (tactical view). */
    @Nullable
    public EncounterView getEncounter() { return encounter; }

    public ServerPlayer getPlayer() { return player; }
    public LivingEntity getTarget() { return target; }

    /** Blocks hide the whole target. By default it can still be hit if an arc over them is free. */
    public boolean isTargetHidden() { return targetHidden; }

    /** The bow, crossbow or thrown item. Don't change it. */
    public ItemStack getStack() { return stack; }
}
