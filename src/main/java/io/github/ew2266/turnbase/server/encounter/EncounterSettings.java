package io.github.ew2266.turnbase.server.encounter;

import io.github.ew2266.turnbase.rules.turn.SurpriseRule;

/**
 * Encounter tuning values. These are constants for now because a {@code ModConfigSpec} needs the mod container,
 * which only {@code TurnbaseEngine} (lead-owned) has. Each field maps 1:1 to a planned server config key
 * (see the comment on each field). Not final, so a later config loader can copy values in at server start.
 */
public final class EncounterSettings {
    private EncounterSettings() { }

    /** {@code encounter.radius}: participants are gathered within this many blocks of a trigger entity. */
    public static volatile double radius = 16.0;

    /** {@code encounter.leaveMargin}: a participant farther than radius + margin from every opponent is removed. */
    public static volatile double leaveMargin = 8.0;

    /** {@code encounter.playerTurnTimeoutTicks}: a player's turn ends automatically after this many ticks (60 s). */
    public static volatile int playerTurnTimeoutTicks = 60 * 20;

    /** {@code encounter.mobTurnTickLimit}: a mob's turn lasts at most this many ticks of live AI. */
    public static volatile int mobTurnTickLimit = 60;

    /**
     * {@code encounter.passiveMobTurnTickLimit}: turn length for a non-hostile participant with no target (passive mobs
     * never attack, so they would always use the full limit; user decision 2026-12-16: 1 s).
     */
    public static volatile int passiveMobTurnTickLimit = 20;

    /** {@code encounter.joinScanIntervalTicks}: how often mobs that wander into range mid-combat are added. */
    public static volatile int joinScanIntervalTicks = 20;

    /** {@code encounter.mobAttackGraceTicks}: after a mob's attack attempt, AI keeps running this long, then re-freezes. */
    public static volatile int mobAttackGraceTicks = 10;

    /** {@code encounter.projectileMaxFlightTicks}: a pending projectile resolves by force after this many ticks. */
    public static volatile int projectileMaxFlightTicks = 200;

    /** {@code encounter.playerSpeedBlocks}: placeholder movement per turn until character sheets load. */
    public static volatile double playerSpeedBlocks = 6.0;

    /** {@code encounter.mobSpeedBlocks}: placeholder movement per turn until stat blocks load (not enforced in v1). */
    public static volatile double mobSpeedBlocks = 6.0;

    /** {@code encounter.surpriseRule}: SRD 5.2.1 by default; CLASSIC is the opt-in variant. */
    public static volatile SurpriseRule surpriseRule = SurpriseRule.DEFAULT;

    /**
     * {@code encounter.playerAttackSpendsAction}: a player's melee attack on their own turn spends the action
     * (and is refused when the action is already spent).
     */
    public static volatile boolean playerAttackSpendsAction = true;
}
