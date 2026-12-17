package io.github.ew2266.battlemap.rules.sheet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.junit.jupiter.api.Test;

class StatBlockTest {

    private static StatBlock boss() {
        return StatBlock.builder()
            .armorClass(17).maxHitPoints(150).speedFeet(40)
            .abilities(AbilityScores.of(21, 9, 15, 18, 15, 18))
            .challengeRating(10)
            .saveProficiency(Ability.CON, Ability.INT)
            .damageModifiers(new DamageModifiers(Set.of("cold"), Set.of(), Set.of("poison")))
            .attacksPerAction(3)
            .legendaryActionsPerRound(3)
            .legendaryResistancesPerDay(3)
            .build();
    }

    @Test
    void derivedValues() {
        StatBlock b = boss();
        assertEquals(4, b.proficiencyBonus());
        assertEquals(8, b.speedBlocks());
        assertEquals(-1, b.initiativeBonus());
        assertEquals(6, b.savingThrowBonus(Ability.CON));
        assertEquals(5, b.savingThrowBonus(Ability.STR));
        assertEquals(3, b.attacksPerAction());
    }

    @Test
    void initiativeOverride() {
        StatBlock b = StatBlock.builder().maxHitPoints(5).initiativeBonus(7).build();
        assertEquals(7, b.initiativeBonus());
    }

    @Test
    void builderValidation() {
        assertThrows(IllegalStateException.class, () -> StatBlock.builder().build());
        assertThrows(IllegalArgumentException.class, () -> StatBlock.builder().maxHitPoints(0).build());
        assertThrows(IllegalArgumentException.class, () -> StatBlock.builder().maxHitPoints(5).attacksPerAction(0).build());
        assertThrows(IllegalArgumentException.class, () -> StatBlock.builder().maxHitPoints(5).legendaryActionsPerRound(-1).build());
        assertThrows(IllegalArgumentException.class, () -> StatBlock.builder().maxHitPoints(5).armorClass(-1).build());
    }

    @Test
    void damageModifiersAndTemporaryHitPoints() {
        StatBlock b = boss();
        b.grantTemporaryHitPoints(5);
        DamageResult r = b.applyDamage(21, "cold");
        assertEquals(10, r.adjustedAmount());
        assertEquals(5, r.absorbedByTemporary());
        assertEquals(145, b.currentHitPoints());
        assertEquals(0, b.applyDamage(99, "poison").adjustedAmount());
    }

    @Test
    void diesAtZeroWithoutDeathSaves() {
        StatBlock m = StatBlock.builder().maxHitPoints(10).build();
        m.applyDamage(5, "slashing");
        assertTrue(m.isBloodied());
        DamageResult r = m.applyDamage(7, "slashing");
        assertTrue(r.droppedToZero());
        assertTrue(r.dead());
        assertFalse(r.instantDeath());
        assertEquals(0, m.currentHitPoints());
        assertTrue(m.isDead());
        assertFalse(m.isBloodied());
        assertEquals(0, m.heal(5));
        DamageResult again = m.applyDamage(3, "slashing");
        assertTrue(again.dead());
        assertFalse(again.droppedToZero());
    }

    @Test
    void healCapsAtMax() {
        StatBlock m = StatBlock.builder().maxHitPoints(10).build();
        m.applyDamage(4, "fire");
        assertEquals(4, m.heal(9));
        assertEquals(10, m.currentHitPoints());
    }

    @Test
    void legendaryActions() {
        StatBlock b = boss();
        assertEquals(3, b.legendaryActionsRemaining());
        b.spendLegendaryAction();
        b.spendLegendaryActions(2);
        assertEquals(0, b.legendaryActionsRemaining());
        assertFalse(b.canSpendLegendaryActions(1));
        assertThrows(IllegalStateException.class, b::spendLegendaryAction);
        b.resetLegendaryActions();
        assertEquals(3, b.legendaryActionsRemaining());
        assertThrows(IllegalStateException.class, () -> b.spendLegendaryActions(4));
        assertThrows(IllegalArgumentException.class, () -> b.spendLegendaryActions(0));
        assertEquals(3, b.legendaryActionsRemaining());
    }

