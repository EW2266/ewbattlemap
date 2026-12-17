package io.github.ew2266.battlemap.server.data.creature;

import io.github.ew2266.battlemap.rules.sheet.Ability;
import java.util.Objects;

/**
 * An attack's {@code rider_save}: on a hit the target makes a saving throw. {@code effect} is an opaque id (e.g.
 * {@code "poisoned"}, {@code "max_hp_drain"}); {@code rounds} is {@code null} when the file gives no duration.
 */
public record RiderSave(Ability ability, int dc, String effect, Integer rounds) {
    public RiderSave {
        Objects.requireNonNull(ability, "ability");
        Objects.requireNonNull(effect, "effect");
        if (dc < 0) throw new IllegalArgumentException("dc must be >= 0, got " + dc);
        if (rounds != null && rounds < 0) throw new IllegalArgumentException("rounds must be >= 0, got " + rounds);
    }
}
