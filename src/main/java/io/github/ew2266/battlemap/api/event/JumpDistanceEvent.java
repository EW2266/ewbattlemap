package io.github.ew2266.battlemap.api.event;

import io.github.ew2266.battlemap.api.EncounterView;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;

/**
 * Asks how far a player leaps with the Jump action, in blocks (1 block = 5 ft). Default: 4, run-up or not. Posted
 * every tick of the player's turn and outside encounters (the action bar shows the range) and again when they jump, so keep listeners cheap.
 */
public final class JumpDistanceEvent extends Event {
    @Nullable private final EncounterView encounter;
    private final ServerPlayer player;
    private final boolean runningStart;
    private double blocks;

    public JumpDistanceEvent(@Nullable EncounterView encounter, ServerPlayer player, boolean runningStart, double blocks) {
        this.encounter = encounter;
        this.player = player;
        this.runningStart = runningStart;
        setBlocks(blocks);
    }

    /** The encounter the player is in, or null when they act outside one (tactical view). */
    @Nullable
    public EncounterView getEncounter() { return encounter; }

    public ServerPlayer getPlayer() { return player; }

    /** The player walked at least 2 blocks (10 ft) this turn since their last leap; always true outside an encounter. */
    public boolean hasRunningStart() { return runningStart; }

    public double getBlocks() { return blocks; }

    /** Clamped to 0..16. */
    public void setBlocks(double value) { this.blocks = Double.isNaN(value) ? 0 : Math.min(16, Math.max(0, value)); }
}