    @Test
    void legendaryResistance() {
        StatBlock b = boss();
        b.useLegendaryResistance();
        b.useLegendaryResistance();
        b.useLegendaryResistance();
        assertEquals(0, b.legendaryResistancesRemaining());
        assertThrows(IllegalStateException.class, b::useLegendaryResistance);
        b.resetLegendaryActions();
        assertEquals(0, b.legendaryResistancesRemaining()); // separate per-day counter
        b.resetLegendaryResistances();
        assertEquals(3, b.legendaryResistancesRemaining());
    }

    @Test
    void ordinaryMobHasNoLegendaryUses() {
        StatBlock m = StatBlock.builder().maxHitPoints(10).build();
        assertEquals(0, m.legendaryActionsRemaining());
        assertThrows(IllegalStateException.class, m::spendLegendaryAction);
        assertThrows(IllegalStateException.class, m::useLegendaryResistance);
    }

    @Test
    void deadBossCannotUseLegendaryActions() {
        StatBlock b = boss();
        b.applyDamage(500, "slashing");
        assertThrows(IllegalStateException.class, b::spendLegendaryAction);
        assertThrows(IllegalStateException.class, b::useLegendaryResistance);
    }

    // ---- level ----

    @Test
    void levelDefaultsToOneAndIsValidated() {
        assertEquals(1, StatBlock.builder().maxHitPoints(20).build().level());
        assertEquals(30, StatBlock.builder().maxHitPoints(20).level(30).build().level());
        assertThrows(IllegalArgumentException.class, () -> StatBlock.builder().maxHitPoints(20).level(0).build());
        assertThrows(IllegalArgumentException.class, () -> StatBlock.builder().maxHitPoints(20).level(31).build());
        // level does not drive PB
        assertEquals(2, StatBlock.builder().maxHitPoints(20).level(25).build().proficiencyBonus());
    }

    // ---- skills and passive perception ----

    @Test
    void passivePerceptionDefaultsToTenPlusWisdom() {
        StatBlock m = StatBlock.builder().maxHitPoints(20).abilities(AbilityScores.of(10, 10, 10, 10, 6, 10)).build();
        assertEquals(-2, m.skillBonus(Skill.PERCEPTION));
        assertEquals(8, m.passivePerception());
        assertEquals(10, StatBlock.builder().maxHitPoints(20).build().passivePerception());
    }

    @Test
    void passivePerceptionWithProficiency() {
        StatBlock m = StatBlock.builder().maxHitPoints(20)
            .abilities(AbilityScores.of(10, 10, 10, 10, 15, 10)) // WIS +2
            .skillProficiency(Skill.PERCEPTION).build();          // PB +2
        assertEquals(4, m.skillBonus(Skill.PERCEPTION));
        assertEquals(14, m.passivePerception());                 // SRD example: 10 + 2 + 2
        assertEquals(2, m.skillBonus(Skill.INSIGHT));            // not proficient: WIS mod only
    }

    @Test
    void printedSkillBonusWinsAndFallsBackToModifier() {
        StatBlock m = StatBlock.builder().maxHitPoints(20)
            .abilities(AbilityScores.of(10, 14, 10, 10, 12, 10))
            .skillProficiency(Skill.PERCEPTION)
            .skillBonus(Skill.PERCEPTION, 5).skillBonus(Skill.STEALTH, 6).build();
        assertEquals(5, m.skillBonus(Skill.PERCEPTION));
        assertEquals(6, m.skillBonus(Skill.STEALTH));
        assertEquals(2, m.skillBonus(Skill.ACROBATICS)); // DEX +2
        assertEquals(15, m.passivePerception());
    }

    @Test
    void passivePerceptionOverride() {
        StatBlock m = StatBlock.builder().maxHitPoints(20).skillBonus(Skill.PERCEPTION, 5).passivePerception(12).build();
        assertEquals(12, m.passivePerception());
        assertEquals(5, m.skillBonus(Skill.PERCEPTION));
        assertThrows(IllegalArgumentException.class,
            () -> StatBlock.builder().maxHitPoints(20).passivePerception(-1).build());
    }

    // ---- setters ----

    @Test
    void armorClassAndSpeedSetters() {
        StatBlock b = boss();
        b.setArmorClass(19);
        b.setSpeedFeet(25);
        assertEquals(19, b.armorClass());
        assertEquals(25, b.speedFeet());
        assertEquals(5, b.speedBlocks());
        assertThrows(IllegalArgumentException.class, () -> b.setArmorClass(-1));
        assertThrows(IllegalArgumentException.class, () -> b.setSpeedFeet(-5));
        assertEquals(19, b.armorClass());
        assertEquals(25, b.speedFeet());
    }

