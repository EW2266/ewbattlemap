package io.github.ew2266.battlemap.rules.turn;

import static io.github.ew2266.battlemap.rules.turn.TestRngs.p;
import static io.github.ew2266.battlemap.rules.turn.TestRngs.script;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.ew2266.battlemap.rules.dice.RollMode;
import java.util.List;
import org.junit.jupiter.api.Test;

class InitiativeOrderTest {

    private static List<String> ids(InitiativeOrder order) {
        return order.entries().stream().map(InitiativeOrder.Entry::id).toList();
    }

    /** Builds an order from pre-rolled totals; tie keys all 1 unless given. */
    private static InitiativeOrder ofTotals(Object... idAndTotal) {
        InitiativeOrder order = new InitiativeOrder(TestRngs.constant(1));
        for (int i = 0; i < idAndTotal.length; i += 2) {
            order.addWithTotal(p((String) idAndTotal[i], 0, 0, false), (Integer) idAndTotal[i + 1]);
        }
        return order;
    }

    @Test
    void sortsByTotalDescending() {
        // rolls: d20 then tie key, per participant
        InitiativeOrder order = new InitiativeOrder(script(10, 1, 3, 1, 15, 1));
        assertEquals(10, order.add(p("a", 0, 0, false), RollMode.NORMAL));
        assertEquals(8, order.add(p("b", 5, 0, false), RollMode.NORMAL));
        assertEquals(17, order.add(p("c", 2, 0, false), RollMode.NORMAL));
        assertEquals(List.of("c", "a", "b"), ids(order));
    }

    @Test
    void tieBrokenByDexModifier() {
        InitiativeOrder order = new InitiativeOrder(TestRngs.constant(1));
        order.addWithTotal(p("low", 0, 1, true), 12);
        order.addWithTotal(p("high", 0, 3, false), 12);
        assertEquals(List.of("high", "low"), ids(order));
    }

    @Test
    void tieBrokenByPlayersFirst() {
        InitiativeOrder order = new InitiativeOrder(TestRngs.constant(1));
        order.addWithTotal(p("mob", 0, 2, false), 12);
        order.addWithTotal(p("player", 0, 2, true), 12);
        assertEquals(List.of("player", "mob"), ids(order));
    }

    @Test
    void tieBrokenByRandomKey() {
        InitiativeOrder order = new InitiativeOrder(script(5, 900));
        order.addWithTotal(p("first", 0, 2, false), 12);
        order.addWithTotal(p("second", 0, 2, false), 12);
        assertEquals(List.of("second", "first"), ids(order));
        assertEquals(900, order.entry("second").orElseThrow().tieBreak());
    }

    @Test
    void identicalKeysFallBackToInsertionOrder() {
        InitiativeOrder order = ofTotals("x", 10, "y", 10, "z", 10);
        assertEquals(List.of("x", "y", "z"), ids(order));
    }

    @Test
    void sameScriptGivesSameOrder() {
        int[] script = {7, 40, 7, 30, 7, 50};
        InitiativeOrder a = new InitiativeOrder(script(script));
        InitiativeOrder b = new InitiativeOrder(script(script));
        for (InitiativeOrder o : List.of(a, b)) {
            o.add(p("a", 0, 0, false), RollMode.NORMAL);
            o.add(p("b", 0, 0, false), RollMode.NORMAL);
            o.add(p("c", 0, 0, false), RollMode.NORMAL);
        }
        assertEquals(List.of("c", "a", "b"), ids(a));
        assertEquals(ids(a), ids(b));
    }

    @Test
    void rollD20Modes() {
        assertEquals(4, InitiativeOrder.rollD20(script(4), RollMode.NORMAL));
        assertEquals(17, InitiativeOrder.rollD20(script(4, 17), RollMode.ADVANTAGE));
        assertEquals(4, InitiativeOrder.rollD20(script(17, 4), RollMode.DISADVANTAGE));
        assertThrows(IllegalStateException.class, () -> InitiativeOrder.rollD20(s -> 21, RollMode.NORMAL));
    }

    @Test
    void surpriseRuleControlsInitiativeMode() {
        Participant surprised = new Participant("s", 0, 0, false, 6, true);
        // classic: one d20 (15) + tie key
        InitiativeOrder classic = new InitiativeOrder(script(15, 1));
        assertEquals(15, classic.add(surprised, SurpriseRule.CLASSIC));
        // 5.2.1: two d20s, keep the lower
        InitiativeOrder disadvantage = new InitiativeOrder(script(15, 6, 1));
        assertEquals(6, disadvantage.add(surprised, SurpriseRule.DISADVANTAGE_ON_INITIATIVE));
        // not surprised: normal even under the 5.2.1 rule
        InitiativeOrder normal = new InitiativeOrder(script(15, 1));
        assertEquals(15, normal.add(surprised.withSurprised(false), SurpriseRule.DISADVANTAGE_ON_INITIATIVE));
    }

