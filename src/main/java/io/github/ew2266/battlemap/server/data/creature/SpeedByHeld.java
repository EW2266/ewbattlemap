package io.github.ew2266.battlemap.server.data.creature;

/** The {@code speed_by_held} object: walking speed in feet with a ranged weapon in hand, and otherwise. */
public record SpeedByHeld(int rangedFeet, int meleeFeet) {
    public SpeedByHeld {
        if (rangedFeet < 0 || meleeFeet < 0) {
            throw new IllegalArgumentException("speed_by_held values must be >= 0, got " + rangedFeet + "/" + meleeFeet);
        }
    }

    public int forHeld(boolean rangedWeaponHeld) {
        return rangedWeaponHeld ? rangedFeet : meleeFeet;
    }
}
