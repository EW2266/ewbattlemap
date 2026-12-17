package io.github.ew2266.battlemap.server.encounter;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.api.EncounterView;
import io.github.ew2266.battlemap.api.event.CombatantStatsEvent;
import io.github.ew2266.battlemap.api.event.EncounterEvent;
import net.neoforged.neoforge.common.NeoForge;
import io.github.ew2266.battlemap.rules.dice.SeededRng;
import io.github.ew2266.battlemap.rules.turn.Encounter;
import io.github.ew2266.battlemap.rules.turn.EncounterListener;
import io.github.ew2266.battlemap.rules.turn.InitiativeOrder;
import io.github.ew2266.battlemap.rules.turn.Participant;
import io.github.ew2266.battlemap.rules.turn.SurpriseRule;
import io.github.ew2266.battlemap.rules.turn.TurnBudget;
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
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
    private Vec3 mobAnchor;
    private boolean ended;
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
                                 Map<? extends LivingEntity, Boolean> participants, long now) {
        CombatEncounter enc = new CombatEncounter(id, seed, level, testGroup);
        enc.now = now;
        SeededRng rng = new SeededRng(seed);
        SurpriseRule rule = EncounterSettings.surpriseRule;
        List<Participant> list = new ArrayList<>();
        Map<String, Integer> preRolled = new HashMap<>();
        for (Map.Entry<? extends LivingEntity, Boolean> m : participants.entrySet()) {
            LivingEntity e = m.getKey();
            if (enc.members.containsKey(e.getUUID())) continue;
            Participant p = participantOf(e);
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
        enc.announce(Component.literal("Combat! Initiative order:").withStyle(ChatFormatting.GOLD));
        for (InitiativeOrder.Entry entry : enc.rules.initiative()) {
            enc.announce(Component.literal("  " + entry.total() + "  ").append(enc.nameOf(entry.id())));
        }
        return enc;
    }

    /**
     * The rules participant for an entity. Vanilla defaults ({@link #vanillaSpeedFeet}, initiative bonus 0, tie-breaker
     * 0), then {@link CombatantStatsEvent} listeners (public API) overwrite them. Public for GameTests.
     */
    public static Participant participantOf(Entity e) {
        boolean player = e instanceof ServerPlayer;
        if (!(e instanceof LivingEntity living)) {
            return new Participant(e.getUUID().toString(), 0, 0, player, EncounterSettings.playerSpeedBlocks, false);
        }
        CombatantStatsEvent stats = NeoForge.EVENT_BUS.post(new CombatantStatsEvent(living, 0, 0, vanillaSpeedFeet(living)));
        return new Participant(e.getUUID().toString(), stats.getInitiativeBonus(), stats.getTieBreaker(), player,
            stats.getSpeedFeet() / 5.0, false);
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
        announce(Component.empty().append(e.getDisplayName()).append(" joins the fight (initiative " + total + ")"));
        NeoForge.EVENT_BUS.post(new EncounterEvent.ParticipantJoined(this, e, total));
    }

    /** Removes a participant (died, fled, logged out) and lifts its freeze/lock. */
    void remove(Entity e, String reason) {
        if (ended || members.remove(e.getUUID()) == null) return;
        hostiles.remove(e.getUUID());
        rules.removeParticipant(e.getUUID().toString());
        if (actor != null && actor.getUUID().equals(e.getUUID())) actorRemoved = true;
        if (e instanceof ServerPlayer sp) {
            BattleMapServices.movement().release(sp);
            sp.sendSystemMessage(Component.literal("You left the combat (" + reason + ")").withStyle(ChatFormatting.GRAY));
        } else {
            releaseMobHold(e);
            if (!e.isRemoved()) BattleMapServices.freeze().unfreeze(level, List.of(e));
        }
        BattleMapMod.LOGGER.debug("Encounter #{}: {} removed ({})", id, e, reason);
        announce(Component.empty().append(e.getDisplayName()).append(" is out of the fight (" + reason + ")")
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

    private void driveTurn() {
        long elapsed = now - turnStartTick;
        if (actor == null || actorRemoved) {
            if (rules.canEndTurn()) rules.endTurn();
            return;
        }
        if (actor instanceof ServerPlayer sp) {
            if (elapsed >= EncounterSettings.playerTurnTimeoutTicks && rules.canEndTurn()) {
                sp.sendSystemMessage(Component.literal("Turn time is up.").withStyle(ChatFormatting.GRAY));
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
        }
        return anyOpponent ? "out of range" : null;
    }

    private boolean hasSide(boolean players) {
        for (Entity e : members.values()) if ((e instanceof ServerPlayer) == players) return true;
        return false;
    }

    // ---------------------------------------------------------------- projectiles and attacks

    /** A projectile owned by a participant entered the level. Returns true if the spawn must be cancelled. */
    boolean onProjectileSpawn(Projectile projectile, Entity owner) {
        if (!isActing(owner)) return true; // no off-turn shots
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
     * Keeps a mob within its Speed on its own turn (stat block {@code speed_ft}, 5 ft = 1 block). Vanilla AI walks
     * freely; after each tick the walked horizontal path is added up, and once it reaches the budget the mob is held at
     * that point: navigation stopped, horizontal motion zeroed, pulled back if it drifts. It can still attack from there.
     * Vertical motion (falling) is free. Flying and swimming mobs are not limited yet: their stat blocks have no
     * structured fly/swim speed (only trait text), and land speed would pin them in place.
     */
    private void limitMobMovement() {
        if (!(actor instanceof Mob mob) || mob.isPassenger() || isFlyingOrSwimming(mob)) return;
        if (mobAnchor != null) {
            // Held by the speed modifier; this only undoes pushes (knockback, other mobs).
            if (Math.hypot(mob.getX() - mobAnchor.x, mob.getZ() - mobAnchor.z) > 0.05) {
                mob.teleportTo(mobAnchor.x, mob.getY(), mobAnchor.z);
            }
            mob.getNavigation().stop();
            return;
        }
        double step = Math.hypot(mob.getX() - mobLastX, mob.getZ() - mobLastZ);
        if (step <= 0) return;
        if (step > MOB_TELEPORT_STEP) {
            // A teleport (enderman, chorus fruit), not walking: not counted, and never clamped into a wall.
            mobLastX = mob.getX();
            mobLastZ = mob.getZ();
            return;
        }
        double left = mobBudget - mobSpent;
        if (step >= left) {
            // Stop exactly where the budget runs out on this tick's step.
            double f = Math.max(0, left) / step;
            mobAnchor = new Vec3(mobLastX + (mob.getX() - mobLastX) * f, mob.getY(), mobLastZ + (mob.getZ() - mobLastZ) * f);
            mobSpent = mobBudget;
            mob.teleportTo(mobAnchor.x, mob.getY(), mobAnchor.z);
            holdMob(mob);
            return;
        }
        mobSpent += step;
        mobLastX = mob.getX();
        mobLastZ = mob.getZ();
    }

    /** −100% movement speed (transient, never saved) so the AI stops walking smoothly; it can still turn and attack. */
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
     * Flyers and swimmers keep free movement on their turn until stat blocks have structured fly/swim speeds. Several
     * flyers use ground navigation (Ghast/Phantom extend FlyingMob; Vex, Blaze, Bat, EnderDragon: build/mcsrc
     * monster/*.java, ambient/Bat.java), so the type is checked as well as the navigation.
     */
    private static boolean isFlyingOrSwimming(Mob mob) {
        return mob instanceof FlyingMob || mob instanceof FlyingAnimal || mob instanceof Vex || mob instanceof Blaze
            || mob instanceof Bat || mob instanceof EnderDragon || mob instanceof WitherBoss
            || mob.getNavigation() instanceof FlyingPathNavigation || mob.getNavigation() instanceof WaterBoundPathNavigation
            || mob.isInWater() && !mob.onGround();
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
        BattleMapServices.movement().addBudget(player, p.speedBlocks());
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
        announce(Component.literal("Round " + round).withStyle(ChatFormatting.GOLD));
        NeoForge.EVENT_BUS.post(new EncounterEvent.RoundStarted(this, round));
    }

    @Override
    public void turnStarted(Encounter encounter, Participant participant, TurnBudget budget) {
        actor = members.get(UUID.fromString(participant.id()));
        actorRemoved = false;
        turnStartTick = now;
        mobDone = false;
        attackObserved = false;
        if (actor == null) return;
        if (actor instanceof ServerPlayer sp) {
            BattleMapServices.movement().startTurn(sp, participant.speedBlocks());
            sp.sendSystemMessage(Component.literal("Your turn! Press the End turn key (default R) or use /ewbattlemap endturn.")
                .withStyle(ChatFormatting.GREEN));
            announceExcept(sp, Component.empty().append(sp.getDisplayName()).append("'s turn"));
        } else {
            prevSwinging = actor instanceof LivingEntity l && l.swinging;
            mobSpent = 0;
            mobBudget = participant.speedBlocks();
            mobLastX = actor.getX();
            mobLastZ = actor.getZ();
            mobAnchor = null;
            BattleMapServices.freeze().unfreeze(level, List.of(actor));
            announce(Component.empty().append(actor.getDisplayName()).append("'s turn"));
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
            if (e instanceof ServerPlayer sp) BattleMapServices.movement().release(sp);
            else {
                releaseMobHold(e);
                if (!e.isRemoved()) mobs.add(e);
            }
        }
        BattleMapServices.freeze().unfreeze(level, mobs);
        BattleMapMod.LOGGER.info("Encounter #{} ended after round {}: {}", id, rules.round(), endReason);
        announce(Component.literal("Combat is over (" + endReason + ").").withStyle(ChatFormatting.GOLD));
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

    private void announce(Component message) {
        for (Entity e : members.values()) if (e instanceof ServerPlayer sp) sp.sendSystemMessage(message);
    }

    private void announceExcept(ServerPlayer skip, Component message) {
        for (Entity e : members.values()) if (e instanceof ServerPlayer sp && sp != skip) sp.sendSystemMessage(message);
    }
}
