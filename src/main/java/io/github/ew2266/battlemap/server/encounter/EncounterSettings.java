package io.github.ew2266.battlemap.server.encounter;

import io.github.ew2266.battlemap.rules.turn.SurpriseRule;

/**
 * Encounter tuning values. Defaults here; the server config ({@code server.config.BattleMapServerConfig},
 * {@code ewbattlemap-server.toml}) copies its values in on load and reload. Each field names its config key.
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

    /** {@code encounter.playerSpeedBlocks}: player movement per turn when no {@code CombatantStatsEvent} listener sets it (6 = 30 ft). */
    public static volatile double playerSpeedBlocks = 6.0;

    /**
     * {@code encounter.mobBaseSpeedFeet}: default Speed (feet per turn) of a mob whose base movement_speed attribute is
     * 0.25; other mobs scale with the square of their attribute (CombatEncounter#vanillaSpeedFeet). Used when no
     * {@code CombatantStatsEvent} listener sets the speed. User decision 2026-12-16: mob speed from the vanilla attribute.
     */
    public static volatile int mobBaseSpeedFeet = 30;
    /** {@code encounter.mobFlySpeedFeet}: default fly speed (feet per turn) of a flying mob; lead choice 2026-12-16. */
    public static volatile int mobFlySpeedFeet = 60;
    /** {@code encounter.mobSwimSpeedFeet}: default swim speed (feet per turn) of a swimming mob; lead choice 2026-12-16. */
    public static volatile int mobSwimSpeedFeet = 30;
    /** {@code encounter.detectSurprise}: mark creatures that haven't noticed the other side as surprised at the start. */
    public static volatile boolean detectSurprise = true;

    /** {@code encounter.surpriseRule}: SRD 5.2.1 by default; CLASSIC is the opt-in variant. */
    public static volatile SurpriseRule surpriseRule = SurpriseRule.DEFAULT;

    /**
     * {@code encounter.playerAttackSpendsAction}: a player's melee attack on their own turn spends the action
     * (and is refused when the action is already spent).
     */
    public static volatile boolean playerAttackSpendsAction = true;
}
