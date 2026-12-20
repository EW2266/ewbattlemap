package io.github.ew2266.battlemap.gametest.sync;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.rules.turn.InitiativeOrder;
import io.github.ew2266.battlemap.rules.turn.TurnBudget;
import io.github.ew2266.battlemap.server.encounter.CombatEncounter;
import io.github.ew2266.battlemap.server.encounter.EncounterManager;
import io.github.ew2266.battlemap.server.encounter.EncounterSettings;
import io.github.ew2266.battlemap.server.sync.TurnActionHandler;
import io.github.ew2266.battlemap.server.sync.TurnActionPayload;
import io.github.ew2266.battlemap.server.sync.TurnHudPayload;
import io.github.ew2266.battlemap.server.sync.TurnHudSync;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Turn HUD sync and turn action payload checks on real encounters (player versus zombie). Entities carry a per-test
 * {@link EncounterManager#TEST_TAG_PREFIX} group. The zombie may act first (up to the mob turn limit), so each test
 * waits for the player's turn tick by tick.
 */
@GameTestHolder(BattleMapMod.MODID)
@PrefixGameTestTemplate(false)
public final class TurnSyncGameTests {
    private TurnSyncGameTests() { }

    @GameTest(template = "arena_9x5x9", timeoutTicks = 400)
    public static void hudPayloadDescribesEncounter(GameTestHelper helper) {
        String group = group("sync.payload");
        ServerPlayer player = mockPlayer(helper, group, new BlockPos(2, 1, 4));
        Zombie zombie = tagged(helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(6, 1, 4)), group);
        zombie.setTarget(player);
        onPlayerTurn(helper, player, (enc, now) -> {
            TurnHudPayload p = TurnHudSync.build(enc, player, now, now);
            helper.assertTrue(p.inCombat() && p.encounterId() == enc.id(), "encounter id should be " + enc.id() + ", got " + p.encounterId());
            helper.assertTrue(p.round() == enc.round() && p.round() >= 1, "round should be " + enc.round() + ", got " + p.round());
            List<InitiativeOrder.Entry> order = enc.initiative();
            helper.assertTrue(p.entries().size() == 2 && order.size() == 2, "expected 2 entries, got " + p.entries().size());
            for (int i = 0; i < 2; i++) {
                Entity e = order.get(i).id().equals(player.getUUID().toString()) ? player : zombie;
                TurnHudPayload.Entry entry = p.entries().get(i);
                helper.assertTrue(entry.entityId() == e.getId(), "entry " + i + " should be " + e + " in initiative order");
                helper.assertTrue(entry.initiative() == order.get(i).total(), "entry " + i + " initiative total");
                helper.assertTrue(entry.player() == (e == player), "entry " + i + " player flag");
                helper.assertTrue(entry.current() == (e == player), "only the player should be the current actor");
            }
            TurnHudPayload.Entry z = p.entries().stream().filter(x -> x.entityId() == zombie.getId()).findFirst().orElseThrow();
            helper.assertTrue(z.hp() == (int) Math.ceil(zombie.getHealth()) && z.maxHp() == (int) Math.ceil(zombie.getMaxHealth()),
                "zombie HP should be " + zombie.getHealth() + "/" + zombie.getMaxHealth() + ", got " + z.hp() + "/" + z.maxHp());
            zombie.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 121, 1));
            TurnHudPayload.Entry weakened = TurnHudSync.build(enc, player, now, now).entries().stream()
                .filter(x -> x.entityId() == zombie.getId()).findFirst().orElseThrow();
            helper.assertTrue(z.effects().isEmpty() && weakened.effects().equals(
                List.of(new TurnHudPayload.Effect(MobEffects.WEAKNESS, 1, 2))), "Weakness II, 2 rounds, got " + weakened.effects());
            zombie.removeEffect(MobEffects.WEAKNESS);
            TurnBudget budget = enc.currentBudget().orElseThrow();
            helper.assertTrue(p.myTurn(), "myTurn should be true on the player's turn");
            helper.assertTrue(p.actionAvailable() && p.actionAvailable() == budget.hasAction(), "action should be available");
            helper.assertTrue(p.bonusActionAvailable() == budget.canTakeBonusAction(), "bonus action flag should match the budget");
            int timeout = EncounterSettings.playerTurnTimeoutTicks;
            int expected = timeout == Integer.MAX_VALUE ? TurnHudPayload.NO_TIMEOUT : timeout;
            helper.assertTrue(p.ticksLeft() == expected, "ticks left at turn start should be " + expected + ", got " + p.ticksLeft());
            if (timeout != Integer.MAX_VALUE) {
                TurnHudPayload later = TurnHudSync.build(enc, player, now - 30, now);
                helper.assertTrue(later.ticksLeft() == Math.max(0, timeout - 30), "ticks left after 30 ticks, got " + later.ticksLeft());
                helper.assertTrue(later.sameStateAs(p) && !later.equals(p), "only the countdown should differ");
            }
            // Stable equality: two builds of an unchanged state must compare equal (else the poller resends every tick).
            helper.assertTrue(TurnHudSync.build(enc, player, now, now).equals(p), "consecutive builds should be equal");
            // Wire round trip.
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
            TurnHudPayload.STREAM_CODEC.encode(buf, p);
            TurnHudPayload decoded = TurnHudPayload.STREAM_CODEC.decode(buf);
            helper.assertTrue(decoded.equals(p), "codec round trip should give an equal payload");
        });
    }

    @GameTest(template = "arena_9x5x9", timeoutTicks = 400)
    public static void endTurnActionEndsTurn(GameTestHelper helper) {
        String group = group("sync.endturn");
        ServerPlayer player = mockPlayer(helper, group, new BlockPos(2, 1, 4));
        Zombie zombie = tagged(helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(6, 1, 4)), group);
        zombie.setTarget(player);
        onPlayerTurn(helper, player, (enc, now) -> {
            helper.assertTrue(TurnActionHandler.handle(player, TurnActionPayload.Action.END_TURN), "END_TURN should succeed on my turn");
            helper.assertTrue(!enc.isActing(player), "the player's turn should be over");
            TurnHudPayload p = TurnHudSync.build(enc, player, now, now);
            helper.assertTrue(!p.myTurn() && !p.actionAvailable() && !p.bonusActionAvailable(), "no turn flags after ending the turn");
            helper.assertTrue(p.ticksLeft() == TurnHudPayload.NO_TIMEOUT, "no countdown when it is not my turn");
            helper.assertTrue(p.entries().stream().noneMatch(e -> e.current() && e.entityId() == player.getId()),
                "the player must not be marked as current actor");
            helper.assertTrue(!TurnActionHandler.handle(player, TurnActionPayload.Action.END_TURN), "a second END_TURN must fail");
        });
    }

    @GameTest(template = "arena_9x5x9", timeoutTicks = 400)
    public static void dashActionSpendsActionOnce(GameTestHelper helper) {
        String group = group("sync.dash");
        ServerPlayer player = mockPlayer(helper, group, new BlockPos(2, 1, 4));
        Zombie zombie = tagged(helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(6, 1, 4)), group);
        zombie.setTarget(player);
        onPlayerTurn(helper, player, (enc, now) -> {
            helper.assertTrue(TurnActionHandler.handle(player, TurnActionPayload.Action.DASH), "first DASH should succeed");
            helper.assertTrue(!enc.currentBudget().orElseThrow().hasAction(), "DASH should spend the action");
            helper.assertTrue(!TurnHudSync.build(enc, player, now, now).actionAvailable(), "payload should show the action spent");
            helper.assertTrue(!TurnActionHandler.handle(player, TurnActionPayload.Action.DASH), "second DASH must fail");
            helper.assertTrue(enc.isActing(player), "a failed DASH must not end the turn");
        });
    }

    @GameTest(template = "empty")
    public static void notInCombatPayloadAndActionCodec(GameTestHelper helper) {
        String group = group("sync.none");
        ServerPlayer player = mockPlayer(helper, group, new BlockPos(1, 1, 1));
        try {
            helper.assertTrue(EncounterManager.find(player).isEmpty(), "player should not be in combat");
            helper.assertTrue(!TurnActionHandler.handle(player, TurnActionPayload.Action.END_TURN), "END_TURN outside combat must fail");
            helper.assertTrue(!TurnActionHandler.handle(player, TurnActionPayload.Action.DASH), "DASH outside combat must fail");
            for (TurnActionPayload.Action a : TurnActionPayload.Action.values()) {
                var buf = Unpooled.buffer();
                TurnActionPayload.STREAM_CODEC.encode(buf, new TurnActionPayload(a));
                helper.assertTrue(TurnActionPayload.STREAM_CODEC.decode(buf).action() == a, "action codec round trip " + a);
            }
            helper.assertTrue(!TurnHudPayload.NOT_IN_COMBAT.inCombat(), "NOT_IN_COMBAT must say so");
        } finally {
            cleanup(player);
        }
        helper.succeed();
    }

    // ---------------------------------------------------------------- helpers

    /** Waits (tick by tick) for the player's turn, runs the checks once, then cleans up and succeeds. */
    private static void onPlayerTurn(GameTestHelper helper, ServerPlayer player, TurnChecks checks) {
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (done[0]) return;
            try {
                Optional<CombatEncounter> found = EncounterManager.find(player);
                if (found.isEmpty()) {
                    if (helper.getTick() > 5) throw new IllegalStateException("encounter missing");
                    return;
                }
                CombatEncounter enc = found.get();
                if (!enc.isActing(player)) return;
                done[0] = true;
                checks.run(enc, player.getServer().getTickCount());
            } catch (RuntimeException e) {
                done[0] = true;
                cleanup(player);
                throw e;
            }
            cleanup(player);
            helper.succeed();
        });
    }

    @FunctionalInterface
    private interface TurnChecks {
        void run(CombatEncounter enc, long now);
    }

    private static String group(String name) {
        return EncounterManager.TEST_TAG_PREFIX + name;
    }

    private static <E extends Entity> E tagged(E entity, String group) {
        entity.addTag(group);
        return entity;
    }

    @SuppressWarnings("removal")
    private static ServerPlayer mockPlayer(GameTestHelper helper, String group, BlockPos relative) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.addTag(group);
        Vec3 pos = helper.absoluteVec(Vec3.atBottomCenterOf(relative));
        player.moveTo(pos.x, pos.y, pos.z, 0, 0);
        return player;
    }

    private static void cleanup(ServerPlayer player) {
        EncounterManager.find(player).ifPresent(enc -> enc.end("test cleanup"));
        var players = player.getServer().getPlayerList();
        if (players.getPlayer(player.getUUID()) == player) players.remove(player);
    }
}
