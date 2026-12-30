package io.github.ew2266.battlemap.server.encounter;

import io.github.ew2266.battlemap.BattleMapMod;
import javax.annotation.Nullable;
import io.github.ew2266.battlemap.api.EncounterView;
import io.github.ew2266.battlemap.api.event.CombatantStatsEvent;
import io.github.ew2266.battlemap.api.event.EncounterEvent;
import io.github.ew2266.battlemap.api.event.ItemCostEvent;
import io.github.ew2266.battlemap.server.sync.FightFeedPayload;
import net.neoforged.neoforge.common.NeoForge;
import io.github.ew2266.battlemap.rules.dice.SeededRng;
import io.github.ew2266.battlemap.rules.turn.Encounter;
import io.github.ew2266.battlemap.rules.turn.EncounterListener;
import io.github.ew2266.battlemap.rules.turn.InitiativeOrder;
import io.github.ew2266.battlemap.rules.turn.Participant;
import io.github.ew2266.battlemap.rules.turn.SurpriseRule;
import io.github.ew2266.battlemap.rules.turn.TurnBudget;
import io.github.ew2266.battlemap.server.effect.RoundClock;
import io.github.ew2266.battlemap.server.effect.SpreadClock;
import io.github.ew2266.battlemap.server.service.BattleMapServices;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.HashSet;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.projectile.Projectile;

/**
 * One running encounter in a level: binds the pure-rules {@link Encounter} to world entities and drives its turn
 * loop from the server tick ({@link #tick}). Two sides in v1: players versus every non-player participant.
 * <p>
 * Only {@link #tick} moves the turn state machine (at most one turn transition per tick); event handlers only change
 * membership, register projectiles or record flags. Server thread only.
 */
public final class CombatEncounter implements EncounterListener, EncounterView {
    /** Result of a player's request to end their turn. */
    public enum EndTurnResult { NOT_IN_ENCOUNTER, NOT_YOUR_TURN, PENDING_RESOLUTION, ENDED }
    /** Result of a player's Dash request. */
    public enum DashResult { NOT_IN_ENCOUNTER, NOT_YOUR_TURN, NO_ACTION_LEFT, DASHED }
    /** Result of spending part of the turn budget for an action-bar action (Dodge, off-hand attack, Use). */
    public enum SpendResult { NOT_YOUR_TURN, NO_ACTION_LEFT, NO_BONUS_ACTION, ATTACK_FIRST, ALREADY_USED, SPENT }

    /** Speed modifier that holds a mob in place once it has used its movement for the turn. */
    public static final ResourceLocation MOB_HOLD_MODIFIER_ID =
        ResourceLocation.fromNamespaceAndPath(BattleMapMod.MODID, "mob_turn_hold");
    /** A single-tick horizontal jump larger than this (blocks) is a teleport, not walking. */
    private static final double MOB_TELEPORT_STEP = 4.0;

    private record PendingShot(Encounter.PendingToken token, Projectile projectile, long startTick) { }

    private final int id;
    private final long seed;
    private final ServerLevel level;
    private final String testGroup;
    private final Encounter rules = new Encounter();
    private final Map<UUID, Entity> members = new LinkedHashMap<>();
    private final Map<EntityType<?>, Integer> groupTotals = new HashMap<>();
    private final Map<UUID, PendingShot> pendingShots = new LinkedHashMap<>();
    /** Non-player members hostile to the players; the encounter ends when none is left. */
    private final Set<UUID> hostiles = new HashSet<>();

    private long now;
    private Entity actor;
    private boolean actorRemoved;
    private long turnStartTick;
    private boolean mobDone;
    private boolean attackObserved;
    private long attackTick;
    private boolean prevSwinging;
    /** Mob turn movement: horizontal path walked this turn, its budget, last sampled position, and the stop point. */
    private double mobSpent;
    private double mobBudget;
    private double mobLastX;
    private double mobLastZ;
    private double mobLastY;
    private double mobFlyBudget;
    private double mobSwimBudget;
    private double mobSwimCost = 1;
    private Vec3 mobAnchor;
    /** The anchor holds all three axes (flying / swimming stop), not only the horizontal ones. */
    private boolean mobAnchorFree;
    /** The acting player's movement allowances this turn (1, +1 per Dash) and the Speed / Slowness factor they were given with. */
    private int speedShares;
    private double speedFactor;
    private boolean ended;
    /** The acting player took the Attack action (a melee hit) this turn: unlocks the off-hand attack. */
    private boolean attackedThisTurn;
    /** The acting player made its off-hand attack this turn. */
    private boolean offHandAttackUsed;
    /** Set while the engine runs an off-hand attack (hands swapped for that one hit). */
    @Nullable private UUID offHandAttacker;
    /** Last projectile spend (owner, server tick): projectiles of one use in the same tick share it (Multishot). */
    @Nullable private UUID lastShotOwner;
    private long lastShotTick = Long.MIN_VALUE;
    private final java.util.Set<UUID> surprised = new java.util.HashSet<>();
    private String endReason = "";

    private CombatEncounter(int id, long seed, ServerLevel level, String testGroup) {
        this.id = id;
        this.seed = seed;
        this.level = level;
        this.testGroup = testGroup;
    }

