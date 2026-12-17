package io.github.ew2266.battlemap.rules.sheet;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Player character sheet: level, ability scores, proficiencies, HP, Armor Class and Speed, with the
 * derived bonuses and the 0 HP / death saving throw rules (SRD 5.2.1 "Damage and Healing").
 * Mutable; not thread-safe. Create with {@link #builder()}.
 */
public final class CharacterSheet {
    /** Speed used when the builder is not given one. */
    public static final int DEFAULT_SPEED_FEET = 30;
    /** Feet per block: one block is one 5 ft square. */
    public static final int FEET_PER_BLOCK = 5;
    /** Successes or failures needed to end a run of death saving throws. */
    public static final int DEATH_SAVES_NEEDED = 3;

    private int level;
    private AbilityScores abilities;
    private int armorClass;
    private int speedFeet;
    private DamageModifiers damageModifiers;
    private final EnumSet<Ability> saveProficiencies;
    private final EnumMap<Skill, SkillProficiency> skills;
    private final HitPoints hp;

    private LifeState lifeState;
    private int deathSaveSuccesses;
    private int deathSaveFailures;

    private CharacterSheet(Builder b) {
        this.level = requireLevel(b.level);
        this.abilities = Objects.requireNonNull(b.abilities, "abilities");
        this.armorClass = requireArmorClass(b.armorClass);
        this.speedFeet = requireSpeed(b.speedFeet);
        this.damageModifiers = Objects.requireNonNull(b.damageModifiers, "damageModifiers");
        this.saveProficiencies = EnumSet.noneOf(Ability.class);
        this.saveProficiencies.addAll(b.saveProficiencies);
        this.skills = new EnumMap<>(b.skills);
        if (b.maxHitPoints == null) {
            throw new IllegalStateException("maxHitPoints is required");
        }
        this.hp = new HitPoints(b.maxHitPoints);
        this.lifeState = LifeState.CONSCIOUS;
    }

    public static Builder builder() {
        return new Builder();
    }

    // ---- core values ----

    public int level() {
        return level;
    }

    public void setLevel(int level) {
        this.level = requireLevel(level);
    }

    public AbilityScores abilities() {
        return abilities;
    }

    public void setAbilities(AbilityScores abilities) {
        this.abilities = Objects.requireNonNull(abilities, "abilities");
    }

    public int armorClass() {
        return armorClass;
    }

    public void setArmorClass(int armorClass) {
        this.armorClass = requireArmorClass(armorClass);
    }

    public int speedFeet() {
        return speedFeet;
    }

    public void setSpeedFeet(int speedFeet) {
        this.speedFeet = requireSpeed(speedFeet);
    }

    /** Speed in blocks (feet / 5, rounded down). */
    public int speedBlocks() {
        return speedFeet / FEET_PER_BLOCK;
    }

    public DamageModifiers damageModifiers() {
        return damageModifiers;
    }

    public void setDamageModifiers(DamageModifiers damageModifiers) {
        this.damageModifiers = Objects.requireNonNull(damageModifiers, "damageModifiers");
    }

    // ---- proficiencies and derived bonuses ----

    public int proficiencyBonus() {
        return ProficiencyBonus.forLevel(level);
    }

    public int abilityModifier(Ability ability) {
        return abilities.modifier(ability);
    }

    public boolean isSaveProficient(Ability ability) {
        return saveProficiencies.contains(Objects.requireNonNull(ability, "ability"));
    }

    public void setSaveProficient(Ability ability, boolean proficient) {
        Objects.requireNonNull(ability, "ability");
        if (proficient) saveProficiencies.add(ability);
        else saveProficiencies.remove(ability);
    }

    public SkillProficiency skillProficiency(Skill skill) {
        return skills.getOrDefault(Objects.requireNonNull(skill, "skill"), SkillProficiency.NONE);
    }

    public void setSkillProficiency(Skill skill, SkillProficiency proficiency) {
        Objects.requireNonNull(skill, "skill");
        Objects.requireNonNull(proficiency, "proficiency");
        if (proficiency == SkillProficiency.NONE) skills.remove(skill);
        else skills.put(skill, proficiency);
    }

    /** Saving throw bonus: ability modifier, plus PB if proficient in that save. */
    public int savingThrowBonus(Ability ability) {
        return abilityModifier(ability) + (isSaveProficient(ability) ? proficiencyBonus() : 0);
    }

    /** Skill check bonus: governing ability modifier plus PB times 0, 1 or 2 (expertise). */
    public int skillBonus(Skill skill) {
        return abilityModifier(skill.ability()) + skillProficiency(skill).multiplier() * proficiencyBonus();
    }

    /** Passive Perception: 10 + Perception skill bonus. */
    public int passivePerception() {
        return 10 + skillBonus(Skill.PERCEPTION);
    }

    /** Initiative bonus: the Dexterity modifier. */
    public int initiativeBonus() {
        return abilityModifier(Ability.DEX);
    }

    // ---- hit points ----

    public int maxHitPoints() {
        return hp.max();
    }

    /** Changes max HP (e.g. on level up); current HP is lowered if above the new max. */
    public void setMaxHitPoints(int max) {
        hp.setMax(max);
    }

    public int currentHitPoints() {
        return hp.current();
    }

    public int temporaryHitPoints() {
        return hp.temporary();
    }

    /** Grants temporary HP; they don't stack, the higher pool is kept. Never wakes a character at 0 HP. */
    public void grantTemporaryHitPoints(int amount) {
        hp.grantTemporary(amount);
    }

    public void clearTemporaryHitPoints() {
        hp.clearTemporary();
    }

    /** Bloodied: current HP at most half of max and above 0. */
    public boolean isBloodied() {
        return hp.isBloodied();
    }

    // ---- life state ----

    public LifeState lifeState() {
        return lifeState;
    }

    public boolean isDead() {
        return lifeState == LifeState.DEAD;
    }

    /** At 0 HP and not dead (dying or stable): the character is Unconscious. */
    public boolean isUnconscious() {
        return lifeState == LifeState.DYING || lifeState == LifeState.STABLE;
    }

    public int deathSaveSuccesses() {
        return deathSaveSuccesses;
    }

    public int deathSaveFailures() {
        return deathSaveFailures;
    }

    /** Same as {@link #applyDamage(int, String, boolean)} with a non-critical hit. */
    public DamageResult applyDamage(int amount, String damageType) {
        return applyDamage(amount, damageType, false);
    }

    /**
     * Deals damage. Immunity/Resistance/Vulnerability apply first, then temporary HP, then current HP.
     * <ul>
     *   <li>Dropping to 0: if the damage left over after reaching 0 is at least max HP, the character
     *       dies outright; otherwise it is dying (death save counters reset). No failure is added.</li>
     *   <li>Already at 0: damage that reaches HP adds one death save failure (two if
     *       {@code critical}); if that damage is at least max HP the character dies outright. A Stable
     *       character hit this way starts dying again. Damage fully absorbed by temporary HP or
     *       immunity adds nothing.</li>
     *   <li>Dead: no effect; the result reports zero damage dealt and {@code dead = true}.</li>
     * </ul>
     *
     * @param amount     damage before modifiers, >= 0
     * @param damageType damage type id, e.g. "slashing"
     * @param critical   whether the damage came from a Critical Hit (matters only at 0 HP)
     */
    public DamageResult applyDamage(int amount, String damageType, boolean critical) {
        int adjusted = damageModifiers.adjust(amount, damageType);
        if (lifeState == LifeState.DEAD) {
            return new DamageResult(amount, 0, 0, 0, false, false, 0, true);
        }
        boolean wasAtZero = hp.isZero();
        HitPoints.Loss loss = hp.take(adjusted);
        boolean instantDeath = false;
        int failuresAdded = 0;
        if (!wasAtZero) {
            if (loss.droppedToZero()) {
                resetDeathSaves();
                if (loss.overflow() >= hp.max()) {
                    instantDeath = true;
                    lifeState = LifeState.DEAD;
                } else {
                    lifeState = LifeState.DYING;
                }
            }
        } else if (loss.reachedHitPoints() > 0) {
            if (lifeState == LifeState.STABLE) {
                resetDeathSaves();
                lifeState = LifeState.DYING;
            }
            if (loss.reachedHitPoints() >= hp.max()) {
                instantDeath = true;
                lifeState = LifeState.DEAD;
            } else {
                failuresAdded = critical ? 2 : 1;
                addFailures(failuresAdded);
            }
        }
        return new DamageResult(amount, adjusted, loss.absorbedByTemporary(), loss.hitPointsLost(),
            loss.droppedToZero(), instantDeath, failuresAdded, lifeState == LifeState.DEAD);
    }

    /**
     * Heals up to max HP. Any healing above 0 wakes a character at 0 HP and resets death saves.
     * The dead can't be healed (returns 0). Returns the HP actually restored.
     */
    public int heal(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("healing must be >= 0, got " + amount);
        }
        if (lifeState == LifeState.DEAD) {
            return 0;
        }
        int restored = hp.heal(amount);
        if (restored > 0 && lifeState != LifeState.CONSCIOUS) {
            lifeState = LifeState.CONSCIOUS;
            resetDeathSaves();
        }
        return restored;
    }

    /**
     * Rolls a death saving throw from a natural d20 value. Only legal while DYING.
     * 10 or more succeeds, below 10 fails, a natural 1 counts as two failures, a natural 20 restores
     * 1 HP. Three successes make the character Stable; three failures kill it.
     */
    public DeathSaveResult deathSave(int naturalD20) {
        if (naturalD20 < 1 || naturalD20 > 20) {
            throw new IllegalArgumentException("natural d20 must be 1-20, got " + naturalD20);
        }
        if (lifeState != LifeState.DYING) {
            throw new IllegalStateException("death saves are only rolled while dying, state is " + lifeState);
        }
        if (naturalD20 == 20) {
            heal(1);
            return new DeathSaveResult(DeathSaveResult.Outcome.REVIVED, 0, 0);
        }
        if (naturalD20 >= 10) {
            deathSaveSuccesses++;
            if (deathSaveSuccesses >= DEATH_SAVES_NEEDED) {
                stabilize();
                return new DeathSaveResult(DeathSaveResult.Outcome.STABILIZED, 0, 0);
            }
            return new DeathSaveResult(DeathSaveResult.Outcome.SUCCESS, deathSaveSuccesses, deathSaveFailures);
        }
        addFailures(naturalD20 == 1 ? 2 : 1);
        DeathSaveResult.Outcome outcome = lifeState == LifeState.DEAD
            ? DeathSaveResult.Outcome.DIED : DeathSaveResult.Outcome.FAILURE;
        return new DeathSaveResult(outcome, deathSaveSuccesses, deathSaveFailures);
    }

    /** Makes a dying character Stable (e.g. a successful Medicine check with Help). Resets counters. */
    public void stabilize() {
        if (lifeState != LifeState.DYING) {
            throw new IllegalStateException("only a dying character can be stabilized, state is " + lifeState);
        }
        lifeState = LifeState.STABLE;
        resetDeathSaves();
    }

    // ---- snapshot / restore ----

    /** Captures everything that can change on this sheet, for persistence or undo. */
    public State snapshot() {
        return new State(level, abilities, armorClass, speedFeet, damageModifiers, saveProficiencies, skills,
            hp.max(), hp.current(), hp.temporary(), lifeState, deathSaveSuccesses, deathSaveFailures);
    }

    /**
     * Replaces this sheet's mutable values with a snapshot. The {@link State} is already validated on
     * construction, so this either applies all of it or (on a null argument) nothing.
     */
    public void restore(State state) {
        Objects.requireNonNull(state, "state");
        hp.restore(state.maxHitPoints(), state.currentHitPoints(), state.temporaryHitPoints());
        this.level = state.level();
        this.abilities = state.abilities();
        this.armorClass = state.armorClass();
        this.speedFeet = state.speedFeet();
        this.damageModifiers = state.damageModifiers();
        this.saveProficiencies.clear();
        this.saveProficiencies.addAll(state.saveProficiencies());
        this.skills.clear();
        this.skills.putAll(state.skills());
        this.lifeState = state.lifeState();
        this.deathSaveSuccesses = state.deathSaveSuccesses();
        this.deathSaveFailures = state.deathSaveFailures();
    }

    /**
     * Immutable snapshot of a {@link CharacterSheet}'s mutable values. The constructor rejects
     * inconsistent combinations:
     * <ul>
     *   <li>CONSCIOUS needs current HP > 0 and both death save counters at 0;</li>
     *   <li>DYING, STABLE and DEAD need current HP 0;</li>
     *   <li>STABLE has both counters at 0;</li>
     *   <li>DYING has 0-2 successes and 0-2 failures (3 of either would have ended the run);</li>
     *   <li>DEAD has 0-2 successes and 0-3 failures (0 after massive damage, 3 after failed saves).</li>
     * </ul>
     * Temporary HP may be above 0 in any state. {@code skills} holds only PROFICIENT/EXPERTISE entries
     * (NONE entries are dropped).
     */
    public record State(int level, AbilityScores abilities, int armorClass, int speedFeet,
                        DamageModifiers damageModifiers, Set<Ability> saveProficiencies,
                        Map<Skill, SkillProficiency> skills, int maxHitPoints, int currentHitPoints,
                        int temporaryHitPoints, LifeState lifeState, int deathSaveSuccesses,
                        int deathSaveFailures) {
        public State {
            requireLevel(level);
            Objects.requireNonNull(abilities, "abilities");
            requireArmorClass(armorClass);
            requireSpeed(speedFeet);
            Objects.requireNonNull(damageModifiers, "damageModifiers");
            saveProficiencies = Set.copyOf(Objects.requireNonNull(saveProficiencies, "saveProficiencies"));
            Objects.requireNonNull(skills, "skills");
            EnumMap<Skill, SkillProficiency> copy = new EnumMap<>(Skill.class);
            skills.forEach((k, v) -> {
                Objects.requireNonNull(k, "skill");
                if (Objects.requireNonNull(v, "proficiency") != SkillProficiency.NONE) copy.put(k, v);
            });
            skills = Map.copyOf(copy);
            HitPoints.validate(maxHitPoints, currentHitPoints, temporaryHitPoints);
            Objects.requireNonNull(lifeState, "lifeState");
            if (deathSaveSuccesses < 0 || deathSaveFailures < 0) {
                throw new IllegalArgumentException("death save counters must be >= 0, got "
                    + deathSaveSuccesses + "/" + deathSaveFailures);
            }
            boolean atZero = currentHitPoints == 0;
            int maxSuccesses = DEATH_SAVES_NEEDED - 1;
            int maxFailures = DEATH_SAVES_NEEDED - 1;
            switch (lifeState) {
                case CONSCIOUS -> {
                    if (atZero) throw inconsistent(lifeState, "current HP must be > 0");
                    maxSuccesses = 0;
                    maxFailures = 0;
                }
                case STABLE -> {
                    if (!atZero) throw inconsistent(lifeState, "current HP must be 0");
                    maxSuccesses = 0;
                    maxFailures = 0;
                }
                case DYING -> {
                    if (!atZero) throw inconsistent(lifeState, "current HP must be 0");
                }
                case DEAD -> {
                    if (!atZero) throw inconsistent(lifeState, "current HP must be 0");
                    maxFailures = DEATH_SAVES_NEEDED;
                }
            }
            if (deathSaveSuccesses > maxSuccesses || deathSaveFailures > maxFailures) {
                throw inconsistent(lifeState, "death saves must be at most " + maxSuccesses + " successes / "
                    + maxFailures + " failures, got " + deathSaveSuccesses + "/" + deathSaveFailures);
            }
        }

        private static IllegalArgumentException inconsistent(LifeState state, String detail) {
            return new IllegalArgumentException("inconsistent " + state + " state: " + detail);
        }
    }

    private void addFailures(int count) {
        deathSaveFailures = Math.min(DEATH_SAVES_NEEDED, deathSaveFailures + count);
        if (deathSaveFailures >= DEATH_SAVES_NEEDED) {
            lifeState = LifeState.DEAD;
        }
    }

    private void resetDeathSaves() {
        deathSaveSuccesses = 0;
        deathSaveFailures = 0;
    }

    private static int requireLevel(int level) {
        if (level < 1 || level > 20) {
            throw new IllegalArgumentException("level must be 1-20, got " + level);
        }
        return level;
    }

    static int requireArmorClass(int ac) {
        if (ac < 0) {
            throw new IllegalArgumentException("armor class must be >= 0, got " + ac);
        }
        return ac;
    }

    static int requireSpeed(int feet) {
        if (feet < 0) {
            throw new IllegalArgumentException("speed must be >= 0 feet, got " + feet);
        }
        return feet;
    }

    /** Builder for {@link CharacterSheet}. Only {@link #maxHitPoints(int)} is required. */
    public static final class Builder {
        private int level = 1;
        private AbilityScores abilities = AbilityScores.AVERAGE;
        private int armorClass = 10;
        private int speedFeet = DEFAULT_SPEED_FEET;
        private Integer maxHitPoints;
        private DamageModifiers damageModifiers = DamageModifiers.NONE;
        private final Set<Ability> saveProficiencies = EnumSet.noneOf(Ability.class);
        private final Map<Skill, SkillProficiency> skills = new EnumMap<>(Skill.class);

        private Builder() {
        }

        public Builder level(int level) {
            this.level = level;
            return this;
        }

        public Builder abilities(AbilityScores abilities) {
            this.abilities = abilities;
            return this;
        }

        public Builder armorClass(int armorClass) {
            this.armorClass = armorClass;
            return this;
        }

        public Builder speedFeet(int speedFeet) {
            this.speedFeet = speedFeet;
            return this;
        }

        public Builder maxHitPoints(int maxHitPoints) {
            this.maxHitPoints = maxHitPoints;
            return this;
        }

        public Builder damageModifiers(DamageModifiers damageModifiers) {
            this.damageModifiers = damageModifiers;
            return this;
        }

        public Builder saveProficiency(Ability... abilities) {
            for (Ability a : abilities) saveProficiencies.add(Objects.requireNonNull(a, "ability"));
            return this;
        }

        public Builder skillProficiency(Skill... skillsToAdd) {
            for (Skill s : skillsToAdd) {
                skills.putIfAbsent(Objects.requireNonNull(s, "skill"), SkillProficiency.PROFICIENT);
            }
            return this;
        }

        /** Expertise in a skill (implies proficiency in it). */
        public Builder expertise(Skill... skillsToAdd) {
            for (Skill s : skillsToAdd) skills.put(Objects.requireNonNull(s, "skill"), SkillProficiency.EXPERTISE);
            return this;
        }

        public CharacterSheet build() {
            return new CharacterSheet(this);
        }
    }
}
