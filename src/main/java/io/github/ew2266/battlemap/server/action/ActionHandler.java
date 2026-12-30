package io.github.ew2266.battlemap.server.action;

import io.github.ew2266.battlemap.api.event.ItemCostEvent;
import io.github.ew2266.battlemap.api.event.RangedActionEvent;
import io.github.ew2266.battlemap.server.action.ActionBar.Reasons;
import io.github.ew2266.battlemap.server.encounter.CombatEncounter;
import io.github.ew2266.battlemap.server.encounter.EncounterManager;
import io.github.ew2266.battlemap.server.sync.TurnActionHandler;
import io.github.ew2266.battlemap.server.sync.TurnActionPayload;
import java.lang.reflect.Method;
import java.util.Optional;
import javax.annotation.Nullable;
import io.github.ew2266.battlemap.server.movement.ServerMovementGate;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Server side of {@link UseActionPayload} (docs/proposals/action-bar.md, lead decisions in action-bar-plan.md). The
 * client is not trusted: turn, hands, cost, range and line of sight are checked again here. Each cost has one choke
 * point: melee hits spend in the attack hook (EncounterManager.onPlayerAttack), shots and throws in the projectile
 * spawn hook (CombatEncounter.onProjectileSpawn), eating / drinking in the item-use Finish hook; Dodge, off-hand
 * attack, Dash and End turn spend through CombatEncounter. Server thread.
 */
public final class ActionHandler {
    /** Bow draw for a full-strength shot (BowItem.getPowerForTime L69-76: 20 ticks = power 1). */
    private static final int BOW_FULL_DRAW = 20;
    /** Trident charge needed to throw (TridentItem.releaseUsing L82). */
    private static final int TRIDENT_CHARGE = 10;
    /** Vanilla attack-packet reach slack (ServerGamePacketListenerImpl L1594: canInteractWithEntity(aabb, 1.0)). */
    private static final double REACH_SLACK = 1.0;

    private static Method completeUsingItem;

    private ActionHandler() { }

    /** Runs the action for the player; failures go to the player's action bar text. Returns true on success. */
    public static boolean handle(ServerPlayer player, UseActionPayload payload) {
        switch (payload.kind()) {
            case DASH -> { return TurnActionHandler.handle(player, TurnActionPayload.Action.DASH); }
            case END_TURN -> { return TurnActionHandler.handle(player, TurnActionPayload.Action.END_TURN); }
            default -> { }
        }
        boolean free = EncounterManager.find(player).isEmpty();
        Component failure;
        try {
            failure = run(player, payload, false);
        } catch (RuntimeException e) {
            io.github.ew2266.battlemap.BattleMapMod.LOGGER.error("Action {} failed for {}", payload.kind(),
                player.getName().getString(), e);
            failure = Reasons.nothingHappened();
        }
        if (failure == null) {
            if (free) FreeActions.used(player, payload.kind());
            return true;
        }
        player.displayClientMessage(failure.copy().withStyle(ChatFormatting.RED), true);
        return false;
    }

    /** Why the action can't be done now, or null. Changes nothing. */
    @Nullable
    static Component check(ServerPlayer player, UseActionPayload payload) {
        try {
            return run(player, payload, true);
        } catch (RuntimeException e) {
            io.github.ew2266.battlemap.BattleMapMod.LOGGER.error("Checking action {} failed for {}", payload.kind(),
                player.getName().getString(), e);
            return Reasons.nothingHappened();
        }
    }

    /** @param dry only check, stop before anything changes */
    @Nullable
    private static Component run(ServerPlayer player, UseActionPayload p, boolean dry) {
        CombatEncounter enc = EncounterManager.find(player).orElse(null);
        if (player.isSpectator() || !player.isAlive()) return Reasons.nothingHappened();
        if (enc == null) {
            if (!FreeActions.allowed(p.kind())) return Reasons.notInCombat();
            if (!FreeActions.ready(player)) return Reasons.tooSoon();
        } else if (!enc.isActing(player)) {
            return Reasons.notYourTurn();
        }
        InteractionHand hand = p.offHand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack stack = player.getItemInHand(hand);
        return switch (p.kind()) {
            case ATTACK -> attack(enc, player, p, dry);
            case SHOOT, THROW -> shootOrThrow(enc, player, p, hand, stack, dry);
            case USE -> use(enc, player, hand, stack, dry);
            case PLACE -> place(enc, player, p, hand, stack, dry);
            case PULL -> pull(enc, player, p, hand, stack, dry);
            case DODGE -> dodge(enc, player, stack, dry);
            case OFFHAND_ATTACK -> offHandAttack(enc, player, p, dry);
            case MACE_SMASH -> maceSmash(enc, player, p, dry);
            case JUMP -> jump(enc, player, p, dry);
            case DASH -> enc.hasActionLeft(player) ? null : Reasons.noAction(); // done by TurnActionHandler
            case END_TURN -> null;
        };
    }