    /**
     * Creates and starts an encounter: rolls initiative (one shared roll per entity type for non-players, SRD 5.2.1
     * group initiative), freezes every non-player participant and locks every player until turns begin on the next tick.
     */
    static CombatEncounter start(int id, long seed, ServerLevel level, String testGroup,
                                 Map<? extends LivingEntity, Boolean> participants, long now,
                                 @Nullable LivingEntity initiator) {
        CombatEncounter enc = new CombatEncounter(id, seed, level, testGroup);
        enc.now = now;
        SeededRng rng = new SeededRng(seed);
        SurpriseRule rule = EncounterSettings.surpriseRule;
        List<Participant> list = new ArrayList<>();
        Map<String, Integer> preRolled = new HashMap<>();
        for (Map.Entry<? extends LivingEntity, Boolean> m : participants.entrySet()) {
            LivingEntity e = m.getKey();
            if (enc.members.containsKey(e.getUUID())) continue;
            Participant p = participantOf(e, surprisedAtStart(e, initiator, participants), e.isInvisible());
            if (p.surprised()) {
                enc.surprised.add(e.getUUID());
                BattleMapMod.LOGGER.debug("Encounter #{}: {} is surprised", id, e.getName().getString());
            }
            enc.members.put(e.getUUID(), e);
            if (m.getValue() && !p.isPlayer()) enc.hostiles.add(e.getUUID());
            list.add(p);
            if (!p.isPlayer()) {
                Integer total = enc.groupTotals.get(e.getType());
                if (total == null) {
                    total = InitiativeOrder.rollD20(rng, rule.initiativeMode(p)) + p.initiativeBonus();
                    enc.groupTotals.put(e.getType(), total);
                }
                preRolled.put(p.id(), total);
            }
        }
        enc.rules.addListener(enc);
        enc.rules.start(list, preRolled, rng, rule);
        BattleMapMod.LOGGER.info("Encounter #{} started in {} with seed {} ({} participants)",
            id, level.dimension().location(), seed, list.size());
        List<Entity> mobs = new ArrayList<>();
        for (Entity e : enc.members.values()) {
            if (e instanceof ServerPlayer sp) BattleMapServices.movement().lock(sp);
            else mobs.add(e);
        }
        BattleMapServices.freeze().freeze(level, mobs);
        enc.announce(Component.translatableWithFallback("ewbattlemap.fight.start", "Combat!").withStyle(ChatFormatting.GOLD)); // the order is in the turn list
        return enc;
    }

    /**
     * The rules participant for an entity. Vanilla defaults ({@link #vanillaSpeedFeet}, initiative bonus 0, tie-breaker
     * 0), then {@link CombatantStatsEvent} listeners (public API) overwrite them. Public for GameTests.
     */
    public static Participant participantOf(Entity e) {
        return participantOf(e, false, false);
    }

    /** As {@link #participantOf(Entity)}, with the surprise / initiative-advantage defaults detected at the start. */
    public static Participant participantOf(Entity e, boolean surprised, boolean initiativeAdvantage) {
        boolean player = e instanceof ServerPlayer;
        if (!(e instanceof LivingEntity living)) {
            return new Participant(e.getUUID().toString(), 0, 0, player, EncounterSettings.playerSpeedBlocks, false);
        }
        CombatantStatsEvent stats = statsOf(living, surprised, initiativeAdvantage);
        return new Participant(e.getUUID().toString(), stats.getInitiativeBonus(), stats.getTieBreaker(), player,
            stats.getSpeedFeet() / 5.0, stats.isSurprised(), stats.hasInitiativeAdvantage());
    }

    /** Posts {@link CombatantStatsEvent} with the vanilla defaults and returns it after the listeners ran. */
    public static CombatantStatsEvent statsOf(LivingEntity living, boolean surprised, boolean initiativeAdvantage) {
        return NeoForge.EVENT_BUS.post(new CombatantStatsEvent(living, 0, 0, vanillaSpeedFeet(living),
            EncounterSettings.mobFlySpeedFeet, EncounterSettings.mobSwimSpeedFeet, surprised, initiativeAdvantage));
    }

    // ---------------------------------------------------------------- surprise detection

    /** Half-angle of a creature's field of view for noticing someone (cos 60°): lead choice 2026-12-16. */
    private static final double VIEW_COS = 0.5;
    /** A mob hurt within this many ticks before the fight knows something is up. */
    private static final int RECENTLY_HURT_TICKS = 100;

    /**
     * Whether {@code e} is surprised when the encounter starts (design.md "Surprise"; SRD 5.2.1 leaves who is surprised
     * to the GM, this is the engine's default, config {@code detectSurprise}). The creature that started the fight is
     * never surprised. A mob already targeting someone, or hurt in the last 5 s, is aware. Otherwise a creature is
     * surprised unless it notices an opponent: one that is not Invisible, in its line of sight and inside its field of
     * view (120°); a sneaking player is noticed only within 2 blocks. Opponents: for a player the hostile mobs, for a
     * mob the players.
     */
    static boolean surprisedAtStart(LivingEntity e, @Nullable LivingEntity initiator, Map<? extends LivingEntity, Boolean> all) {
        if (!EncounterSettings.detectSurprise || e == initiator) return false;
        if (e instanceof net.minecraft.world.entity.Mob mob) {
            if (mob.getTarget() != null) return false;
            if (mob.getLastHurtByMob() != null && mob.tickCount - mob.getLastHurtByMobTimestamp() < RECENTLY_HURT_TICKS) {
                return false;
            }
        }
        boolean isPlayer = e instanceof ServerPlayer;
        for (Map.Entry<? extends LivingEntity, Boolean> m : all.entrySet()) {
            LivingEntity other = m.getKey();
            if (other == e) continue;
            boolean opponent = isPlayer ? !(other instanceof ServerPlayer) && m.getValue() : other instanceof ServerPlayer;
            if (opponent && notices(e, other)) return false;
        }
        return true;
    }

