package io.github.ew2266.battlemap.rules.dice;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class DiceExpressionTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "d20|1d20", "1d8|1d8", "2d6+3|2d6+3", "1d8+1d6+2|1d8+1d6+2", "3d4-1|3d4-1",
        "D20|1d20", " 2d6 + 3 |2d6+3", "1d8 +\t1d6 - 1|1d8+1d6-1", "2D6+1+2|2d6+3", "1d6+2-2|1d6", "5|5", "-3|-3",
        "+1d4|1d4", "100d1000|100d1000"})
    void parsesToCanonicalForm(String input, String canonical) {
        assertEquals(canonical, DiceExpression.parse(input).toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "d", "2d", "d0", "0d6", "1d1001", "101d6", "60d6+41d4", "2d6+",
        "+", "2d6++3", "2x6", "abc", "2d6 3", "2 d6", "1d 8", "1 0", "1d8-1d6", "dd6", "2d6d3", "1.5d6", "99999999",
        "1d6+9999999", "1d-6"})
    void rejectsMalformed(String input) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> DiceExpression.parse(input));
        assertTrue(e.getMessage().contains("invalid dice expression"), e.getMessage());
    }

    @Test
    void rejectsNull() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> DiceExpression.parse(null));
        assertTrue(e.getMessage().contains("invalid dice expression"), e.getMessage());
    }

    @Test
    void minMaxAverage() {
        DiceExpression e = DiceExpression.parse("2d6+3");
        assertEquals(5, e.min());
        assertEquals(15, e.max());
        assertEquals(10.0, e.average(), 1e-9);

        DiceExpression m = DiceExpression.parse("1d8+1d6+2");
        assertEquals(4, m.min());
        assertEquals(16, m.max());
        assertEquals(10.0, m.average(), 1e-9);

        DiceExpression neg = DiceExpression.parse("3d4-1");
        assertEquals(2, neg.min());
        assertEquals(11, neg.max());
        assertEquals(6.5, neg.average(), 1e-9);

        assertEquals(10.5, DiceExpression.parse("d20").average(), 1e-9);
    }

    @Test
    void rollSumsFacesAndModifierInOrder() {
        QueueRng rng = new QueueRng(7, 2, 5);
        DiceRollResult r = DiceExpression.parse("1d8+2d6+2").roll(rng);
        assertEquals(List.of(8, 6, 6), rng.sidesAsked);
        assertEquals(List.of(new DieRoll(8, 7), new DieRoll(6, 2), new DieRoll(6, 5)), r.dice());
        assertEquals(2, r.modifier());
        assertEquals(16, r.total());
        assertEquals(14, r.diceTotal());
        assertFalse(r.critical());
        assertTrue(rng.exhausted());
    }

    @Test
    void criticalDoublesDiceButNotModifier() {
        QueueRng rng = new QueueRng(3, 4, 1, 6, 8, 2);
        DiceRollResult r = DiceExpression.parse("2d6+1d8+3").rollCritical(rng);
        assertEquals(List.of(6, 6, 6, 6, 8, 8), rng.sidesAsked);
        assertEquals(6, r.dice().size());
        assertEquals(3 + 4 + 1 + 6 + 8 + 2 + 3, r.total());
        assertEquals(3, r.modifier());
        assertTrue(r.critical());
        assertTrue(rng.exhausted());
    }

    @Test
    void negativeTotalIsReportedAsIs() {
        assertEquals(-1, DiceExpression.parse("1d4-2").roll(new QueueRng(1)).total());
    }

    @Test
    void outOfRangeRngFaceIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> DiceExpression.parse("1d6").roll(new QueueRng(7)));
        assertThrows(IllegalArgumentException.class, () -> DiceExpression.parse("1d6").roll(new QueueRng(0)));
    }

    @Test
    void equalityAndFactories() {
        assertEquals(DiceExpression.parse("2d6+3"), DiceExpression.of(2, 6, 3));
        assertEquals(DiceExpression.parse("2d6+3").hashCode(), DiceExpression.of(2, 6, 3).hashCode());
        assertNotEquals(DiceExpression.parse("2d6+3"), DiceExpression.parse("2d6+2"));
        assertThrows(IllegalArgumentException.class, () -> DiceExpression.of(0, 6, 0));
        assertThrows(IllegalArgumentException.class,
            () -> DiceExpression.of(List.of(new DiceExpression.Dice(60, 6), new DiceExpression.Dice(41, 6)), 0));
    }

    @Test
    void diceListIsImmutable() {
        DiceExpression e = DiceExpression.parse("1d6");
        assertThrows(UnsupportedOperationException.class, () -> e.dice().add(new DiceExpression.Dice(1, 4)));
    }
}
