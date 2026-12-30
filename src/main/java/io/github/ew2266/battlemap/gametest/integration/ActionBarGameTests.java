package io.github.ew2266.battlemap.gametest.integration;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.api.event.EncounterAttackEvent;
import io.github.ew2266.battlemap.api.event.RangedActionEvent;
import io.github.ew2266.battlemap.gametest.TestPlayers;
import io.github.ew2266.battlemap.server.action.ActionBar;
import io.github.ew2266.battlemap.server.action.ActionBarPayload;
import io.github.ew2266.battlemap.server.action.ActionHandler;
import io.github.ew2266.battlemap.server.action.ActionKind;
import io.github.ew2266.battlemap.server.action.ActionTiming;
import io.github.ew2266.battlemap.server.action.ActionWindup;
import io.github.ew2266.battlemap.server.action.MeleeActions;
import io.github.ew2266.battlemap.server.action.UseActionPayload;
import io.github.ew2266.battlemap.server.encounter.CombatEncounter;
import io.github.ew2266.battlemap.server.encounter.EncounterManager;
import io.github.ew2266.battlemap.server.sync.TurnHudSync;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import io.github.ew2266.battlemap.server.movement.ServerMovementGate;
import io.github.ew2266.battlemap.server.service.BattleMapServices;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The action bar's server side (docs/proposals/action-bar.md, action-bar-plan.md): bar entries from the hands, shots
 * spend the action (Multishot once), Dodge lasts until the next turn, off-hand attack after Attack with the off-hand
 * weapon's damage, mace smash bonus from the drop.
 * <p>
 * The target is a zombie without AI that targets the player (keeps the fight going; on its turn it does nothing and
 * the turn ends at the mob tick limit). Hits on it are recorded through {@link EncounterAttackEvent} (amount before
 * armor) and cancelled, so it never dies and no invulnerability frames get in the way. Players and mobs stand at
 * relative y=2 (arena floor at y=1).
 */
@GameTestHolder(BattleMapMod.MODID)
@PrefixGameTestTemplate(false)
public final class ActionBarGameTests {
    /** Hits on entities with this tag are recorded in {@link #HITS} and cancelled. */
    static final String CAPTURE_TAG = "ewbattlemap.actionbar.capture";
    static final Map<UUID, List<Float>> HITS = new ConcurrentHashMap<>();
    private static final float EPS = 1.0E-3F;

    private ActionBarGameTests() { }

    /** Plays a rules mod that says creatures with the tag are out of range. */
    @EventBusSubscriber(modid = BattleMapMod.MODID)
    static final class OutOfRange {
        static final String TAG = "ewbattlemap.out_of_range";

        private OutOfRange() { }

        @SubscribeEvent
        static void onRanged(RangedActionEvent event) {
            if (event.getTarget().getTags().contains(TAG)) event.setCanceled(true);
        }
    }

    /** Logic run every tick once the encounter is running; returns true when the test passed. */
    private interface TurnLogic {
        boolean tick(CombatEncounter enc, boolean acting, int playerTurn, boolean firstTickOfTurn);
    }

    // ---------------------------------------------------------------- tests