    @Test
    void rejectsDuplicateIds() {
        InitiativeOrder order = ofTotals("a", 10);
        assertThrows(IllegalArgumentException.class, () -> order.addWithTotal(p("a", 0, 0, true), 5));
    }

    @Test
    void roundCountingAndWrap() {
        InitiativeOrder order = ofTotals("a", 20, "b", 10, "c", 5);
        assertEquals(0, order.round());
        assertTrue(order.current().isEmpty());
        assertTrue(order.nextAdvanceStartsRound());
        assertEquals("a", order.advance().id());
        assertEquals(1, order.round());
        assertEquals("b", order.advance().id());
        assertEquals("c", order.advance().id());
        assertEquals(1, order.round());
        assertTrue(order.nextAdvanceStartsRound());
        assertEquals("a", order.advance().id());
        assertEquals(2, order.round());
    }

    @Test
    void lateJoinAfterCursorActsThisRound() {
        InitiativeOrder order = ofTotals("a", 20, "b", 10, "c", 5);
        order.advance(); // a
        order.addWithTotal(p("late", 0, 0, false), 8);
        assertEquals("a", order.current().orElseThrow().id());
        assertEquals("b", order.advance().id());
        assertEquals("late", order.advance().id());
        assertEquals("c", order.advance().id());
        assertEquals(1, order.round());
    }

    @Test
    void lateJoinBeforeCursorWaitsForNextRound() {
        InitiativeOrder order = ofTotals("a", 20, "b", 10, "c", 5);
        order.advance();
        order.advance(); // b
        order.addWithTotal(p("late", 0, 0, false), 25);
        assertEquals("b", order.current().orElseThrow().id());
        assertEquals("c", order.advance().id());
        assertEquals("late", order.advance().id());
        assertEquals(2, order.round());
        assertEquals("a", order.advance().id());
    }

    @Test
    void removeOtherParticipants() {
        InitiativeOrder order = ofTotals("a", 20, "b", 10, "c", 5, "d", 1);
        order.advance();
        order.advance(); // b
        assertTrue(order.remove("a")); // before cursor
        assertEquals("b", order.current().orElseThrow().id());
        assertTrue(order.remove("d")); // after cursor
        assertFalse(order.remove("missing"));
        assertEquals("c", order.advance().id());
        assertEquals("b", order.advance().id());
        assertEquals(2, order.round());
    }

    @Test
    void removeCurrentThenAdvanceReturnsFollower() {
        InitiativeOrder order = ofTotals("a", 20, "b", 10, "c", 5);
        order.advance();
        order.advance(); // b
        assertTrue(order.remove("b"));
        assertTrue(order.current().isEmpty());
        assertEquals("c", order.advance().id());
        assertEquals(1, order.round());
    }

    @Test
    void removeCurrentFirstDoesNotStartRound() {
        InitiativeOrder order = ofTotals("a", 20, "b", 10);
        order.advance(); // a, round 1
        order.remove("a");
        assertFalse(order.nextAdvanceStartsRound());
        assertEquals("b", order.advance().id());
        assertEquals(1, order.round());
    }

    @Test
    void removeCurrentLastWrapsOnce() {
        InitiativeOrder order = ofTotals("a", 20, "b", 10, "c", 5);
        order.advance();
        order.advance();
        order.advance(); // c
        order.remove("c");
        assertEquals("a", order.advance().id());
        assertEquals(2, order.round());
    }

    @Test
    void removeCurrentThenItsPredecessor() {
        InitiativeOrder order = ofTotals("a", 20, "b", 10, "c", 5, "d", 1);
        order.advance();
        order.advance(); // b
        order.remove("b");
        order.remove("a");
        assertEquals("c", order.advance().id());
        assertEquals(1, order.round());
    }

    @Test
    void lateJoinIntoSlotOfRemovedCurrent() {
        InitiativeOrder order = ofTotals("a", 20, "b", 10, "c", 5);
        order.advance();
        order.advance(); // b
        order.remove("b");
        order.addWithTotal(p("late", 0, 0, false), 10);
        assertEquals("late", order.advance().id());
        assertEquals("c", order.advance().id());
    }

    @Test
    void lateJoinAheadOfRemovedCurrentWaitsForNextRound() {
        InitiativeOrder order = ofTotals("a", 20, "b", 10, "c", 5);
        order.advance();
        order.advance(); // b
        order.remove("b");
        order.addWithTotal(p("late", 0, 0, false), 15); // would have been before b
        assertEquals("c", order.advance().id());
        assertEquals("a", order.advance().id());
        assertEquals(2, order.round());
        assertEquals("late", order.advance().id());
    }

    @Test
    void emptyOrderCannotAdvance() {
        InitiativeOrder order = ofTotals("a", 20);
        order.advance();
        order.remove("a");
        assertTrue(order.isEmpty());
        assertThrows(IllegalStateException.class, order::advance);
    }
}
