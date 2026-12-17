package io.github.ew2266.battlemap.rules.dice;

/** Result of an attack roll against Armor Class. A critical hit is also a hit. */
public enum AttackOutcome {
    MISS, HIT, CRITICAL_HIT;

    public boolean isHit() {
        return this != MISS;
    }
}