    @Test
    void maxHitPointsSetterClampsOrKeepsCurrent() {
        StatBlock b = StatBlock.builder().maxHitPoints(100).build();
        b.applyDamage(30, "slashing"); // 70/100
        b.setMaxHitPoints(150);
        assertEquals(150, b.maxHitPoints());
        assertEquals(70, b.currentHitPoints());
        b.setMaxHitPoints(50);
        assertEquals(50, b.currentHitPoints());
        assertThrows(IllegalArgumentException.class, () -> b.setMaxHitPoints(0));
        assertEquals(50, b.maxHitPoints());
    }

    @Test
    void raisingMaxKeepsDeadMobDead() {
        StatBlock m = StatBlock.builder().maxHitPoints(10).build();
        m.applyDamage(10, "fire");
        m.setMaxHitPoints(40);
        assertTrue(m.isDead());
        assertEquals(0, m.currentHitPoints());
    }

    // ---- snapshot / restore ----

    @Test
    void snapshotRoundTrip() {
        StatBlock b = boss();
        b.applyDamage(40, "slashing");
        b.grantTemporaryHitPoints(7);
        b.spendLegendaryActions(2);
        b.useLegendaryResistance();
        b.setArmorClass(18);
        b.setSpeedFeet(30);
        StatBlock.State s = b.snapshot();
        assertEquals(new StatBlock.State(1, 18, 30, 150, 110, 7, 1, 2), s);

        StatBlock other = boss();
        other.restore(s);
        assertEquals(s, other.snapshot());
        assertEquals(110, other.currentHitPoints());
        assertEquals(7, other.temporaryHitPoints());
        assertEquals(1, other.legendaryActionsRemaining());
        assertEquals(2, other.legendaryResistancesRemaining());
        assertEquals(18, other.armorClass());

        b.applyDamage(500, "slashing");
        assertTrue(b.isDead());
        b.restore(s); // rewind
        assertFalse(b.isDead());
        assertEquals(110, b.currentHitPoints());
    }

    @Test
    void snapshotRoundTripDeadAndLevel() {
        StatBlock m = StatBlock.builder().maxHitPoints(10).level(4).build();
        m.applyDamage(15, "fire");
        m.grantTemporaryHitPoints(3);
        StatBlock.State s = m.snapshot();
        assertEquals(4, s.level());
        StatBlock fresh = StatBlock.builder().maxHitPoints(10).build();
        fresh.restore(s);
        assertTrue(fresh.isDead());
        assertEquals(4, fresh.level());
        assertEquals(s, fresh.snapshot());
    }

    @Test
    void stateRejectsInvalidValues() {
        assertThrows(IllegalArgumentException.class, () -> new StatBlock.State(0, 10, 30, 10, 10, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new StatBlock.State(31, 10, 30, 10, 10, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new StatBlock.State(1, -1, 30, 10, 10, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new StatBlock.State(1, 10, -5, 10, 10, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new StatBlock.State(1, 10, 30, 0, 0, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new StatBlock.State(1, 10, 30, 10, 11, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new StatBlock.State(1, 10, 30, 10, -1, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new StatBlock.State(1, 10, 30, 10, 10, -1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new StatBlock.State(1, 10, 30, 10, 10, 0, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> new StatBlock.State(1, 10, 30, 10, 10, 0, 0, -1));
    }

    @Test
    void restoreRejectsLegendaryCountersAboveMaxAndChangesNothing() {
        StatBlock b = boss();
        b.applyDamage(20, "slashing");
        StatBlock.State before = b.snapshot();
        assertThrows(IllegalArgumentException.class, () -> b.restore(new StatBlock.State(1, 10, 30, 50, 50, 0, 4, 0)));
        assertThrows(IllegalArgumentException.class, () -> b.restore(new StatBlock.State(1, 10, 30, 50, 50, 0, 0, 4)));
        assertEquals(before, b.snapshot());
        StatBlock mob = StatBlock.builder().maxHitPoints(10).build();
        assertThrows(IllegalArgumentException.class, () -> mob.restore(new StatBlock.State(1, 10, 30, 10, 10, 0, 1, 0)));
        assertThrows(NullPointerException.class, () -> mob.restore(null));
    }
}
