package io.github.ew2266.battlemap.rules.sheet;

/**
 * Hit point pool shared by {@link CharacterSheet} and {@link StatBlock}: maximum, current and
 * temporary HP (SRD 5.2.1 "Damage and Healing"). Current HP stays in {@code [0, max]}. Temporary HP
 * is a separate buffer that is spent first, never stacks (a new grant keeps the higher value) and is
 * not healing. Mutable; not thread-safe.
 */
public final class HitPoints {
    private int max;
    private int current;
    private int temporary;

    /** Starts at full health with no temporary HP. */
    public HitPoints(int max) {
        this.max = requirePositiveMax(max);
        this.current = max;
    }

    public int max() {
        return max;
    }

    public int current() {
        return current;
    }

    public int temporary() {
        return temporary;
    }

    /** Changes the maximum; current HP is lowered to the new maximum if needed. */
    public void setMax(int newMax) {
        this.max = requirePositiveMax(newMax);
        this.current = Math.min(current, newMax);
    }

    /** Sets current HP directly (e.g. loading a save). Must be in {@code [0, max]}. */
    public void setCurrent(int value) {
        if (value < 0 || value > max) {
            throw new IllegalArgumentException("current HP must be 0-" + max + ", got " + value);
        }
        this.current = value;
    }

    /**
     * Validates {@code max, current, temporary} as a whole HP pool without changing anything.
     *
     * @throws IllegalArgumentException if {@code max < 1}, current is outside {@code [0, max]} or {@code temporary < 0}
     */
    static void validate(int max, int current, int temporary) {
        requirePositiveMax(max);
        if (current < 0 || current > max) {
            throw new IllegalArgumentException("current HP must be 0-" + max + ", got " + current);
        }
        if (temporary < 0) {
            throw new IllegalArgumentException("temporary HP must be >= 0, got " + temporary);
        }
    }

    /** Replaces the whole pool at once (loading a snapshot). Validates first; on error nothing changes. */
    void restore(int max, int current, int temporary) {
        validate(max, current, temporary);
        this.max = max;
        this.current = current;
        this.temporary = temporary;
    }

    /** Grants temporary HP. They don't stack: the pool becomes the higher of old and new. */
    public void grantTemporary(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("temporary HP must be >= 0, got " + amount);
        }
        this.temporary = Math.max(temporary, amount);
    }

    /** Removes all temporary HP. */
    public void clearTemporary() {
        this.temporary = 0;
    }

    /** Bloodied: current HP is at most half the maximum, but above 0. */
    public boolean isBloodied() {
        return current > 0 && current * 2L <= max;
    }

    public boolean isZero() {
        return current == 0;
    }

    /** Heals up to the maximum. Returns the HP actually restored. */
    public int heal(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("healing must be >= 0, got " + amount);
        }
        int restored = Math.min(amount, max - current);
        current += restored;
        return restored;
    }

    /**
     * Removes already-adjusted damage: temporary HP first, then current HP (floored at 0).
     *
     * @param amount damage after immunity/resistance/vulnerability, must be >= 0
     */
    public Loss take(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("damage must be >= 0, got " + amount);
        }
        boolean wasZero = current == 0;
        int absorbed = Math.min(amount, temporary);
        temporary -= absorbed;
        int remaining = amount - absorbed;
        int lost = Math.min(remaining, current);
        current -= lost;
        int overflow = remaining - lost;
        return new Loss(absorbed, lost, remaining, overflow, !wasZero && current == 0);
    }

    /**
     * Result of {@link #take}.
     *
     * @param absorbedByTemporary damage soaked by temporary HP
     * @param hitPointsLost       current HP removed
     * @param reachedHitPoints    damage left after temporary HP (= hitPointsLost + overflow)
     * @param overflow            damage left over after current HP reached 0
     * @param droppedToZero       true if this damage took current HP from above 0 to 0
     */
    public record Loss(int absorbedByTemporary, int hitPointsLost, int reachedHitPoints, int overflow,
                       boolean droppedToZero) {
    }

    private static int requirePositiveMax(int max) {
        if (max < 1) {
            throw new IllegalArgumentException("max HP must be >= 1, got " + max);
        }
        return max;
    }
}
