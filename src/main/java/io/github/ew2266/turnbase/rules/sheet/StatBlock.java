package io.github.ew2266.turnbase.rules.sheet;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * Stat block for mobs and bosses (SRD 5.2.1 "Monsters", "Parts of a Stat Block"): AC, HP, Speed,
 * ability scores, Proficiency Bonus, initiative, damage modifiers, Multiattack count and the boss
 * counters for Legendary Actions and Legendary Resistance. A stat block at 0 HP is dead; there are
 * no death saving throws. Mutable; not thread-safe. Create with {@link #builder()}.
 */
public final class StatBlock {
    private final int armorClass;
    private final int speedFeet;
    private final AbilityScores abilities;
    private final int proficiencyBonus;
    private final Integer initiativeOverride;
    private final Set<Ability> saveProficiencies;
    private final DamageModifiers damageModifiers;
    private final int attacksPerAction;
    private final int legendaryActionsPerRound;
    private final int legendaryResistancesPerDay;
    private final HitPoints hp;

    private int legendaryActionsRemaining;
    private int legendaryResistancesRemaining;

    private StatBlock(Builder b) {
        this.armorClass = CharacterSheet.requireArmorClass(b.armorClass);
        this.speedFeet = CharacterSheet.requireSpeed(b.speedFeet);
        this.abilities = Objects.requireNonNull(b.abilities, "abilities");
        if (b.proficiencyBonus < 0) {
            throw new IllegalArgumentException("proficiency bonus must be >= 0, got " + b.proficiencyBonus);
        }
        this.proficiencyBonus = b.proficiencyBonus;
        this.initiativeOverride = b.initiativeOverride;
        this.saveProficiencies = Set.copyOf(b.saveProficiencies);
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

    // ---- static values ----

    public int armorClass() {
        return armorClass;
    }

    public int speedFeet() {
        return speedFeet;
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

    /** Builder for {@link StatBlock}. Only {@link #maxHitPoints(int)} is required. */
    public static final class Builder {
        private int armorClass = 10;
        private int speedFeet = CharacterSheet.DEFAULT_SPEED_FEET;
        private Integer maxHitPoints;
        private AbilityScores abilities = AbilityScores.AVERAGE;
        private int proficiencyBonus = 2;
        private Integer initiativeOverride;
        private final Set<Ability> saveProficiencies = EnumSet.noneOf(Ability.class);
        private DamageModifiers damageModifiers = DamageModifiers.NONE;
        private int attacksPerAction = 1;
        private int legendaryActionsPerRound;
        private int legendaryResistancesPerDay;

        private Builder() {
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