    // ---------------------------------------------------------------- melee

    /**
     * Attack from the bar or a click in the tactical view (the client walks into reach first): the same attack as
     * vanilla's packet. The action is spent by the attack hook.
     */
    @Nullable
    private static Component attack(@Nullable CombatEncounter enc, ServerPlayer player, UseActionPayload p, boolean dry) {
        if (enc != null && !enc.hasActionLeft(player)) return Reasons.noAction();
        LivingEntity target = livingTarget(player, p);
        if (target == null) return p.targetEntity() == UseActionPayload.NO_ENTITY ? Reasons.noTarget() : Reasons.badTarget();
        if (!player.canInteractWithEntity(target, REACH_SLACK)) return Reasons.outOfReach();
        if (dry) return null;
        player.attack(target);
        return null;
    }

    @Nullable
    private static Component offHandAttack(CombatEncounter enc, ServerPlayer player, UseActionPayload p, boolean dry) {
        if (player.getOffhandItem().isEmpty() || !ActionItems.offHandAttackAllowed(player)) return Reasons.offHandNotAllowed();
        if (!enc.hasAttackedThisTurn(player)) return Reasons.attackFirst();
        if (enc.offHandAttackUsed(player)) return Reasons.offHandUsed();
        LivingEntity target = livingTarget(player, p);
        if (target == null) return p.targetEntity() == UseActionPayload.NO_ENTITY ? Reasons.noTarget() : Reasons.badTarget();
        if (!player.canInteractWithEntity(target, REACH_SLACK)) return Reasons.outOfReach();
        if (!player.hasLineOfSight(target)) return Reasons.noLineOfSight();
        if (dry) return enc.hasBonusActionLeft(player) ? null : Reasons.noBonusAction();
        switch (enc.spendOffHandAttack(player)) {
            case SPENT -> { }
            case ATTACK_FIRST -> { return Reasons.attackFirst(); }
            case ALREADY_USED -> { return Reasons.offHandUsed(); }
            case NOT_YOUR_TURN -> { return Reasons.notYourTurn(); }
            default -> { return Reasons.noBonusAction(); }
        }
        MeleeActions.offHandHit(enc, player, target);
        return null;
    }

    @Nullable
    private static Component maceSmash(CombatEncounter enc, ServerPlayer player, UseActionPayload p, boolean dry) {
        if (p.offHand() || !ActionItems.isMace(player.getMainHandItem())) return Reasons.wrongItem();
        if (!enc.hasActionLeft(player)) return Reasons.noAction();
        LivingEntity target = livingTarget(player, p);
        if (target == null) return p.targetEntity() == UseActionPayload.NO_ENTITY ? Reasons.noTarget() : Reasons.badTarget();
        Optional<MeleeActions.SmashPlan> plan = MeleeActions.planSmash(player, target);
        if (plan.isEmpty()) return Reasons.cannotSmash();
        if (dry) return null;
        MeleeActions.smash(player, plan.get());
        return null;
    }

    // ---------------------------------------------------------------- shoot / throw

