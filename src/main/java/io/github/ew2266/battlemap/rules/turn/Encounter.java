package io.github.ew2266.battlemap.rules.turn;

import io.github.ew2266.battlemap.rules.dice.Rng;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Pure-logic encounter state machine (no world access).
 * <p>
 * Encounter states: {@link State#NOT_STARTED} → {@link State#ACTIVE} → {@link State#ENDED}.
 * Turn phases while active: {@link Phase#BETWEEN_TURNS} → {@link #beginTurn()} → START_OF_TURN (only visible
 * to listeners) → ACTING ⇄ RESOLVING → {@link #endTurn()} → END_OF_TURN (only visible to listeners) →
 * BETWEEN_TURNS. The phase is RESOLVING while any pending resolution is registered, e.g. a projectile still
 * in flight: projectiles land in their shooter's turn, so the turn cannot end until they are resolved.
 * <p>
 * Removing the participant whose turn it is keeps that turn open (its pending resolutions still have to be
 * resolved and {@link #endTurn()} still has to be called, which fires {@code turnEnded} for it); the next
 * {@link #beginTurn()} continues with whoever followed it.
 * <p>
 * <b>Not thread-safe:</b> use only from the server thread.
 */
public final class Encounter {
    public enum State { NOT_STARTED, ACTIVE, ENDED }

    public enum Phase { BETWEEN_TURNS, START_OF_TURN, ACTING, RESOLVING, END_OF_TURN }

    /** Handle for something that must resolve before the current turn can end. */
    public record PendingToken(long id) {
    }

    /** Default flat movement cost of a jump, in blocks (design value still open). */
    public static final double DEFAULT_JUMP_COST_BLOCKS = 1.0;

    private final double jumpCostBlocks;
    private final List<EncounterListener> listeners = new ArrayList<>();
    private final Map<String, TurnBudget> budgets = new LinkedHashMap<>();
    private final Set<Long> pending = new LinkedHashSet<>();
    private State state = State.NOT_STARTED;
    private Phase phase = Phase.BETWEEN_TURNS;
    private SurpriseRule surpriseRule;
    private InitiativeOrder order;
    private Participant turnOwner;
    private TurnBudget turnBudget;
    private long nextToken;

    public Encounter() {
        this(DEFAULT_JUMP_COST_BLOCKS);
    }

    /** @param jumpCostBlocks flat movement cost per jump, finite and >= 0 */
    public Encounter(double jumpCostBlocks) {
        if (!Double.isFinite(jumpCostBlocks) || jumpCostBlocks < 0) {
            throw new IllegalArgumentException("jumpCostBlocks must be finite and >= 0, got " + jumpCostBlocks);
        }
        this.jumpCostBlocks = jumpCostBlocks;
    }

    public void addListener(EncounterListener listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
    }

    public boolean removeListener(EncounterListener listener) {
        return listeners.remove(listener);
    }

    /** Starts the encounter, rolling initiative for everyone in the given order. */
    public void start(Collection<Participant> participants, Rng rng, SurpriseRule rule) {
        start(participants, Map.of(), rng, rule);
    }

    /**
     * Starts the encounter. Participants whose id is a key of {@code preRolledTotals} use that initiative
     * total (e.g. a static score); the others roll. Rng is consumed in the iteration order of
     * {@code participants} (see {@link InitiativeOrder}).
     */
    public void start(Collection<Participant> participants, Map<String, Integer> preRolledTotals, Rng rng,
                      SurpriseRule rule) {
        requireState(State.NOT_STARTED, "start");
        Objects.requireNonNull(participants, "participants");
        Objects.requireNonNull(preRolledTotals, "preRolledTotals");
        Objects.requireNonNull(rule, "rule");
        if (participants.isEmpty()) throw new IllegalArgumentException("an encounter needs participants");
        InitiativeOrder newOrder = new InitiativeOrder(rng);
        Map<String, TurnBudget> newBudgets = new LinkedHashMap<>();
        for (Participant p : participants) {
            Objects.requireNonNull(p, "participant");
            Integer total = preRolledTotals.get(p.id());
            if (total != null) newOrder.addWithTotal(p, total);
            else newOrder.add(p, rule);
            newBudgets.put(p.id(), new TurnBudget(jumpCostBlocks, rule.restrictsFirstTurn(p)));
        }
        this.order = newOrder;
        this.surpriseRule = rule;
        budgets.putAll(newBudgets);
        state = State.ACTIVE;
        phase = Phase.BETWEEN_TURNS;
    }

    /**
     * Starts the next participant's turn (fires roundStarted if a round begins, then turnStarted) and returns
     * that participant.
     *
     * @throws IllegalStateException if not active, a turn is in progress, or nobody is left in the order
     */
    public Participant beginTurn() {
        requireState(State.ACTIVE, "beginTurn");
        if (phase != Phase.BETWEEN_TURNS) throw new IllegalStateException("a turn is in progress (phase " + phase + ")");
        if (order.isEmpty()) throw new IllegalStateException("no participants left in the initiative order");
        boolean newRound = order.nextAdvanceStartsRound();
        Participant p = order.advance();
        TurnBudget budget = budgets.get(p.id());
        budget.startTurn(p.speedBlocks(), false);
        turnOwner = p;
        turnBudget = budget;
        phase = Phase.START_OF_TURN;
        try {
            if (newRound) {
                for (EncounterListener l : listenersSnapshot()) l.roundStarted(this, order.round());
            }
            for (EncounterListener l : listenersSnapshot()) l.turnStarted(this, p, budget);
        } finally {
            if (state == State.ACTIVE) phase = pending.isEmpty() ? Phase.ACTING : Phase.RESOLVING;
        }
        return p;
    }

    /**
     * Registers something that must resolve before the current turn can end (e.g. a projectile in flight).
     *
     * @throws IllegalStateException if no turn is in progress
     */
    public PendingToken registerPendingResolution() {
        requireState(State.ACTIVE, "registerPendingResolution");
        if (phase != Phase.START_OF_TURN && phase != Phase.ACTING && phase != Phase.RESOLVING) {
            throw new IllegalStateException("no turn in progress (phase " + phase + ")");
        }
        PendingToken token = new PendingToken(nextToken++);
        pending.add(token.id());
        if (phase == Phase.ACTING) phase = Phase.RESOLVING;
        return token;
    }

    /** Marks a pending resolution as done. Returns false if the token is unknown or was already resolved. */
    public boolean resolvePending(PendingToken token) {
        Objects.requireNonNull(token, "token");
        if (!pending.remove(token.id())) return false;
        if (pending.isEmpty() && phase == Phase.RESOLVING) phase = Phase.ACTING;
        return true;
    }

    public int pendingCount() {
        return pending.size();
    }

    /** True if {@link #endTurn()} would currently succeed. */
    public boolean canEndTurn() {
        return state == State.ACTIVE && phase == Phase.ACTING;
    }

    /**
     * Ends the current turn and fires turnEnded.
     *
     * @throws IllegalStateException if not active, no turn is in progress, or resolutions are still pending
     */
    public void endTurn() {
        requireState(State.ACTIVE, "endTurn");
        if (phase == Phase.RESOLVING) {
            throw new IllegalStateException("cannot end turn: " + pending.size() + " pending resolution(s)");
        }
        if (phase != Phase.ACTING) throw new IllegalStateException("no turn in progress (phase " + phase + ")");
        Participant p = turnOwner;
        turnBudget.endTurn();
        phase = Phase.END_OF_TURN;
        try {
            for (EncounterListener l : listenersSnapshot()) l.turnEnded(this, p);
        } finally {
            turnOwner = null;
            turnBudget = null;
            if (state == State.ACTIVE) phase = Phase.BETWEEN_TURNS;
        }
    }

    /** Late join: rolls initiative (same Rng and surprise rule as the start) and inserts. Returns the total. */
    public int addParticipant(Participant participant) {
        requireState(State.ACTIVE, "addParticipant");
        int total = order.add(participant, surpriseRule);
        budgets.put(participant.id(), new TurnBudget(jumpCostBlocks, surpriseRule.restrictsFirstTurn(participant)));
        return total;
    }

    /** Late join with a pre-rolled or static initiative total. */
    public void addParticipant(Participant participant, int initiativeTotal) {
        requireState(State.ACTIVE, "addParticipant");
        order.addWithTotal(participant, initiativeTotal);
        budgets.put(participant.id(), new TurnBudget(jumpCostBlocks, surpriseRule.restrictsFirstTurn(participant)));
    }

    /** Removes a participant (died, fled). Returns false if unknown. See the class doc for the current turn. */
    public boolean removeParticipant(String id) {
        requireState(State.ACTIVE, "removeParticipant");
        Objects.requireNonNull(id, "id");
        if (!order.remove(id)) return false;
        budgets.remove(id);
        return true;
    }

    /** Ends the encounter (also mid-turn; pending resolutions are dropped) and fires encounterEnded. */
    public void end() {
        if (state == State.ENDED) throw new IllegalStateException("encounter already ended");
        state = State.ENDED;
        pending.clear();
        turnOwner = null;
        turnBudget = null;
        phase = Phase.BETWEEN_TURNS;
        for (EncounterListener l : listenersSnapshot()) l.encounterEnded(this);
    }

    public State state() {
        return state;
    }

    public Phase phase() {
        return phase;
    }

    /** Current round (1-based), 0 before the first turn. */
    public int round() {
        return order == null ? 0 : order.round();
    }

    public SurpriseRule surpriseRule() {
        return surpriseRule;
    }

    /** The participant whose turn is in progress (also if it was removed mid-turn); empty between turns. */
    public Optional<Participant> currentTurnOwner() {
        return Optional.ofNullable(turnOwner);
    }

    /** Budget of the turn in progress; empty between turns. */
    public Optional<TurnBudget> currentBudget() {
        return Optional.ofNullable(turnBudget);
    }

    /** Budget of a participant still in the encounter (e.g. to spend a reaction off-turn). */
    public Optional<TurnBudget> budget(String id) {
        return Optional.ofNullable(budgets.get(id));
    }

    /** Snapshot of the initiative order, highest first; empty before start. */
    public List<InitiativeOrder.Entry> initiative() {
        return order == null ? List.of() : order.entries();
    }

    private List<EncounterListener> listenersSnapshot() {
        return List.copyOf(listeners);
    }

    private void requireState(State expected, String operation) {
        if (state != expected) {
            throw new IllegalStateException(operation + " requires state " + expected + " but was " + state);
        }
    }
}
