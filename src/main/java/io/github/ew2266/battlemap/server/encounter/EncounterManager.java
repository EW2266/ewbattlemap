package io.github.ew2266.battlemap.server.encounter;

import io.github.ew2266.battlemap.api.BattleMapApi;
import io.github.ew2266.battlemap.api.event.EncounterAttackEvent;
import io.github.ew2266.battlemap.api.event.ItemCostEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.monster.warden.AngerLevel;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import io.github.ew2266.battlemap.server.action.ActionItems;
import io.github.ew2266.battlemap.server.action.ItemCosts;

/**
 * Server-wide registry of running encounters and the entry points the event listeners call. Several independent
 * encounters can run in one level; an entity is in at most one. Server thread only.
 * <p>
 * GameTest isolation: on a {@link GameTestServer} only entities tagged {@link #TEST_TAG_PREFIX}{@code <group>} take
 * part, and only with entities of the same group, so encounter tests don't reach into other tests' arenas and other
 * subsystems' tests never start encounters by accident. Normal servers are unaffected.
 */
public final class EncounterManager {
    /** Entity tag prefix that opts an entity into encounters on a GameTest server. */
    public static final String TEST_TAG_PREFIX = "ewbattlemap.enctest.";

    private static final List<CombatEncounter> ENCOUNTERS = new ArrayList<>();
    private static final AtomicInteger NEXT_ID = new AtomicInteger(1);
    private static final SecureRandom SEEDS = new SecureRandom();
    private static long lastTick;

    static {
        // Public API lookup (api.BattleMapApi); this class loads on the first server tick (EncounterEvents).
        BattleMapApi.installLookup(EncounterManager::find);
    }

    private EncounterManager() { }

    // ---------------------------------------------------------------- queries

    public static List<CombatEncounter> encounters() {
        return Collections.unmodifiableList(new ArrayList<>(ENCOUNTERS));
    }

    public static Optional<CombatEncounter> find(Entity e) {
        for (CombatEncounter enc : ENCOUNTERS) if (!enc.isEnded() && enc.contains(e)) return Optional.of(enc);
        return Optional.empty();
    }

    public static Optional<CombatEncounter> byId(int id) {
        for (CombatEncounter enc : ENCOUNTERS) if (enc.id() == id && !enc.isEnded()) return Optional.of(enc);
        return Optional.empty();
    }

    /** The running encounter with the member closest to {@code pos} within range (radius + leave margin), or null. */
    @Nullable
    public static CombatEncounter nearestTo(ServerLevel level, BlockPos pos) {
        if (ENCOUNTERS.isEmpty()) return null; // asked for every fluid and fire tick
        double range = EncounterSettings.radius + EncounterSettings.leaveMargin;
        double best = range * range;
        CombatEncounter nearest = null;
        for (CombatEncounter enc : ENCOUNTERS) {
            if (enc.isEnded() || enc.level() != level) continue;
            for (Entity m : enc.members()) {
                double d = m.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
                if (d <= best) {
                    best = d;
                    nearest = enc;
                }
            }
        }
        return nearest;
    }

    /** Ends the player's turn (command entry point). */
    public static CombatEncounter.EndTurnResult requestEndTurn(ServerPlayer player) {
        return find(player).map(enc -> enc.requestEndTurn(player)).orElse(CombatEncounter.EndTurnResult.NOT_IN_ENCOUNTER);
    }

    /** Dash for the player (command / key binding entry point). */
    public static CombatEncounter.DashResult requestDash(ServerPlayer player) {
        return find(player).map(enc -> enc.requestDash(player)).orElse(CombatEncounter.DashResult.NOT_IN_ENCOUNTER);
    }

    // ---------------------------------------------------------------- starting and joining