    @Nullable
    private static Component shootOrThrow(@Nullable CombatEncounter enc, ServerPlayer player, UseActionPayload p,
                                          InteractionHand hand, ItemStack stack, boolean dry) {
        boolean shoot = p.kind() == ActionKind.SHOOT;
        if (shoot ? !ActionItems.isShooter(stack) : !ActionItems.isThrowable(stack)) return Reasons.wrongItem();
        if (enc != null && !enc.hasActionLeft(player)) return Reasons.noAction();
        if (player.getCooldowns().isOnCooldown(stack.getItem())) return Reasons.cooldown();
        if (shoot && !ActionItems.hasAmmo(player, stack)) return Reasons.noAmmo();
        if (ActionItems.isRiptide(player, stack)) return Reasons.riptide();

        Vec3 eye = player.getEyePosition();
        java.util.List<Vec3> aims;
        BlockPos block = null;
        if (p.targetEntity() != UseActionPayload.NO_ENTITY) {
            LivingEntity target = livingTarget(player, p);
            if (target == null) return Reasons.badTarget();
            RangedActionEvent event = NeoForge.EVENT_BUS.post(new RangedActionEvent(enc, player, target, stack, Trajectory.hidden(player, target)));
            if (event.isCanceled()) return event.isTargetHidden() ? Reasons.noLineOfSight() : Reasons.outOfRange();
            aims = Trajectory.aimPoints(target);
        } else if (p.targetBlock().isPresent() && (!shoot || RocketBlast.explodes(player, stack))) {
            block = p.targetBlock().get();
            aims = java.util.List.of(RocketBlast.aimPoint(block));
        } else {
            return Reasons.noTarget();
        }
        Vec3 aimPoint = aims.get(0);
        if (eye.distanceTo(aimPoint) > AutoAim.MAX_RANGE) return Reasons.outOfRange();
        ItemStack rocket = RocketBlast.rocket(player, stack);
        if (shoot && !rocket.isEmpty() && eye.distanceTo(aimPoint) > RocketBlast.reach(rocket)) return Reasons.outOfRange();

        // Choose the flight before a crossbow is loaded: a refusal must not change anything.
        AutoAim.Ballistics flight = AutoAim.of(stack, !rocket.isEmpty());
        if (flight == null) return Reasons.wrongItem();
        Vec3 launch = new Vec3(player.getX(), player.getEyeY() - 0.1, player.getZ()); // AbstractArrow/Throwable spawn
        if (AutoAim.pitch(launch, aimPoint, flight).isEmpty()) return Reasons.outOfRange();
        Trajectory.Shot shot = Trajectory.find(player.level(), player, launch, aims, block, flight);
        if (shot == null) return Reasons.blocked();

        if (dry) return null;
        // Loading the crossbow is part of the same action (ActionWindup has usually done it by now).
        if (stack.getItem() instanceof CrossbowItem && !CrossbowItem.isCharged(stack)) {
            if (!loadCrossbow(player, hand, stack)) return Reasons.noAmmo();
        }

        // Face the target (ServerPlayer.lookAt L1426-1429 also turns the client), then set the ballistic pitch.
        player.lookAt(EntityAnchorArgument.Anchor.EYES, shot.aim());
        float yaw = AutoAim.yaw(launch, shot.aim());
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.setXRot((float) shot.pitch());

        LobbedShot.run(player, shot.speed(), () -> fire(player, hand, stack));
        // The projectile spawn hook spends the action; if it is still there nothing was launched.
        return enc != null && enc.hasActionLeft(player) ? Reasons.nothingHappened() : null;
    }

    /** Runs the vanilla release / use of the held item at full strength, server-side. */
    private static void fire(ServerPlayer player, InteractionHand hand, ItemStack stack) {
        ServerLevel level = player.serverLevel();
        if (stack.getItem() instanceof BowItem) {
            // BowItem.releaseUsing reads the used hand (L40), so the use is started on the right hand first.
            if (startUse(player, hand)) {
                stack.releaseUsing(level, player, stack.getUseDuration(player) - BOW_FULL_DRAW);
                player.stopUsingItem();
            }
        } else if (stack.getItem() instanceof CrossbowItem crossbow) {
            ChargedProjectiles charged = stack.getOrDefault(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY);
            float power = charged.contains(Items.FIREWORK_ROCKET) ? 1.6F : 3.15F; // CrossbowItem.getShootingPower L94-96
            crossbow.performShooting(level, player, hand, stack, power, 1.0F, null); // L192, aims with the rotation
        } else if (stack.is(Items.TRIDENT)) {
            if (startUse(player, hand)) {
                stack.releaseUsing(level, player, stack.getUseDuration(player) - TRIDENT_CHARGE);
                player.stopUsingItem();
            }
        } else {
            vanillaUse(player, hand, stack);
        }
    }

    /** Loads an unloaded crossbow as a full charge would (CrossbowItem.releaseUsing L102-120). */
    static boolean loadCrossbow(ServerPlayer player, InteractionHand hand, ItemStack stack) {
        if (!startUse(player, hand)) return false;
        stack.releaseUsing(player.serverLevel(), player, 0); // charge = use duration >= charge duration
        player.stopUsingItem();
        return CrossbowItem.isCharged(stack);
    }

    private static boolean startUse(ServerPlayer player, InteractionHand hand) {
        if (player.isUsingItem()) player.stopUsingItem();
        player.startUsingItem(hand); // fires LivingEntityUseItemEvent.Start (LivingEntity L3192-3205)
        return player.isUsingItem();
    }

