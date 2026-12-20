package io.github.ew2266.battlemap.server.movement;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.rules.turn.MovementLedger;
import io.github.ew2266.battlemap.server.service.MovementGate;
import io.github.ew2266.battlemap.tactical.LevelGridWorld;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server-authoritative movement gate (spike S2, "Recommendation").
 * <ul>
 *   <li><b>Turn:</b> a {@link MovementLedger} per player. {@link #checkPlayer} (run from {@code ServerTickEvent.Post},
 *   after the connection ticks) charges the horizontal path since the last accepted position. An overrun beyond
 *   {@link MovementLedger#DEFAULT_TOLERANCE} teleports the player ONCE back to the last accepted position; no new
 *   correction is issued while ours is still pending (stale teleport ids lock out high-ping players, S2 §1).</li>
 *   <li><b>Locked (off-turn):</b> transient -100% movement speed / jump strength modifiers, plus a drift check that
 *   pulls the player back to the lock anchor when they drift more than the tolerance horizontally.</li>
 *   <li>Knockback, explosions and command teleports are recorded as exempt (re-baseline, no charge).</li>
 * </ul>
 */
public final class ServerMovementGate implements MovementGate {
    public static final ServerMovementGate INSTANCE = new ServerMovementGate();

    /** Flat jump cost in blocks. Placeholder from docs/tasks.md ("decide in playtest"). */
    public static final double JUMP_COST = 1.0;
    /** Blocks over budget (turn) or away from the anchor (locked) before a teleport-back. */
    public static final double TOLERANCE = MovementLedger.DEFAULT_TOLERANCE;
    /** Ticks to wait for the client to come back to a correction target before re-evaluating anyway. */
    static final int CORRECTION_TIMEOUT_TICKS = 40;
    /** Minimum exempt window after knockback / explosion, in ticks; it then lasts until the player lands. */
    static final int EXEMPT_MIN_TICKS = 5;
    /** Hard cap of an exempt window, in ticks. */
    static final int EXEMPT_MAX_TICKS = 60;
    /** Periodic resync while in a turn, in ticks. */
    static final int SYNC_INTERVAL_TICKS = 20;

    public static final ResourceLocation SPEED_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(BattleMapMod.MODID, "movement_lock_speed");
    public static final ResourceLocation JUMP_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(BattleMapMod.MODID, "movement_lock_jump");

    private final Map<UUID, PlayerState> states = new ConcurrentHashMap<>();

    private ServerMovementGate() { }

    // ---------------------------------------------------------------- MovementGate

    @Override
    public void startTurn(ServerPlayer player, double budgetBlocks) {
        startTurn(player, budgetBlocks, 1);
    }

    @Override
    public void startTurn(ServerPlayer player, double budgetBlocks, double swimCost) {
        PlayerState s = new PlayerState(Mode.TURN);
        s.swimCost = swimCost;
        s.ledger = new MovementLedger(budgetBlocks, JUMP_COST);
        s.ledger.start(player.getX(), player.getZ());
        s.lastValid = player.position();
        states.put(player.getUUID(), s);
        removeModifiers(player);
        clearForbiddenMovement(player);
        sync(player, s, now(player));
    }

    @Override
    public void addBudget(ServerPlayer player, double blocks) {
        PlayerState s = states.get(player.getUUID());
        if (s == null || s.mode != Mode.TURN) return;
        s.ledger.addBudget(blocks);
        sync(player, s, now(player));
    }

    @Override
    public void adjustBudget(ServerPlayer player, double delta) {
        PlayerState s = states.get(player.getUUID());
        if (s == null || s.mode != Mode.TURN) return;
        s.ledger.adjustBudget(delta);
        sync(player, s, now(player));
    }

    @Override
    public void lock(ServerPlayer player) {
        PlayerState s = new PlayerState(Mode.LOCKED);
        s.anchor = player.position();
        states.put(player.getUUID(), s);
        applyModifiers(player);
        clearForbiddenMovement(player);
        sync(player, s, now(player));
    }

    @Override
    public void release(ServerPlayer player) {
        states.remove(player.getUUID());
        removeModifiers(player);
        send(player, new MovementSyncPayload(MovementSyncPayload.MODE_FREE, 0, JUMP_COST, 1));
    }

    @Override
    public double remaining(ServerPlayer player) {
        PlayerState s = states.get(player.getUUID());
        if (s == null) return Double.POSITIVE_INFINITY;
        return s.mode == Mode.LOCKED ? 0 : s.ledger.remaining();
    }

    @Override
    public double runUp(ServerPlayer player) {
        PlayerState s = states.get(player.getUUID());
        return s == null || s.mode != Mode.TURN ? 0 : s.ledger.runUp();
    }

    @Override
    public void chargeLeap(ServerPlayer player, double blocks) {
        PlayerState s = states.get(player.getUUID());
        if (s == null || s.mode != Mode.TURN) return;
        s.ledger.charge(blocks);
        s.ledger.resetRunUp();
        s.forceSync = true; // sent by the re-baselining check, after the teleport: the client re-baselines too
    }

    // ---------------------------------------------------------------- queries used by listeners / commands / tests

    /** True if the player is in a turn or locked (mounting and elytra are forbidden). */
    public boolean isGated(ServerPlayer player) {
        return states.containsKey(player.getUUID());
    }

    public boolean isLocked(ServerPlayer player) {
        PlayerState s = states.get(player.getUUID());
        return s != null && s.mode == Mode.LOCKED;
    }

    /** True while a teleport-back we issued has not been observed as settled yet. */
    public boolean isCorrectionPending(ServerPlayer player) {
        PlayerState s = states.get(player.getUUID());
        return s != null && s.pendingTarget != null;
    }

    /** Human-readable state for {@code /ewbattlemap move status}. */
    public String describe(ServerPlayer player) {
        PlayerState s = states.get(player.getUUID());
        if (s == null) return "free (no encounter)";
        if (s.mode == Mode.LOCKED) {
            return String.format("locked at %.2f %.2f %.2f%s", s.anchor.x, s.anchor.y, s.anchor.z,
                    s.pendingTarget != null ? ", correction pending" : "");
        }
        return String.format("turn: budget %.2f, spent %.2f, remaining %.2f, jump cost %.2f%s",
                s.ledger.budget(), s.ledger.spent(), s.ledger.remaining(), s.ledger.jumpCost(),
                s.pendingTarget != null ? ", correction pending" : "");
    }

    // ---------------------------------------------------------------- event hooks (package-private)

    /** A server-side jump (fired from handleMovePlayer during the connection tick). */
    void onJump(ServerPlayer player) {
        PlayerState s = states.get(player.getUUID());
        if (s == null || s.mode != Mode.TURN) return; // locked: JUMP_STRENGTH is 0, drift check covers the rest
        if (s.ledger.spent() + s.ledger.jumpCost() <= s.ledger.budget() + TOLERANCE) {
            s.ledger.recordJump();
            sync(player, s, now(player));
        } else {
            s.jumpDenied = true; // next check pulls the player back to the last accepted position
        }
    }

    /** Knockback / explosion push: don't charge movement until the player has landed again. */
    void onExemptImpulse(ServerPlayer player) {
        PlayerState s = states.get(player.getUUID());
        if (s == null) return;
        long t = now(player);
        s.exemptFrom = t;
        s.exemptActive = true;
    }

    /** A teleport we accept (command, spreadplayers): re-baseline at the next check. */
    public void onExemptTeleport(ServerPlayer player) {
        PlayerState s = states.get(player.getUUID());
        if (s != null) s.rebaseline = true;
    }

    /** Logout, death, dimension change: drop all state and modifiers. */
    void forget(ServerPlayer player) {
        states.remove(player.getUUID());
        removeModifiers(player);
        send(player, new MovementSyncPayload(MovementSyncPayload.MODE_FREE, 0, JUMP_COST, 1));
    }

    /** Remove leftover modifiers on login (they are transient, but be safe). */
    void onLogin(ServerPlayer player) {
        if (!states.containsKey(player.getUUID())) removeModifiers(player);
    }

    void tickAll(MinecraftServer server) {
        Iterator<Map.Entry<UUID, PlayerState>> it = states.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, PlayerState> e = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
            if (player == null) {
                it.remove();
                continue;
            }
            checkPlayer(player);
        }
    }

    // ---------------------------------------------------------------- the check

    /**
     * Runs the movement check for one player. Called every {@code ServerTickEvent.Post}; public so GameTests can
     * drive it after moving a mock player server-side.
     */
    public void checkPlayer(ServerPlayer player) {
        PlayerState s = states.get(player.getUUID());
        if (s == null) return;
        long t = now(player);
        clearForbiddenMovement(player);
        Vec3 pos = player.position();

        if (s.rebaseline) {
            s.rebaseline = false;
            rebaseline(s, pos);
            sync(player, s, t);
            return;
        }
        if (s.exemptActive) {
            long age = t - s.exemptFrom;
            boolean landed = age >= EXEMPT_MIN_TICKS && player.onGround();
            rebaseline(s, pos);
            if (landed || age >= EXEMPT_MAX_TICKS) s.exemptActive = false;
            return;
        }
        if (s.pendingTarget != null) {
            boolean atTarget = horizontal(pos, s.pendingTarget) < MovementLedger.MIN_STEP
                    && Math.abs(pos.y - s.pendingTarget.y) < MovementLedger.MIN_STEP;
            // Until the client acks, the server ignores its move packets, so the position stays at the target.
            // The first position away from the target means the ack happened; evaluate it normally.
            if (atTarget && t - s.pendingSince < CORRECTION_TIMEOUT_TICKS) return;
            s.pendingTarget = null;
        }

        if (s.mode == Mode.LOCKED) {
            if (horizontal(pos, s.anchor) > TOLERANCE) correct(player, s, s.anchor, t);
            return;
        }

        // Mode.TURN
        if (s.jumpDenied) {
            s.jumpDenied = false;
            correct(player, s, s.lastValid, t);
            return;
        }
        double delta = horizontal(pos, s.lastValid);
        double factor = LevelGridWorld.isSwimming(player) ? s.swimCost : 1;
        if (delta < MovementLedger.MIN_STEP) {
            // Vertical-only change (falling, stepping in place): keep x/z (ledger baseline), follow y.
            s.lastValid = new Vec3(s.lastValid.x, pos.y, s.lastValid.z);
        } else if (s.ledger.spent() + delta * factor <= s.ledger.budget() + TOLERANCE) {
            s.ledger.moveTo(pos.x, pos.z, factor);
            s.lastValid = pos;
        } else {
            correct(player, s, s.lastValid, t);
            return;
        }
        sync(player, s, t);
    }

    private void correct(ServerPlayer player, PlayerState s, Vec3 target, long t) {
        player.stopFallFlying();
        player.setDeltaMovement(Vec3.ZERO);
        player.teleportTo(target.x, target.y, target.z); // keeps rotation (RelativeMovement.ROTATION)
        s.pendingTarget = target;
        s.pendingSince = t;
        s.forceSync = true;
        sync(player, s, t);
    }

    private static void rebaseline(PlayerState s, Vec3 pos) {
        s.pendingTarget = null;
        s.jumpDenied = false;
        if (s.mode == Mode.LOCKED) {
            s.anchor = pos;
        } else {
            s.ledger.recordExempt(pos.x, pos.z);
            s.lastValid = pos;
        }
    }

    // ---------------------------------------------------------------- helpers

    private static void clearForbiddenMovement(ServerPlayer player) {
        if (player.isFallFlying()) player.stopFallFlying();
        if (player.isPassenger()) player.stopRiding();
    }

    private static void applyModifiers(ServerPlayer player) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.addOrUpdateTransientModifier(new AttributeModifier(SPEED_MODIFIER_ID, -1.0,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        AttributeInstance jump = player.getAttribute(Attributes.JUMP_STRENGTH);
        if (jump != null) {
            jump.addOrUpdateTransientModifier(new AttributeModifier(JUMP_MODIFIER_ID, -1.0,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private static void removeModifiers(ServerPlayer player) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(SPEED_MODIFIER_ID);
        AttributeInstance jump = player.getAttribute(Attributes.JUMP_STRENGTH);
        if (jump != null) jump.removeModifier(JUMP_MODIFIER_ID);
    }

    private static double horizontal(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    private static long now(ServerPlayer player) {
        return player.server.getTickCount();
    }

    private void sync(ServerPlayer player, PlayerState s, long t) {
        int mode = s.mode == Mode.LOCKED ? MovementSyncPayload.MODE_LOCKED : MovementSyncPayload.MODE_TURN;
        double remaining = s.mode == Mode.LOCKED ? 0 : s.ledger.remaining();
        boolean changed = s.forceSync || s.lastSentMode != mode || Math.abs(s.lastSentRemaining - remaining) >= 0.05;
        if (!changed && t - s.lastSentTick < SYNC_INTERVAL_TICKS) return;
        s.forceSync = false;
        s.lastSentMode = mode;
        s.lastSentRemaining = remaining;
        s.lastSentTick = t;
        send(player, new MovementSyncPayload(mode, remaining, JUMP_COST, s.swimCost));
    }

    private static void send(ServerPlayer player, MovementSyncPayload payload) {
        // Mock GameTest players and clients without the mod have no channel; sending would throw.
        if (player.connection != null && player.connection.hasChannel(MovementSyncPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    // ---------------------------------------------------------------- state

    private enum Mode { TURN, LOCKED }

    private static final class PlayerState {
        final Mode mode;
        MovementLedger ledger; // TURN only
        Vec3 lastValid;        // TURN: last accepted position
        Vec3 anchor;           // LOCKED: lock position
        Vec3 pendingTarget;    // our own correction-pending flag (null = none)
        long pendingSince;
        boolean jumpDenied;
        boolean rebaseline;
        boolean exemptActive;
        long exemptFrom;
        double swimCost = 1;   // TURN
        boolean forceSync = true;
        int lastSentMode = -1;
        double lastSentRemaining = Double.NaN;
        long lastSentTick = Long.MIN_VALUE / 2;

        PlayerState(Mode mode) {
            this.mode = mode;
        }
    }
}
