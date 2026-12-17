package io.github.ew2266.battlemap.rules.dice;

import java.util.List;
import java.util.Objects;

/**
 * Rolls a d20 test (SRD 5.2.1 "D20 Tests"): attack roll, ability check or saving throw. With
 * Advantage two d20s are rolled and the higher counts, with Disadvantage the lower. Combine several
 * sources with {@link RollMode#combine} first. Resolve the result with {@link D20Resolution}.
 */
public final class D20Roller {
    private D20Roller() {}

    public static D20Result roll(Rng rng, int modifier, RollMode mode) {
        Objects.requireNonNull(rng, "rng");
        Objects.requireNonNull(mode, "mode");
        int first = rng.roll(20);
        checkFace(first);
        if (mode == RollMode.NORMAL) {
            return new D20Result(List.of(first), first, modifier, mode, first + modifier);
        }
        int second = rng.roll(20);
        checkFace(second);
        int used = mode == RollMode.ADVANTAGE ? Math.max(first, second) : Math.min(first, second);
        return new D20Result(List.of(first, second), used, modifier, mode, used + modifier);
    }

    private static void checkFace(int face) {
        if (face < 1 || face > 20) throw new IllegalStateException("Rng returned " + face + " for a d20");
    }
}
