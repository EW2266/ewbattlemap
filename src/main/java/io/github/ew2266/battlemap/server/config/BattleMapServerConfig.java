package io.github.ew2266.battlemap.server.config;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.rules.turn.SurpriseRule;
import io.github.ew2266.battlemap.server.encounter.EncounterSettings;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Server config {@code config/ewbattlemap-server.toml}; a copy in {@code <world>/serverconfig/} overrides it for that world
 * (ServerLifecycleHooks L96). Registered by {@link BattleMapMod}.
 * Values are copied into {@link EncounterSettings} on load and reload, so game code (and GameTests) keep reading the
 * plain static fields and never touch a spec value before the config is loaded.
 */
@EventBusSubscriber(modid = BattleMapMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class BattleMapServerConfig {
    private BattleMapServerConfig() { }

    public static final ModConfigSpec SPEC;

    private static final ModConfigSpec.DoubleValue RADIUS;
    private static final ModConfigSpec.DoubleValue LEAVE_MARGIN;
    private static final ModConfigSpec.IntValue PLAYER_TURN_TIMEOUT;
    private static final ModConfigSpec.IntValue MOB_TURN_TICKS;
    private static final ModConfigSpec.IntValue PASSIVE_MOB_TURN_TICKS;
    private static final ModConfigSpec.IntValue JOIN_SCAN_INTERVAL;
    private static final ModConfigSpec.IntValue MOB_ATTACK_GRACE;
    private static final ModConfigSpec.IntValue PROJECTILE_MAX_FLIGHT;
    private static final ModConfigSpec.DoubleValue PLAYER_SPEED;
    private static final ModConfigSpec.IntValue MOB_BASE_SPEED;
    private static final ModConfigSpec.IntValue MOB_FLY_SPEED;
    private static final ModConfigSpec.IntValue MOB_SWIM_SPEED;
    private static final ModConfigSpec.BooleanValue DETECT_SURPRISE;
    private static final ModConfigSpec.EnumValue<SurpriseRule> SURPRISE_RULE;
    private static final ModConfigSpec.BooleanValue PLAYER_ATTACK_SPENDS_ACTION;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Turn-based encounters").push("encounter");
        RADIUS = b.comment("Participants are gathered within this many blocks of the entity that starts the fight.")
            .defineInRange("radius", 16.0, 2.0, 64.0);
        LEAVE_MARGIN = b.comment("A participant farther than radius + leaveMargin blocks from every opponent leaves the encounter.")
            .defineInRange("leaveMargin", 8.0, 0.0, 64.0);
        PLAYER_TURN_TIMEOUT = b.comment("A player's turn ends automatically after this many ticks (20 ticks = 1 s). 0 = never.")
            .defineInRange("playerTurnTimeoutTicks", 60 * 20, 0, 20 * 60 * 30);
        MOB_TURN_TICKS = b.comment("A mob's turn lasts at most this many ticks of live AI.")
            .defineInRange("mobTurnTickLimit", 60, 1, 20 * 60);
        PASSIVE_MOB_TURN_TICKS = b.comment("Turn length for a non-hostile participant with no target.")
            .defineInRange("passiveMobTurnTickLimit", 20, 1, 20 * 60);
        JOIN_SCAN_INTERVAL = b.comment("How often (ticks) mobs that wander into range mid-combat are added.")
            .defineInRange("joinScanIntervalTicks", 20, 1, 20 * 60);
        MOB_ATTACK_GRACE = b.comment("After a mob's attack attempt, its AI keeps running this many ticks, then its turn ends.")
            .defineInRange("mobAttackGraceTicks", 10, 0, 20 * 10);
        PROJECTILE_MAX_FLIGHT = b.comment("A projectile still flying after this many ticks is resolved by force so the next turn can start.")
            .defineInRange("projectileMaxFlightTicks", 200, 20, 20 * 60);
        PLAYER_SPEED = b.comment("Player movement per turn in blocks (1 block = 5 ft) when no other mod sets it.")
            .defineInRange("playerSpeedBlocks", 6.0, 0.0, 64.0);
        MOB_BASE_SPEED = b.comment("Speed in feet per turn of a mob whose base movement_speed attribute is 0.25 (skeleton, creeper);",
                "other mobs scale with the square of their attribute (zombie 25 ft, spider 45 ft), rounded to 5 ft, 5..60 ft.",
                "Used for mobs that no other mod gives a speed.")
            .defineInRange("mobBaseSpeedFeet", 30, 5, 120);
        MOB_FLY_SPEED = b.comment("Fly speed in feet per turn of a flying mob (bat, phantom, ghast, bee, ...), unless another mod sets it.")
            .defineInRange("mobFlySpeedFeet", 60, 5, 240);
        MOB_SWIM_SPEED = b.comment("Swim speed in feet per turn of a mob while it swims (fish, squid, guardian, drowned in water, ...).")
            .defineInRange("mobSwimSpeedFeet", 30, 5, 240);
        DETECT_SURPRISE = b.comment("Mark creatures that haven't noticed the other side when a fight starts as surprised (see surpriseRule).")
            .define("detectSurprise", true);
        SURPRISE_RULE = b.comment("DISADVANTAGE_ON_INITIATIVE (SRD 5.2.1, default) or CLASSIC (surprised creatures lose their first turn).")
            .defineEnum("surpriseRule", SurpriseRule.DEFAULT);
        PLAYER_ATTACK_SPENDS_ACTION = b.comment("A player's melee attack on their own turn spends their action.")
            .define("playerAttackSpendsAction", true);
        b.pop();
        SPEC = b.build();
    }

    @SubscribeEvent
    static void onLoad(ModConfigEvent.Loading event) { apply(event.getConfig()); }

    @SubscribeEvent
    static void onReload(ModConfigEvent.Reloading event) { apply(event.getConfig()); }

    private static void apply(ModConfig config) {
        if (config.getSpec() != SPEC) return;
        EncounterSettings.radius = RADIUS.get();
        EncounterSettings.leaveMargin = LEAVE_MARGIN.get();
        EncounterSettings.playerTurnTimeoutTicks = PLAYER_TURN_TIMEOUT.get() == 0 ? Integer.MAX_VALUE : PLAYER_TURN_TIMEOUT.get();
        EncounterSettings.mobTurnTickLimit = MOB_TURN_TICKS.get();
        EncounterSettings.passiveMobTurnTickLimit = PASSIVE_MOB_TURN_TICKS.get();
        EncounterSettings.joinScanIntervalTicks = JOIN_SCAN_INTERVAL.get();
        EncounterSettings.mobAttackGraceTicks = MOB_ATTACK_GRACE.get();
        EncounterSettings.projectileMaxFlightTicks = PROJECTILE_MAX_FLIGHT.get();
        EncounterSettings.playerSpeedBlocks = PLAYER_SPEED.get();
        EncounterSettings.mobBaseSpeedFeet = MOB_BASE_SPEED.get();
        EncounterSettings.mobFlySpeedFeet = MOB_FLY_SPEED.get();
        EncounterSettings.mobSwimSpeedFeet = MOB_SWIM_SPEED.get();
        EncounterSettings.detectSurprise = DETECT_SURPRISE.get();
        EncounterSettings.surpriseRule = SURPRISE_RULE.get();
        EncounterSettings.playerAttackSpendsAction = PLAYER_ATTACK_SPENDS_ACTION.get();
        BattleMapMod.LOGGER.info("Encounter config applied: radius {} blocks, surprise rule {}",
            EncounterSettings.radius, EncounterSettings.surpriseRule);
    }
}