    /**
     * Vanilla item use as ServerPlayerGameMode.useItem (L306-338) without the RightClickItem event: the movement gate
     * cancels wind charges on that event while in combat (MovementEvents#onWindCharge), and the bar is the way to use
     * them as an action.
     */
    private static void vanillaUse(ServerPlayer player, InteractionHand hand, ItemStack stack) {
        InteractionResultHolder<ItemStack> result = stack.use(player.serverLevel(), player, hand);
        ItemStack out = result.getObject();
        if (out != stack) player.setItemInHand(hand, out);
        if (out.isEmpty()) player.setItemInHand(hand, ItemStack.EMPTY);
        if (!player.isUsingItem()) player.inventoryMenu.sendAllDataToRemote();
    }

    // ---------------------------------------------------------------- use / dodge

    /**
     * Eat or drink: starts the vanilla use and completes it at once. A use started by the server would be released by
     * the client at once (LocalPlayer.onSyncedDataUpdated L587-594 starts it client-side, Minecraft.handleKeybinds
     * L2016-2018 releases it when the use key is up), and in a turn the effect should land now. Completion goes
     * through ServerPlayer.completeUsingItem (L1418), so LivingEntityUseItemEvent.Finish spends the action.
     */
    @Nullable
    private static Component use(@Nullable CombatEncounter enc, ServerPlayer player, InteractionHand hand, ItemStack stack, boolean dry) {
        if (!ActionItems.isUsable(stack)) return Reasons.wrongItem();
        ItemCostEvent.Cost cost = enc == null ? ItemCostEvent.Cost.NONE : ItemCosts.cost(enc, player, stack, ItemCostEvent.Use.CONSUME);
        Component refusal = enc == null ? null : ItemCosts.refusal(enc, player, cost, ItemCostEvent.Use.CONSUME);
        if (refusal != null) return refusal;
        if (player.getCooldowns().isOnCooldown(stack.getItem())) return Reasons.cooldown();
        if (ActionItems.cannotEat(player, stack)) return Reasons.notHungry();
        if (dry) return null;
        if (player.isUsingItem()) player.stopUsingItem();
        vanillaUse(player, hand, stack);
        if (!player.isUsingItem()) return Reasons.nothingHappened();
        completeUse(player);
        if (player.isUsingItem()) player.stopUsingItem();
        boolean paid = switch (cost) {
            case ACTION -> !enc.hasActionLeft(player);
            case BONUS_ACTION -> !enc.hasBonusActionLeft(player);
            default -> true;
        };
        return paid ? null : Reasons.nothingHappened();
    }

    // ---------------------------------------------------------------- place / pull