    /** {@code watcher} notices {@code other}: visible, in line of sight and in its field of view. */
    static boolean notices(LivingEntity watcher, LivingEntity other) {
        if (other.isInvisible()) return false;
        if (other.isShiftKeyDown() && watcher.distanceTo(other) > 2.0) return false;
        if (!watcher.hasLineOfSight(other)) return false;
        Vec3 look = watcher.getViewVector(1.0F);
        Vec3 to = other.getEyePosition().subtract(watcher.getEyePosition());
        double len = to.length();
        return len < 1.0E-6 || look.dot(to) / len >= VIEW_COS;
    }

    /**
     * Speed in feet without any listener. Players: config {@code playerSpeedBlocks} (6 blocks = 30 ft). Mobs: from the
     * BASE {@code movement_speed} attribute (not the current value, so the turn hold, potions and baby bonus don't
     * count). Vanilla mobs walk with acceleration proportional to speed squared (Mob.setSpeed sets zza = speed,
     * LivingEntity.travel scales the input by speed again), so feet = {@code mobBaseSpeedFeet} × (base / 0.25)²,
     * rounded to 5 ft and clamped to 5..60. Zombie 0.23 → 25 ft, skeleton/creeper 0.25 → 30 ft, spider 0.3 → 45 ft.
     */
    public static int vanillaSpeedFeet(LivingEntity e) {
        if (e instanceof ServerPlayer) return (int) Math.round(EncounterSettings.playerSpeedBlocks * 5);
        AttributeInstance speed = e.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return EncounterSettings.mobBaseSpeedFeet;
        double ratio = speed.getBaseValue() / 0.25;
        int feet = (int) (Math.round(EncounterSettings.mobBaseSpeedFeet * ratio * ratio / 5.0) * 5);
        return Math.max(5, Math.min(60, feet));
    }

    /**
     * Speed and Slowness change the movement per turn as much as vanilla changes walking speed: +20% per Speed level,
     * -15% per Slowness level (MobEffects L31-43), never below 0. Applied on top of {@link CombatantStatsEvent}.
     */
    public static double speedFactor(Entity e) {
        if (!(e instanceof LivingEntity living)) return 1;
        MobEffectInstance fast = living.getEffect(MobEffects.MOVEMENT_SPEED);
        MobEffectInstance slow = living.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        double factor = 1;
        if (fast != null) factor *= 1 + 0.2 * (fast.getAmplifier() + 1);
        if (slow != null) factor *= Math.max(0, 1 - 0.15 * (slow.getAmplifier() + 1));
        return factor;
    }

    /** Speed or Slowness gained or lost during the player's own turn (a potion, milk) counts at once. */
    private void updateSpeedFactor(ServerPlayer player) {
        double factor = speedFactor(player);
        if (factor == speedFactor) return;
        double blocks = rules.currentTurnOwner().map(Participant::speedBlocks).orElse(0.0);
        BattleMapServices.movement().adjustBudget(player, speedShares * blocks * (factor - speedFactor));
        speedFactor = factor;
    }

    // ---------------------------------------------------------------- membership

    /**
     * Late joiner: rolls initiative (or reuses its type's group roll) and is frozen/locked until its turn.
     * {@code hostile}: a non-player that fights the players (an existing member can only become hostile, never calm).
     */
    void join(LivingEntity e, boolean hostile) {
        if (ended) return;
        if (hostile && !(e instanceof ServerPlayer) && members.containsKey(e.getUUID())) hostiles.add(e.getUUID());
        if (members.containsKey(e.getUUID())) return;
        Participant p = participantOf(e);
        members.put(e.getUUID(), e);
        if (hostile && !p.isPlayer()) hostiles.add(e.getUUID());
        int total;
        if (!p.isPlayer() && groupTotals.containsKey(e.getType())) {
            total = groupTotals.get(e.getType());
            rules.addParticipant(p, total);
        } else {
            total = rules.addParticipant(p);
            if (!p.isPlayer()) groupTotals.put(e.getType(), total);
        }
        if (e instanceof ServerPlayer sp) BattleMapServices.movement().lock(sp);
        else BattleMapServices.freeze().freeze(level, List.of(e));
        BattleMapMod.LOGGER.debug("Encounter #{}: {} joined with initiative {}", id, e, total);
        announce(Component.translatableWithFallback("ewbattlemap.fight.joined",
            "%1$s joins the fight (initiative %2$s)", e.getDisplayName(), total));
        NeoForge.EVENT_BUS.post(new EncounterEvent.ParticipantJoined(this, e, total));
    }

    /** Removes a participant (died, fled, logged out) and lifts its freeze/lock. */
    void remove(Entity e, String reason) {
        if (ended || members.remove(e.getUUID()) == null) return;
        hostiles.remove(e.getUUID());
        RoundClock.forget(e);
        rules.removeParticipant(e.getUUID().toString());
        if (actor != null && actor.getUUID().equals(e.getUUID())) actorRemoved = true;
        if (e instanceof ServerPlayer sp) {
            BattleMapServices.movement().release(sp);
            FightFeedPayload.send(sp, Component.translatableWithFallback("ewbattlemap.fight.you_left",
                "You left the combat (%s)", reasonText(reason)).withStyle(ChatFormatting.GRAY));
        } else {
            releaseMobHold(e);
            if (!e.isRemoved()) BattleMapServices.freeze().unfreeze(level, List.of(e));
        }
        BattleMapMod.LOGGER.debug("Encounter #{}: {} removed ({})", id, e, reason);
        announce(Component.translatableWithFallback("ewbattlemap.fight.left", "%1$s is out of the fight (%2$s)",
            e.getDisplayName(), reasonText(reason))
            .withStyle(ChatFormatting.GRAY));
        NeoForge.EVENT_BUS.post(new EncounterEvent.ParticipantLeft(this, e, reason));
    }

