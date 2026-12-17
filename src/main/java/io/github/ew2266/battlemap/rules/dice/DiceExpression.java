package io.github.ew2266.battlemap.rules.dice;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Immutable dice expression such as {@code d20}, {@code 2d6+3} or {@code 1d8+1d6+2}.
 * <p>
 * Grammar (case-insensitive; whitespace allowed around {@code +}/{@code -} and at the ends, not inside a term): one or more terms joined by {@code +} or
 * {@code -}; a term is either {@code [N]dS} (N defaults to 1) or a flat integer. Dice terms may
 * only be added, never subtracted. At most {@value #MAX_DICE} dice in total and {@value #MAX_SIDES}
 * sides per die. Flat terms are summed into one modifier. Dice groups keep their written order.
 */
public final class DiceExpression {
    public static final int MAX_DICE = 100;
    public static final int MAX_SIDES = 1000;
    /** Bound on the absolute flat modifier, keeps every total well inside {@code int}. */
    public static final int MAX_MODIFIER = 1_000_000;
    private static final Pattern WHITESPACE_INSIDE_TERM = Pattern.compile("[0-9dD]\\s+[0-9dD]");

    /** A group of identical dice, e.g. {@code 2d6}. */
    public record Dice(int count, int sides) {
        public Dice {
            if (count < 1 || count > MAX_DICE) {
                throw new IllegalArgumentException("dice count must be 1.." + MAX_DICE + ", got " + count);
            }
            if (sides < 1 || sides > MAX_SIDES) {
                throw new IllegalArgumentException("die sides must be 1.." + MAX_SIDES + ", got " + sides);
            }
        }

        @Override
        public String toString() {
            return count + "d" + sides;
        }
    }

    private final List<Dice> dice;
    private final int modifier;

    private DiceExpression(List<Dice> dice, int modifier) {
        this.dice = List.copyOf(dice);
        this.modifier = modifier;
        int total = 0;
        for (Dice d : this.dice) total += d.count();
        if (total > MAX_DICE) throw new IllegalArgumentException("too many dice: " + total + " (max " + MAX_DICE + ")");
        if (Math.abs((long) modifier) > MAX_MODIFIER) {
            throw new IllegalArgumentException("modifier out of range: " + modifier);
        }
    }

    /** Builds {@code countdSides+modifier}. */
    public static DiceExpression of(int count, int sides, int modifier) {
        return new DiceExpression(List.of(new Dice(count, sides)), modifier);
    }

    /** Builds an expression from dice groups (may be empty) and a flat modifier. */
    public static DiceExpression of(List<Dice> dice, int modifier) {
        return new DiceExpression(dice, modifier);
    }

    /**
     * Parses an expression.
     *
     * @throws IllegalArgumentException if the text is null, empty or malformed, or exceeds the caps
     */
    public static DiceExpression parse(String text) {
        if (text == null) throw new IllegalArgumentException("invalid dice expression: null");
        if (WHITESPACE_INSIDE_TERM.matcher(text).find()) {
            throw bad(text, "whitespace is only allowed around '+' and '-'");
        }
        String s = text.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
        if (s.isEmpty()) throw bad(text, "empty");
        List<Dice> dice = new ArrayList<>();
        long modifier = 0;
        int i = 0;
        boolean first = true;
        while (i < s.length()) {
            int sign = 1;
            char c = s.charAt(i);
            if (c == '+' || c == '-') {
                sign = c == '-' ? -1 : 1;
                i++;
            } else if (!first) {
                throw bad(text, "expected '+' or '-' at position " + i);
            }
            first = false;
            int start = i;
            while (i < s.length() && s.charAt(i) != '+' && s.charAt(i) != '-') i++;
            String term = s.substring(start, i);
            if (term.isEmpty()) throw bad(text, "missing term at position " + start);
            int d = term.indexOf('d');
            if (d < 0) {
                modifier += sign * number(text, term);
            } else {
                if (sign < 0) throw bad(text, "dice cannot be subtracted ('" + term + "')");
                int count = d == 0 ? 1 : number(text, term.substring(0, d));
                String sidesText = term.substring(d + 1);
                if (sidesText.isEmpty()) throw bad(text, "missing die size in '" + term + "'");
                try {
                    dice.add(new Dice(count, number(text, sidesText)));
                } catch (IllegalArgumentException e) {
                    throw bad(text, e.getMessage());
                }
            }
            if (Math.abs(modifier) > MAX_MODIFIER) throw bad(text, "modifier out of range");
        }
        try {
            return new DiceExpression(dice, (int) modifier);
        } catch (IllegalArgumentException e) {
            throw bad(text, e.getMessage());
        }
    }

    private static int number(String text, String digits) {
        if (digits.isEmpty() || digits.length() > 7 || !digits.chars().allMatch(ch -> ch >= '0' && ch <= '9')) {
            throw bad(text, "'" + digits + "' is not a valid number");
        }
        return Integer.parseInt(digits);
    }

    private static IllegalArgumentException bad(String text, String why) {
        return new IllegalArgumentException("invalid dice expression \"" + text + "\": " + why);
    }

    public List<Dice> dice() {
        return dice;
    }

    public int modifier() {
        return modifier;
    }

    /** Smallest possible total (every die shows 1). */
    public int min() {
        int sum = modifier;
        for (Dice d : dice) sum += d.count();
        return sum;
    }

    /** Largest possible total (every die shows its maximum face). */
    public int max() {
        int sum = modifier;
        for (Dice d : dice) sum += d.count() * d.sides();
        return sum;
    }

    /** Expected total: each die averages {@code (sides + 1) / 2}. */
    public double average() {
        double sum = modifier;
        for (Dice d : dice) sum += d.count() * (d.sides() + 1) / 2.0;
        return sum;
    }

    /** Rolls every die once and adds the modifier. */
    public DiceRollResult roll(Rng rng) {
        return roll(rng, 1, false);
    }

    /**
     * Rolls for a Critical Hit (SRD 5.2.1 "Critical Hits"): every die in the expression is rolled
     * twice as many times, while the flat modifier is still added only once.
     */
    public DiceRollResult rollCritical(Rng rng) {
        return roll(rng, 2, true);
    }

    private DiceRollResult roll(Rng rng, int multiplier, boolean critical) {
        List<DieRoll> rolls = new ArrayList<>();
        int total = modifier;
        for (Dice d : dice) {
            for (int n = 0; n < d.count() * multiplier; n++) {
                DieRoll r = new DieRoll(d.sides(), rng.roll(d.sides()));
                rolls.add(r);
                total += r.face();
            }
        }
        return new DiceRollResult(rolls, modifier, total, critical);
    }

    /** Canonical form, e.g. {@code 1d20}, {@code 2d6+3}, {@code 3d4-1}, {@code 1d8+1d6+2}, {@code 5}. */
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        for (Dice d : dice) {
            if (!sb.isEmpty()) sb.append('+');
            sb.append(d);
        }
        if (dice.isEmpty()) sb.append(modifier);
        else if (modifier > 0) sb.append('+').append(modifier);
        else if (modifier < 0) sb.append(modifier);
        return sb.toString();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof DiceExpression e && e.modifier == modifier && e.dice.equals(dice);
    }

    @Override
    public int hashCode() {
        return 31 * dice.hashCode() + modifier;
    }
}