    /**
     * Uses the held block, bucket, fire starter or end crystal on the target block, on the side the player sees (the top
     * if possible). Vanilla's use-item-on-block, sneaking so that a chest or lever is built on instead of used; the cost
     * is paid in there (ItemCosts). Buckets aim with the player's view (BucketItem.use).
     */
    @Nullable
    private static Component place(@Nullable CombatEncounter enc, ServerPlayer player, UseActionPayload p, InteractionHand hand, ItemStack stack, boolean dry) {
        if (!ItemCosts.isPlaceAction(stack)) return Reasons.wrongItem();
        if (enc != null && !enc.hasActionLeft(player)) return Reasons.noAction();
        if (p.targetBlock().isEmpty()) return Reasons.noTarget();
        BlockPos pos = p.targetBlock().get();
        if (!player.canInteractWithBlock(pos, 0)) return Reasons.outOfReach();
        BlockHitResult hit = sightOf(player, pos);
        if (hit == null) return Reasons.noLineOfSight();
        if (dry) return null;
        player.lookAt(EntityAnchorArgument.Anchor.EYES, hit.getLocation());
        ServerLevel level = player.serverLevel();
        boolean sneaking = player.isShiftKeyDown();
        boolean worked;
        player.setShiftKeyDown(!level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.TNT));
        try {
            worked = player.gameMode.useItemOn(player, level, stack, hand, hit).consumesAction()
                || player.gameMode.useItem(player, level, player.getItemInHand(hand), hand).consumesAction();
        } finally {
            player.setShiftKeyDown(sneaking);
        }
        player.inventoryMenu.sendAllDataToRemote();
        return (enc == null ? !worked : enc.hasActionLeft(player)) ? Reasons.cannotPlace() : null;
    }

    /** Where the player sees the block: the middle of its top, else its centre, else any side; null if hidden. */
    @Nullable
    private static BlockHitResult sightOf(ServerPlayer player, BlockPos pos) {
        Vec3 eye = player.getEyePosition();
        Vec3 center = Vec3.atCenterOf(pos);
        java.util.List<Vec3> points = new java.util.ArrayList<>(java.util.List.of(center.add(0, 0.49, 0), center));
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
            points.add(center.add(Vec3.atLowerCornerOf(side.getNormal()).scale(0.49)));
        }
        for (Vec3 point : points) {
            Vec3 end = point.add(point.subtract(eye).normalize().scale(0.1));
            BlockHitResult hit = player.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE, player));
            if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos)) return hit;
        }
        return null;
    }

    /** The whole cast at once: the hook would need several ticks, and the creature can't move meanwhile anyway. */
    @Nullable
    private static Component pull(@Nullable CombatEncounter enc, ServerPlayer player, UseActionPayload p, InteractionHand hand, ItemStack stack, boolean dry) {
        if (!(stack.getItem() instanceof FishingRodItem)) return Reasons.wrongItem();
        if (enc != null && !enc.hasActionLeft(player)) return Reasons.noAction();
        LivingEntity target = livingTarget(player, p);
        if (target == null) return p.targetEntity() == UseActionPayload.NO_ENTITY ? Reasons.noTarget() : Reasons.badTarget();
        if (player.distanceTo(target) > RodPull.RANGE) return Reasons.outOfRange();
        if (!player.hasLineOfSight(target)) return Reasons.noLineOfSight();
        if (dry) return null;
        if (enc != null) enc.spend(player, ItemCostEvent.Cost.ACTION, "pull");
        player.lookAt(EntityAnchorArgument.Anchor.EYES, target, EntityAnchorArgument.Anchor.EYES);
        player.swing(hand, true);
        player.level().playSound(null, player.blockPosition(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 1.0F, 1.0F);
        stack.hurtAndBreak(5, player, LivingEntity.getSlotForHand(hand)); // FishingHook.retrieve: 5 for a creature
        RodPull.pull(enc, player, target);
        return null;
    }

    @Nullable
    private static Component jump(@Nullable CombatEncounter enc, ServerPlayer player, UseActionPayload p, boolean dry) {
        if (p.targetBlock().isEmpty()) return Reasons.noTarget();
        ServerMovementGate.INSTANCE.checkPlayer(player); // charge what was walked before the leap
        Component refusal = ActionBar.jumpRefusal(enc, player);
        if (refusal != null) return refusal;
        LeapAction.Plan plan = LeapAction.plan(player.level(), player, p.targetBlock().get(), LeapAction.range(enc, player));
        if (!plan.ok()) return plan.failure();
        if (dry) return null;
        LeapAction.leap(enc, player, plan);
        return null;
    }

    @SuppressWarnings("removal")
    private static void completeUse(ServerPlayer player) {
        try {
            if (completeUsingItem == null) {
                completeUsingItem = net.neoforged.fml.util.ObfuscationReflectionHelper.findMethod(
                    net.minecraft.world.entity.LivingEntity.class, "completeUsingItem");
            }
            completeUsingItem.invoke(player); // virtual: ServerPlayer's override runs
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("cannot complete item use", e);
        }
    }

    @Nullable
    private static Component dodge(CombatEncounter enc, ServerPlayer player, ItemStack stack, boolean dry) {
        if (!ActionItems.isShield(stack)) return Reasons.noShield();
        if (dry) return enc.hasActionLeft(player) ? null : Reasons.noAction();
        return switch (enc.dodge(player)) {
            case SPENT -> {
                player.displayClientMessage(Reasons.dodging().copy().withStyle(ChatFormatting.GREEN), true);
                yield null;
            }
            case NOT_YOUR_TURN -> Reasons.notYourTurn();
            default -> Reasons.noAction();
        };
    }

    // ---------------------------------------------------------------- helpers

    /** The living target named by the payload (not the player itself), or null. */
    @Nullable
    private static LivingEntity livingTarget(ServerPlayer player, UseActionPayload p) {
        if (p.targetEntity() == UseActionPayload.NO_ENTITY) return null;
        Entity e = player.serverLevel().getEntity(p.targetEntity());
        if (!(e instanceof LivingEntity living) || e == player || !living.isAlive()) return null;
        return living;
    }
}
