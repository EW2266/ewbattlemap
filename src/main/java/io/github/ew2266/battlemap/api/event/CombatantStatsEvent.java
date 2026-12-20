package io.github.ew2266.battlemap.api.event;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.Event;

/**
 * Asks for an entity's combat numbers when it enters an encounter (players too). The engine fills vanilla defaults
 * first; listeners overwrite what they know, in event priority order, so a later (lower priority) listener wins.
 * <p>
 * Vanilla defaults: initiative bonus 0, tie-breaker 0; speed = config {@code playerSpeedBlocks} × 5 ft for players,
 * and for mobs derived from the base {@code movement_speed} attribute (see {@code EncounterSettings}); fly and swim
 * speeds from config ({@code mobFlySpeedFeet}, {@code mobSwimSpeedFeet}); surprised / initiative advantage as the engine
 * detected them when the encounter started (always false for creatures joining later; see design.md "Surprise").
 * The event is also posted at the start of each turn to read the speeds and the swim cost.
 * Speeds are without the Speed and Slowness effects: the engine applies those on top.
 */
public final class CombatantStatsEvent extends Event {
    private final LivingEntity entity;
    private int initiativeBonus;
    private int tieBreaker;
    private int speedFeet;
    private int flySpeedFeet;
    private int swimSpeedFeet;
    private double swimCost = 1;
    private boolean surprised;
    private boolean initiativeAdvantage;

    public CombatantStatsEvent(LivingEntity entity, int initiativeBonus, int tieBreaker, int speedFeet) {
        this(entity, initiativeBonus, tieBreaker, speedFeet, 0, 0, false, false);
    }

    public CombatantStatsEvent(LivingEntity entity, int initiativeBonus, int tieBreaker, int speedFeet, int flySpeedFeet,
                               int swimSpeedFeet, boolean surprised, boolean initiativeAdvantage) {
        this.entity = entity;
        this.initiativeBonus = initiativeBonus;
        this.tieBreaker = tieBreaker;
        this.speedFeet = speedFeet;
        this.flySpeedFeet = flySpeedFeet;
        this.swimSpeedFeet = swimSpeedFeet;
        this.surprised = surprised;
        this.initiativeAdvantage = initiativeAdvantage;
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

    /** Flying movement per turn in feet, used while the mob flies (players: unused). Clamped to at least 0. */
    public int getFlySpeedFeet() { return flySpeedFeet; }
    public void setFlySpeedFeet(int feet) { this.flySpeedFeet = Math.max(0, feet); }

    /** Swimming movement per turn in feet, used while the mob swims (players: unused). Clamped to at least 0. */
    public int getSwimSpeedFeet() { return swimSpeedFeet; }
    public void setSwimSpeedFeet(int feet) { this.swimSpeedFeet = Math.max(0, feet); }

    /**
     * Blocks of walking movement that swimming one block costs a creature without a swim speed. Default 1. Players always pay
     * it; a mob with a cost above 1 swims with its walking speed instead of {@link #getSwimSpeedFeet()}. Wading is walking.
     */
    public double getSwimCost() { return swimCost; }
    public void setSwimCost(double cost) { this.swimCost = Double.isFinite(cost) ? Math.max(1, cost) : 1; }

    /** Surprised when the encounter started: Disadvantage on initiative (SRD 5.2.1), or a lost first turn (CLASSIC). */
    public boolean isSurprised() { return surprised; }
    public void setSurprised(boolean value) { this.surprised = value; }

    /** Advantage on the initiative roll (default: Invisible when the encounter started, SRD 5.2.1 Invisible). */
    public boolean hasInitiativeAdvantage() { return initiativeAdvantage; }
    public void setInitiativeAdvantage(boolean value) { this.initiativeAdvantage = value; }
}
