package io.github.ew2266.battlemap.rules.turn;

import static io.github.ew2266.battlemap.rules.turn.TestRngs.p;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.ew2266.battlemap.rules.turn.Encounter.Phase;
import io.github.ew2266.battlemap.rules.turn.Encounter.State;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EncounterTest {

    /** Records listener calls as strings. */
    private static final class Log implements EncounterListener {
        final List<String> events = new ArrayList<>();
        final List<Phase> phases = new ArrayList<>();

        @Override
        public void roundStarted(Encounter e, int round) {
            events.add("round " + round);
        }

        @Override
        public void turnStarted(Encounter e, Participant p, TurnBudget b) {
            events.add("start " + p.id());
            phases.add(e.phase());
        }

        @Override
        public void turnEnded(Encounter e, Participant p) {
            events.add("end " + p.id());
            phases.add(e.phase());
        }

        @Override
        public void encounterEnded(Encounter e) {
            events.add("over");
        }
    }

    /** a(20) b(10) c(5) via pre-rolled totals; tie keys from a constant Rng. */
    private static Encounter started(Log log) {
        Encounter e = new Encounter();
        e.addListener(log);
        e.start(List.of(p("a", 0, 0, true), p("b", 0, 0, false), p("c", 0, 0, false)),
            Map.of("a", 20, "b", 10, "c", 5), TestRngs.constant(1), SurpriseRule.CLASSIC);
        return e;
    }

    private static void fullTurn(Encounter e) {
        e.beginTurn();
        e.endTurn();
    }

    @Test
    void statesAndPhases() {
        Log log = new Log();
        Encounter e = new Encounter();
        assertEquals(State.NOT_STARTED, e.state());
        assertThrows(IllegalStateException.class, e::beginTurn);
        e.addListener(log);
        e.start(List.of(p("a", 0, 0, true)), Map.of("a", 12), TestRngs.constant(1), SurpriseRule.CLASSIC);
        assertEquals(State.ACTIVE, e.state());
        assertEquals(Phase.BETWEEN_TURNS, e.phase());
        assertThrows(IllegalStateException.class, e::endTurn);
        assertEquals("a", e.beginTurn().id());
        assertEquals(Phase.ACTING, e.phase());
        assertThrows(IllegalStateException.class, e::beginTurn);
        e.endTurn();
        assertEquals(Phase.BETWEEN_TURNS, e.phase());
        assertEquals(List.of(Phase.START_OF_TURN, Phase.END_OF_TURN), log.phases);
        e.end();
        assertEquals(State.ENDED, e.state());
        assertThrows(IllegalStateException.class, e::beginTurn);
        assertThrows(IllegalStateException.class, e::end);
        assertEquals(List.of("round 1", "start a", "end a", "over"), log.events);
    }

    @Test
    void endTurnRefusedWhileProjectilePending() {
        Encounter e = started(new Log());
        e.beginTurn();
        Encounter.PendingToken arrow = e.registerPendingResolution();
        Encounter.PendingToken bolt = e.registerPendingResolution();
        assertEquals(Phase.RESOLVING, e.phase());
        assertFalse(e.canEndTurn());
        assertThrows(IllegalStateException.class, e::endTurn);
        assertTrue(e.resolvePending(arrow));
        assertFalse(e.resolvePending(arrow)); // double resolve
        assertEquals(Phase.RESOLVING, e.phase());
        assertTrue(e.resolvePending(bolt));
        assertEquals(Phase.ACTING, e.phase());
        assertTrue(e.canEndTurn());
        e.endTurn();
        assertThrows(IllegalStateException.class, e::registerPendingResolution); // between turns
    }

    @Test
    void roundsAndListenerOrder() {
        Log log = new Log();
        Encounter e = started(log);
        for (int i = 0; i < 4; i++) fullTurn(e);
        assertEquals(2, e.round());
        assertEquals(List.of("round 1", "start a", "end a", "start b", "end b", "start c", "end c",
            "round 2", "start a", "end a"), log.events);
    }

    @Test
    void lateJoinMidRound() {
        Log log = new Log();
        Encounter e = started(log);
        fullTurn(e); // a
        e.beginTurn(); // b
        e.addParticipant(p("late", 0, 0, false), 7); // between b and c
        e.addParticipant(p("fast", 0, 0, false), 30); // ahead of a: next round
        assertEquals("b", e.currentTurnOwner().orElseThrow().id());
        e.endTurn();
        assertEquals("late", e.beginTurn().id());
        e.endTurn();
        assertEquals("c", e.beginTurn().id());
        e.endTurn();
        assertEquals("fast", e.beginTurn().id());
        assertEquals(2, e.round());
    }

    @Test
    void lateJoinRollsWithEncounterRng() {
        Encounter e = new Encounter();
        // a: d20 10, key 1; late: d20 15, key 1
        e.start(List.of(p("a", 0, 0, true)), TestRngs.script(10, 1, 15, 1), SurpriseRule.CLASSIC);
        assertEquals(17, e.addParticipant(p("late", 2, 0, false)));
        assertTrue(e.budget("late").isPresent());
    }

    @Test
    void removeCurrentParticipantKeepsTurnOpenUntilEnded() {
        Log log = new Log();
        Encounter e = started(log);
        fullTurn(e); // a
        e.beginTurn(); // b
        Encounter.PendingToken arrow = e.registerPendingResolution();
        assertTrue(e.removeParticipant("b")); // dies while its arrow flies
        assertEquals("b", e.currentTurnOwner().orElseThrow().id());
        assertTrue(e.budget("b").isEmpty());
        assertThrows(IllegalStateException.class, e::endTurn);
        e.resolvePending(arrow);
        e.endTurn();
        assertEquals("c", e.beginTurn().id());
        e.endTurn();
        assertEquals("a", e.beginTurn().id());
        assertEquals(2, e.round());
        assertTrue(log.events.contains("end b"));
    }

    @Test
    void removeOtherParticipant() {
        Encounter e = started(new Log());
        e.beginTurn(); // a
        assertTrue(e.removeParticipant("b"));
        assertFalse(e.removeParticipant("b"));
        e.endTurn();
        assertEquals("c", e.beginTurn().id());
    }

    @Test
    void removingEveryoneMakesBeginTurnFail() {
        Encounter e = started(new Log());
        e.removeParticipant("a");
        e.removeParticipant("b");
        e.removeParticipant("c");
        assertThrows(IllegalStateException.class, e::beginTurn);
    }

    @Test
    void classicSurpriseBlocksFirstTurnAndReactionUntilItEnds() {
        Encounter e = new Encounter();
        Participant ambushed = new Participant("ambushed", 0, 0, true, 6, true);
        e.start(List.of(p("hider", 0, 0, false), ambushed), Map.of("hider", 15, "ambushed", 10),
            TestRngs.constant(1), SurpriseRule.CLASSIC);
        TurnBudget budget = e.budget("ambushed").orElseThrow();
        e.beginTurn(); // hider
        assertFalse(budget.spendReaction()); // can't react to the ambush
        e.endTurn();
        e.beginTurn(); // ambushed
        assertSame(budget, e.currentBudget().orElseThrow());
        assertFalse(budget.hasAction());
        assertEquals(0, budget.remainingMovement(), 1e-9);
        e.endTurn();
        assertTrue(budget.spendReaction()); // may react after its first turn
        e.beginTurn();
        e.endTurn();
        e.beginTurn(); // ambushed, round 2
        assertTrue(budget.hasAction());
        assertEquals(6, budget.remainingMovement(), 1e-9);
    }

    @Test
    void disadvantageSurpriseOnlyAffectsInitiative() {
        Encounter e = new Encounter();
        Participant ambushed = new Participant("ambushed", 0, 0, true, 6, true);
        // ambushed: d20s 18 and 3 -> 3, key 1; hider: d20 9, key 1
        e.start(List.of(ambushed, p("hider", 0, 0, false)), TestRngs.script(18, 3, 1, 9, 1),
            SurpriseRule.DISADVANTAGE_ON_INITIATIVE);
        assertEquals(List.of("hider", "ambushed"),
            e.initiative().stream().map(InitiativeOrder.Entry::id).toList());
        TurnBudget budget = e.budget("ambushed").orElseThrow();
        assertTrue(budget.hasReaction());
        fullTurn(e);
        e.beginTurn();
        assertTrue(budget.hasAction());
        assertEquals(6, budget.remainingMovement(), 1e-9);
    }

    @Test
    void listenerCanGrantBonusActionAtTurnStart() {
        Encounter e = new Encounter();
        e.addListener(new EncounterListener() {
            @Override
            public void turnStarted(Encounter enc, Participant p, TurnBudget b) {
                b.grantBonusAction();
            }
        });
        e.start(List.of(p("a", 0, 0, true)), Map.of("a", 10), TestRngs.constant(1), SurpriseRule.CLASSIC);
        e.beginTurn();
        assertTrue(e.currentBudget().orElseThrow().hasBonusAction());
    }

    @Test
    void throwingRoundListenerDoesNotCorruptTheTurn() {
        Encounter e = new Encounter();
        e.addListener(new EncounterListener() {
            @Override
            public void roundStarted(Encounter enc, int round) {
                assertEquals(Phase.START_OF_TURN, enc.phase());
                throw new IllegalStateException("boom");
            }
        });
        e.start(List.of(p("a", 0, 0, true), p("b", 0, 0, false)), Map.of("a", 20, "b", 10),
            TestRngs.constant(1), SurpriseRule.CLASSIC);
        assertThrows(IllegalStateException.class, e::beginTurn);
        assertEquals(Phase.ACTING, e.phase());
        assertEquals("a", e.currentTurnOwner().orElseThrow().id());
        e.endTurn();
        assertEquals("b", e.beginTurn().id());
    }

    @Test
    void endDropsPendingResolutions() {
        Log log = new Log();
        Encounter e = started(log);
        e.beginTurn();
        e.registerPendingResolution();
        e.end();
        assertEquals(0, e.pendingCount());
        assertEquals(State.ENDED, e.state());
        assertTrue(e.currentTurnOwner().isEmpty());
    }

    @Test
    void startValidation() {
        Encounter e = new Encounter();
        assertThrows(IllegalArgumentException.class,
            () -> e.start(List.of(), TestRngs.constant(1), SurpriseRule.CLASSIC));
        assertThrows(IllegalArgumentException.class,
            () -> e.start(List.of(p("a", 0, 0, true), p("a", 1, 1, false)), TestRngs.constant(1), SurpriseRule.CLASSIC));
        assertEquals(State.NOT_STARTED, e.state());
        assertThrows(IllegalStateException.class, () -> e.addParticipant(p("x", 0, 0, true)));
        assertThrows(IllegalArgumentException.class, () -> new Encounter(-1));
    }
}