    @GameTest(template = "arena_9x5x9", timeoutTicks = 400)
    public static void barEntriesFollowTheHands(GameTestHelper helper) {
        ServerPlayer player = player(helper, "bar", new BlockPos(2, 2, 4));
        Zombie zombie = zombie(helper, "bar", new BlockPos(6, 2, 4), player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        player.getInventory().add(new ItemStack(Items.ARROW, 16));
        drive(helper, player, zombie, (enc, acting, turn, first) -> {
            if (!acting) return false;
            ActionBarPayload bar = ActionBar.build(enc, player);
            assertKinds(helper, bar, List.of(ActionKind.ATTACK, ActionKind.SHOOT, ActionKind.DODGE, ActionKind.JUMP, ActionKind.DASH,
                ActionKind.END_TURN), "bow + shield");
            helper.assertTrue(bar.entries().get(1).enabled() && !bar.entries().get(1).offHand(), "shoot from the main hand");
            helper.assertTrue(bar.entries().get(2).offHand(), "dodge from the off-hand shield");

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.IRON_AXE));
            bar = ActionBar.build(enc, player);
            assertKinds(helper, bar, List.of(ActionKind.ATTACK, ActionKind.OFFHAND_ATTACK, ActionKind.JUMP, ActionKind.DASH,
                ActionKind.END_TURN), "sword + axe");
            helper.assertFalse(bar.entries().get(1).enabled(), "off-hand attack needs the Attack action first");

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.MACE));
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SNOWBALL, 4));
            bar = ActionBar.build(enc, player);
            assertKinds(helper, bar, List.of(ActionKind.ATTACK, ActionKind.MACE_SMASH, ActionKind.THROW,
                ActionKind.JUMP, ActionKind.DASH, ActionKind.END_TURN), "mace + snowball");
            helper.assertFalse(bar.entries().get(1).enabled(), "no creature below: no smash");
            helper.assertTrue(bar.entries().get(2).offHand(), "throw from the off hand");

            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.BREAD));
            bar = ActionBar.build(enc, player);
            assertKinds(helper, bar, List.of(ActionKind.ATTACK, ActionKind.USE, ActionKind.JUMP, ActionKind.DASH, ActionKind.END_TURN),
                "empty hand + bread");

            helper.assertTrue(enc.requestEndTurn(player) == CombatEncounter.EndTurnResult.ENDED, "end turn");
            helper.assertTrue(ActionBar.build(enc, player).entries().isEmpty(), "no bar off your turn");
            return true;
        });
    }

    @GameTest(template = "arena_9x5x9", timeoutTicks = 400)
    public static void shotSpendsTheActionAndASecondIsRefused(GameTestHelper helper) {
        ServerPlayer player = player(helper, "shoot", new BlockPos(2, 2, 4));
        Zombie zombie = zombie(helper, "shoot", new BlockPos(6, 2, 4), player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        player.getInventory().add(new ItemStack(Items.ARROW, 16));
        drive(helper, player, zombie, (enc, acting, turn, first) -> {
            if (!acting) return false;
            UseActionPayload shot = new UseActionPayload(ActionKind.SHOOT, false, zombie.getId(), Optional.empty());
            helper.assertTrue(ActionHandler.handle(player, shot), "first shot should fire");
            helper.assertFalse(enc.hasActionLeft(player), "the shot spends the action");
            helper.assertValueEqual(player.getInventory().countItem(Items.ARROW), 15, "one arrow used");
            helper.assertValueEqual(enc.pendingCount(), 1, "one arrow in flight");
            helper.assertFalse(ActionHandler.handle(player, shot), "second shot must be refused");
            helper.assertValueEqual(player.getInventory().countItem(Items.ARROW), 15, "no arrow used by the refused shot");
            return true;
        });
    }

    /**
     * A shot from the bar plays for 2 seconds: checked at once, fired and paid at the impact, one action at a time, End
     * turn queued until it is over. Changing the item breaks it off for free.
     */
    @GameTest(template = "arena_9x5x9", timeoutTicks = 500)
    public static void actionsTakeTwoSeconds(GameTestHelper helper) {
        ServerPlayer player = player(helper, "windup", new BlockPos(2, 2, 4));
        Zombie zombie = zombie(helper, "windup", new BlockPos(6, 2, 4), player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        player.getInventory().add(new ItemStack(Items.ARROW, 16));
        UseActionPayload shot = new UseActionPayload(ActionKind.SHOOT, false, zombie.getId(), Optional.empty());
        UseActionPayload endTurn = new UseActionPayload(ActionKind.END_TURN, false, UseActionPayload.NO_ENTITY, Optional.empty());
        int[] step = {0};
        long[] start = {0};
        int impact = ActionTiming.impact(ActionKind.SHOOT, player.getMainHandItem(), player);
        drive(helper, player, zombie, (enc, acting, turn, first) -> {
            long age = helper.getTick() - start[0];
            switch (step[0]) {
                case 0 -> {
                    if (!acting) return false;
                    helper.assertFalse(ActionWindup.request(player, new UseActionPayload(ActionKind.SHOOT, false, player.getId(),
                        Optional.empty())), "a bad target is refused at once");
                    helper.assertTrue(ActionWindup.request(player, shot), "the shot starts");
                    start[0] = helper.getTick();
                    step[0] = 1;
                }
                case 1 -> {
                    if (age < 5) return false;
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
                    step[0] = 2;
                }
                case 2 -> {
                    if (age < 8) return false;
                    helper.assertFalse(ActionWindup.busy(player), "another item breaks the action off");
                    helper.assertTrue(enc.hasActionLeft(player), "which costs nothing");
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
                    helper.assertTrue(ActionWindup.request(player, shot), "the second shot starts");
                    helper.assertFalse(ActionWindup.request(player, shot), "one action at a time");
                    helper.assertTrue(ActionWindup.request(player, endTurn), "End turn is queued");
                    start[0] = helper.getTick();
                    step[0] = 3;
                }
                case 3 -> {
                    if (age < impact - 2) {
                        helper.assertTrue(acting && enc.hasActionLeft(player), "nothing spent before the impact");
                        helper.assertValueEqual(player.getInventory().countItem(Items.ARROW), 16, "no arrow shot before the impact");
                    } else if (age > impact + 1) {
                        helper.assertValueEqual(player.getInventory().countItem(Items.ARROW), 15, "the arrow flies at the impact");
                        if (age < ActionTiming.MIN_TICKS - 2) helper.assertTrue(acting, "the turn waits for the animation");
                        if (acting) return false;
                        helper.assertTrue(age >= ActionTiming.MIN_TICKS - 1, "turn ended after " + age + " ticks");
                        return true;
                    }
                }
                default -> { }
            }
            return false;
        });
    }

    /** Eating takes 2 seconds or, if longer, vanilla's time; loading a crossbow and firing it fit into one action. */
    @GameTest(template = "arena_9x5x9")
    public static void actionTimes(GameTestHelper helper) {
        ServerPlayer player = player(helper, "times", new BlockPos(2, 2, 4));
        for (var item : List.of(Items.BREAD, Items.POTION, Items.HONEY_BOTTLE, Items.DRIED_KELP, Items.GOAT_HORN)) {
            ItemStack stack = new ItemStack(item);
            helper.assertValueEqual(ActionTiming.total(ActionKind.USE, stack, player), Math.max(40, stack.getUseDuration(player)), "using " + item);
        }
        ItemStack crossbow = new ItemStack(Items.CROSSBOW);
        for (ActionKind kind : ActionKind.values()) {
            helper.assertTrue(ActionTiming.total(kind, crossbow, player) >= 40, kind + " plays for 2 seconds");
            helper.assertTrue(ActionTiming.impact(kind, crossbow, player) <= ActionTiming.total(kind, crossbow, player), kind + " acts in time");
        }
        helper.assertTrue(ActionTiming.loaded(crossbow, player) < ActionTiming.impact(ActionKind.SHOOT, crossbow, player), "loaded before it fires");
        player.discard();
        helper.succeed();
    }

    /** A pillager with an empty crossbow gets the time to load, aim and fire in its turn. */
    @GameTest(template = "arena_33x6x33", timeoutTicks = 800)
    public static void crossbowMobShootsOnItsTurn(GameTestHelper helper) {
        ServerPlayer player = player(helper, "pillager", new BlockPos(8, 2, 16));
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        player.setHealth(1000);
        var pillager = helper.spawn(EntityType.PILLAGER, new BlockPos(15, 2, 16));
        pillager.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
        pillager.addTag(EncounterManager.TEST_TAG_PREFIX + "actionbar.pillager");
        pillager.setPersistenceRequired();
        pillager.setTarget(player);
        int[] turns = {0};
        boolean[] was = {false};
        helper.onEachTick(() -> guarded(() -> {
            EncounterManager.find(player).ifPresent(e -> e.end("test over"));
            pillager.discard();
            player.discard();
        }, () -> {
            CombatEncounter enc = EncounterManager.find(player).orElse(null);
            if (enc == null) {
                pillager.setTarget(player);
                return;
            }
            if (enc.isActing(player)) enc.requestEndTurn(player);
            boolean acting = enc.isActing(pillager);
            if (acting && !was[0]) turns[0]++;
            was[0] = acting;
            boolean fired = !helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.projectile.AbstractArrow.class,
                new net.minecraft.world.phys.AABB(helper.absolutePos(new BlockPos(16, 2, 16))).inflate(24),
                a -> a.getOwner() == pillager).isEmpty();
            if (!fired) {
                helper.assertTrue(turns[0] < 2, "the pillager's first turn ended without a shot");
                return;
            }
            EncounterManager.find(player).ifPresent(e -> e.end("test over"));
            pillager.discard();
            player.discard();
            helper.succeed();
        }));
    }

    @GameTest(template = "arena_9x5x9", timeoutTicks = 400)
    public static void multishotSpendsOneAction(GameTestHelper helper) {
        ServerPlayer player = player(helper, "multishot", new BlockPos(2, 2, 4));
        Zombie zombie = zombie(helper, "multishot", new BlockPos(6, 2, 4), player);
        ItemStack crossbow = new ItemStack(Items.CROSSBOW);
        crossbow.enchant(helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT)
            .getHolderOrThrow(Enchantments.MULTISHOT), 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, crossbow);
        player.getInventory().add(new ItemStack(Items.ARROW, 16));
        drive(helper, player, zombie, (enc, acting, turn, first) -> {
            if (!acting) return false;
            UseActionPayload shot = new UseActionPayload(ActionKind.SHOOT, false, zombie.getId(), Optional.empty());
            helper.assertTrue(ActionHandler.handle(player, shot), "the crossbow should load and fire");
            helper.assertValueEqual(enc.pendingCount(), 3, "Multishot fires three arrows");
            helper.assertFalse(enc.hasActionLeft(player), "the volley spends the action");
            helper.assertValueEqual(player.getInventory().countItem(Items.ARROW), 15, "Multishot uses one arrow");
            helper.assertFalse(ActionHandler.handle(player, shot), "no second volley");
            return true;
        });
    }

    /** A rocket with a star aimed at the ground spends one action, holds the turn until it explodes, and hurts in a radius. */
    @GameTest(template = "arena_33x6x33", timeoutTicks = 400)
    public static void rocketAimedAtTheGroundExplodes(GameTestHelper helper) {
        ServerPlayer player = player(helper, "rocket", new BlockPos(3, 2, 16));
        Zombie zombie = zombie(helper, "rocket", new BlockPos(15, 2, 16), player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CROSSBOW));
        ItemStack plain = new ItemStack(Items.FIREWORK_ROCKET, 4);
        BlockPos ground = helper.absolutePos(new BlockPos(13, 1, 16)); // two blocks in front of the zombie
        UseActionPayload shot = new UseActionPayload(ActionKind.SHOOT, false, UseActionPayload.NO_ENTITY, Optional.of(ground));
        boolean[] fired = {false};
        drive(helper, player, zombie, (enc, acting, turn, first) -> {
            if (!fired[0]) {
                if (!acting) return false;
                player.setItemInHand(InteractionHand.OFF_HAND, plain);
                helper.assertFalse(ActionHandler.handle(player, shot), "a rocket without stars can't target a block");
                helper.assertTrue(enc.hasActionLeft(player), "the refused shot costs nothing");
                ItemStack star = new ItemStack(Items.FIREWORK_ROCKET, 4);
                star.set(net.minecraft.core.component.DataComponents.FIREWORKS, new net.minecraft.world.item.component.Fireworks(1,
                    List.of(net.minecraft.world.item.component.FireworkExplosion.DEFAULT)));
                player.setItemInHand(InteractionHand.OFF_HAND, star);
                helper.assertTrue(ActionHandler.handle(player, shot), "rocket at the ground");
                fired[0] = true;
                helper.assertFalse(enc.hasActionLeft(player), "the rocket spends the action");
                helper.assertValueEqual(player.getOffhandItem().getCount(), 3, "one rocket used");
                helper.assertValueEqual(enc.pendingCount(), 1, "the turn waits for the rocket");
                helper.assertTrue(hitsOf(zombie).isEmpty(), "no damage before it lands");
                return false;
            }
            if (enc.pendingCount() > 0) return false;
            List<Float> hits = hitsOf(zombie);
            if (hits.isEmpty()) {
                helper.assertTrue(acting, "the blast should hit before the turn ends");
                return false;
            }
            // One star: at most 5 + 2 = 7, less with distance (FireworkRocketEntity L223-254).
            helper.assertTrue(hits.size() == 1 && hits.get(0) > 0 && hits.get(0) < 7.0F, "one blast hit below 7, got " + hits);
            return true;
        });
    }

    @GameTest(template = "arena_9x5x9", timeoutTicks = 500)
    public static void dodgeLastsUntilTheNextTurn(GameTestHelper helper) {
        ServerPlayer player = player(helper, "dodge", new BlockPos(2, 2, 4));
        Zombie zombie = zombie(helper, "dodge", new BlockPos(6, 2, 4), player);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        boolean[] seenDodgingOffTurn = {false};
        drive(helper, player, zombie, (enc, acting, turn, first) -> {
            if (turn == 0) return false; // before the player's first turn
            if (turn == 1 && acting) {
                if (!first) return false;
                helper.assertFalse(enc.isDodging(player), "not dodging before the action");
                UseActionPayload dodge = new UseActionPayload(ActionKind.DODGE, true, UseActionPayload.NO_ENTITY, Optional.empty());
                helper.assertTrue(ActionHandler.handle(player, dodge), "dodge with the off-hand shield");
                helper.assertTrue(enc.isDodging(player), "dodging after the action");
                helper.assertFalse(enc.hasActionLeft(player), "dodge spends the action");
                helper.assertFalse(ActionHandler.handle(player, dodge), "no second dodge");
                helper.assertTrue(enc.requestEndTurn(player) == CombatEncounter.EndTurnResult.ENDED, "end turn");
                return false;
            }
            if (turn == 1) {
                helper.assertTrue(enc.isDodging(player), "still dodging on the zombie's turn");
                helper.assertTrue(TurnHudSync.build(enc, player, 0, 0).isDodging(player.getId()), "clients should keep the shield up");
                if (enc.isActing(zombie)) seenDodgingOffTurn[0] = true;
                return false;
            }
            helper.assertTrue(seenDodgingOffTurn[0], "the zombie's turn should have come between");
            helper.assertFalse(enc.isDodging(player), "dodge ends when the player's next turn starts");
            helper.assertFalse(TurnHudSync.build(enc, player, 0, 0).isDodging(player.getId()), "clients should lower the shield");
            return true;
        });
    }

    @GameTest(template = "arena_9x5x9", timeoutTicks = 400)
    public static void offHandAttackAfterAttackUsesTheOffHandWeapon(GameTestHelper helper) {
        ServerPlayer player = player(helper, "offhand", new BlockPos(3, 2, 4));
        Zombie zombie = zombie(helper, "offhand", new BlockPos(4, 2, 4), player);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);   // 1 + 5 attack damage
        ItemStack axe = new ItemStack(Items.DIAMOND_AXE);    // 1 + 8 attack damage
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        player.setItemInHand(InteractionHand.OFF_HAND, axe);
        MeleeActions.refreshMainHandModifiers(player, ItemStack.EMPTY, sword); // mock players never tick
        drive(helper, player, zombie, (enc, acting, turn, first) -> {
            if (!acting) return false;
            List<Float> hits = HITS.computeIfAbsent(zombie.getUUID(), k -> new ArrayList<>());
            UseActionPayload off = new UseActionPayload(ActionKind.OFFHAND_ATTACK, true, zombie.getId(), Optional.empty());
            helper.assertFalse(ActionHandler.handle(player, off), "off-hand attack needs the Attack action first");
            helper.assertTrue(hits.isEmpty(), "the refused off-hand attack must not hit");

            fullStrength(player);
            player.attack(zombie); // the Attack action (as the vanilla attack packet)
            helper.assertValueEqual(hits.size(), 1, "main-hand hit");
            helper.assertTrue(Math.abs(hits.get(0) - 6.0F) < EPS, "iron sword hit should deal 6, got " + hits.get(0));
            helper.assertFalse(enc.hasActionLeft(player), "the Attack spends the action");
            helper.assertTrue(enc.hasAttackedThisTurn(player), "attacked this turn");

            helper.assertTrue(ActionHandler.handle(player, off), "off-hand attack after Attack");
            helper.assertValueEqual(hits.size(), 2, "off-hand hit");
            helper.assertTrue(Math.abs(hits.get(1) - 9.0F) < EPS, "diamond axe off-hand hit should deal 9, got " + hits.get(1));
            helper.assertFalse(enc.currentBudget().orElseThrow().hasBonusAction(), "the off-hand attack spends the bonus action");
            helper.assertTrue(player.getMainHandItem().is(Items.IRON_SWORD), "sword back in the main hand");
            helper.assertTrue(player.getOffhandItem().is(Items.DIAMOND_AXE), "axe back in the off hand");
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.ATTACK_DAMAGE) - 6.0) < EPS,
                "main-hand modifiers restored, attack damage " + player.getAttributeValue(Attributes.ATTACK_DAMAGE));
            helper.assertFalse(enc.isOffHandAttack(player), "off-hand flag cleared");
            helper.assertFalse(ActionHandler.handle(player, off), "one off-hand attack per turn");
            helper.assertValueEqual(hits.size(), 2, "no third hit");
            return true;
        });
    }

    /** The smash lands beside a wide creature, not inside it, and never on top of somebody else. */
    @GameTest(template = "arena_33x6x33", timeoutTicks = 100)
    public static void maceSmashLandsOnAFreeSpot(GameTestHelper helper) {
        helper.setBlock(new BlockPos(3, 2, 4), Blocks.STONE);
        helper.setBlock(new BlockPos(3, 3, 4), Blocks.STONE);
        ServerPlayer player = player(helper, "mace_spot", new BlockPos(3, 4, 4));
        // Nearly 2 blocks wide: every cell around its own overlaps it.
        var ravager = helper.spawnWithNoFreeWill(EntityType.RAVAGER, new BlockPos(7, 2, 4));
        smashSpot(helper, player, ravager, "ravager");
        ravager.discard();
        // The nearest cell next to the target is taken.
        var target = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(7, 2, 4));
        double free = smashSpot(helper, player, target, "zombie").horizontal();
        helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(6, 2, 4));
        double crowded = smashSpot(helper, player, target, "zombie next to a pig").horizontal();
        helper.assertTrue(Math.abs(free - 3.0) < EPS, "nearest cell beside the zombie, leap of " + free);
        helper.assertTrue(crowded > free, "another cell when the nearest is taken, leap of " + crowded);
        player.discard();
        helper.succeed();
    }

    private static MeleeActions.SmashPlan smashSpot(GameTestHelper helper, ServerPlayer player,
                                                    LivingEntity target, String what) {
        MeleeActions.SmashPlan plan = MeleeActions.planSmash(player, target).orElse(null);
        helper.assertTrue(plan != null, "a smash onto the " + what + " should be possible");
        var box = player.getBoundingBox().move(plan.landing().subtract(player.position()));
        var inTheWay = helper.getLevel().getEntitiesOfClass(LivingEntity.class, box, e -> e != player);
        helper.assertTrue(inTheWay.isEmpty(), "smash onto the " + what + " lands inside " + inTheWay);
        helper.assertTrue(box.inflate(1.0).intersects(target.getBoundingBox()), "smash onto the " + what + " lands next to it");
        return plan;
    }

    @GameTest(template = "arena_33x6x33", timeoutTicks = 400)
    public static void maceSmashAddsTheDropBonus(GameTestHelper helper) {
        // Ledge: two stone blocks; the player stands on top (feet at y=4), the zombie below (feet at y=2): a 2-block drop.
        helper.setBlock(new BlockPos(3, 2, 4), Blocks.STONE);
        helper.setBlock(new BlockPos(3, 3, 4), Blocks.STONE);
        ServerPlayer player = player(helper, "mace", new BlockPos(3, 4, 4));
        Zombie zombie = zombie(helper, "mace", new BlockPos(5, 2, 4), player);
        ItemStack mace = new ItemStack(Items.MACE); // 1 + 5 attack damage
        player.setItemInHand(InteractionHand.MAIN_HAND, mace);
        MeleeActions.refreshMainHandModifiers(player, ItemStack.EMPTY, mace);
        double[] movementBefore = {0};
        drive(helper, player, zombie, (enc, acting, turn, first) -> {
            if (turn == 0) return false;
            if (turn == 1 && acting && hitsOf(zombie).isEmpty()) {
                ActionBarPayload bar = ActionBar.build(enc, player);
                helper.assertTrue(bar.entries().stream().anyMatch(e -> e.kind() == ActionKind.MACE_SMASH && e.enabled()),
                    "mace smash offered with a creature 2 blocks below");
                movementBefore[0] = io.github.ew2266.battlemap.server.service.BattleMapServices.movement().remaining(player);
                UseActionPayload smash = new UseActionPayload(ActionKind.MACE_SMASH, false, zombie.getId(), Optional.empty());
                helper.assertTrue(ActionHandler.handle(player, smash), "mace smash");
                List<Float> hits = hitsOf(zombie);
                helper.assertValueEqual(hits.size(), 1, "one smash hit");
                // MaceItem.getAttackDamageBonus: 4 per block for a fall up to 3 blocks -> 6 + 4 * 2 = 14.
                helper.assertTrue(Math.abs(hits.get(0) - 14.0F) < EPS, "smash should deal 6 + 8 = 14, got " + hits.get(0));
                helper.assertFalse(enc.hasActionLeft(player), "the smash spends the action");
                helper.assertTrue(Math.abs(player.getY() - zombie.getY()) < 0.01, "the player landed on the zombie's level");
                helper.assertTrue(player.fallDistance == 0.0F, "fall distance reset (no fall damage)");
                return false;
            }
            if (turn == 1 && acting) {
                // The movement gate charges the leap at its next check (after this tick's server tick end).
                double left = io.github.ew2266.battlemap.server.service.BattleMapServices.movement().remaining(player);
                if (movementBefore[0] - left < 0.5) return false;
                helper.assertTrue(movementBefore[0] - left <= 1.5, "leap of about one block charged, charged "
                    + (movementBefore[0] - left));
                return true;
            }
            throw new IllegalStateException("the leap's movement was never charged");
        });
    }

    /** An ender pearl thrown from the bar costs the action and really teleports; it costs no movement. */
    @GameTest(template = "arena_33x6x33", timeoutTicks = 400)
    public static void enderPearlTeleportsOnYourTurn(GameTestHelper helper) {
        ServerPlayer player = player(helper, "pearl", new BlockPos(3, 2, 16));
        Zombie zombie = zombie(helper, "pearl", new BlockPos(17, 2, 16), player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ENDER_PEARL, 4));
        BlockPos ground = helper.absolutePos(new BlockPos(13, 1, 16));
        Vec3 goal = Vec3.atBottomCenterOf(ground.above());
        long[] landed = {-1};
        boolean[] thrown = {false};
        drive(helper, player, zombie, (enc, acting, turn, first) -> {
            if (!acting) {
                helper.assertFalse(thrown[0], "the turn goes on after the pearl");
                return false;
            }
            if (!thrown[0]) {
                helper.assertTrue(ActionHandler.handle(player, new UseActionPayload(ActionKind.THROW, false,
                    UseActionPayload.NO_ENTITY, Optional.of(ground))), "throw the pearl");
                thrown[0] = true;
                helper.assertFalse(enc.hasActionLeft(player), "the throw spends the action");
                helper.assertValueEqual(player.getMainHandItem().getCount(), 3, "one pearl used");
                return false;
            }
            if (enc.pendingCount() > 0) return false;
            if (landed[0] < 0) landed[0] = helper.getTick();
            if (helper.getTick() - landed[0] < 5) return false; // the movement gate must not pull the player back
            helper.assertTrue(player.position().distanceTo(goal) < 2.5, "teleported to " + player.position() + ", aimed at " + goal);
            helper.assertTrue(Math.abs(movementLeft(player) - 6.0) < 0.01, "no movement charged, left " + movementLeft(player));
            return true;
        });
    }

    /**
     * A throw a rules mod calls out of range costs nothing, and a trident stuck in the ground or a dropped item doesn't
     * disappear while the fight goes on.
     */
    @GameTest(template = "arena_33x6x33", timeoutTicks = 400)
    public static void tridentIsNotLost(GameTestHelper helper) {
        ServerPlayer player = player(helper, "trident", new BlockPos(3, 2, 16));
        Zombie zombie = zombie(helper, "trident", new BlockPos(13, 2, 16), player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TRIDENT));
        zombie.addTag(OutOfRange.TAG);
        ThrownTrident[] thrown = {null};
        ItemEntity[] item = {null};
        long[] since = {0};
        drive(helper, player, zombie, (enc, acting, turn, first) -> {
            if (!acting) return false;
            if (item[0] == null) {
                helper.assertFalse(ActionHandler.handle(player, new UseActionPayload(ActionKind.THROW, false, zombie.getId(),
                    Optional.empty())), "out of range: refused");
                helper.assertTrue(enc.hasActionLeft(player) && player.getMainHandItem().is(Items.TRIDENT), "nothing spent");
                helper.assertTrue(ActionHandler.handle(player, new UseActionPayload(ActionKind.THROW, false,
                    UseActionPayload.NO_ENTITY, Optional.of(helper.absolutePos(new BlockPos(9, 1, 20))))), "throw at the ground");
                helper.assertTrue(player.getMainHandItem().isEmpty(), "thrown");
                thrown[0] = helper.getLevel().getEntitiesOfClass(ThrownTrident.class, player.getBoundingBox().inflate(3)).get(0);
                item[0] = new ItemEntity(helper.getLevel(), player.getX() + 5, player.getY(), player.getZ() + 5,
                    new ItemStack(Items.DIAMOND));
                item[0].lifespan = 20;
                helper.getLevel().addFreshEntity(item[0]);
                return false;
            }
            if (since[0] == 0) {
                if (enc.pendingCount() > 0) return false;
                CompoundTag tag = thrown[0].saveWithoutId(new CompoundTag());
                tag.putShort("life", (short) 1199);
                thrown[0].load(tag);
                since[0] = helper.getTick();
            }
            if (helper.getTick() - since[0] < 60) return false;
            helper.assertTrue(thrown[0].isAlive(), "the trident is still there");
            helper.assertTrue(item[0].isAlive(), "and the dropped item");
            return true;
        });
    }

    /** Chorus fruit costs the action and teleports without using movement. */
    @GameTest(template = "arena_33x6x33", timeoutTicks = 400)
    public static void chorusFruitTeleportsOnYourTurn(GameTestHelper helper) {
        ServerPlayer player = player(helper, "chorus", new BlockPos(16, 2, 16));
        Zombie zombie = zombie(helper, "chorus", new BlockPos(20, 2, 16), player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CHORUS_FRUIT, 4));
        Vec3[] after = {null};
        long[] eaten = {0};
        drive(helper, player, zombie, (enc, acting, turn, first) -> {
            if (!acting) return false;
            if (after[0] == null) {
                Vec3 before = player.position();
                helper.assertTrue(ActionHandler.handle(player, new UseActionPayload(ActionKind.USE, false,
                    UseActionPayload.NO_ENTITY, Optional.empty())), "eat the fruit");
                helper.assertFalse(enc.hasActionLeft(player), "eating spends the action");
                after[0] = player.position();
                eaten[0] = helper.getTick();
                helper.assertTrue(after[0].distanceTo(before) > 0.05, "teleported");
                return false;
            }
            if (helper.getTick() - eaten[0] < 5) return false;
            helper.assertTrue(player.position().distanceTo(after[0]) < 0.01, "not pulled back");
            helper.assertTrue(Math.abs(movementLeft(player) - 6.0) < 0.01, "no movement charged, left " + movementLeft(player));
            return true;
        });
    }

    /** Effects, burning: one round (120 ticks) per own turn for players and mobs, however much real time passes. */
    @GameTest(template = "arena_9x5x9", timeoutTicks = 500)
    public static void effectsCountPerRound(GameTestHelper helper) {
        ServerPlayer player = player(helper, "rounds", new BlockPos(2, 2, 4));
        Zombie zombie = zombie(helper, "rounds", new BlockPos(6, 2, 4), player);
        player.getFoodData().setFoodLevel(10); // no hunger healing here
        long[] start = {0};
        drive(helper, player, zombie, (enc, acting, turn, first) -> {
            if (turn == 0) return false;
            if (turn == 1 && first) {
                start[0] = helper.getTick();
                player.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
                zombie.addEffect(new MobEffectInstance(MobEffects.GLOWING, 600));
                zombie.setRemainingFireTicks(200);
                return false;
            }
            if (turn == 1 && acting) {
                if (helper.getTick() - start[0] < 30) return false; // real time on my turn changes nothing
                helper.assertTrue(player.getHealth() == 20.0F, "no poison damage while the turn runs");
                helper.assertValueEqual(player.getEffect(MobEffects.POISON).getDuration(), 200, "poison time paused");
                helper.assertValueEqual(zombie.getEffect(MobEffects.GLOWING).getDuration(), 600, "frozen zombie paused");
                helper.assertTrue(enc.requestEndTurn(player) == CombatEncounter.EndTurnResult.ENDED, "end turn");
                return false;
            }
            if (turn == 1) return false;
            // Poison I hurts every 25 ticks: at 200, 175, 150, 125 and 100 ticks left.
            helper.assertTrue(player.getHealth() == 15.0F, "one round of poison is 5 damage, health " + player.getHealth());
            helper.assertValueEqual(player.getEffect(MobEffects.POISON).getDuration(), 80, "poison left");
            helper.assertValueEqual(zombie.getEffect(MobEffects.GLOWING).getDuration(), 480, "the zombie had one round");
            helper.assertTrue(zombie.getHealth() == 14.0F, "one round of burning is 6 damage, health " + zombie.getHealth());
            helper.assertValueEqual(zombie.getRemainingFireTicks(), 80, "fire left");
            return true;
        });
    }

    /** The player's real tick: effects and fire stand still inside an encounter (mock players don't tick by themselves). */
    @GameTest(template = "arena_9x5x9", timeoutTicks = 500)
    public static void playerTicksDoNotAgeEffects(GameTestHelper helper) {
        ServerPlayer player = player(helper, "pause", new BlockPos(2, 2, 4));
        Zombie zombie = zombie(helper, "pause", new BlockPos(6, 2, 4), player);
        drive(helper, player, zombie, (enc, acting, turn, first) -> {
            if (!acting) return false;
            player.getFoodData().setFoodLevel(20);
            player.getFoodData().setSaturation(5.0F);
            player.setHealth(10.0F);
            player.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
            player.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 200));
            player.setRemainingFireTicks(100);
            for (int i = 0; i < 40; i++) player.doTick();
            helper.assertTrue(player.getHealth() == 10.0F, "no poison, fire or hunger healing, health " + player.getHealth());
            helper.assertValueEqual(player.getEffect(MobEffects.POISON).getDuration(), 200, "poison paused");
            helper.assertValueEqual(player.getRemainingFireTicks(), 100, "fire paused");
            helper.assertValueEqual(player.getEffect(MobEffects.LEVITATION).getDuration(), 200, "levitation paused");
            return true;
        });
    }

    /** Contact damage: one hit per round on contact, the rest of the 6 seconds at the end of your own turn. */
    @GameTest(template = "arena_9x5x9", timeoutTicks = 500)
    public static void contactHazardsCountPerRound(GameTestHelper helper) {
        ServerPlayer player = player(helper, "hazard", new BlockPos(2, 2, 4));
        Zombie zombie = zombie(helper, "hazard", new BlockPos(6, 2, 4), player);
        player.getFoodData().setFoodLevel(10);
        drive(helper, player, zombie, (enc, acting, turn, first) -> {
            if (!acting) return false;
            for (int i = 0; i < 40; i++) {
                player.hurt(player.damageSources().fellOutOfWorld(), 4.0F);
                player.hurt(player.damageSources().lava(), 4.0F);
            }
            helper.assertTrue(player.getHealth() == 12.0F, "one void hit and one lava hit, health " + player.getHealth());
            player.setHealth(20.0F);
            helper.setBlock(new BlockPos(2, 2, 4), Blocks.CAMPFIRE);
            for (int i = 0; i < 40; i++) player.hurt(player.damageSources().campfire(), 1.0F);
            helper.assertTrue(player.getHealth() == 19.0F, "one campfire hit, health " + player.getHealth());
            enc.requestEndTurn(player);
            helper.assertTrue(player.getHealth() == 8.0F, "6 seconds in a campfire are 12 hits, health " + player.getHealth());
            return true;
        });
    }

    /** Fire blocks don't add burn time while you wait in them. */
    @GameTest(template = "arena_9x5x9", timeoutTicks = 500)
    public static void waitingInFireDoesNotAddBurnTime(GameTestHelper helper) {
        ServerPlayer player = player(helper, "infire", new BlockPos(2, 2, 4));
        Zombie zombie = zombie(helper, "infire", new BlockPos(6, 2, 4), player);
        drive(helper, player, zombie, (enc, acting, turn, first) -> {
            if (!acting) return false;
            player.setRemainingFireTicks(100);
            for (int i = 0; i < 40; i++) {
                net.neoforged.neoforge.event.EventHooks.firePlayerTickPre(player);
                player.baseTick();
                player.setRemainingFireTicks(player.getRemainingFireTicks() + 2); // two fire blocks (BaseFireBlock)
                net.neoforged.neoforge.event.EventHooks.firePlayerTickPost(player);
            }
            helper.assertValueEqual(player.getRemainingFireTicks(), 100, "fire ticks");
            return true;
        });
    }

    /** Air stands still while time does; one round under water passes at the end of your turn. */
    @GameTest(template = "arena_9x5x9", timeoutTicks = 500)
    public static void breathingCountsPerRound(GameTestHelper helper) {
        ServerPlayer player = player(helper, "breath", new BlockPos(2, 2, 4));
        Zombie zombie = zombie(helper, "breath", new BlockPos(6, 2, 4), player);
        player.getFoodData().setFoodLevel(10);
        drive(helper, player, zombie, (enc, acting, turn, first) -> {
            if (!acting) return false;
            // Waterlogged: water that doesn't have to be cleaned up.
            helper.setBlock(new BlockPos(2, 3, 4), Blocks.OAK_SIGN.defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, true));
            player.setAirSupply(20);
            for (int i = 0; i < 40; i++) player.doTick();
            helper.assertValueEqual(player.getAirSupply(), 20, "air paused");
            enc.requestEndTurn(player);
            // Out of air after 20 ticks, then 2 damage every 20 ticks: at 40, 60, 80, 100 and 120.
            helper.assertTrue(player.getHealth() == 10.0F, "5 drowning hits, health " + player.getHealth());
            helper.setBlock(new BlockPos(2, 3, 4), Blocks.AIR);
            return true;
        });
    }

    /** Levitation: hovering between turns, one round of rising at the start of the own turn. */
    @GameTest(template = "arena_9x5x9", timeoutTicks = 500)
    public static void levitationLiftsPerRound(GameTestHelper helper) {
        ServerPlayer player = player(helper, "levitate", new BlockPos(2, 2, 4));
        Zombie zombie = zombie(helper, "levitate", new BlockPos(6, 2, 4), player);
        double[] y = {0};
        drive(helper, player, zombie, (enc, acting, turn, first) -> {
            if (!acting) return false;
            if (turn == 1) {
                zombie.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 200));
                double before = zombie.getY();
                zombie.setNoAi(false);
                for (int i = 0; i < 20; i++) zombie.travel(Vec3.ZERO);
                zombie.setNoAi(true);
                helper.assertTrue(Math.abs(zombie.getY() - before) < 0.01, "hovers, moved " + (zombie.getY() - before));
                zombie.removeAllEffects();
                player.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 40));
                y[0] = player.getY();
                enc.requestEndTurn(player);
                return false;
            }
            double up = player.getY() - y[0];
            helper.assertTrue(Math.abs(up - 1.81) < 0.05, "2 seconds of rising, about 1.8 blocks, got " + up);
            helper.assertFalse(player.hasEffect(MobEffects.LEVITATION), "it ran out during the round");
            return true;
        });
    }

    /** Water near a fight stands still, flows for one round when a round starts, and goes on by itself after the fight. */
    @GameTest(template = "arena_9x5x9", timeoutTicks = 800, batch = "spread")
    public static void waterSpreadsPerRound(GameTestHelper helper) {
        ServerPlayer player = player(helper, "spread", new BlockPos(2, 2, 3));
        Zombie zombie = zombie(helper, "spread", new BlockPos(6, 2, 3), player);
        trough(helper, 5, Blocks.WATER);
        trough(helper, 7, Blocks.LAVA);
        helper.getLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOFIRETICK).set(true, null); // off on a test server
        long[] mark = {0};
        boolean[] over = {false};
        helper.onEachTick(() -> {
            if (over[0]) return;
            CombatEncounter enc = EncounterManager.find(player).orElse(null);
            if (enc == null) return;
            if (mark[0] == 0) {
                if (!enc.isActing(player)) return;
                // Whatever flowed before the fight started doesn't matter: start again.
                trough(helper, 5, Blocks.WATER);
                trough(helper, 7, Blocks.LAVA);
                helper.setBlock(new BlockPos(2, 2, 1), Blocks.FIRE.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.FireBlock.AGE, 15)); // goes out on its next tick
                mark[0] = helper.getTick();
                return;
            }
            if (enc.round() == 1) {
                if (helper.getTick() - mark[0] == 60) {
                    helper.assertBlockPresent(Blocks.AIR, new BlockPos(2, 2, 5));
                    helper.assertBlockPresent(Blocks.AIR, new BlockPos(2, 2, 7));
                    helper.assertBlockPresent(Blocks.FIRE, new BlockPos(2, 2, 1));
                    enc.requestEndTurn(player);
                }
                return;
            }
            over[0] = true;
            helper.getLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOFIRETICK).set(false, null);
            for (int x = 2; x <= 5; x++) helper.assertBlockPresent(Blocks.WATER, new BlockPos(x, 2, 5)); // 4 x 5 ticks
            helper.assertBlockPresent(Blocks.LAVA, new BlockPos(3, 2, 7)); // 30 ticks per block
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(2, 2, 1)); // the fire went out
            trough(helper, 5, Blocks.WATER); // a new source, just before the fight ends
            cleanup(player, zombie);
            helper.runAfterDelay(60, () -> {
                for (int x = 2; x <= 5; x++) helper.assertBlockPresent(Blocks.WATER, new BlockPos(x, 2, 5));
                helper.succeed();
            });
        });
    }

    /** Placing costs the action, only on your turn, from first person and from the bar; opening things stays free. */
    @GameTest(template = "arena_9x5x9", timeoutTicks = 500)
    public static void placingCostsTheAction(GameTestHelper helper) {
        ServerPlayer player = player(helper, "place", new BlockPos(2, 2, 4));
        Zombie zombie = zombie(helper, "place", new BlockPos(6, 2, 4), player);
        BlockPos floor = new BlockPos(2, 1, 6), above = floor.above();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE, 8));
        helper.setBlock(new BlockPos(1, 2, 3), Blocks.LEVER.defaultBlockState()
            .setValue(net.minecraft.world.level.block.LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
        boolean[] refused = {false};
        drive(helper, player, zombie, (enc, acting, turn, first) -> {
            if (!acting) {
                if (!refused[0]) {
                    useOn(helper, player, floor);
                    helper.assertBlockPresent(Blocks.AIR, above); // not your turn
                    refused[0] = true;
                }
                return false;
            }
            if (first && turn == 1) {
                useOn(helper, player, new BlockPos(1, 2, 3));
                helper.assertTrue(enc.hasActionLeft(player), "pulling a lever with a block in hand is free");
                assertKinds(helper, ActionBar.build(enc, player), List.of(ActionKind.ATTACK, ActionKind.PLACE, ActionKind.JUMP, ActionKind.DASH,
                    ActionKind.END_TURN), "stone");
                useOn(helper, player, floor);
                helper.assertBlockPresent(Blocks.STONE, above);
                helper.assertFalse(enc.hasActionLeft(player), "placing spent the action");
                helper.assertValueEqual(player.getMainHandItem().getCount(), 7, "one stone used");
                useOn(helper, player, floor.east());
                helper.assertBlockPresent(Blocks.AIR, above.east()); // no action left
                enc.requestEndTurn(player);
                return false;
            }
            if (turn == 2) { // the bar, with a bucket
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LAVA_BUCKET));
                helper.assertTrue(place(helper, player, floor.west()), "lava from the bar");
                helper.assertBlockPresent(Blocks.LAVA, above.west());
                helper.setBlock(above.west(), Blocks.AIR);
                helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "the bucket is empty");
                helper.assertFalse(enc.hasActionLeft(player), "pouring spent the action");
                enc.requestEndTurn(player);
                return false;
            }
            if (turn < 3) return false;
            helper.setBlock(above, Blocks.TNT);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FLINT_AND_STEEL));
            helper.assertTrue(place(helper, player, above), "light TNT from the bar");
            helper.assertBlockPresent(Blocks.AIR, above);
            helper.assertFalse(enc.hasActionLeft(player), "lighting TNT spent the action");
            helper.getEntities(EntityType.TNT).forEach(Entity::discard);
            return refused[0];
        });
    }

    private static void useOn(GameTestHelper helper, ServerPlayer player, BlockPos rel) {
        BlockPos pos = helper.absolutePos(rel);
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
            new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), net.minecraft.core.Direction.UP, pos, false));
    }

    private static boolean place(GameTestHelper helper, ServerPlayer player, BlockPos rel) {
        return ActionHandler.handle(player, new UseActionPayload(ActionKind.PLACE, false, UseActionPayload.NO_ENTITY,
            Optional.of(helper.absolutePos(rel))));
    }

    /** Pulling with a fishing rod: the action, and the frozen creature moves 2 blocks towards the player. */
    @GameTest(template = "arena_9x5x9", timeoutTicks = 500)
    public static void fishingRodPulls(GameTestHelper helper) {
        ServerPlayer player = player(helper, "rod", new BlockPos(1, 2, 4));
        Zombie zombie = zombie(helper, "rod", new BlockPos(7, 2, 4), player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FISHING_ROD));
        drive(helper, player, zombie, (enc, acting, turn, first) -> {
            if (!acting) return false;
            double x = zombie.getX();
            UseActionPayload pull = new UseActionPayload(ActionKind.PULL, false, zombie.getId(), Optional.empty());
            helper.assertTrue(ActionHandler.handle(player, pull), "pull");
            helper.assertTrue(Math.abs(x - zombie.getX() - 2) < 0.01, "2 blocks closer, moved " + (x - zombie.getX()));
            helper.assertFalse(enc.hasActionLeft(player), "pulling spent the action");
            helper.assertFalse(ActionHandler.handle(player, pull), "only once");
            // First person: the cast is free, reeling in a hooked creature is not.
            player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
            helper.assertTrue(player.fishing != null, "casting is free");
            player.fishing.discard();
            player.fishing = null;
            return true;
        });
    }

    /** Jump: over a hole for the Bonus Action and 2 blocks of movement; a refused jump costs nothing. */
    @GameTest(template = "arena_9x5x9", timeoutTicks = 500)
    public static void jumpLeapsOverAHole(GameTestHelper helper) {
        ServerPlayer player = player(helper, "jump", new BlockPos(1, 2, 4));
        Zombie zombie = zombie(helper, "jump", new BlockPos(7, 2, 1), player);
        for (int x = 2; x <= 3; x++) helper.setBlock(new BlockPos(x, 1, 4), Blocks.AIR);
        helper.setBlock(new BlockPos(1, 2, 2), Blocks.OAK_FENCE);
        drive(helper, player, zombie, (enc, acting, turn, first) -> {
            if (!acting || !first) return false;
            player.setOnGround(true);
            double left = movementLeft(player);
            if (turn == 1) {
                ActionBarPayload.Entry entry = ActionBar.build(enc, player).entries().stream()
                    .filter(e -> e.kind() == ActionKind.JUMP).findFirst().orElseThrow();
                helper.assertTrue(entry.enabled() && entry.range() == 4, "Jump is offered, 4 blocks");
                helper.assertFalse(jump(helper, player, new BlockPos(6, 2, 4)), "5 blocks is too far");
                helper.assertFalse(jump(helper, player, new BlockPos(3, 2, 4)), "no landing in mid-air");
                helper.assertFalse(jump(helper, player, new BlockPos(1, 2, 1)), "a fence is in the way");
                Zombie blocker = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 2, 4));
                helper.assertFalse(jump(helper, player, new BlockPos(4, 2, 4)), "someone stands there");
                blocker.discard();
                player.setOnGround(false);
                helper.assertFalse(jump(helper, player, new BlockPos(4, 2, 4)), "not from the air");
                player.setOnGround(true);
                helper.assertTrue(enc.hasBonusActionLeft(player) && movementLeft(player) == left, "refusals are free");

                helper.assertTrue(jump(helper, player, new BlockPos(5, 2, 4)), "4 blocks");
                ServerMovementGate.INSTANCE.checkPlayer(player);
                Vec3 landed = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(5, 2, 4)));
                helper.assertTrue(player.position().distanceTo(landed) < 0.01, "landed at " + player.position());
                helper.assertTrue(Math.abs(left - movementLeft(player) - 2) < 0.01, "2 blocks, spent " + (left - movementLeft(player)));
                helper.assertTrue(enc.hasActionLeft(player) && !enc.hasBonusActionLeft(player), "Bonus Action spent, action kept");
                helper.assertFalse(jump(helper, player, new BlockPos(1, 2, 4)), "only once");
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
                player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.IRON_AXE));
                player.attack(zombie);
                helper.assertTrue(enc.hasAttackedThisTurn(player) && ActionBar.build(enc, player).entries().stream()
                    .noneMatch(e -> e.kind() == ActionKind.OFFHAND_ATTACK && e.enabled()), "no Bonus Action left for the off hand");
                enc.requestEndTurn(player);
                return false;
            }
            // A short leap costs the same; walking first is charged as usual and gives a running start.
            player.teleportTo(player.getX(), player.getY(), player.getZ() + 2);
            ServerMovementGate.INSTANCE.checkPlayer(player);
            helper.assertTrue(BattleMapServices.movement().runUp(player) > 1.99, "running start");
            helper.assertTrue(jump(helper, player, new BlockPos(5, 2, 7)), "1 block");
            ServerMovementGate.INSTANCE.checkPlayer(player);
            helper.assertTrue(Math.abs(left - movementLeft(player) - 4) < 0.01, "2 walked + 2, spent " + (left - movementLeft(player)));
            helper.assertTrue(BattleMapServices.movement().runUp(player) == 0, "the run-up starts again");
            return true;
        });
    }

    /** Outside a fight the actions are free, with a wait in between; fight-only ones are refused. */
    @GameTest(template = "arena_9x5x9", timeoutTicks = 200)
    public static void actionsOutsideAFight(GameTestHelper helper) {
        ServerPlayer player = player(helper, "free", new BlockPos(1, 2, 4));
        player.setOnGround(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE, 8));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SNOWBALL, 8));
        Runnable done = () -> player.getServer().getPlayerList().remove(player);
        helper.runAtTickTime(2, () -> guarded(done, () -> {
            ActionBarPayload bar = ActionBar.build(null, player);
            assertKinds(helper, bar, List.of(ActionKind.ATTACK, ActionKind.THROW, ActionKind.PLACE, ActionKind.JUMP), "free bar");
            helper.assertTrue(bar.entries().stream().allMatch(e -> e.enabled() && e.cost() == ActionKind.Cost.NONE), "all free");
            helper.assertTrue(jump(helper, player, new BlockPos(4, 2, 4)), "jump");
            helper.assertTrue(player.position().distanceTo(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, 2, 4)))) < 0.01, "landed");
            helper.assertFalse(place(helper, player, new BlockPos(4, 1, 6)), "too soon");
            helper.assertFalse(use(player, ActionKind.DASH) || use(player, ActionKind.END_TURN) || use(player, ActionKind.DODGE), "fight only");
        }));
        helper.runAtTickTime(30, () -> guarded(done, () -> {
            helper.assertTrue(place(helper, player, new BlockPos(4, 1, 6)), "place");
            helper.assertBlockPresent(Blocks.STONE, new BlockPos(4, 2, 6));
        }));
        helper.runAtTickTime(40, () -> guarded(done, () -> {
            helper.assertTrue(ActionHandler.handle(player, new UseActionPayload(ActionKind.THROW, true, UseActionPayload.NO_ENTITY,
                Optional.of(helper.absolutePos(new BlockPos(7, 1, 4))))), "throw");
            helper.assertValueEqual(player.getOffhandItem().getCount(), 7, "one snowball thrown");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.POTION));
        }));
        helper.runAtTickTime(70, () -> {
            guarded(done, () -> helper.assertTrue(use(player, ActionKind.USE), "drink"));
            done.run();
            helper.succeed();
        });
    }

    /** The free bar is built every tick for everyone: no held item may break it. Fight-only actions stay away. */
    @GameTest(template = "arena_9x5x9")
    public static void freeBarForEveryItem(GameTestHelper helper) {
        ServerPlayer player = player(helper, "freebar", new BlockPos(2, 2, 4));
        player.getInventory().add(new ItemStack(Items.ARROW, 5));
        guarded(() -> player.getServer().getPlayerList().remove(player), () -> {
            for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
                for (InteractionHand hand : InteractionHand.values()) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                    player.setItemInHand(hand, new ItemStack(item));
                    for (var e : ActionBar.build(null, player).entries()) {
                        helper.assertTrue(e.cost() == ActionKind.Cost.NONE && FREE.contains(e.kind()), item + " gives " + e.kind());
                    }
                }
            }
        });
        player.getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    private static final java.util.Set<ActionKind> FREE = java.util.EnumSet.of(ActionKind.ATTACK, ActionKind.SHOOT, ActionKind.THROW,
        ActionKind.USE, ActionKind.PLACE, ActionKind.PULL, ActionKind.JUMP);

    /** Pull and Shoot work without an encounter too. */
    @GameTest(template = "arena_9x5x9", timeoutTicks = 100)
    public static void pullAndShootOutsideAFight(GameTestHelper helper) {
        ServerPlayer player = player(helper, "freepull", new BlockPos(1, 2, 4));
        var pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(6, 2, 4));
        pig.addTag(EncounterManager.TEST_TAG_PREFIX + "actionbar.freepull");
        Runnable done = () -> player.getServer().getPlayerList().remove(player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FISHING_ROD));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.ARROW, 5));
        double[] x = new double[1];
        helper.runAtTickTime(2, () -> guarded(done, () -> {
            x[0] = pig.getX();
            helper.assertTrue(ActionHandler.handle(player, new UseActionPayload(ActionKind.PULL, false, pig.getId(), Optional.empty())), "pull");
            helper.assertTrue(pig.getX() < x[0] - 1, "the pig is pulled closer");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        }));
        helper.runAtTickTime(30, () -> {
            guarded(done, () -> {
                helper.assertTrue(ActionHandler.handle(player, new UseActionPayload(ActionKind.SHOOT, false, pig.getId(), Optional.empty())), "shoot");
                helper.assertValueEqual(player.getOffhandItem().getCount(), 4, "one arrow shot");
            });
            done.run();
            helper.succeed();
        });
    }

    /** A wall in front: the shot goes over it and hits as hard as a straight one. Walled in completely: refused for free. */
    @GameTest(template = "arena_9x5x9", timeoutTicks = 400, skyAccess = true)
    public static void shootOverAWall(GameTestHelper helper) {
        ServerPlayer player = player(helper, "wall", new BlockPos(1, 2, 4));
        Zombie zombie = zombie(helper, "wall", new BlockPos(7, 2, 4), player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CROSSBOW));
        player.getInventory().add(new ItemStack(Items.ARROW, 5));
        for (int z = 1; z <= 7; z++) for (int y = 2; y <= 3; y++) helper.setBlock(new BlockPos(3, y, z), Blocks.STONE);
        boolean[] shot = {false};
        drive(helper, player, zombie, (enc, acting, turn, first) -> {
            if (first && !shot[0]) {
                UseActionPayload payload = new UseActionPayload(ActionKind.SHOOT, false, zombie.getId(), Optional.empty());
                BlockPos[] shell = BlockPos.betweenClosedStream(new BlockPos(6, 2, 3), new BlockPos(8, 5, 5))
                    .map(BlockPos::immutable).filter(b -> b.getX() != 7 || b.getZ() != 4 || b.getY() > 3).toArray(BlockPos[]::new);
                for (BlockPos b : shell) helper.setBlock(b, Blocks.STONE);
                helper.assertFalse(ActionHandler.handle(player, payload), "walled in");
                helper.assertTrue(enc.hasActionLeft(player) && !net.minecraft.world.item.CrossbowItem.isCharged(player.getMainHandItem()),
                    "a refused shot costs nothing and loads nothing");
                for (BlockPos b : shell) helper.setBlock(b, Blocks.AIR);
                helper.assertTrue(ActionHandler.handle(player, payload), "over the wall");
                shot[0] = true;
            }
            List<Float> hits = HITS.get(zombie.getUUID());
            if (hits == null || hits.isEmpty()) return false;
            helper.assertTrue(hits.get(0) >= 6, "full arrow damage, was " + hits.get(0));
            return true;
        });
    }

    private static boolean use(ServerPlayer player, ActionKind kind) {
        return ActionHandler.handle(player, new UseActionPayload(kind, false, UseActionPayload.NO_ENTITY, Optional.empty()));
    }

    private static void guarded(Runnable cleanup, Runnable step) {
        try {
            step.run();
        } catch (RuntimeException e) {
            cleanup.run();
            throw e;
        }
    }

    private static boolean jump(GameTestHelper helper, ServerPlayer player, BlockPos feet) {
        return ActionHandler.handle(player, new UseActionPayload(ActionKind.JUMP, false, UseActionPayload.NO_ENTITY,
            Optional.of(helper.absolutePos(feet))));
    }

    /** A 5 long channel along x at z (stone all around) with a fluid source at x = 1. */
    private static void trough(GameTestHelper helper, int z, net.minecraft.world.level.block.Block fluid) {
        for (int x = 0; x <= 6; x++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean channel = dz == 0 && x >= 1 && x <= 5;
                helper.setBlock(new BlockPos(x, 2, z + dz), channel ? Blocks.AIR : Blocks.STONE);
            }
        }
        helper.setBlock(new BlockPos(1, 2, z), fluid);
    }

    /** Speed and Slowness change the movement per turn, at once when gained on your own turn. */
    @GameTest(template = "arena_9x5x9", timeoutTicks = 500)
    public static void speedAndSlownessChangeMovement(GameTestHelper helper) {
        ServerPlayer player = player(helper, "speed", new BlockPos(2, 2, 4));
        Zombie zombie = zombie(helper, "speed", new BlockPos(6, 2, 4), player);
        int[] step = {0};
        drive(helper, player, zombie, (enc, acting, turn, first) -> {
            if (!acting) return false;
            double left = movementLeft(player);
            switch (step[0]++) {
                case 0 -> {
                    helper.assertTrue(Math.abs(left - 6.0) < 0.01, "6 blocks without effects, got " + left);
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 3600, 1));
                }
                case 1 -> { } // the encounter notices it on its next tick
                case 2 -> {
                    helper.assertTrue(Math.abs(left - 8.4) < 0.01, "Speed II: 6 + 40%, got " + left);
                    helper.assertTrue(enc.requestDash(player) == CombatEncounter.DashResult.DASHED, "dash");
                    helper.assertTrue(Math.abs(movementLeft(player) - 16.8) < 0.01, "dash doubles it, got " + movementLeft(player));
                    player.removeAllEffects();
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 3600, 0));
                }
                case 3 -> { }
                case 4 -> {
                    helper.assertTrue(Math.abs(left - 10.2) < 0.01, "Slowness I: 12 - 15%, got " + left);
                    enc.requestEndTurn(player);
                }
                default -> {
                    if (turn < 2) return false;
                    helper.assertTrue(Math.abs(left - 5.1) < 0.01, "next turn with Slowness I: 5.1, got " + left);
                    return true;
                }
            }
            return false;
        });
    }

    // ---------------------------------------------------------------- helpers

    private static double movementLeft(ServerPlayer player) {
        return io.github.ew2266.battlemap.server.service.BattleMapServices.movement().remaining(player);
    }

    private static List<Float> hitsOf(Entity e) {
        return HITS.computeIfAbsent(e.getUUID(), k -> new ArrayList<>());
    }

    private static void assertKinds(GameTestHelper helper, ActionBarPayload bar, List<ActionKind> expected, String what) {
        List<ActionKind> kinds = bar.entries().stream().map(ActionBarPayload.Entry::kind).toList();
        helper.assertTrue(kinds.equals(expected), what + ": expected " + expected + ", got " + kinds);
    }

    @SuppressWarnings("removal")
    private static void fullStrength(ServerPlayer player) {
        net.neoforged.fml.util.ObfuscationReflectionHelper.setPrivateValue(LivingEntity.class, player, 1000,
            "attackStrengthTicker");
    }

    @SuppressWarnings("removal")
    private static ServerPlayer player(GameTestHelper helper, String name, BlockPos relative) {
        ServerPlayer player = TestPlayers.survival(helper);
        player.addTag(EncounterManager.TEST_TAG_PREFIX + "actionbar." + name);
        // Mock players never tick, so vanilla spawn protection would never run out.
        net.neoforged.fml.util.ObfuscationReflectionHelper.setPrivateValue(ServerPlayer.class, player, 0, "spawnInvulnerableTime");
        Vec3 p = helper.absoluteVec(Vec3.atBottomCenterOf(relative));
        player.moveTo(p.x, p.y, p.z, -90, 0); // facing +x, toward the zombie: not surprised
        player.setYHeadRot(-90);
        return player;
    }

    private static Zombie zombie(GameTestHelper helper, String name, BlockPos relative, ServerPlayer target) {
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, relative);
        zombie.addTag(EncounterManager.TEST_TAG_PREFIX + "actionbar." + name);
        zombie.addTag(CAPTURE_TAG);
        // The GameTest world starts at day: a head item keeps the zombie from burning (Zombie.java L239-250).
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        zombie.setTarget(target); // starts the encounter (LivingChangeTargetEvent) and keeps its aggro
        return zombie;
    }

    private static void drive(GameTestHelper helper, ServerPlayer player, Zombie zombie, TurnLogic logic) {
        boolean[] done = {false};
        boolean[] wasActing = {false};
        int[] turns = {0};
        helper.onEachTick(() -> {
            if (done[0]) return;
            try {
                CombatEncounter enc = EncounterManager.find(player).orElse(null);
                if (enc == null) {
                    if (helper.getTick() < 5) return;
                    throw new IllegalStateException("encounter should be running");
                }
                boolean acting = enc.isActing(player);
                boolean first = acting && !wasActing[0];
                if (first) turns[0]++;
                wasActing[0] = acting;
                if (logic.tick(enc, acting, turns[0], first)) {
                    done[0] = true;
                    cleanup(player, zombie);
                    helper.succeed();
                }
            } catch (RuntimeException e) {
                done[0] = true;
                cleanup(player, zombie);
                throw e;
            }
        });
    }

    private static void cleanup(ServerPlayer player, Zombie zombie) {
        EncounterManager.find(player).ifPresent(enc -> enc.end("test cleanup"));
        HITS.remove(zombie.getUUID());
        var players = player.getServer().getPlayerList();
        if (players.getPlayer(player.getUUID()) == player) players.remove(player);
        zombie.discard();
    }

    /** Game-bus listener: only on a GameTest server and only for {@link #CAPTURE_TAG} targets. */
    @EventBusSubscriber(modid = BattleMapMod.MODID)
    public static final class Listeners {
        private Listeners() { }

        @SubscribeEvent
        public static void onAttack(EncounterAttackEvent event) {
            LivingEntity target = event.getTarget();
            if (!(target.getServer() instanceof GameTestServer) || !target.getTags().contains(CAPTURE_TAG)) return;
            HITS.computeIfAbsent(target.getUUID(), k -> new ArrayList<>()).add(event.getAmount());
            event.setCanceled(true);
        }
    }
}