    /**
     * Starts an encounter around the trigger entities, or adds them to the encounter they or their surroundings are
     * already in. Returns the encounter, or empty if nothing started (e.g. not allowed on a GameTest server).
     */
    public static Optional<CombatEncounter> startOrJoin(ServerLevel level, List<? extends LivingEntity> triggers) {
        if (triggers.isEmpty()) return Optional.empty();
        String group = testGroup(triggers.get(0));
        if (group == null) return Optional.empty();
        for (LivingEntity t : triggers) {
            if (!t.isAlive() || t.isSpectator() || t.level() != level || !group.equals(testGroup(t))) return Optional.empty();
        }
        Set<CombatEncounter> existing = new LinkedHashSet<>();
        for (LivingEntity t : triggers) find(t).ifPresent(existing::add);
        if (existing.size() > 1) return Optional.empty(); // v1: encounters never merge
        CombatEncounter target = existing.isEmpty() ? findNear(level, triggers, group) : existing.iterator().next();
        if (target != null) {
            for (LivingEntity t : triggers) target.join(t, true);
            return Optional.of(target);
        }
        Map<LivingEntity, Boolean> participants = gather(level, triggers, group);
        CombatEncounter enc = CombatEncounter.start(NEXT_ID.getAndIncrement(), SEEDS.nextLong(), level, group,
            participants, lastTick, triggers.get(0));
        ENCOUNTERS.add(enc);
        enc.postStarted(); // after registering, so BattleMapApi.encounterOf works inside listeners
        return Optional.of(enc);
    }

    private static CombatEncounter findNear(ServerLevel level, List<? extends LivingEntity> triggers, String group) {
        double r2 = EncounterSettings.radius * EncounterSettings.radius;
        for (CombatEncounter enc : ENCOUNTERS) {
            if (enc.isEnded() || enc.level() != level || !group.equals(enc.testGroup())) continue;
            for (Entity m : enc.members()) {
                for (LivingEntity t : triggers) if (m.distanceToSqr(t) <= r2) return enc;
            }
        }
        return null;
    }