    /** Ends the encounter: unfreezes its own entities (not the whole level) and releases its players. */
    public void end(String reason) {
        if (ended) return;
        endReason = reason;
        rules.end(); // fires encounterEnded
    }

    // ---------------------------------------------------------------- tick driver

    void tick(long now) {
        if (ended) return;
        this.now = now;
        for (Entity e : List.copyOf(members.values())) {
            String reason = invalidReason(e);
            if (reason != null) remove(e, reason);
        }
        resolveFinishedShots();
        if (!hasSide(true)) { end("no players left"); return; }
        refreshHostiles();
        if (hostiles.isEmpty()) { end("no enemies left"); return; }
        switch (rules.phase()) {
            case BETWEEN_TURNS -> rules.beginTurn();
            case ACTING, RESOLVING -> driveTurn();
            default -> { }
        }
    }

    /**
     * Hostility is live (EncounterManager#isHostileNow): a neutral mob that calms down, or a passive mob the players
     * only hit, stops counting, and the encounter ends when no member wants to fight. A trigger that just picked a
     * player as target counts from the event, since the target is set right after it.
     */
    private void refreshHostiles() {
        hostiles.clear();
        for (Entity e : members.values()) {
            if (!(e instanceof ServerPlayer) && EncounterManager.hasAggro(e)) hostiles.add(e.getUUID());
        }
    }

    /** A crossbow takes a mob up to 65 ticks to load and aim (RangedCrossbowAttackGoal), more than its turn: let it finish. */
    private static final int MOB_AIM_TICKS = 60;

    /** Drawing a bow or loading a crossbow, or a loaded crossbow with the target in sight. */
    private static boolean isAiming(Entity e) {
        if (!(e instanceof net.minecraft.world.entity.Mob mob) || mob.getTarget() == null) return false;
        return mob.isUsingItem() || mob.isHolding(net.minecraft.world.item.CrossbowItem::isCharged) && mob.hasLineOfSight(mob.getTarget());
    }

    private void driveTurn() {
        long elapsed = now - turnStartTick;
        if (actor == null || actorRemoved) {
            if (rules.canEndTurn()) rules.endTurn();
            return;
        }
        if (actor instanceof ServerPlayer sp) {
            updateSpeedFactor(sp);
            if (elapsed >= EncounterSettings.playerTurnTimeoutTicks && rules.canEndTurn()
                && !io.github.ew2266.battlemap.server.action.ActionWindup.busy(sp)) {
                FightFeedPayload.send(sp, Component.translatableWithFallback("ewbattlemap.fight.time_up", "Turn time is up.").withStyle(ChatFormatting.GRAY));
                rules.endTurn();
            }
            return;
        }
        if (!mobDone) {
            limitMobMovement();
            if (actor instanceof LivingEntity living) {
                if (living.swinging && !prevSwinging) noteAttack();
                prevSwinging = living.swinging;
            }
            boolean attackDone = attackObserved && now - attackTick >= EncounterSettings.mobAttackGraceTicks;
            boolean passive = !isHostile(actor) && !(actor instanceof net.minecraft.world.entity.Mob m && m.getTarget() != null);
            int limit = passive ? EncounterSettings.passiveMobTurnTickLimit : EncounterSettings.mobTurnTickLimit;
            if (!passive && isAiming(actor)) limit += MOB_AIM_TICKS;
            if (attackDone || elapsed >= limit) {
                mobDone = true;
                BattleMapMod.LOGGER.debug("Encounter #{}: {} turn done after {} ticks ({}), walked {}/{} blocks", id,
                    actor.getName().getString(), elapsed, attackDone ? "attacked" : passive ? "passive limit" : "tick limit",
                    String.format("%.2f", mobSpent), mobBudget);
                BattleMapServices.freeze().freeze(level, List.of(actor));
            }
        }
        if (mobDone && rules.canEndTurn()) rules.endTurn();
    }

    private String invalidReason(Entity e) {
        if (e.isRemoved()) return "gone";
        if (e instanceof LivingEntity l && !l.isAlive()) return "down";
        if (e.level() != level) return "left the area";
        if (e instanceof ServerPlayer sp && (sp.hasDisconnected() || sp.isSpectator())) return "left";
        double max = EncounterSettings.radius + EncounterSettings.leaveMargin;
        boolean player = e instanceof ServerPlayer;
        boolean anyOpponent = false;
        for (Entity o : members.values()) {
            if ((o instanceof ServerPlayer) == player || o.isRemoved() || o.level() != level) continue;
            anyOpponent = true;
            if (o.distanceToSqr(e) <= max * max) return null;
            // A player falling into the void stays in the fight, so the void waits for the end of their turn too.
            if ((fallsIntoVoid(o) || fallsIntoVoid(e)) && Math.hypot(o.getX() - e.getX(), o.getZ() - e.getZ()) <= max) return null;
        }
        return anyOpponent ? "out of range" : null;
    }

    private static boolean fallsIntoVoid(Entity e) {
        if (!(e instanceof ServerPlayer player) || player.onGround() || player.getAbilities().flying) return false;
        for (BlockPos.MutableBlockPos pos = player.blockPosition().mutable(); pos.getY() >= player.level().getMinBuildHeight(); pos.move(0, -1, 0)) {
            if (!player.level().getBlockState(pos).isAir()) return false;
        }
        return true;
    }

