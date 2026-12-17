package io.github.ew2266.battlemap.gametest.api;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.api.BattleMapApi;
import io.github.ew2266.battlemap.api.EncounterView;
import io.github.ew2266.battlemap.rules.turn.Participant;
import io.github.ew2266.battlemap.server.encounter.CombatEncounter;
import io.github.ew2266.battlemap.server.encounter.EncounterManager;
import io.github.ew2266.battlemap.server.encounter.EncounterSettings;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Public API (package {@code api}): stats event, attack event, lifecycle events, encounter lookup. */
@GameTestHolder(BattleMapMod.MODID)
@PrefixGameTestTemplate(false)
public final class ApiGameTests {
    private ApiGameTests() { }

    /** Vanilla defaults without listeners: player config speed, mob speed from the base movement_speed attribute. */
    @GameTest(template = "arena_9x5x9")
    public static void vanillaSpeedDefaults(GameTestHelper helper) {
        assertFeet(helper, helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 1)), 25);
        assertFeet(helper, helper.spawnWithNoFreeWill(EntityType.SKELETON, new BlockPos(3, 1, 1)), 30);
        assertFeet(helper, helper.spawnWithNoFreeWill(EntityType.SPIDER, new BlockPos(5, 1, 3)), 45);
        assertFeet(helper, helper.spawn(EntityType.ARMOR_STAND, new BlockPos(1, 1, 6)), 60); // base 0.7, clamped
        ServerPlayer player = mockPlayer(helper, null, new BlockPos(7, 1, 7));
        try {
            int expected = (int) Math.round(EncounterSettings.playerSpeedBlocks * 5);
            helper.assertTrue(CombatEncounter.vanillaSpeedFeet(player) == expected, "player speed should be " + expected + " ft");
            Participant p = CombatEncounter.participantOf(player);
            helper.assertTrue(p.isPlayer() && p.initiativeBonus() == 0 && p.dexModifier() == 0, "player defaults: bonus 0, tie 0");
        } finally {
            remove(player);
        }
        helper.succeed();
    }

    /** A listener at LOWEST priority overrides the vanilla default (and any listener at a higher priority). */
    @GameTest(template = "arena_9x5x9")
    public static void statsListenerOverrides(GameTestHelper helper) {
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 1, 4));
        zombie.addTag(ApiTestListeners.STATS);
        Participant p = CombatEncounter.participantOf(zombie);
        helper.assertTrue(p.speedBlocks() == 8.0, "40 ft = 8 blocks, got " + p.speedBlocks());
        helper.assertTrue(p.initiativeBonus() == 7, "initiative bonus 7, got " + p.initiativeBonus());
        helper.assertTrue(p.dexModifier() == 2, "tie-breaker 2, got " + p.dexModifier());
        helper.succeed();
    }

    /** On the player's turn: a cancelled attack event is a miss, setAmount changes the damage; lookup works. */
    @GameTest(template = "arena_9x5x9", timeoutTicks = 400)
    public static void attackEventMissAndDamage(GameTestHelper helper) {
        String group = EncounterManager.TEST_TAG_PREFIX + "api.attack";
        ServerPlayer player = mockPlayer(helper, group, new BlockPos(2, 1, 4));
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 1, 4));
        zombie.addTag(group);
        zombie.setTarget(player);
        onPlayerTurn(helper, player, enc -> {
            Optional<EncounterView> view = BattleMapApi.encounterOf(player);
            helper.assertTrue(view.isPresent() && view.get().id() == enc.id(), "BattleMapApi.encounterOf finds the encounter");
            helper.assertTrue(BattleMapApi.isActing(player) && !BattleMapApi.isActing(zombie), "isActing: player yes, zombie no");

            zombie.addTag(ApiTestListeners.MISS);
            float before = zombie.getHealth();
            zombie.hurt(player.damageSources().playerAttack(player), 6.0F);
            helper.assertTrue(zombie.getHealth() == before, "a cancelled attack event is a miss (health " + zombie.getHealth() + ")");
            EncounterAttackEventCheck.last(helper, player, zombie);

            zombie.removeTag(ApiTestListeners.MISS);
            zombie.addTag(ApiTestListeners.ONE_DAMAGE);
            zombie.hurt(player.damageSources().playerAttack(player), 6.0F);
            float lost = before - zombie.getHealth();
            helper.assertTrue(lost > 0 && lost <= 1.0F, "setAmount(1) should deal at most 1 damage, lost " + lost);
            EncounterAttackEventCheck.last(helper, player, zombie);
        });
    }

    /** Lifecycle: Started → RoundStarted → TurnStarted …; Dash posts ActionSpent; a death posts ParticipantLeft; Ended. */
    @GameTest(template = "arena_9x5x9", timeoutTicks = 400)
    public static void lifecycleEventsFire(GameTestHelper helper) {
        String group = EncounterManager.TEST_TAG_PREFIX + "api.life";
        ServerPlayer player = mockPlayer(helper, group, new BlockPos(2, 1, 4));
        player.addTag(ApiTestListeners.LIFE);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(6, 1, 4));
        zombie.addTag(group);
        zombie.setTarget(player);
        int[] encId = {-1};
        long[] killedAt = {-1};
        helper.onEachTick(() -> {
            if (killedAt[0] >= 0) {
                if (helper.getTick() < killedAt[0] + 3) return;
                killedAt[0] = Long.MAX_VALUE / 2; // run the checks once
                List<String> seen = List.copyOf(ApiTestListeners.LIFECYCLE.getOrDefault(encId[0], List.of()));
                remove(player);
                helper.assertTrue(!seen.isEmpty() && seen.get(0).equals("Started"),
                    "Started comes first, with the encounter findable through BattleMapApi: " + seen);
                for (String name : List.of("RoundStarted", "TurnStarted", "ActionSpent:dash", "TurnEnded",
                    "ParticipantLeft", "Ended")) {
                    helper.assertTrue(seen.contains(name), name + " missing: " + seen);
                }
                helper.assertTrue(seen.get(seen.size() - 1).equals("Ended"), "Ended comes last: " + seen);
                helper.succeed();
                return;
            }
            Optional<CombatEncounter> found = EncounterManager.find(player);
            if (found.isEmpty()) {
                if (helper.getTick() > 5) { remove(player); helper.fail("encounter missing"); }
                return;
            }
            CombatEncounter enc = found.get();
            encId[0] = enc.id();
            if (!enc.isActing(player)) return;
            helper.assertTrue(enc.requestDash(player) == CombatEncounter.DashResult.DASHED, "dash should work");
            helper.assertTrue(enc.requestEndTurn(player) == CombatEncounter.EndTurnResult.ENDED, "end turn should work");
            zombie.kill();
            killedAt[0] = helper.getTick();
        });
    }

    // ---------------------------------------------------------------- helpers

    private static void assertFeet(GameTestHelper helper, LivingEntity e, int expected) {
        int feet = CombatEncounter.vanillaSpeedFeet(e);
        helper.assertTrue(feet == expected, e.getType().toShortString() + " speed should be " + expected + " ft, got " + feet);
    }

    /** Waits for the player's turn, runs the checks once, ends the encounter and succeeds (or fails). */
    private static void onPlayerTurn(GameTestHelper helper, ServerPlayer player, java.util.function.Consumer<CombatEncounter> checks) {
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (done[0]) return;
            try {
                Optional<CombatEncounter> found = EncounterManager.find(player);
                if (found.isEmpty()) {
                    if (helper.getTick() > 5) throw new IllegalStateException("encounter missing");
                    return;
                }
                if (!found.get().isActing(player)) return;
                done[0] = true;
                checks.accept(found.get());
            } catch (RuntimeException e) {
                done[0] = true;
                remove(player);
                throw e;
            }
            remove(player);
            helper.succeed();
        });
    }

    @SuppressWarnings("removal")
    private static ServerPlayer mockPlayer(GameTestHelper helper, String group, BlockPos relative) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        if (group != null) player.addTag(group);
        Vec3 pos = helper.absoluteVec(Vec3.atBottomCenterOf(relative));
        player.moveTo(pos.x, pos.y, pos.z, 0, 0);
        return player;
    }

    private static void remove(ServerPlayer player) {
        EncounterManager.find(player).ifPresent(enc -> enc.end("test cleanup"));
        var players = player.getServer().getPlayerList();
        if (players.getPlayer(player.getUUID()) == player) players.remove(player);
    }

    /** Checks the last recorded attack event. */
    private static final class EncounterAttackEventCheck {
        static void last(GameTestHelper helper, Entity attacker, LivingEntity target) {
            var attacks = ApiTestListeners.ATTACKS;
            helper.assertTrue(!attacks.isEmpty(), "an EncounterAttackEvent should have been posted");
            var e = attacks.get(attacks.size() - 1);
            helper.assertTrue(e.getAttacker() == attacker && e.getTarget() == target && e.isTargetMember(),
                "attack event: attacker, target and membership");
        }
    }
}
