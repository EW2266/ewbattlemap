package io.github.ew2266.battlemap.rules.sheet;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Stat block for mobs and bosses (SRD 5.2.1 "Monsters", "Parts of a Stat Block"): AC, HP, Speed,
 * ability scores, Proficiency Bonus, initiative, damage modifiers, Multiattack count and the boss
 * counters for Legendary Actions and Legendary Resistance. A stat block at 0 HP is dead; there are
 * no death saving throws. Mutable; not thread-safe. Create with {@link #builder()}.
 * <p>
 * <b>Level and HP:</b> mobs have a level (1-{@value #MAX_LEVEL}, default 1). At level 1 the max HP is the
 * entity's vanilla {@code max_health} (one HP number, 1:1): the server layer passes it in as
 * {@link Builder#maxHitPoints(int)}, not the SRD stat block's HP. Per-level HP growth is designed later;
 * for now the level is stored but changes nothing else (PB still comes from the builder or CR).
 */
public final class StatBlock {
    /** Highest mob level. */
    public static final int MAX_LEVEL = 30;

    private int level;
    private int armorClass;
    private int speedFeet;
    private final AbilityScores abilities;
    private final int proficiencyBonus;
    private final Integer initiativeOverride;
    private final Set<Ability> saveProficiencies;
    private final Map<Skill, Integer> skillBonuses;
    private final Set<Skill> skillProficiencies;
    private final Integer passivePerceptionOverride;
    private final DamageModifiers damageModifiers;
    private final int attacksPerAction;
    private final int legendaryActionsPerRound;
    private final int legendaryResistancesPerDay;
    private final HitPoints hp;

    private int legendaryActionsRemaining;
    private int legendaryResistancesRemaining;

    private StatBlock(Builder b) {
        this.level = requireLevel(b.level);
        this.armorClass = CharacterSheet.requireArmorClass(b.armorClass);
        this.speedFeet = CharacterSheet.requireSpeed(b.speedFeet);
        this.abilities = Objects.requireNonNull(b.abilities, "abilities");
        if (b.proficiencyBonus < 0) {
            throw new IllegalArgumentException("proficiency bonus must be >= 0, got " + b.proficiencyBonus);
        }
        this.proficiencyBonus = b.proficiencyBonus;
        this.initiativeOverride = b.initiativeOverride;
        this.saveProficiencies = Set.copyOf(b.saveProficiencies);
        this.skillBonuses = Map.copyOf(b.skillBonuses);
        this.skillProficiencies = Set.copyOf(b.skillProficiencies);
        if (b.passivePerceptionOverride != null && b.passivePerceptionOverride < 0) {
            throw new IllegalArgumentException("passive perception must be >= 0, got " + b.passivePerceptionOverride);
        }
        this.passivePerceptionOverride = b.passivePerceptionOverride;
        this.damageModifiers = Objects.requireNonNull(b.damageModifiers, "damageModifiers");
        if (b.attacksPerAction < 1) {
            throw new IllegalArgumentException("attacks per Attack action must be >= 1, got " + b.attacksPerAction);
        }
        this.attacksPerAction = b.attacksPerAction;
        if (b.legendaryActionsPerRound < 0) {
            throw new IllegalArgumentException("legendary actions must be >= 0, got " + b.legendaryActionsPerRound);
        }
        this.legendaryActionsPerRound = b.legendaryActionsPerRound;
        if (b.legendaryResistancesPerDay < 0) {
            throw new IllegalArgumentException("legendary resistances must be >= 0, got " + b.legendaryResistancesPerDay);
        }
        this.legendaryResistancesPerDay = b.legendaryResistancesPerDay;
        if (b.maxHitPoints == null) {
            throw new IllegalStateException("maxHitPoints is required");
        }
        this.hp = new HitPoints(b.maxHitPoints);
        this.legendaryActionsRemaining = legendaryActionsPerRound;
        this.legendaryResistancesRemaining = legendaryResistancesPerDay;
    }

    public static Builder builder() {
        return new Builder();
    }

    // ---- core values ----

    /** Mob level, 1-{@value #MAX_LEVEL}. See the class comment for how it relates to HP. */
    public int level() {
        return level;
    }

    public int armorClass() {
        return armorClass;
    }

    /** Changes AC (buffs, boss phases). Must be >= 0. */
    public void setArmorClass(int armorClass) {
        this.armorClass = CharacterSheet.requireArmorClass(armorClass);
    }

    public int speedFeet() {
        return speedFeet;
    }

    /** Changes Speed in feet (buffs, boss phases). Must be >= 0. */
    public void setSpeedFeet(int speedFeet) {
        this.speedFeet = CharacterSheet.requireSpeed(speedFeet);
    }

    /** Speed in blocks (feet / 5, rounded down). */
    public int speedBlocks() {
        return speedFeet / CharacterSheet.FEET_PER_BLOCK;
    }

    public AbilityScores abilities() {
        return abilities;
    }

    public int abilityModifier(Ability ability) {
        return abilities.modifier(ability);
    }

    public int proficiencyBonus() {
        return proficiencyBonus;
    }

    /** Initiative bonus: the override if one was set, else the Dexterity modifier. */
    public int initiativeBonus() {
        return initiativeOverride != null ? initiativeOverride : abilityModifier(Ability.DEX);
    }

    public boolean isSaveProficient(Ability ability) {
        return saveProficiencies.contains(Objects.requireNonNull(ability, "ability"));
    }

    /** Saving throw bonus: ability modifier, plus PB if proficient in that save. */
    public int savingThrowBonus(Ability ability) {
        return abilityModifier(ability) + (isSaveProficient(ability) ? proficiencyBonus : 0);
    }

    /**
     * Skill check bonus: the printed bonus from the stat block's Skills line if it has one for this
     * skill (it already includes PB or doubled PB), else the governing ability modifier plus PB if
     * marked proficient with {@link Builder#skillProficiency(Skill...)}.
     */
    public int skillBonus(Skill skill) {
        Integer printed = skillBonuses.get(Objects.requireNonNull(skill, "skill"));
        if (printed != null) return printed;
        return abilityModifier(skill.ability()) + (skillProficiencies.contains(skill) ? proficiencyBonus : 0);
    }

    /**
     * Passive Perception: the explicit value from data if one was set, else 10 + the Wisdom
     * (Perception) check bonus, i.e. 10 + {@link #skillBonus(Skill) skillBonus(PERCEPTION)}
     * (SRD 5.2.1 "Rules Definitions", Passive Perception, srd-5.2.1.txt line 33957). Advantage/Disadvantage (+/-5) is applied by the caller.
     */
    public int passivePerception() {
        return passivePerceptionOverride != null ? passivePerceptionOverride : 10 + skillBonus(Skill.PERCEPTION);
    }

    public DamageModifiers damageModifiers() {
        return damageModifiers;
    }

    /** Attacks made as one Attack action (Multiattack); 1 for an ordinary mob. */
    public int attacksPerAction() {
        return attacksPerAction;
    }

    // ---- hit points ----

    public int maxHitPoints() {
        return hp.max();
    }

    /**
     * Changes max HP (buffs, boss phases). Lowering it clamps current HP to the new max; raising it
     * keeps current HP (no free healing). A dead stat block stays at 0 HP. Must be >= 1.
     */
    public void setMaxHitPoints(int max) {
        hp.setMax(max);
    }

    public int currentHitPoints() {
        return hp.current();
    }

    public int temporaryHitPoints() {
        return hp.temporary();
    }

    /** Grants temporary HP; they don't stack, the higher pool is kept. */
    public void grantTemporaryHitPoints(int amount) {
        hp.grantTemporary(amount);
    }

    public boolean isBloodied() {
        return hp.isBloodied();
    }

    /** Mobs die at 0 HP. */
    public boolean isDead() {
        return hp.isZero();
    }

    /**
     * Deals damage: Immunity/Resistance/Vulnerability first, then temporary HP, then current HP
     * (floored at 0). Reaching 0 HP kills. Damage to a dead stat block has no effect.
     */
    public DamageResult applyDamage(int amount, String damageType) {
        int adjusted = damageModifiers.adjust(amount, damageType);
        if (isDead()) {
            return new DamageResult(amount, 0, 0, 0, false, false, 0, true);
        }
        HitPoints.Loss loss = hp.take(adjusted);
        return new DamageResult(amount, adjusted, loss.absorbedByTemporary(), loss.hitPointsLost(),
            loss.droppedToZero(), false, 0, isDead());
    }

    /** Heals up to max HP. The dead can't be healed (returns 0). Returns the HP restored. */
    public int heal(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("healing must be >= 0, got " + amount);
        }
        return isDead() ? 0 : hp.heal(amount);
    }

    // ---- legendary actions ----

    public int legendaryActionsPerRound() {
        return legendaryActionsPerRound;
    }

    public int legendaryActionsRemaining() {
        return legendaryActionsRemaining;
    }

    public boolean canSpendLegendaryActions(int cost) {
        return cost >= 1 && !isDead() && legendaryActionsRemaining >= cost;
    }

    /** Spends one Legendary Action use. */
    public void spendLegendaryAction() {
        spendLegendaryActions(1);
    }

    /**
     * Spends Legendary Action uses (cost is 1 in SRD 5.2.1; higher costs allowed for custom bosses).
     *
     * @throws IllegalStateException if too few uses remain or the creature is dead
     */
    public void spendLegendaryActions(int cost) {
        if (cost < 1) {
            throw new IllegalArgumentException("cost must be >= 1, got " + cost);
        }
        if (!canSpendLegendaryActions(cost)) {
            throw new IllegalStateException("cannot spend " + cost + " legendary action(s): "
                + legendaryActionsRemaining + " remaining" + (isDead() ? ", creature is dead" : ""));
        }
        legendaryActionsRemaining -= cost;
    }

    /** Restores all Legendary Action uses. Call at the start of this creature's own turn. */
    public void resetLegendaryActions() {
        legendaryActionsRemaining = legendaryActionsPerRound;
    }

    // ---- legendary resistance ----

    public int legendaryResistancesPerDay() {
        return legendaryResistancesPerDay;
    }

    public int legendaryResistancesRemaining() {
        return legendaryResistancesRemaining;
    }

    /**
     * Spends one Legendary Resistance use to turn a failed saving throw into a success.
     *
     * @throws IllegalStateException if none remain or the creature is dead
     */
    public void useLegendaryResistance() {
        if (isDead() || legendaryResistancesRemaining < 1) {
            throw new IllegalStateException("no legendary resistance available: "
                + legendaryResistancesRemaining + " remaining" + (isDead() ? ", creature is dead" : ""));
        }
        legendaryResistancesRemaining--;
    }

    /** Restores all Legendary Resistance uses (per day; the engine decides when a "day" ends). */
    public void resetLegendaryResistances() {
        legendaryResistancesRemaining = legendaryResistancesPerDay;
    }

    // ---- snapshot / restore ----

    /** Captures everything that can change on this stat block, for persistence or undo. */
    public State snapshot() {
        return new State(level, armorClass, speedFeet, hp.max(), hp.current(), hp.temporary(),
            legendaryActionsRemaining, legendaryResistancesRemaining);
    }

    /**
     * Replaces this stat block's mutable values with a snapshot. All checks run before anything changes:
     * the remaining legendary uses must not exceed this stat block's per-round / per-day counts.
     *
     * @throws IllegalArgumentException if the snapshot does not fit this stat block (nothing is changed)
     */
    public void restore(State state) {
        Objects.requireNonNull(state, "state");
        if (state.legendaryActionsRemaining() > legendaryActionsPerRound) {
            throw new IllegalArgumentException("legendary actions remaining " + state.legendaryActionsRemaining()
                + " exceeds per-round count " + legendaryActionsPerRound);
        }
        if (state.legendaryResistancesRemaining() > legendaryResistancesPerDay) {
            throw new IllegalArgumentException("legendary resistances remaining " + state.legendaryResistancesRemaining()
                + " exceeds per-day count " + legendaryResistancesPerDay);
        }
        hp.restore(state.maxHitPoints(), state.currentHitPoints(), state.temporaryHitPoints());
        this.level = state.level();
        this.armorClass = state.armorClass();
        this.speedFeet = state.speedFeet();
        this.legendaryActionsRemaining = state.legendaryActionsRemaining();
        this.legendaryResistancesRemaining = state.legendaryResistancesRemaining();
    }

    /**
     * Immutable snapshot of a {@link StatBlock}'s mutable values. Dead is not stored: a stat block is
     * dead exactly when current HP is 0. The constructor checks ranges; {@link StatBlock#restore} also
     * checks the legendary counters against the target stat block.
     */
    public record State(int level, int armorClass, int speedFeet, int maxHitPoints, int currentHitPoints,
                        int temporaryHitPoints, int legendaryActionsRemaining, int legendaryResistancesRemaining) {
        public State {
            requireLevel(level);
            CharacterSheet.requireArmorClass(armorClass);
            CharacterSheet.requireSpeed(speedFeet);
            HitPoints.validate(maxHitPoints, currentHitPoints, temporaryHitPoints);
            if (legendaryActionsRemaining < 0 || legendaryResistancesRemaining < 0) {
                throw new IllegalArgumentException("legendary counters must be >= 0, got "
                    + legendaryActionsRemaining + "/" + legendaryResistancesRemaining);
            }
        }
    }

    private static int requireLevel(int level) {
        if (level < 1 || level > MAX_LEVEL) {
            throw new IllegalArgumentException("level must be 1-" + MAX_LEVEL + ", got " + level);
        }
        return level;
    }

    /** Builder for {@link StatBlock}. Only {@link #maxHitPoints(int)} is required. */
    public static final class Builder {
        private int level = 1;
        private int armorClass = 10;
        private int speedFeet = CharacterSheet.DEFAULT_SPEED_FEET;
        private Integer maxHitPoints;
        private AbilityScores abilities = AbilityScores.AVERAGE;
        private int proficiencyBonus = 2;
        private Integer initiativeOverride;
        private final Set<Ability> saveProficiencies = EnumSet.noneOf(Ability.class);
        private final Map<Skill, Integer> skillBonuses = new EnumMap<>(Skill.class);
        private final Set<Skill> skillProficiencies = EnumSet.noneOf(Skill.class);
        private Integer passivePerceptionOverride;
        private DamageModifiers damageModifiers = DamageModifiers.NONE;
        private int attacksPerAction = 1;
        private int legendaryActionsPerRound;
        private int legendaryResistancesPerDay;

        private Builder() {
        }

        /** Mob level, 1-{@value StatBlock#MAX_LEVEL} (default 1). */
        public Builder level(int level) {
            this.level = level;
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

        public Builder abilities(AbilityScores abilities) {
            this.abilities = abilities;
            return this;
        }

        /** Sets PB directly (default +2). */
        public Builder proficiencyBonus(int proficiencyBonus) {
            this.proficiencyBonus = proficiencyBonus;
            return this;
        }

        /** Sets PB from a challenge rating, see {@link ProficiencyBonus#forChallengeRating(double)}. */
        public Builder challengeRating(double challengeRating) {
            this.proficiencyBonus = ProficiencyBonus.forChallengeRating(challengeRating);
            return this;
        }

        /** Fixed initiative bonus instead of the Dexterity modifier. */
        public Builder initiativeBonus(int initiativeBonus) {
            this.initiativeOverride = initiativeBonus;
            return this;
        }

        public Builder saveProficiency(Ability... abilitiesToAdd) {
            for (Ability a : abilitiesToAdd) saveProficiencies.add(Objects.requireNonNull(a, "ability"));
            return this;
        }

        /**
         * Printed total bonus from the stat block's Skills line, e.g. {@code skillBonus(PERCEPTION, 5)}
         * for "Perception +5" (already includes PB). Skills without one use the ability modifier.
         */
        public Builder skillBonus(Skill skill, int bonus) {
            skillBonuses.put(Objects.requireNonNull(skill, "skill"), bonus);
            return this;
        }

        /** Proficiency in skills without a printed bonus: ability modifier + PB. A printed bonus wins. */
        public Builder skillProficiency(Skill... skillsToAdd) {
            for (Skill s : skillsToAdd) skillProficiencies.add(Objects.requireNonNull(s, "skill"));
            return this;
        }

        /** Printed Passive Perception from the Senses line; overrides the computed value. Must be >= 0. */
        public Builder passivePerception(int passivePerception) {
            this.passivePerceptionOverride = passivePerception;
            return this;
        }

        public Builder damageModifiers(DamageModifiers damageModifiers) {
            this.damageModifiers = damageModifiers;
            return this;
        }

        public Builder attacksPerAction(int attacksPerAction) {
            this.attacksPerAction = attacksPerAction;
            return this;
        }

        public Builder legendaryActionsPerRound(int count) {
            this.legendaryActionsPerRound = count;
            return this;
        }

        public Builder legendaryResistancesPerDay(int count) {
            this.legendaryResistancesPerDay = count;
            return this;
        }

        public StatBlock build() {
            return new StatBlock(this);
        }
    }
}
