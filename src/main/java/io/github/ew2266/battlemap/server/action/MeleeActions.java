package io.github.ew2266.battlemap.server.action;

import io.github.ew2266.battlemap.server.encounter.CombatEncounter;
import io.github.ew2266.battlemap.server.service.BattleMapServices;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Engine-run melee hits of the action bar: the off-hand attack (lead decision 3) and the mace smash (lead decision 4),
 * docs/proposals/action-bar-plan.md. Both are vanilla {@code Player.attack} calls at full strength, so the damage is
 * vanilla and goes through the encounter's attack hooks (AttackEntityEvent, EncounterAttackEvent). Server thread.
 */
public final class MeleeActions {
    /** A mace smash needs the target at least this far below the player (MaceItem.canSmashAttack: fall > 1.5). */
    public static final double SMASH_MIN_DROP = 2.0;
    /** Highest leap down onto a target. */
    public static final double SMASH_MAX_DROP = 10.0;
    /** A smash lands less than this far from the target's body. */
    private static final double SMASH_MAX_GAP = 1.0;
    /** Attack-strength ticks set before a hit: well above any weapon's delay, so getAttackStrengthScale is 1. */
    private static final int FULL_STRENGTH_TICKS = 1000;

    private record HeldModifier(Holder<Attribute> attribute, AttributeModifier modifier) { }

    /** Where a mace smash lands and how far the player drops. */
    public record SmashPlan(LivingEntity target, Vec3 landing, double drop, double horizontal) { }

    private MeleeActions() { }

    // ---------------------------------------------------------------- full-strength hit

    /**
     * One vanilla melee hit with the current main hand at full strength. The attack-strength ticker is a field only
     * the player's tick raises (Player.java L319, read at L1230 via getAttackStrengthScale L2112-2113, reset at L1414),
     * so it is set high first. The target's invulnerability frames are cleared: a frozen mob never counts them down
     * (LivingEntity.baseTick skipped while frozen; LivingEntity.hurt L1190-1203 would reduce or drop the second hit of
     * a turn).
     */
    @SuppressWarnings("removal")
    public static void fullStrengthHit(ServerPlayer player, Entity target) {
        target.invulnerableTime = 0;
        net.neoforged.fml.util.ObfuscationReflectionHelper.setPrivateValue(LivingEntity.class, player,
            FULL_STRENGTH_TICKS, "attackStrengthTicker");
        player.attack(target);
    }

    /**
     * Re-applies the held-item attribute modifiers of the main hand after it changed from {@code from} to {@code to}
     * without a tick in between. Vanilla only does this in LivingEntity.collectEquipmentChanges (L2592-2640, from
     * detectEquipmentUpdates L2581 in the tick): the old stack's modifiers are removed, the new one's added as
     * transient modifiers (removed by id first, as L2628-2632). Public for GameTests (mock players never tick, so they
     * never get their held weapon's modifiers otherwise).
     */
    public static void refreshMainHandModifiers(LivingEntity entity, ItemStack from, ItemStack to) {
        applyMainHandModifiers(entity, modifiersOf(from), modifiersOf(to));
    }

    private static List<HeldModifier> modifiersOf(ItemStack stack) {
        List<HeldModifier> list = new ArrayList<>();
        if (!stack.isEmpty()) {
            stack.forEachModifier(EquipmentSlot.MAINHAND, (attr, mod) -> list.add(new HeldModifier(attr, mod)));
        }
        return list;
    }

    private static void applyMainHandModifiers(LivingEntity entity, List<HeldModifier> remove, List<HeldModifier> add) {
        for (HeldModifier m : remove) {
            AttributeInstance inst = entity.getAttributes().getInstance(m.attribute());
            if (inst != null) inst.removeModifier(m.modifier().id());
        }
        for (HeldModifier m : add) {
            AttributeInstance inst = entity.getAttributes().getInstance(m.attribute());
            if (inst != null) {
                inst.removeModifier(m.modifier().id());
                inst.addTransientModifier(m.modifier());
            }
        }
    }

    // ---------------------------------------------------------------- off-hand attack

