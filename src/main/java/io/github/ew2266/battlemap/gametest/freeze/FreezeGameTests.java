package io.github.ew2266.battlemap.gametest.freeze;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.server.service.FreezeService;
import io.github.ew2266.battlemap.server.service.BattleMapServices;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * M3 freeze service checks (spike S1). Helper coordinates are relative to the structure block, and the template is
 * placed one block above it (StructureUtils.java L94 {@code pos.above()}): the arena's stone floor is at relative
 * y=1, so mobs stand at y=2.
 */
@GameTestHolder(BattleMapMod.MODID)
@PrefixGameTestTemplate(false)
public final class FreezeGameTests {
    private static final String ARENA = "arena_9x5x9";

    private FreezeGameTests() { }

    private static FreezeService freeze() {
        FreezeService service = BattleMapServices.freeze();
        if (service == FreezeService.NO_OP) {
            throw new IllegalStateException("FreezeService not registered (FMLCommonSetupEvent listener missing?)");
        }
        return service;
    }

    /** Helmet so the open-sky arena's daylight does not burn the zombie during the test. */
    private static Zombie zombie(GameTestHelper helper, Vec3 pos) {
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, pos);
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        return zombie;
    }

    @GameTest(template = ARENA)
    public static void frozenZombieDoesNotFall(GameTestHelper helper) {
        Zombie frozen = zombie(helper, new Vec3(2.5, 4.0, 2.5));
        Zombie control = zombie(helper, new Vec3(6.5, 4.0, 6.5));
        Vec3 frozenStart = frozen.position();
        Vec3 controlStart = control.position();
        freeze().freeze(helper.getLevel(), List.of(frozen));
        helper.assertTrue(freeze().isFrozen(frozen), "zombie should be frozen");
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(frozen.position().equals(frozenStart), "frozen zombie moved: " + frozen.position());
            helper.assertTrue(control.getY() < controlStart.y - 1.0, "unfrozen control zombie did not fall: y=" + control.getY() + " startY=" + controlStart.y
                    + " ticks=" + control.tickCount + " onGround=" + control.onGround() + " removed=" + control.isRemoved()
                    + " entityTicking=" + helper.getLevel().isPositionEntityTicking(control.blockPosition()));
            helper.succeed();
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void frozenZombieDoesNotAttack(GameTestHelper helper) {
        Zombie frozen = zombie(helper, new Vec3(1.5, 2.0, 1.5));
        Villager frozenVictim = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(1.5, 2.0, 2.5));
        Zombie control = zombie(helper, new Vec3(7.5, 2.0, 7.5));
        Villager controlVictim = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(7.5, 2.0, 6.5));
        Vec3 frozenStart = frozen.position();
        freeze().freeze(helper.getLevel(), List.of(frozen));
        helper.succeedWhen(() -> {
            helper.assertTrue(frozenVictim.getHealth() == frozenVictim.getMaxHealth(), "frozen zombie attacked");
            helper.assertTrue(frozen.position().equals(frozenStart), "frozen zombie moved");
            helper.assertTrue(frozen.getTarget() == null, "frozen zombie acquired a target");
            helper.assertTrue(controlVictim.getHealth() < controlVictim.getMaxHealth(),
                    "unfrozen control zombie has not attacked yet");
        });
    }

    @GameTest(template = ARENA)
    public static void frozenArrowHoldsThenFlies(GameTestHelper helper) {
        Arrow arrow = helper.spawn(EntityType.ARROW, new Vec3(1.5, 2.5, 4.5));
        Vec3 velocity = new Vec3(0.6, 0.1, 0.0);
        arrow.setDeltaMovement(velocity);
        Vec3 start = arrow.position();
        freeze().freeze(helper.getLevel(), List.of(arrow));
        helper.startSequence()
                .thenExecuteAfter(20, () -> {
                    helper.assertTrue(arrow.position().equals(start), "frozen arrow moved: " + arrow.position());
                    helper.assertTrue(arrow.getDeltaMovement().equals(Vec3.ZERO), "frozen arrow velocity not zeroed");
                    freeze().unfreeze(helper.getLevel(), List.of(arrow));
                    helper.assertFalse(freeze().isFrozen(arrow), "arrow still frozen");
                    helper.assertTrue(arrow.getDeltaMovement().equals(velocity), "arrow velocity not restored");
                })
                .thenExecuteAfter(3, () -> helper.assertTrue(arrow.getX() > start.x + 1.0,
                        "unfrozen arrow did not fly on: " + arrow.position()))
                .thenSucceed();
    }

    @GameTest(template = ARENA)
    public static void frozenMobTakesRepeatedDamage(GameTestHelper helper) {
        Zombie zombie = zombie(helper, new Vec3(4.5, 2.0, 4.5));
        freeze().freeze(helper.getLevel(), List.of(zombie));
        float[] last = {zombie.getHealth()};
        Runnable hit = () -> {
            // Equal amounts: exactly what vanilla i-frames reject (LivingEntity L1190-1193) if invulnerableTime > 10.
            zombie.hurt(helper.getLevel().damageSources().generic(), 2.0F);
            helper.assertTrue(zombie.getHealth() < last[0], "hit was ignored, health " + zombie.getHealth());
            last[0] = zombie.getHealth();
        };
        helper.startSequence()
                .thenExecute(hit)
                .thenExecuteAfter(1, hit)
                .thenExecuteAfter(1, hit)
                .thenExecute(hit) // same tick as the previous hit
                .thenExecute(() -> helper.assertTrue(freeze().isFrozen(zombie), "zombie should still be frozen"))
                .thenSucceed();
    }

    @GameTest(template = ARENA)
    public static void frozenMobKilledDiesAndIsRemoved(GameTestHelper helper) {
        Zombie zombie = zombie(helper, new Vec3(4.5, 2.0, 4.5));
        freeze().freeze(helper.getLevel(), List.of(zombie));
        zombie.hurt(helper.getLevel().damageSources().genericKill(), 1000.0F);
        helper.assertTrue(zombie.isDeadOrDying(), "zombie should be dying");
        // Death animation takes 20 ticks (LivingEntity.tickDeath); default timeout 100.
        helper.succeedWhen(() -> {
            helper.assertTrue(zombie.isRemoved(), "dead frozen zombie not removed yet");
            helper.assertFalse(freeze().isFrozen(zombie), "removed zombie still in frozen set");
        });
    }

    @GameTest(template = ARENA)
    public static void velocityRestoredOnUnfreeze(GameTestHelper helper) {
        Zombie zombie = zombie(helper, new Vec3(4.5, 4.0, 4.5));
        Vec3 velocity = new Vec3(0.1, 0.3, -0.2);
        zombie.setDeltaMovement(velocity);
        Vec3 start = zombie.position();
        freeze().freeze(helper.getLevel(), List.of(zombie));
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(zombie.getDeltaMovement().equals(Vec3.ZERO), "velocity not zeroed while frozen");
            helper.assertTrue(zombie.position().equals(start), "frozen zombie moved");
            freeze().unfreeze(helper.getLevel(), List.of(zombie));
            helper.assertTrue(zombie.getDeltaMovement().equals(velocity),
                    "velocity not restored: " + zombie.getDeltaMovement());
            helper.succeed();
        });
    }

    /**
     * A player whose connection lacks our channel (GameTest mock player) must not make the sync throw: sending an
     * unnegotiated payload throws (NetworkRegistry.checkPacket L440-451). The tracker does not pair mock players
     * reliably within a test, so the late-tracker path is driven by posting StartTracking directly.
     */
    @GameTest(template = ARENA)
    @SuppressWarnings("removal") // makeMockServerPlayerInLevel is deprecated-for-removal but the only server-player mock
    public static void syncToUnnegotiatedPlayerDoesNotThrow(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Zombie zombie = zombie(helper, new Vec3(4.5, 2.0, 6.5));
        try {
            freeze().freeze(helper.getLevel(), List.of(zombie, player));
            helper.assertTrue(freeze().isFrozen(zombie), "zombie should be frozen");
            helper.assertFalse(freeze().isFrozen(player), "a server player was frozen");
            NeoForge.EVENT_BUS.post(new PlayerEvent.StartTracking(player, zombie));
            freeze().unfreeze(helper.getLevel(), List.of(zombie));
            helper.assertFalse(freeze().isFrozen(zombie), "zombie should be unfrozen");
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void playersAreNeverFrozen(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        freeze().freeze(helper.getLevel(), List.of(player));
        helper.assertFalse(freeze().isFrozen(player), "a player was frozen");
        helper.succeed();
    }
}
