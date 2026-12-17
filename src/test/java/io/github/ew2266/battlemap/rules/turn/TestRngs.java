package io.github.ew2266.battlemap.rules.turn;

import io.github.ew2266.battlemap.rules.dice.Rng;

/** Deterministic test Rngs built from lambdas. */
final class TestRngs {
    private TestRngs() {
    }

    /** Returns the given values in order; fails the test if exhausted or a value doesn't fit the die. */
    static Rng script(int... values) {
        int[] next = {0};
        return sides -> {
            if (next[0] >= values.length) throw new AssertionError("Rng script exhausted after " + values.length);
            int v = values[next[0]++];
            if (v < 1 || v > sides) throw new AssertionError("scripted " + v + " does not fit d" + sides);
            return v;
        };
    }

    /** Always returns the same value (clamped to the die). */
    static Rng constant(int value) {
        return sides -> Math.min(value, sides);
    }

    static Participant p(String id, int bonus, int dex, boolean player) {
        return new Participant(id, bonus, dex, player, 6.0, false);
    }
}
