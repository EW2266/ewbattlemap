package io.github.ew2266.battlemap.gametest.encounter;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.gametest.TestPlayers;
import io.github.ew2266.battlemap.server.encounter.CombatEncounter;
import io.github.ew2266.battlemap.server.encounter.EncounterManager;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Encounter manager checks. Entities are tagged with a per-test {@link EncounterManager#TEST_TAG_PREFIX} group so
 * encounters stay inside their own arena (and never touch other subsystems' tests). Assertions are on manager
 * state only: freeze and movement services may be NO_OP or real.
 */
@GameTestHolder(BattleMapMod.MODID)
@PrefixGameTestTemplate(false)
public final class EncounterGameTests {
    private EncounterGameTests() { }

    @GameTest(template = "arena_9x5x9")
    public static void zombieTargetingPlayerStartsEncounter(GameTestHelper helper) {
        String group = group("target");
        ServerPlayer player = mockPlayer(helper, group, new BlockPos(2, 1, 4));
        Zombie zombie = tagged(helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(6, 1, 4)), group);
        zombie.setTarget(player);
        finishAfter(helper, 2, player, () -> {
            CombatEncounter enc = EncounterManager.find(player).orElse(null);
            helper.assertTrue(enc != null, "player should be in an encounter");
            helper.assertTrue(enc.contains(zombie), "zombie should be in the same encounter");
            helper.assertTrue(enc.initiativeOf(player).isPresent(), "player should be in the initiative order");
            helper.assertTrue(enc.initiativeOf(zombie).isPresent(), "zombie should be in the initiative order");
            helper.assertTrue(enc.initiative().size() == 2, "expected 2 in initiative, got " + enc.initiative().size());
        });
    }

    @GameTest(template = "arena_9x5x9")
    public static void playerAttackStartsEncounterWithoutHit(GameTestHelper helper) {
        String group = group("attack");
        ServerPlayer player = survivalPlayer(helper, group, new BlockPos(3, 1, 4));
        Zombie zombie = tagged(helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 1, 4)), group);
        // The GameTest world has a day cycle and starts at day: if the zombie wins initiative it ticks on its turn and
        // may catch fire in the sun (Zombie.aiStep L237-254, ~4%/tick), taking exactly 1 damage on the next tick
        // (Entity.baseTick L467-468). A head item stops the burning (Zombie.java L239-250), so only the hit is measured.
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        float before = zombie.getHealth();
        player.attack(zombie);
        finishAfter(helper, 2, player, () -> {
            helper.assertTrue(zombie.getHealth() == before, "the triggering hit must not land (health " + zombie.getHealth() + ")");
            CombatEncounter enc = EncounterManager.find(player).orElse(null);
            helper.assertTrue(enc != null, "attacking a hostile mob should start an encounter");
            helper.assertTrue(enc.contains(zombie), "the attacked zombie should be a participant");
            helper.assertTrue(zombie.getTarget() == player, "the attacked zombie should now target the attacker");
        });
    }

    /** User decision 2026-12-16 (playtest 2): combat ends when no mob has aggro on a player, even a hostile kind. */
    @GameTest(template = "arena_9x5x9")
    public static void combatEndsWhenNoMobTargetsPlayer(GameTestHelper helper) {
        String group = group("aggro");
        ServerPlayer player = mockPlayer(helper, group, new BlockPos(2, 1, 4));
        Zombie zombie = tagged(helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(6, 1, 4)), group);
        zombie.setTarget(player);
        helper.runAfterDelay(3, () -> {
            CombatEncounter enc = EncounterManager.find(player).orElse(null);
            if (enc == null || !enc.isHostile(zombie)) {
                cleanup(player);
                helper.fail("a zombie targeting the player should start combat as an enemy");
            }
            zombie.setTarget(null);
        });
        finishAfter(helper, 7, player, () -> {
            helper.assertTrue(zombie.isAlive(), "the zombie is still there");
            helper.assertTrue(EncounterManager.find(player).isEmpty(), "combat should end once no mob targets the player");
        });
    }

    /** User decision 2026-12-16: hitting a passive mob is not a fight; the hit lands in real time. */
    @GameTest(template = "arena_9x5x9")
    public static void hittingPassiveMobStartsNoEncounter(GameTestHelper helper) {
        String group = group("passivehit");
        ServerPlayer player = mockPlayer(helper, group, new BlockPos(3, 1, 4));
        Cow cow = tagged(helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(4, 1, 4)), group);
        float before = cow.getHealth();
        player.attack(cow);
        finishAfter(helper, 2, player, () -> {
            helper.assertTrue(EncounterManager.find(player).isEmpty(), "hitting a cow must not start combat");
            helper.assertTrue(cow.getHealth() < before, "the hit on the cow should land (health " + cow.getHealth() + ")");
        });
    }

    /** Monsters never target a creative player, so hitting one is no fight: the hit lands in real time. */
    @GameTest(template = "arena_9x5x9")
    public static void creativeHitOnMonsterLands(GameTestHelper helper) {
        String group = group("creativehit");
        ServerPlayer player = mockPlayer(helper, group, new BlockPos(3, 1, 4)); // the vanilla mock is always creative
        Zombie zombie = tagged(helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 1, 4)), group);
        float before = zombie.getHealth();
        player.attack(zombie);
        boolean started = EncounterManager.find(player).isPresent();
        finishAfter(helper, 2, player, () -> {
            helper.assertTrue(!started, "a creative player's hit must not start combat");
            helper.assertTrue(zombie.getHealth() < before, "the hit should land (health " + zombie.getHealth() + ")");
        });
    }

    /** A hoglin that hasn't noticed the player keeps its target in the brain: hitting it starts a fight that lasts. */
    @GameTest(template = "arena_9x5x9")
    public static void hittingCalmHoglinStartsLastingFight(GameTestHelper helper) {
        String group = group("hoglinhit");
        ServerPlayer player = TestPlayers.survival(helper);
        player.addTag(group);
        Vec3 pos = helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(3, 1, 4)));
        player.moveTo(pos.x, pos.y, pos.z, 0, 0);
        var hoglin = tagged(helper.spawn(EntityType.HOGLIN, new BlockPos(4, 1, 4)), group);
        hoglin.setImmuneToZombification(true);
        player.attack(hoglin);
        finishAfter(helper, 5, player, () -> {
            CombatEncounter enc = EncounterManager.find(player).orElse(null);
            helper.assertTrue(enc != null && enc.isHostile(hoglin), "the hoglin should fight back");
        });
    }

    /** A neutral mob takes the hit in real time and then starts the fight itself. */
    @GameTest(template = "arena_9x5x9")
    public static void hittingCalmGolemLandsThenItFightsBack(GameTestHelper helper) {
        String group = group("golemhit");
        ServerPlayer player = TestPlayers.survival(helper);
        player.addTag(group);
        Vec3 pos = helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(3, 1, 4)));
        player.moveTo(pos.x, pos.y, pos.z, 0, 0);
        var golem = tagged(helper.spawn(EntityType.IRON_GOLEM, new BlockPos(5, 1, 4)), group);
        float before = golem.getHealth();
        // Not on its first tick: HurtByTargetGoal ignores a hit whose timestamp equals its initial 0.
        boolean[] landed = new boolean[1];
        helper.runAfterDelay(5, () -> {
            player.attack(golem);
            landed[0] = golem.getHealth() < before;
        });
        finishAfter(helper, 30, player, () -> {
            helper.assertTrue(landed[0], "the hit on a calm golem should land");
            helper.assertTrue(EncounterManager.find(player).isPresent(), "the golem should fight back");
        });
    }

    /** A neutral mob counts as an enemy only while it targets a player; when it calms down, combat ends. */
    @GameTest(template = "arena_9x5x9")
    public static void neutralWolfFightsOnlyWhileTargeting(GameTestHelper helper) {
        String group = group("wolf");
        ServerPlayer player = mockPlayer(helper, group, new BlockPos(2, 1, 4));
        Wolf wolf = tagged(helper.spawnWithNoFreeWill(EntityType.WOLF, new BlockPos(6, 1, 4)), group);
        helper.runAfterDelay(2, () -> {
            if (EncounterManager.find(player).isPresent()) {
                cleanup(player);
                helper.fail("a calm wolf nearby must not start combat");
            }
            wolf.setTarget(player);
        });
        helper.runAfterDelay(5, () -> {
            CombatEncounter enc = EncounterManager.find(player).orElse(null);
            if (enc == null || !enc.isHostile(wolf)) {
                cleanup(player);
                helper.fail("a wolf targeting the player should start combat as an enemy");
            }
            wolf.setTarget(null);
            wolf.stopBeingAngry();
        });
        finishAfter(helper, 9, player, () ->
            helper.assertTrue(EncounterManager.find(player).isEmpty(), "combat should end once the wolf calms down"));
    }

    @GameTest(template = "arena_9x5x9")
    public static void encounterEndsWhenZombieDies(GameTestHelper helper) {
        String group = group("death");
        ServerPlayer player = mockPlayer(helper, group, new BlockPos(2, 1, 4));
        Zombie zombie = tagged(helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(6, 1, 4)), group);
        zombie.setTarget(player);
        helper.runAfterDelay(2, () -> {
            if (EncounterManager.find(player).isEmpty()) {
                cleanup(player);
                helper.fail("encounter did not start");
            }
            zombie.kill();
        });
        finishAfter(helper, 6, player, () -> {
            helper.assertTrue(EncounterManager.find(player).isEmpty(), "encounter should end once the zombie is dead");
        });
    }

    /**
     * A non-hostile third party (iron golem) never keeps an encounter going: once the zombie is dead, the encounter ends
     * and the golem is released. Polls each tick instead of checking at fixed ticks: the golem may join in a later round
     * (target event or late-join scan), and the end is checked only after the full setup was seen, so an early end
     * can never pass the test.
     */
    @GameTest(template = "arena_9x5x9", timeoutTicks = 300)
    public static void encounterEndsWhenOnlyThirdPartyRemains(GameTestHelper helper) {
        String group = group("thirdparty");
        ServerPlayer player = mockPlayer(helper, group, new BlockPos(2, 1, 4));
        Zombie zombie = tagged(helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(6, 1, 4)), group);
        IronGolem golem = tagged(helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new BlockPos(6, 1, 1)), group);
        // removeFreeWill clears only the goal selector and the brain (Mob.java L1558-1561), not the target selector.
        // The zombie's NearestAttackableTargetGoal<IronGolem> (Zombie.java L116) could switch its target from the mock
        // player (creative, so its player goal never re-picks it) to the golem on its turn: no aggro left, the
        // encounter ends ("no enemies left") before the zombie is killed. Keep the targets the test sets.
        zombie.targetSelector.removeAllGoals(g -> true);
        golem.targetSelector.removeAllGoals(g -> true);
        golem.setTarget(zombie);
        zombie.setTarget(player);
        int[] stage = {0};
        helper.onEachTick(() -> {
            if (stage[0] < 0) return;
            try {
                CombatEncounter enc = EncounterManager.find(player).orElse(null);
                switch (stage[0]) {
                    case 0 -> { // the fight is on; wait until the golem has joined as a third party
                        if (enc == null || !enc.isHostile(zombie)) {
                            throw new IllegalStateException("the zombie should keep the encounter going until it dies ("
                                + state(enc, zombie, golem) + ")");
                        }
                        if (!enc.contains(golem)) return;
                        if (enc.isHostile(golem)) throw new IllegalStateException("the golem should join as a third party, not hostile ("
                            + state(enc, zombie, golem) + ")");
                        zombie.kill();
                        stage[0] = 1;
                    }
                    case 1 -> { // only the third party is left: the encounter ends and releases it
                        if (enc != null || EncounterManager.find(golem).isPresent()) return;
                        stage[0] = -1;
                        cleanup(player);
                        helper.succeed();
                    }
                    default -> { }
                }
            } catch (RuntimeException e) {
                stage[0] = -1;
                cleanup(player);
                throw e;
            }
        });
    }

    private static String state(CombatEncounter enc, Zombie zombie, IronGolem golem) {
        if (enc == null) return "no encounter; zombie target " + zombie.getTarget();
        return "zombie member " + enc.contains(zombie) + " hostile " + enc.isHostile(zombie) + " target " + zombie.getTarget()
            + ", golem member " + enc.contains(golem) + " hostile " + enc.isHostile(golem);
    }

    @GameTest(template = "arena_33x6x33")
    public static void farZombieNotIncluded(GameTestHelper helper) {
        String group = group("far");
        ServerPlayer player = mockPlayer(helper, group, new BlockPos(4, 1, 4));
        Zombie near = tagged(helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(8, 1, 4)), group);
        Zombie idleNear = tagged(helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 1, 12)), group);
        Zombie far = tagged(helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(29, 1, 29)), group);
        near.setTarget(player);
        finishAfter(helper, 2, player, () -> {
            CombatEncounter enc = EncounterManager.find(player).orElse(null);
            helper.assertTrue(enc != null, "encounter should start");
            helper.assertTrue(enc.contains(near), "targeting zombie should be included");
            helper.assertTrue(enc.contains(idleNear), "hostile zombie within range should be included");
            helper.assertTrue(!enc.contains(far), "zombie ~35 blocks away must not be included");
            helper.assertTrue(EncounterManager.find(far).isEmpty(), "far zombie must not be in any encounter");
            // group initiative: identical creatures share one roll
            helper.assertTrue(enc.initiativeOf(near).equals(enc.initiativeOf(idleNear)),
                "zombies should share one initiative roll");
        });
    }

    @GameTest(template = "arena_9x5x9", timeoutTicks = 400)
    public static void pendingProjectileBlocksEndTurn(GameTestHelper helper) {
        String group = group("projectile");
        ServerPlayer player = mockPlayer(helper, group, new BlockPos(2, 1, 4));
        Zombie zombie = tagged(helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(6, 1, 4)), group);
        zombie.setTarget(player);
        int[] stage = {0};
        Arrow[] arrow = {null};
        helper.onEachTick(() -> {
            if (stage[0] < 0) return;
            try {
                Optional<CombatEncounter> found = EncounterManager.find(player);
                if (found.isEmpty()) throw new IllegalStateException("encounter missing at stage " + stage[0]);
                CombatEncounter enc = found.get();
                switch (stage[0]) {
                    case 0 -> { // wait for the player's turn (the zombie may act first for up to 60 ticks)
                        if (!enc.isActing(player)) return;
                        Arrow a = EntityType.ARROW.create(helper.getLevel());
                        a.setOwner(player);
                        a.setNoGravity(true);
                        a.setDeltaMovement(Vec3.ZERO);
                        Vec3 pos = helper.absoluteVec(new Vec3(4.5, 3.5, 4.5));
                        a.moveTo(pos.x, pos.y, pos.z, 0, 0);
                        helper.getLevel().addFreshEntity(a);
                        arrow[0] = a;
                        helper.assertTrue(enc.pendingCount() == 1, "arrow should register a pending resolution");
                        helper.assertTrue(enc.requestEndTurn(player) == CombatEncounter.EndTurnResult.PENDING_RESOLUTION,
                            "endTurn must be refused while the arrow is in flight");
                        arrow[0].discard();
                        stage[0] = 1;
                    }
                    case 1 -> { // next tick: the removed arrow resolved, endTurn now works
                        helper.assertTrue(enc.pendingCount() == 0, "pending should resolve once the arrow is gone");
                        CombatEncounter.EndTurnResult r = enc.requestEndTurn(player);
                        helper.assertTrue(r == CombatEncounter.EndTurnResult.ENDED, "endTurn should succeed, got " + r);
                        stage[0] = -1;
                        cleanup(player);
                        helper.succeed();
                    }
                    default -> { }
                }
            } catch (RuntimeException e) {
                stage[0] = -1;
                cleanup(player);
                throw e;
            }
        });
    }

    // ---------------------------------------------------------------- helpers

    private static String group(String name) {
        return EncounterManager.TEST_TAG_PREFIX + name;
    }

    private static <E extends Entity> E tagged(E entity, String group) {
        entity.addTag(group);
        return entity;
    }

    @SuppressWarnings("removal")
    private static ServerPlayer survivalPlayer(GameTestHelper helper, String group, BlockPos relative) {
        ServerPlayer player = io.github.ew2266.battlemap.gametest.TestPlayers.survival(helper);
        player.addTag(group);
        Vec3 pos = helper.absoluteVec(Vec3.atBottomCenterOf(relative));
        player.moveTo(pos.x, pos.y, pos.z, 0, 0);
        return player;
    }

    private static ServerPlayer mockPlayer(GameTestHelper helper, String group, BlockPos relative) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.addTag(group);
        Vec3 pos = helper.absoluteVec(Vec3.atBottomCenterOf(relative));
        player.moveTo(pos.x, pos.y, pos.z, 0, 0);
        return player;
    }

    /** Runs the checks after a delay, always ending the encounter and removing the mock player. */
    private static void finishAfter(GameTestHelper helper, int ticks, ServerPlayer player, Runnable checks) {
        helper.runAfterDelay(ticks, () -> {
            try {
                checks.run();
            } finally {
                cleanup(player);
            }
            helper.succeed();
        });
    }

    private static void cleanup(ServerPlayer player) {
        EncounterManager.find(player).ifPresent(enc -> enc.end("test cleanup"));
        var players = player.getServer().getPlayerList();
        if (players.getPlayer(player.getUUID()) == player) players.remove(player);
    }
}
