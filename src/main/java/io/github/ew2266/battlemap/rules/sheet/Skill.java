package io.github.ew2266.battlemap.rules.sheet;

/** The 18 skills, each tied to the ability that governs it (SRD 5.2.1 "Skills"). */
public enum Skill {
    ACROBATICS(Ability.DEX, "Acrobatics"),
    ANIMAL_HANDLING(Ability.WIS, "Animal Handling"),
    ARCANA(Ability.INT, "Arcana"),
    ATHLETICS(Ability.STR, "Athletics"),
    DECEPTION(Ability.CHA, "Deception"),
    HISTORY(Ability.INT, "History"),
    INSIGHT(Ability.WIS, "Insight"),
    INTIMIDATION(Ability.CHA, "Intimidation"),
    INVESTIGATION(Ability.INT, "Investigation"),
    MEDICINE(Ability.WIS, "Medicine"),
    NATURE(Ability.INT, "Nature"),
    PERCEPTION(Ability.WIS, "Perception"),
    PERFORMANCE(Ability.CHA, "Performance"),
    PERSUASION(Ability.CHA, "Persuasion"),
    RELIGION(Ability.INT, "Religion"),
    SLEIGHT_OF_HAND(Ability.DEX, "Sleight of Hand"),
    STEALTH(Ability.DEX, "Stealth"),
    SURVIVAL(Ability.WIS, "Survival");

    private final Ability ability;
    private final String displayName;

    Skill(Ability ability, String displayName) {
        this.ability = ability;
        this.displayName = displayName;
    }

    /** The ability whose modifier this skill uses. */
    public Ability ability() {
        return ability;
    }

    /** English name, e.g. "Sleight of Hand". UI code should prefer translation keys. */
    public String displayName() {
        return displayName;
    }
}