    /**
     * Participants of a new encounter: the triggers, then every non-creative player within the radius of a trigger,
     * then every mob within the radius that is hostile (an {@link Enemy} that is not a calm {@link NeutralMob}) or
     * targets someone already gathered. Creative players take part only as triggers; spectators never.
     * Value: whether the entity is hostile to the players. Non-player triggers are hostile (they targeted or were
     * attacked by a player); a gathered mob is hostile if it is a non-calm Enemy or targets a gathered player. A mob
     * that only targets a hostile mob (e.g. an iron golem), and every passive or calm neutral mob in range, joins as a
     * non-hostile third party: it takes turns (vanilla AI wanders) but never keeps the encounter going.
     */
    static Map<LivingEntity, Boolean> gather(ServerLevel level, List<? extends LivingEntity> triggers, String group) {
        double r = EncounterSettings.radius;
        AABB box = triggers.get(0).getBoundingBox();
        for (LivingEntity t : triggers) box = box.minmax(t.getBoundingBox());
        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, box.inflate(r), e ->
            e.isAlive() && !e.isSpectator() && !(e instanceof ArmorStand) && find(e).isEmpty()
                && group.equals(testGroup(e)) && withinRange(e, triggers, r));
        Map<LivingEntity, Boolean> result = new LinkedHashMap<>();
        for (LivingEntity t : triggers) result.put(t, !(t instanceof ServerPlayer));
        for (LivingEntity c : candidates) {
            if (c instanceof ServerPlayer sp && !sp.isCreative()) result.putIfAbsent(c, false);
        }
        for (LivingEntity c : candidates) {
            if (!(c instanceof Mob mob) || result.containsKey(c)) continue;
            boolean hostile = isHostileNow(mob);
            // Passive and neutral mobs in range join too, as non-hostile third parties (user decision 2026-12-16).
            result.put(c, hostile);
        }
        return result;
    }

    private static boolean withinRange(Entity e, List<? extends LivingEntity> triggers, double r) {
        for (LivingEntity t : triggers) if (e.distanceToSqr(t) <= r * r) return true;
        return false;
    }

    /**
     * The entity's GameTest group: "" on normal servers (everyone matches), on a GameTest server its
     * {@link #TEST_TAG_PREFIX} tag, or null if it has none (it never takes part).
     */
    static String testGroup(Entity e) {
        MinecraftServer server = e.getServer();
        if (!(server instanceof GameTestServer)) return "";
        for (String tag : e.getTags()) if (tag.startsWith(TEST_TAG_PREFIX)) return tag;
        return null;
    }

    private static boolean canJoin(CombatEncounter enc, Entity e, Entity near) {
        double max = EncounterSettings.radius + EncounterSettings.leaveMargin;
        return Objects.equals(enc.testGroup(), testGroup(e)) && e.level() == enc.level()
            && e.distanceToSqr(near) <= max * max;
    }

    /**
     * Hostile to players right now (user decision 2026-12-16: combat only starts and lasts while something actually
     * wants to fight). True when the mob targets a player, or it is an {@link Enemy} that is not a calm-unless-provoked
     * kind. Neutral mobs ({@link NeutralMob}: wolf, iron golem, bee, polar bear, enderman, zombified piglin) and piglins
     * ({@link AbstractPiglin}, brain target: AbstractPiglin.java L114-115) and spiders / cave spiders (neutral in light,
     * Spider.java L227-229) count only while they target a player.
     * Passive mobs (cow, villager…) never do unless they target a player (llama spit, goat…).
     */
    public static boolean isHostileNow(Entity e) {
        if (!(e instanceof Mob mob) || !mob.isAlive()) return false;
        if (mob.getTarget() instanceof Player p && p.isAlive() && !p.isSpectator()) return true;
        if (mob instanceof NeutralMob || mob instanceof AbstractPiglin || mob instanceof Spider) return false;
        return mob instanceof Enemy;
    }

    /**
     * Has aggro on a player right now: what keeps a running encounter going (user decision 2026-12-16, playtest 2:
     * combat ends when no mob targets a player). {@link Mob#getTarget()} covers brain-driven mobs too (hoglin, zoglin,
     * piglins, warden, breeze override it to read the brain: e.g. Hoglin.java L393-395). Frozen mobs don't tick, so they
     * keep their target between turns; a mob loses it only through its own AI on its turn (out of follow range, out
     * of sight too long, calmed down). The ender dragon never sets a target, so it always counts while alive.
     */
    public static boolean hasAggro(Entity e) {
        if (!(e instanceof Mob mob) || !mob.isAlive()) return false;
        if (mob instanceof EnderDragon) return true;
        return mob.getTarget() instanceof Player p && p.isAlive() && !p.isSpectator();
    }

    // ---------------------------------------------------------------- event entry points

    /** A mob is about to get a new target (LivingChangeTargetEvent). Starts or extends an encounter. */
    static void onTargetChanged(Mob mob, LivingEntity target) {
        if (target == null || !(mob.level() instanceof ServerLevel level) || target.level() != level) return;
        if (!mob.isAlive() || !target.isAlive()) return;
        CombatEncounter mobEnc = find(mob).orElse(null);
        CombatEncounter targetEnc = find(target).orElse(null);
        boolean targetIsPlayer = target instanceof ServerPlayer sp && !sp.isSpectator();
        if (mobEnc != null && mobEnc == targetEnc) {
            if (targetIsPlayer) mobEnc.join(mob, true); // a third party turning on a player becomes hostile
            return;
        }
        if (mobEnc == null && targetEnc != null) {
            if (canJoin(targetEnc, mob, target)) targetEnc.join(mob, targetIsPlayer); // late joiner
            return;
        }
        if (mobEnc != null && targetEnc == null) {
            if (targetIsPlayer && canJoin(mobEnc, target, mob)) {
                mobEnc.join(target, false);
                mobEnc.join(mob, true);
            }
            return;
        }
        if (mobEnc == null && targetIsPlayer && mob.distanceToSqr(target) <= EncounterSettings.radius * EncounterSettings.radius) {
            startOrJoin(level, List.of(mob, target));
        }
    }

    /** A player attacks an entity (AttackEntityEvent). Returns true if the attack must be cancelled. */
    static boolean onPlayerAttack(ServerPlayer player, Entity targetEntity) {
        if (!(targetEntity instanceof LivingEntity target) || target instanceof ArmorStand || !target.isAlive()
            || player.isSpectator()) {
            return false;
        }
        CombatEncounter enc = find(player).orElse(null);
        CombatEncounter targetEnc = find(target).orElse(null);
        if (enc != null) {
            if (!enc.isActing(player)) {
                refuse(player, "ewbattlemap.turn.not_your_turn", "It is not your turn.");
                return true;
            }
            if (targetEnc != null && targetEnc != enc) return true;
            if (targetEnc == null && !canJoin(enc, target, player)) return true;
            enc.join(target, isHostileNow(target)); // joins; it turns hostile only if it fights back
            // The off-hand attack was paid with the Bonus Action by the action bar (server.action.ActionHandler).
            if (enc.isOffHandAttack(player)) return false;
            if (EncounterSettings.playerAttackSpendsAction) {
                var budget = enc.currentBudget();
                if (budget.isPresent() && !budget.get().spendAction()) {
                    refuse(player, "ewbattlemap.turn.no_action", "You have already used your action this turn.");
                    return true;
                }
                if (budget.isPresent()) enc.postActionSpent(player, "attack");
            }
            enc.noteMeleeAttack(player);
            return false;
        }
        if (targetEnc != null) {
            if (canJoin(targetEnc, player, target)) {
                targetEnc.join(player, false);
                targetEnc.join(target, isHostileNow(target));
                provoke(target, player);
                return true; // no free hit: the attack can be made on the player's turn
            }
            return false;
        }
        // Hitting a passive or calm neutral mob is not a fight: the hit lands in real time. If the mob fights back
        // (wolf, iron golem, piglin…), its new target starts the encounter (onTargetChanged).
        if (!isHostileNow(target)) return false;
        // Mobs never target a creative player, so there would be no fight to have: the hit lands in real time too.
        if (player.isCreative() && !hasAggro(target)) return false;
        CombatEncounter started = startOrJoin(player.serverLevel(), List.of(player, target)).orElse(null);
        if (started == null) return false;
        provoke(target, player);
        if (started.members().stream().noneMatch(EncounterManager::hasAggro)) {
            started.end("no enemies left"); // it can't be provoked (e.g. another mod forbids the target): let the hit land
            return false;
        }
        return true;
    }

    /**
     * The triggering hit is cancelled, so vanilla's hurt-by retaliation never happens: make the attacked mob target
     * the attacker, or the encounter would end at once for lack of aggro (see {@link #hasAggro}).
     */
    private static void provoke(LivingEntity target, ServerPlayer player) {
        if (!(target instanceof Mob mob) || mob.getTarget() != null || player.isCreative()) return;
        mob.setTarget(player);
        if (mob.getTarget() != null) return;
        // Brain-driven mobs (hoglin, zoglin, warden, breeze) read their target from the brain, which setTarget doesn't write.
        if (mob instanceof Warden warden) {
            warden.increaseAngerAt(player, AngerLevel.ANGRY.getMinimumAnger() + 20, false); // as Warden.hurt L526-536
            warden.setAttackTarget(player);
        } else if (mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) {
            mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, player);
        }
    }

    /**
     * Incoming damage. Participants deal damage only on their own turn. Safety net for mobs that acquired their
     * target out of range (brain-based mobs fire the target event only once): a non-participant mob hitting a player
     * or a participant starts or joins an encounter instead of landing the hit. A hit by the acting member goes through
     * {@link EncounterAttackEvent}. Returns true to cancel.
     */
    static boolean onDamage(LivingEntity victim, DamageContainer container) {
        DamageSource source = container.getSource();
        Entity attacker = source.getEntity();
        if (attacker == null) return false;
        CombatEncounter enc = find(attacker).orElse(null);
        if (enc == null) {
            if (!(attacker instanceof Mob mob) || !(mob.level() instanceof ServerLevel level) || !mob.isAlive()) return false;
            CombatEncounter victimEnc = find(victim).orElse(null);
            boolean victimIsPlayer = victim instanceof ServerPlayer sp && !sp.isSpectator();
            if (victimEnc != null) {
                if (!canJoin(victimEnc, mob, victim)) return false;
                victimEnc.join(mob, victimIsPlayer);
                return true;
            }
            double r = EncounterSettings.radius;
            return victimIsPlayer && mob.distanceToSqr(victim) <= r * r
                && startOrJoin(level, List.of(mob, victim)).isPresent();
        }
        if (enc.isActing(attacker)) {
            if (!(attacker instanceof ServerPlayer)) enc.noteAttack(); // before the API event: a miss still ends the turn
            // Public API: listeners may turn the hit into a miss (cancel) or change the damage (EncounterAttackEvent).
            return NeoForge.EVENT_BUS.post(new EncounterAttackEvent(enc, attacker, victim, container, enc.contains(victim)))
                .isCanceled();
        }
        return true;
    }

    /** A fresh projectile joins the level. Returns true if its spawn must be cancelled (off-turn shot). */
    static boolean onProjectileSpawn(Projectile projectile) {
        if (projectile instanceof FishingHook) return false;
        Entity owner = projectile.getOwner();
        if (owner == null) return false;
        CombatEncounter enc = find(owner).orElse(null);
        return enc != null && enc.onProjectileSpawn(projectile, owner);
    }

    /**
     * A living entity starts using an item (LivingEntityUseItemEvent.Start). Eating and drinking (the action bar's Use)
     * cost the action (or what {@link ItemCostEvent} says): refused off the player's turn and when it can't be paid. Returns true to cancel.
     */
    static boolean onItemUseStart(LivingEntity entity, ItemStack stack) {
        if (!(entity instanceof ServerPlayer player) || !ActionItems.isUsable(stack)) return false;
        CombatEncounter enc = find(player).orElse(null);
        if (enc == null) return false;
        Component reason = ItemCosts.refusal(enc, player, ItemCosts.cost(enc, player, stack, ItemCostEvent.Use.CONSUME),
            ItemCostEvent.Use.CONSUME);
        if (reason == null) return false;
        player.displayClientMessage(reason.copy().withStyle(ChatFormatting.RED), true);
        return true;
    }

    /** An item use completed (LivingEntityUseItemEvent.Finish): a finished Use (eat, drink) is paid. */
    static void onItemUseFinish(LivingEntity entity, ItemStack stack) {
        if (!(entity instanceof ServerPlayer player) || !ActionItems.isUsable(stack)) return;
        find(player).ifPresent(enc ->
            enc.spend(player, ItemCosts.cost(enc, player, stack, ItemCostEvent.Use.CONSUME), "use"));
    }

    /**
     * First-person right-click of a bow, crossbow or throwable in combat (PlayerInteractEvent.RightClickItem): refused
     * off the player's turn and when the action is spent, before vanilla draws or consumes the ammo (the projectile
     * hook would cancel the spawn only after that). Returns true to cancel.
     */
    static boolean onRightClickItem(ServerPlayer player, ItemStack stack) {
        if (!ActionItems.isShooter(stack) && !ActionItems.isThrowable(stack)) return false;
        CombatEncounter enc = find(player).orElse(null);
        if (enc == null) return false;
        if (!enc.isActing(player)) {
            refuse(player, "ewbattlemap.turn.not_your_turn", "It is not your turn.");
            return true;
        }
        if (EncounterSettings.playerAttackSpendsAction && !enc.hasActionLeft(player)) {
            refuse(player, "ewbattlemap.turn.no_action", "You have already used your action this turn.");
            return true;
        }
        return false;
    }

    private static void refuse(ServerPlayer player, String key, String fallback) {
        player.displayClientMessage(Component.translatableWithFallback(key, fallback).withStyle(ChatFormatting.RED), true);
    }

    static void onProjectileImpact(Projectile projectile) {
        for (CombatEncounter enc : ENCOUNTERS) if (!enc.isEnded()) enc.onProjectileImpact(projectile);
    }

    static void onLogout(ServerPlayer player) {
        find(player).ifPresent(enc -> enc.remove(player, "logged out"));
    }

    static void tick(MinecraftServer server) {
        lastTick = server.getTickCount();
        for (CombatEncounter enc : List.copyOf(ENCOUNTERS)) {
            enc.tick(lastTick);
            if (!enc.isEnded() && lastTick % EncounterSettings.joinScanIntervalTicks == 0) scanLateJoiners(enc);
        }
        ENCOUNTERS.removeIf(CombatEncounter::isEnded);
    }

    /**
     * Mobs that wander into range of a running encounter join it (user decision 2026-12-16: passive mobs too).
     * Hostility uses the same rule as {@link #gather}.
     */
    static void scanLateJoiners(CombatEncounter enc) {
        double r = EncounterSettings.radius;
        List<Entity> anchors = List.copyOf(enc.members());
        for (Entity anchor : anchors) {
            if (!(anchor instanceof ServerPlayer)) continue;
            for (Mob mob : enc.level().getEntitiesOfClass(Mob.class, anchor.getBoundingBox().inflate(r), e ->
                    e.isAlive() && find(e).isEmpty() && Objects.equals(enc.testGroup(), testGroup(e))
                        && e.distanceToSqr(anchor) <= r * r)) {
                enc.join(mob, isHostileNow(mob));
            }
        }
    }

    /** Ends every encounter (server stop). */
    static void endAll(String reason) {
        for (CombatEncounter enc : List.copyOf(ENCOUNTERS)) enc.end(reason);
        ENCOUNTERS.clear();
    }
}
