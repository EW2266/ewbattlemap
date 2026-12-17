package io.github.ew2266.battlemap.rules.sheet;

/** The six abilities (SRD 5.2.1 "The Six Abilities"). */
public enum Ability {
    STR("Strength"),
    DEX("Dexterity"),
    CON("Constitution"),
    INT("Intelligence"),
    WIS("Wisdom"),
    CHA("Charisma");

    private final String displayName;

    Ability(String displayName) {
        this.displayName = displayName;
    }

    /** Full English name, e.g. "Strength". UI code should prefer translation keys. */
    public String displayName() {
        return displayName;
    }
}
