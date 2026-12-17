package io.github.ew2266.battlemap.rules.dice;

/**
 * Source of randomness for all rules code. Implementations must be deterministic for a given seed so
 * tests and replays are reproducible. Shared contract (lead-owned): do not change without the lead.
 */
@FunctionalInterface
public interface Rng {
    /** Returns a uniformly random integer in {@code [1, sides]}. {@code sides} must be >= 1. */
    int roll(int sides);
}
