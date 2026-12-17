package io.github.ew2266.battlemap.api.event;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.Event;

/**
 * Asks for an entity's combat numbers when it enters an encounter (players too). The engine fills vanilla defaults
 * first; listeners overwrite what they know, in event priority order, so a later (lower priority) listener wins.
 * <p>
 * Vanilla defaults: initiative bonus 0, tie-breaker 0; speed = config {@code playerSpeedBlocks} × 5 ft for players,
 * and for mobs derived from the base {@code movement_speed} attribute (see {@code EncounterSettings}).
 */
public final class CombatantStatsEvent extends Event {
    private final LivingEntity entity;
    private int initiativeBonus;
    private int tieBreaker;
    private int speedFeet;

    public CombatantStatsEvent(LivingEntity entity, int initiativeBonus, int tieBreaker, int speedFeet) {
        this.entity = entity;
        this.initiativeBonus = initiativeBonus;
        this.tieBreaker = tieBreaker;
        this.speedFeet = speedFeet;
    }

    public LivingEntity getEntity() { return entity; }

    /** Added to the d20 initiative roll. */
    public int getInitiativeBonus() { return initiativeBonus; }
    public void setInitiativeBonus(int bonus) { this.initiativeBonus = bonus; }

    /** Breaks initiative ties, higher first (fifth edition: Dexterity modifier). */
    public int getTieBreaker() { return tieBreaker; }
    public void setTieBreaker(int value) { this.tieBreaker = value; }

    /** Movement per turn in feet (5 ft = 1 block). Clamped to at least 0. */
    public int getSpeedFeet() { return speedFeet; }
    public void setSpeedFeet(int feet) { this.speedFeet = Math.max(0, feet); }
}
