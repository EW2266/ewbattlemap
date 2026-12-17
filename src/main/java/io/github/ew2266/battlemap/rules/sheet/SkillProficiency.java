package io.github.ew2266.battlemap.rules.sheet;

/**
 * How proficient a character is in a skill. Expertise doubles the Proficiency Bonus for that skill
 * and only exists on top of proficiency, so it is a separate level rather than a flag.
 */
public enum SkillProficiency {
    NONE(0), PROFICIENT(1), EXPERTISE(2);

    private final int multiplier;

    SkillProficiency(int multiplier) {
        this.multiplier = multiplier;
    }

    /** How many times the Proficiency Bonus is added (0, 1 or 2). */
    public int multiplier() {
        return multiplier;
    }
}