    private boolean hasSide(boolean players) {
        for (Entity e : members.values()) if ((e instanceof ServerPlayer) == players) return true;
        return false;
    }

    // ---------------------------------------------------------------- projectiles and attacks

    /**
     * A projectile owned by a participant entered the level. Returns true if the spawn must be cancelled.
     * <p>
     * A player's shot or throw spends the action here (lead decision 1, docs/proposals/action-bar-plan.md), for the
     * action bar and first-person use alike. One spend per use: projectiles of the same owner in the same server tick
     * (Multishot: 3 arrows) share it. A later projectile with no action left is cancelled.
     */
    boolean onProjectileSpawn(Projectile projectile, Entity owner) {
        if (!isActing(owner)) return true; // no off-turn shots
        if (owner instanceof ServerPlayer sp && EncounterSettings.playerAttackSpendsAction) {
            long tick = sp.server.getTickCount();
            boolean sameUse = owner.getUUID().equals(lastShotOwner) && tick == lastShotTick;
            if (!sameUse) {
                TurnBudget budget = rules.currentBudget().orElse(null);
                if (budget == null || !budget.spendAction()) {
                    sp.displayClientMessage(Component.translatableWithFallback("ewbattlemap.turn.no_action",
                        "You have already used your action this turn.").withStyle(ChatFormatting.RED), true);
                    return true;
                }
                lastShotOwner = owner.getUUID();
                lastShotTick = tick;
                boolean shot = projectile instanceof net.minecraft.world.entity.projectile.FireworkRocketEntity
                    || (projectile instanceof net.minecraft.world.entity.projectile.AbstractArrow
                        && !(projectile instanceof net.minecraft.world.entity.projectile.ThrownTrident));
                postActionSpent(sp, shot ? "shoot" : "throw");
            }
        }
        PendingShot shot = new PendingShot(rules.registerPendingResolution(), projectile, now);
        pendingShots.put(projectile.getUUID(), shot);
        if (!(owner instanceof ServerPlayer)) noteAttack();
        return false;
    }

    /** A projectile hit something (event not cancelled). Resolves its pending resolution if it was ours. */
    void onProjectileImpact(Projectile projectile) {
        PendingShot shot = pendingShots.remove(projectile.getUUID());
        if (shot != null) rules.resolvePending(shot.token());
    }

    private void resolveFinishedShots() {
        var it = pendingShots.values().iterator();
        while (it.hasNext()) {
            PendingShot shot = it.next();
            if (shot.projectile().isRemoved() || now - shot.startTick() >= EncounterSettings.projectileMaxFlightTicks) {
                it.remove();
                rules.resolvePending(shot.token());
            }
        }
    }

    /** Records that the acting mob attempted an attack (swing, damage dealt, projectile fired). */
    /**
     * Keeps a mob within its Speed on its own turn ({@link CombatantStatsEvent} speed, 5 ft = 1 block). Vanilla AI walks
     * freely; after each tick the walked horizontal path is added up, and once it reaches the budget the mob is held at
     * that point: navigation stopped, horizontal motion zeroed, pulled back if it drifts. It can still attack from there.
     * Vertical motion (falling) is free. Flying and swimming mobs are not limited yet: the API has no
     * fly/swim speed yet, and land speed would pin them in place.
     */
    /**
     * Holds the acting mob to its speed. One spent counter for the turn; the limit is the speed for how the mob moves
     * this tick (SRD 5.2.1 "Using different speeds": switching speeds subtracts the distance already moved). Walking:
     * horizontal distance vs walking speed, held by a speed modifier. Flying / swimming: 3D distance vs fly / swim
     * speed (CombatantStatsEvent; defaults mobFlySpeedFeet / mobSwimSpeedFeet), held in place by teleport each tick
     * (flyers ignore movement_speed). The Ender Dragon is not limited (its phase AI moves across the whole arena).
     */
    private void limitMobMovement() {
        if (!(actor instanceof Mob mob) || mob.isPassenger() || mob instanceof EnderDragon) return;
        MoveMode mode = moveMode(mob);
        if (mobAnchor != null) {
            if (!mobAnchorFree) {
                // Held by the speed modifier; this only undoes pushes (knockback, other mobs).
                if (Math.hypot(mob.getX() - mobAnchor.x, mob.getZ() - mobAnchor.z) > 0.05) {
                    mob.teleportTo(mobAnchor.x, mob.getY(), mobAnchor.z);
                }
            } else if (mob.position().distanceTo(mobAnchor) > 0.05) {
                mob.teleportTo(mobAnchor.x, mobAnchor.y, mobAnchor.z);
            }
            if (mobAnchorFree) mob.setDeltaMovement(Vec3.ZERO);
            mob.getNavigation().stop();
            return;
        }
        double dx = mob.getX() - mobLastX, dy = mob.getY() - mobLastY, dz = mob.getZ() - mobLastZ;
        double step = mode == MoveMode.WALK ? Math.hypot(dx, dz) : Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (step <= 0) return;
        if (step > MOB_TELEPORT_STEP) {
            // A teleport (enderman, chorus fruit), not walking: not counted, and never clamped into a wall.
            rememberMobPosition(mob);
            return;
        }
        double budget = switch (mode) {
            case WALK -> mobBudget;
            case FLY -> mobFlyBudget;
            case SWIM -> mobSwimBudget;
        };
        double cost = mode == MoveMode.SWIM ? mobSwimCost : 1;
        double left = (budget - mobSpent) / cost;
        if (step >= left) {
            // Stop exactly where the budget runs out on this tick's step.
            double f = Math.max(0, left) / step;
            mobSpent = Math.max(mobSpent, budget);
            if (mode == MoveMode.WALK) {
                mobAnchor = new Vec3(mobLastX + dx * f, mob.getY(), mobLastZ + dz * f);
                mobAnchorFree = false;
                mob.teleportTo(mobAnchor.x, mob.getY(), mobAnchor.z);
                holdMob(mob);
            } else {
                mobAnchor = new Vec3(mobLastX + dx * f, mobLastY + dy * f, mobLastZ + dz * f);
                mobAnchorFree = true;
                mob.teleportTo(mobAnchor.x, mobAnchor.y, mobAnchor.z);
                mob.setDeltaMovement(Vec3.ZERO);
                holdMob(mob);
            }
            BattleMapMod.LOGGER.debug("Encounter #{}: {} out of {} movement ({} blocks)", id, mob.getName().getString(),
                mode.name().toLowerCase(java.util.Locale.ROOT), String.format("%.2f", budget));
            return;
        }
        mobSpent += step * cost;
        rememberMobPosition(mob);
    }

