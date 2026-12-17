package io.github.ew2266.battlemap.rules.dice;

import java.util.SplittableRandom;

/**
 * Deterministic {@link Rng} backed by {@link SplittableRandom}: the same seed always yields the same
 * sequence of rolls. Not thread-safe; give each user (encounter, test) its own instance.
 */
public final class SeededRng implements Rng {
    private final SplittableRandom random;

    public SeededRng(long seed) {
        this.random = new SplittableRandom(seed);
    }

    /** @throws IllegalArgumentException if {@code sides < 1} */
    @Override
    public int roll(int sides) {
        if (sides < 1) throw new IllegalArgumentException("die must have at least 1 side, got " + sides);
        return random.nextInt(sides) + 1;
    }
}
