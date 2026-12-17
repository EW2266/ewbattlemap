package io.github.ew2266.battlemap.rules.dice;

/** One physical die that was rolled: its size and the face that came up ({@code 1..sides}). */
public record DieRoll(int sides, int face) {
    public DieRoll {
        if (sides < 1) throw new IllegalArgumentException("sides must be >= 1, got " + sides);
        if (face < 1 || face > sides) {
            throw new IllegalArgumentException("face " + face + " out of range 1.." + sides);
        }
    }
}