    private void rememberMobPosition(Mob mob) {
        mobLastX = mob.getX();
        mobLastY = mob.getY();
        mobLastZ = mob.getZ();
    }

    /** How the acting mob moves this tick. */
    public enum MoveMode { WALK, FLY, SWIM }

    public static MoveMode moveMode(Mob mob) {
        if (mob.isInWater() && !mob.onGround() || mob.getNavigation() instanceof WaterBoundPathNavigation) return MoveMode.SWIM;
        if (isFlyer(mob)) return MoveMode.FLY;
        return MoveMode.WALK;
    }

    private static void holdMob(Mob mob) {
        AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.addOrUpdateTransientModifier(new AttributeModifier(MOB_HOLD_MODIFIER_ID, -1.0,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        mob.getNavigation().stop();
        Vec3 v = mob.getDeltaMovement();
        mob.setDeltaMovement(0, v.y, 0);
    }

    private static void releaseMobHold(Entity e) {
        if (e instanceof LivingEntity living) {
            AttributeInstance speed = living.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.removeModifier(MOB_HOLD_MODIFIER_ID);
        }
    }

    /**
     * Flyers and swimmers keep free movement on their turn until the API carries fly/swim speeds. Several
     * flyers use ground navigation (Ghast/Phantom extend FlyingMob; Vex, Blaze, Bat, EnderDragon: build/mcsrc
     * monster/*.java, ambient/Bat.java), so the type is checked as well as the navigation.
     */
    /** Mobs that fly (not counting a walking mob that is merely falling). */
    private static boolean isFlyer(Mob mob) {
        return mob instanceof FlyingMob || mob instanceof FlyingAnimal || mob instanceof Vex || mob instanceof Blaze
            || mob instanceof Bat || mob instanceof WitherBoss || mob.getNavigation() instanceof FlyingPathNavigation;
    }

    /** Horizontal blocks the acting mob has walked this turn (0 when a player or nobody acts). */
    public double mobMovementSpent() {
        return actor instanceof ServerPlayer ? 0 : mobSpent;
    }

    void noteAttack() {
        if (!attackObserved) {
            attackObserved = true;
            attackTick = now;
        }
    }

    @Override
    public boolean isDodging(Entity e) {
        if (ended) return false;
        return rules.budget(e.getUUID().toString()).map(TurnBudget::isDodging).orElse(false);
    }

    @Override
    public boolean isOffHandAttack(Entity attacker) {
        return offHandAttacker != null && offHandAttacker.equals(attacker.getUUID());
    }

    /** Marks the off-hand attack in progress ({@link #isOffHandAttack}); null when it is over. Server.action only. */
    public void setOffHandAttacker(@Nullable Entity attacker) {
        offHandAttacker = attacker == null ? null : attacker.getUUID();
    }

    /** The acting player made a melee attack (Attack action) this turn. */
    void noteMeleeAttack(Entity e) {
        if (isActing(e)) attackedThisTurn = true;
    }

    /** True if {@code e} is acting and took the Attack action (a melee hit) this turn. */
    public boolean hasAttackedThisTurn(Entity e) {
        return isActing(e) && attackedThisTurn;
    }

    /** True if {@code e} is acting and already made its off-hand attack this turn. */
    public boolean offHandAttackUsed(Entity e) {
        return isActing(e) && offHandAttackUsed;
    }

    /** Dodge (SRD 5.2.1): spends the action; the creature is Dodging until the start of its next turn. */
    public SpendResult dodge(ServerPlayer player) {
        if (!isActing(player)) return SpendResult.NOT_YOUR_TURN;
        TurnBudget budget = rules.currentBudget().orElse(null);
        if (budget == null || !budget.dodge(TurnBudget.Slot.ACTION)) return SpendResult.NO_ACTION_LEFT;
        postActionSpent(player, "dodge");
        return SpendResult.SPENT;
    }

    /**
     * Pays for the off-hand attack: only after the Attack action this turn, once per turn, with the Bonus Action
     * (granted here if nothing granted one yet this turn; TurnBudget allows one grant per turn).
     */
    public SpendResult spendOffHandAttack(ServerPlayer player) {
        if (!isActing(player)) return SpendResult.NOT_YOUR_TURN;
        if (!attackedThisTurn) return SpendResult.ATTACK_FIRST;
        if (offHandAttackUsed) return SpendResult.ALREADY_USED;
        TurnBudget budget = rules.currentBudget().orElse(null);
        if (budget == null) return SpendResult.NOT_YOUR_TURN;
        if (!budget.takeBonusAction()) return SpendResult.NO_BONUS_ACTION;
        offHandAttackUsed = true;
        return SpendResult.SPENT;
    }

    /** Pays an item's cost (server.action.ItemCosts) on the player's own turn; {@code kind} names an action spent. */
    public SpendResult spend(ServerPlayer player, ItemCostEvent.Cost cost, String kind) {
        if (cost == ItemCostEvent.Cost.NONE) return SpendResult.SPENT;
        if (!isActing(player)) return SpendResult.NOT_YOUR_TURN;
        TurnBudget budget = rules.currentBudget().orElse(null);
        if (cost == ItemCostEvent.Cost.BONUS_ACTION) {
            return budget != null && budget.takeBonusAction() ? SpendResult.SPENT : SpendResult.NO_BONUS_ACTION;
        }
        if (budget == null || !budget.spendAction()) return SpendResult.NO_ACTION_LEFT;
        postActionSpent(player, kind);
        return SpendResult.SPENT;
    }

    /** True if {@code e} is acting and can still take a Bonus Action. */
    public boolean hasBonusActionLeft(Entity e) {
        return isActing(e) && rules.currentBudget().map(TurnBudget::canTakeBonusAction).orElse(false);
    }

    /** True if {@code e} is acting and still has its action. */
    public boolean hasActionLeft(Entity e) {
        return isActing(e) && rules.currentBudget().map(TurnBudget::hasAction).orElse(false);
    }

        /** Whether this creature was surprised when the encounter started (always false for later joiners). */
    public boolean wasSurprised(Entity e) {
        return surprised.contains(e.getUUID());
    }

    /** True if it is this entity's turn right now (a turn is in progress and it was not removed). */
    public boolean isActing(Entity e) {
        return !ended && actor != null && !actorRemoved && actor.getUUID().equals(e.getUUID())
            && rules.state() == Encounter.State.ACTIVE && rules.currentTurnOwner().isPresent();
    }

    /** The budget of the turn in progress. */
    public Optional<TurnBudget> currentBudget() {
        return rules.currentBudget();
    }

    /** Ends the player's turn if it is theirs and nothing is pending (the command and tests go through here). */
    public EndTurnResult requestEndTurn(ServerPlayer player) {
        if (!contains(player)) return EndTurnResult.NOT_IN_ENCOUNTER;
        if (!isActing(player)) return EndTurnResult.NOT_YOUR_TURN;
        if (rules.phase() == Encounter.Phase.RESOLVING) return EndTurnResult.PENDING_RESOLUTION;
        if (!rules.canEndTurn()) return EndTurnResult.NOT_YOUR_TURN;
        rules.endTurn();
        return EndTurnResult.ENDED;
    }

    /**
     * Dash (SRD 5.2.1): spends the player's action and adds their Speed to this turn's movement again.
     * Command, key binding and tests go through here.
     */
    public DashResult requestDash(ServerPlayer player) {
        if (!contains(player)) return DashResult.NOT_IN_ENCOUNTER;
        if (!isActing(player)) return DashResult.NOT_YOUR_TURN;
        Optional<TurnBudget> budget = rules.currentBudget();
        if (budget.isEmpty()) return DashResult.NOT_YOUR_TURN;
        Participant p = rules.currentTurnOwner().orElse(null);
        if (p == null || !budget.get().dash(TurnBudget.Slot.ACTION)) return DashResult.NO_ACTION_LEFT;
        updateSpeedFactor(player);
        BattleMapServices.movement().addBudget(player, p.speedBlocks() * speedFactor);
        speedShares++;
        postActionSpent(player, "dash");
        return DashResult.DASHED;
    }

    /** Public API {@link EncounterEvent.Started}; the manager posts it once the encounter is registered (findable). */
    void postStarted() {
        NeoForge.EVENT_BUS.post(new EncounterEvent.Started(this));
    }

    /** Public API notification that the acting entity spent its action ({@link EncounterEvent.ActionSpent}). */
    void postActionSpent(Entity entity, String kind) {
        NeoForge.EVENT_BUS.post(new EncounterEvent.ActionSpent(this, entity, kind));
    }

    // ---------------------------------------------------------------- rules listener

    @Override
    public void roundStarted(Encounter encounter, int round) {
        announce(Component.translatableWithFallback("ewbattlemap.fight.round", "Round %s", round).withStyle(ChatFormatting.GOLD));
        if (round > 1) SpreadClock.advanceRound(this); // one round of water, lava and fire spreading
        NeoForge.EVENT_BUS.post(new EncounterEvent.RoundStarted(this, round));
    }

    @Override
    public void turnStarted(Encounter encounter, Participant participant, TurnBudget budget) {
        actor = members.get(UUID.fromString(participant.id()));
        actorRemoved = false;
        turnStartTick = now;
        mobDone = false;
        attackObserved = false;
        attackedThisTurn = false;
        offHandAttackUsed = false;
        offHandAttacker = null;
        lastShotOwner = null;
        if (actor == null) return;
        boolean surprisedTurn = budget.isSurprised(); // CLASSIC surprise rule: the first turn is lost
        // One round passes for its effects, burning and hunger healing (user decision 2026-12-19).
        if (actor instanceof LivingEntity living) RoundClock.advanceRound(living);
        speedFactor = speedFactor(actor);
        if (surprisedTurn) {
            announce(Component.translatableWithFallback("ewbattlemap.fight.surprised",
                "%s is surprised and loses this turn", actor.getDisplayName())
                .withStyle(ChatFormatting.GRAY));
        }
        if (actor instanceof ServerPlayer sp) {
            BattleMapServices.movement().startTurn(sp, surprisedTurn ? 0 : participant.speedBlocks() * speedFactor,
                statsOf(sp, false, false).getSwimCost());
            speedShares = surprisedTurn ? 0 : 1;
            FightFeedPayload.send(sp, Component.translatableWithFallback("ewbattlemap.fight.your_turn", "Your turn!").withStyle(ChatFormatting.GREEN));
        } else {
            prevSwinging = actor instanceof LivingEntity l && l.swinging;
            mobSpent = 0;
            mobBudget = participant.speedBlocks() * speedFactor;
            if (actor instanceof LivingEntity living) {
                CombatantStatsEvent stats = statsOf(living, false, false);
                mobFlyBudget = stats.getFlySpeedFeet() / 5.0 * speedFactor;
                mobSwimCost = stats.getSwimCost();
                mobSwimBudget = mobSwimCost > 1 ? mobBudget : stats.getSwimSpeedFeet() / 5.0 * speedFactor;
            }
            mobLastX = actor.getX();
            mobLastY = actor.getY();
            mobLastZ = actor.getZ();
            mobAnchor = null;
            mobAnchorFree = false;
            mobDone = surprisedTurn;
            if (!surprisedTurn) BattleMapServices.freeze().unfreeze(level, List.of(actor));
        }
        NeoForge.EVENT_BUS.post(new EncounterEvent.TurnStarted(this, actor));
    }

    @Override
    public void turnEnded(Encounter encounter, Participant participant) {
        Entity e = actor;
        actor = null;
        actorRemoved = false;
        if (e == null) return;
        if (members.containsKey(e.getUUID())) {
            if (e instanceof LivingEntity living) RoundClock.endTurn(living); // what it stands in, and breathing
            if (e instanceof ServerPlayer sp) BattleMapServices.movement().lock(sp);
            else {
                releaseMobHold(e);
                BattleMapServices.freeze().freeze(level, List.of(e));
            }
        }
        NeoForge.EVENT_BUS.post(new EncounterEvent.TurnEnded(this, e));
    }

    @Override
    public void encounterEnded(Encounter encounter) {
        ended = true;
        actor = null;
        pendingShots.clear();
        List<Entity> mobs = new ArrayList<>();
        for (Entity e : members.values()) {
            RoundClock.forget(e);
            if (e instanceof ServerPlayer sp) BattleMapServices.movement().release(sp);
            else {
                releaseMobHold(e);
                if (!e.isRemoved()) mobs.add(e);
            }
        }
        BattleMapServices.freeze().unfreeze(level, mobs);
        BattleMapMod.LOGGER.info("Encounter #{} ended after round {}: {}", id, rules.round(), endReason);
        announce(Component.translatableWithFallback("ewbattlemap.fight.over", "Combat is over (%s).", reasonText(endReason)).withStyle(ChatFormatting.GOLD));
        NeoForge.EVENT_BUS.post(new EncounterEvent.Ended(this, endReason));
    }

    // ---------------------------------------------------------------- queries

    public int id() { return id; }
    public long seed() { return seed; }
    public ServerLevel level() { return level; }
    String testGroup() { return testGroup; }
    public boolean isEnded() { return ended; }
    public boolean contains(Entity e) { return members.containsKey(e.getUUID()); }
    public boolean isHostile(Entity e) { return hostiles.contains(e.getUUID()); }
    public Collection<Entity> members() { return Collections.unmodifiableCollection(members.values()); }
    public int pendingCount() { return rules.pendingCount(); }
    public int round() { return rules.round(); }
    public Encounter.Phase phase() { return rules.phase(); }
    public Optional<Entity> currentActor() { return Optional.ofNullable(actorRemoved ? null : actor); }

    /** Initiative order snapshot, highest first. */
    public List<InitiativeOrder.Entry> initiative() { return rules.initiative(); }

    /** Initiative total of a participant, if it is in the order. */
    public Optional<Integer> initiativeOf(Entity e) {
        String key = e.getUUID().toString();
        return rules.initiative().stream().filter(x -> x.id().equals(key)).map(InitiativeOrder.Entry::total).findFirst();
    }

    /** Multi-line status for the debug command. */
    public List<Component> describe() {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal("Encounter #" + id + " in " + level.dimension().location() + ", seed " + seed
            + ", round " + rules.round() + ", phase " + rules.phase() + ", pending " + rules.pendingCount()));
        String current = actor == null ? "" : actor.getUUID().toString();
        for (InitiativeOrder.Entry entry : rules.initiative()) {
            MutableComponent line = Component.literal((entry.id().equals(current) ? " > " : "   ") + entry.total() + "  ");
            lines.add(line.append(nameOf(entry.id())));
        }
        return lines;
    }

    private Component nameOf(String uuid) {
        Entity e = members.get(UUID.fromString(uuid));
        return e == null ? Component.literal(uuid) : e.getDisplayName();
    }

    /** A reason ("out of range") as shown to players; the API and the log keep the English text. */
    private static Component reasonText(String reason) {
        return Component.translatableWithFallback("ewbattlemap.reason." + reason.replace(' ', '_'), reason);
    }

    private void announce(Component message) {
        for (Entity e : members.values()) if (e instanceof ServerPlayer sp) FightFeedPayload.send(sp, message);
    }
}