    /**
     * The off-hand attack: main and off hand are swapped for this one hit (so vanilla uses the off-hand weapon's damage,
     * speed and enchantments), {@link CombatEncounter#isOffHandAttack} is true during it, and everything is swapped back
     * afterwards. If the weapon breaks during the hit, the empty hand goes back to the off hand.
     */
    public static void offHandHit(CombatEncounter enc, ServerPlayer player, Entity target) {
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        List<HeldModifier> mainMods = modifiersOf(main);
        List<HeldModifier> offMods = modifiersOf(off);
        enc.setOffHandAttacker(player);
        player.setItemInHand(InteractionHand.MAIN_HAND, off);
        player.setItemInHand(InteractionHand.OFF_HAND, main);
        applyMainHandModifiers(player, mainMods, offMods);
        try {
            fullStrengthHit(player, target);
        } finally {
            ItemStack weaponNow = player.getMainHandItem(); // the off-hand weapon, or empty if it broke
            ItemStack mainNow = player.getOffhandItem();
            player.setItemInHand(InteractionHand.MAIN_HAND, mainNow);
            player.setItemInHand(InteractionHand.OFF_HAND, weaponNow);
            applyMainHandModifiers(player, offMods, modifiersOf(mainNow));
            enc.setOffHandAttacker(null);
        }
    }

    // ---------------------------------------------------------------- mace smash

    /**
     * The leap for a mace smash onto {@code target}: it must be {@link #SMASH_MIN_DROP}..{@link #SMASH_MAX_DROP} blocks
     * below the player, with a free cell next to its body (on its level, solid ground, room for the player, nobody
     * standing there) that the player can reach in a straight line and within the movement left this turn. The nearest
     * such cell is chosen. A wide target (ravager) covers the cells around its own, so the search grows with its width.
     */
    public static Optional<SmashPlan> planSmash(ServerPlayer player, LivingEntity target) {
        if (target == player || !target.isAlive() || target.level() != player.level()) return Optional.empty();
        double drop = player.getY() - target.getY();
        if (drop < SMASH_MIN_DROP - 1.0E-3 || drop > SMASH_MAX_DROP) return Optional.empty();
        double movement = BattleMapServices.movement().remaining(player);
        ServerLevel level = player.serverLevel();
        BlockPos base = target.blockPosition();
        AABB beside = target.getBoundingBox().inflate(SMASH_MAX_GAP);
        int radius = Mth.ceil((target.getBbWidth() + player.getBbWidth()) / 2 + SMASH_MAX_GAP);
        SmashPlan best = null;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx == 0 && dz == 0) continue;
                BlockPos cell = base.offset(dx, 0, dz);
                Vec3 landing = new Vec3(cell.getX() + 0.5, target.getY(), cell.getZ() + 0.5);
                double horizontal = Math.hypot(landing.x - player.getX(), landing.z - player.getZ());
                if (horizontal > movement || (best != null && horizontal >= best.horizontal())) continue;
                AABB there = player.getBoundingBox().move(landing.subtract(player.position())).deflate(1.0E-4);
                if (!there.intersects(beside) || !level.noCollision(player, there)) continue;
                if (!level.getEntitiesOfClass(LivingEntity.class, there,
                        e -> e != player && e.isAlive() && !e.isSpectator()).isEmpty()) continue;
                BlockPos below = BlockPos.containing(landing.x, landing.y - 0.01, landing.z);
                if (level.getBlockState(below).getCollisionShape(level, below).isEmpty()) continue;
                Vec3 eyeThere = landing.add(0, player.getEyeHeight(), 0);
                if (level.clip(new ClipContext(player.getEyePosition(), eyeThere, ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) continue;
                best = new SmashPlan(target, landing, player.getY() - landing.y, horizontal);
            }
        }
        return Optional.ofNullable(best);
    }

    /** Any encounter member the player could smash now. */
    public static boolean anySmashTarget(CombatEncounter enc, ServerPlayer player) {
        for (Entity e : enc.members()) {
            if (e instanceof LivingEntity l && e != player && planSmash(player, l).isPresent()) return true;
        }
        return false;
    }

    /**
     * Runs the smash: the player is moved next to the target (the movement gate charges the horizontal distance at its
     * next check, ServerMovementGate.checkPlayer), {@code fallDistance} is set to the drop so vanilla's smash bonus
     * applies (MaceItem.canSmashAttack L203-205, getAttackDamageBonus L119-139), the hit is made on the ground (no
     * vanilla jump critical, Player.attack L1252-1260), and the fall distance is reset (no fall damage). The action is
     * spent by the attack hook like any melee attack.
     */
    public static void smash(ServerPlayer player, SmashPlan plan) {
        LivingEntity target = plan.target();
        player.teleportTo(plan.landing().x, plan.landing().y, plan.landing().z); // ServerPlayer.teleportTo L1524-1526
        player.lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(target.getX(), target.getY(0.5), target.getZ()));
        player.setOnGround(true);
        player.fallDistance = (float) plan.drop();
        try {
            fullStrengthHit(player, target);
        } finally {
            player.resetFallDistance();
        }
    }
}
