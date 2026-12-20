package io.github.ew2266.battlemap.api.event;

import io.github.ew2266.battlemap.api.EncounterView;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * A player in an encounter is about to pull a creature with a fishing rod. Cancel = it resists: the action is spent, but
 * the creature stays where it is.
 */
public final class RodPullEvent extends EncounterEvent implements ICancellableEvent {
    private final ServerPlayer puller;
    private final LivingEntity target;
    private double blocks;

    public RodPullEvent(EncounterView encounter, ServerPlayer puller, LivingEntity target, double blocks) {
        super(encounter);
        this.puller = puller;
        this.target = target;
        this.blocks = blocks;
    }

    public ServerPlayer getPuller() { return puller; }
    public LivingEntity getTarget() { return target; }

    /** How far the creature is pulled at most (it stops next to the puller and at walls). */
    public double getBlocks() { return blocks; }
    public void setBlocks(double value) { this.blocks = Math.max(0, value); }
}
