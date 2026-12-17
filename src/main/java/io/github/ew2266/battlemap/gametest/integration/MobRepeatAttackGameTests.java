package io.github.ew2266.battlemap.gametest.integration;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.api.event.EncounterAttackEvent;
import io.github.ew2266.battlemap.gametest.TestPlayers;
import io.github.ew2266.battlemap.server.encounter.CombatEncounter;
import io.github.ew2266.battlemap.server.encounter.EncounterManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Regression: a melee mob next to a player must attack on every one of its turns, not only the first, even after its
 * attacks miss and it is hit between its turns. The zombie's hits are turned into misses through
 * {@link EncounterAttackEvent} (as a rules mod would) and the player punches the zombie on each of the player's turns.
 * <p>
 * Both stand ON the arena floor (relative y=2, docs/dev-notes.md). Placed at y=1 they are inside the floor block: the
 * zombie sinks one block in its first live ticks, its eyes end up inside the floor (isInWall), and without line of
 * sight (MeleeAttackGoal.canPerformAttack L166-168, LivingEntity.hasLineOfSight L3033-3042) it never attacks again,
 * so every later turn runs to the mob turn tick limit.
 */
@GameTestHolder(BattleMapMod.MODID)
@PrefixGameTestTemplate(false)
public final class MobRepeatAttackGameTests {
    /** Attacks aimed at a player with this tag are cancelled (a miss) and counted per player. */
    static final String MISS_TAG = "ewbattlemap.repeatattack.miss";
    static final Map<UUID, AtomicInteger> ATTACKS_ON = new ConcurrentHashMap<>();
    private static final int ZOMBIE_TURNS = 3;

    private MobRepeatAttackGameTests() { }

    @GameTest(template = "arena_9x5x9", timeoutTicks = 900)
    @SuppressWarnings("removal")
    public static void meleeMobAttacksOnEveryTurn(GameTestHelper helper) {
        String group = EncounterManager.TEST_TAG_PREFIX + "repeatattack";
        ServerPlayer player = TestPlayers.survival(helper);
        player.addTag(group);
        player.addTag(MISS_TAG);
        // Mock players are never ticked: vanilla spawn protection (ServerPlayer.spawnInvulnerableTime) would never run
        // out and every zombie hit would be dropped before the damage event.
        net.neoforged.fml.util.ObfuscationReflectionHelper.setPrivateValue(ServerPlayer.class, player, 0, "spawnInvulnerableTime");
        AtomicInteger attacks = ATTACKS_ON.computeIfAbsent(player.getUUID(), k -> new AtomicInteger());
        Vec3 p = helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(3, 2, 4)));
        player.moveTo(p.x, p.y, p.z, -90, 0); // facing the zombie (+x): not surprised
        player.setYHeadRot(-90);
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(4, 2, 4));
        zombie.addTag(group);
        // The GameTest world starts at day: a head item keeps the zombie from burning down over several turns
        // (Zombie.java L239-250).
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        zombie.setTarget(player);

        boolean[] done = {false};
        int[] zombieTurns = {0};
        boolean[] zombieActing = {false};
        int[] attacksBefore = {0};
        long[] turnStart = {0};
        boolean[] punched = {false};
        List<String> turnLog = new ArrayList<>();
        helper.onEachTick(() -> {
            if (done[0]) return;
            try {
                CombatEncounter enc = EncounterManager.find(player).orElse(null);
                if (enc == null) {
                    if (helper.getTick() < 3) return;
                    throw new IllegalStateException("encounter should be running; zombie turns so far: " + turnLog);
                }
                if (enc.isActing(player)) {
                    if (!punched[0]) {
                        punched[0] = true;
                        player.attack(zombie);
                    }
                    enc.requestEndTurn(player);
                } else {
                    punched[0] = false;
                }
                boolean acting = enc.isActing(zombie);
                if (acting && !zombieActing[0]) {
                    turnStart[0] = helper.getTick();
                } else if (!acting && zombieActing[0]) {
                    zombieTurns[0]++;
                    int made = attacks.get() - attacksBefore[0];
                    turnLog.add("turn " + zombieTurns[0] + ": " + made + " attack(s) in " + (helper.getTick() - turnStart[0]) + " ticks");
                    helper.assertTrue(made > 0, "the zombie should attack on each of its turns: " + turnLog);
                    if (zombieTurns[0] >= ZOMBIE_TURNS) {
                        done[0] = true;
                        enc.end("test cleanup");
                        cleanup(player, zombie);
                        helper.succeed();
                    }
                }
                zombieActing[0] = acting;
                // Taken while the zombie is not acting: its turn starts in the encounter's server-tick-end handler and
                // it may attack in the very next entity tick, before this callback first sees it acting.
                if (!acting) attacksBefore[0] = attacks.get();
            } catch (RuntimeException e) {
                done[0] = true;
                cleanup(player, zombie);
                throw e;
            }
        });
    }

    private static void cleanup(ServerPlayer player, Zombie zombie) {
        ATTACKS_ON.remove(player.getUUID());
        var players = player.getServer().getPlayerList();
        if (players.getPlayer(player.getUUID()) == player) players.remove(player);
        zombie.discard();
    }

    /** Game-bus listener: only on a GameTest server and only for {@link #MISS_TAG} targets. */
    @EventBusSubscriber(modid = BattleMapMod.MODID)
    public static final class Listeners {
        private Listeners() { }

        @SubscribeEvent
        public static void onAttack(EncounterAttackEvent event) {
            var target = event.getTarget();
            if (!(target.getServer() instanceof GameTestServer) || !target.getTags().contains(MISS_TAG)) return;
            AtomicInteger count = ATTACKS_ON.get(target.getUUID());
            if (count != null) count.incrementAndGet();
            event.setCanceled(true);
        }
    }
}
