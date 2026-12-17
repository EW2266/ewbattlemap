package io.github.ew2266.battlemap.rules.sheet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.junit.jupiter.api.Test;

class CharacterSheetTest {

    private static CharacterSheet sheet(int maxHp) {
        return CharacterSheet.builder().maxHitPoints(maxHp).build();
    }

    // ---- derived values ----

    @Test
    void defaults() {
        CharacterSheet s = sheet(10);
        assertEquals(1, s.level());
        assertEquals(30, s.speedFeet());
        assertEquals(6, s.speedBlocks());
        assertEquals(10, s.currentHitPoints());
        assertEquals(LifeState.CONSCIOUS, s.lifeState());
        assertThrows(IllegalStateException.class, () -> CharacterSheet.builder().build());
    }

    @Test
    void speedBlocksRoundsDown() {
        CharacterSheet s = sheet(10);
        s.setSpeedFeet(25);
        assertEquals(5, s.speedBlocks());
        assertThrows(IllegalArgumentException.class, () -> s.setSpeedFeet(-5));
    }

    @Test
    void savesAndSkillsWithProficiencyAndExpertise() {
        CharacterSheet s = CharacterSheet.builder()
            .level(5) // PB +3
            .abilities(AbilityScores.of(16, 14, 12, 8, 13, 10))
            .maxHitPoints(40)
            .saveProficiency(Ability.STR, Ability.CON)
            .skillProficiency(Skill.ATHLETICS, Skill.PERCEPTION)
            .expertise(Skill.STEALTH)
            .build();
        assertEquals(3, s.proficiencyBonus());
        assertEquals(6, s.savingThrowBonus(Ability.STR));  // +3 mod +3 PB
        assertEquals(2, s.savingThrowBonus(Ability.DEX));  // not proficient
        assertEquals(4, s.savingThrowBonus(Ability.CON));
        assertEquals(6, s.skillBonus(Skill.ATHLETICS));
        assertEquals(8, s.skillBonus(Skill.STEALTH));      // +2 mod + 2*3
        assertEquals(-1, s.skillBonus(Skill.ARCANA));
        assertEquals(SkillProficiency.EXPERTISE, s.skillProficiency(Skill.STEALTH));
        assertEquals(14, s.passivePerception());          // 10 + 1 + 3
        assertEquals(2, s.initiativeBonus());

        s.setLevel(9); // PB +4
        assertEquals(15, s.passivePerception());
        s.setSkillProficiency(Skill.PERCEPTION, SkillProficiency.NONE);
        assertEquals(11, s.passivePerception());
        assertThrows(IllegalArgumentException.class, () -> s.setLevel(21));
    }

    @Test
    void expertiseBeforeProficiencyIsNotDowngraded() {
        CharacterSheet s = CharacterSheet.builder().maxHitPoints(5)
            .expertise(Skill.INSIGHT).skillProficiency(Skill.INSIGHT).build();
        assertEquals(SkillProficiency.EXPERTISE, s.skillProficiency(Skill.INSIGHT));
    }

    @Test
    void bloodied() {
        CharacterSheet s = sheet(11);
        s.applyDamage(5, "slashing"); // 6 left, 12 > 11
        assertFalse(s.isBloodied());
        s.applyDamage(1, "slashing"); // 5 left, 10 <= 11
        assertTrue(s.isBloodied());
        s.applyDamage(5, "slashing"); // 0
        assertFalse(s.isBloodied());
    }

    // ---- damage ----

    @Test
    void temporaryHitPointsAbsorbFirstAndDontStack() {
        CharacterSheet s = sheet(20);
        s.grantTemporaryHitPoints(5);
        s.grantTemporaryHitPoints(3);
        assertEquals(5, s.temporaryHitPoints());
        DamageResult r = s.applyDamage(8, "piercing");
        assertEquals(5, r.absorbedByTemporary());
        assertEquals(3, r.hitPointsLost());
        assertEquals(0, s.temporaryHitPoints());
        assertEquals(17, s.currentHitPoints());
        s.grantTemporaryHitPoints(10);
        s.applyDamage(4, "piercing");
        assertEquals(6, s.temporaryHitPoints());
        assertEquals(17, s.currentHitPoints());
    }

    @Test
    void modifiersApplyBeforeTemporaryHitPoints() {
        CharacterSheet s = CharacterSheet.builder().maxHitPoints(20)
            .damageModifiers(new DamageModifiers(Set.of("fire"), Set.of("cold"), Set.of("poison"))).build();
        s.grantTemporaryHitPoints(4);
        DamageResult r = s.applyDamage(10, "fire");
        assertEquals(10, r.rawAmount());
        assertEquals(5, r.adjustedAmount());
        assertEquals(4, r.absorbedByTemporary());
        assertEquals(1, r.hitPointsLost());
        r = s.applyDamage(3, "cold");
        assertEquals(6, r.adjustedAmount());
        assertEquals(13, s.currentHitPoints());
        r = s.applyDamage(100, "poison");
        assertEquals(0, r.adjustedAmount());
        assertEquals(13, s.currentHitPoints());
    }

    @Test
    void dropToZeroMakesDyingWithoutFailure() {
        CharacterSheet s = sheet(10);
        DamageResult r = s.applyDamage(15, "bludgeoning"); // 5 left over < 10
        assertTrue(r.droppedToZero());
        assertFalse(r.instantDeath());
        assertEquals(0, r.deathSaveFailuresAdded());
        assertEquals(10, r.hitPointsLost());
        assertEquals(0, s.currentHitPoints());
        assertEquals(LifeState.DYING, s.lifeState());
        assertTrue(s.isUnconscious());
        assertEquals(0, s.deathSaveFailures());
    }

    @Test
    void instantDeathWhenLeftoverReachesMax() {
        CharacterSheet s = sheet(10);
        s.applyDamage(4, "slashing"); // 6 left
        DamageResult r = s.applyDamage(16, "slashing"); // 10 left over = max
        assertTrue(r.instantDeath());
        assertTrue(r.dead());
        assertTrue(s.isDead());
    }

    @Test
    void justBelowInstantDeath() {
        CharacterSheet s = sheet(10);
        DamageResult r = s.applyDamage(19, "slashing");
        assertFalse(r.instantDeath());
        assertEquals(LifeState.DYING, s.lifeState());
    }

    @Test
    void temporaryHitPointsDontCountAsLeftover() {
        CharacterSheet s = sheet(10);
        s.grantTemporaryHitPoints(10);
        DamageResult r = s.applyDamage(29, "slashing"); // 10 temp, 10 HP, 9 left over
        assertFalse(r.instantDeath());
        assertEquals(LifeState.DYING, s.lifeState());
    }

    @Test
    void damageAtZeroAddsFailures() {
        CharacterSheet s = sheet(10);
        s.applyDamage(10, "slashing");
        DamageResult r = s.applyDamage(1, "slashing");
        assertEquals(1, r.deathSaveFailuresAdded());
        assertEquals(1, s.deathSaveFailures());
        r = s.applyDamage(1, "slashing", true);
        assertEquals(2, r.deathSaveFailuresAdded());
        assertTrue(r.dead());
        assertEquals(3, s.deathSaveFailures());
        assertEquals(LifeState.DEAD, s.lifeState());
    }

    @Test
    void bigHitAtZeroKillsOutright() {
        CharacterSheet s = sheet(10);
        s.applyDamage(10, "slashing");
        DamageResult r = s.applyDamage(10, "slashing");
        assertTrue(r.instantDeath());
        assertTrue(s.isDead());
    }

    @Test
    void zeroEffectiveDamageAtZeroAddsNoFailure() {
        CharacterSheet s = CharacterSheet.builder().maxHitPoints(10)
            .damageModifiers(new DamageModifiers(Set.of(), Set.of(), Set.of("poison"))).build();
        s.applyDamage(10, "slashing");
        s.grantTemporaryHitPoints(5);
        assertEquals(0, s.applyDamage(3, "slashing").deathSaveFailuresAdded());
        assertEquals(0, s.applyDamage(30, "poison").deathSaveFailuresAdded());
        assertEquals(0, s.deathSaveFailures());
        assertEquals(LifeState.DYING, s.lifeState());
    }

    @Test
    void damageToStableRestartsDying() {
        CharacterSheet s = sheet(10);
        s.applyDamage(10, "slashing");
        s.stabilize();
        assertEquals(LifeState.STABLE, s.lifeState());
        assertThrows(IllegalStateException.class, () -> s.deathSave(15));
        DamageResult r = s.applyDamage(2, "slashing");
        assertEquals(1, r.deathSaveFailuresAdded());
        assertEquals(LifeState.DYING, s.lifeState());
        assertEquals(1, s.deathSaveFailures());
    }

    @Test
    void damageToDeadIsIgnored() {
        CharacterSheet s = sheet(10);
        s.applyDamage(20, "slashing");
        DamageResult r = s.applyDamage(5, "slashing");
        assertTrue(r.dead());
        assertEquals(0, r.adjustedAmount());
        assertEquals(0, s.heal(5));
        assertTrue(s.isDead());
    }

    @Test
    void negativeDamageRejected() {
        assertThrows(IllegalArgumentException.class, () -> sheet(10).applyDamage(-1, "fire"));
        assertThrows(IllegalArgumentException.class, () -> sheet(10).heal(-1));
        assertThrows(IllegalArgumentException.class, () -> sheet(10).grantTemporaryHitPoints(-1));
    }

    // ---- healing ----

    @Test
    void healingCapsAtMax() {
        CharacterSheet s = sheet(10);
        s.applyDamage(3, "slashing");
        assertEquals(3, s.heal(10));
        assertEquals(10, s.currentHitPoints());
    }

    @Test
    void healingFromZeroRevivesAndResetsSaves() {
        CharacterSheet s = sheet(10);
        s.applyDamage(10, "slashing");
        s.deathSave(15);
        s.deathSave(5);
        assertEquals(1, s.deathSaveSuccesses());
        assertEquals(1, s.deathSaveFailures());
        assertEquals(4, s.heal(4));
        assertEquals(LifeState.CONSCIOUS, s.lifeState());
        assertEquals(0, s.deathSaveSuccesses());
        assertEquals(0, s.deathSaveFailures());
        assertEquals(4, s.currentHitPoints());
    }

    @Test
    void temporaryHitPointsDontWake() {
        CharacterSheet s = sheet(10);
        s.applyDamage(10, "slashing");
        s.grantTemporaryHitPoints(5);
        assertEquals(LifeState.DYING, s.lifeState());
        assertEquals(0, s.heal(0));
        assertEquals(LifeState.DYING, s.lifeState());
    }

    @Test
    void lowerMaxClampsCurrent() {
        CharacterSheet s = sheet(10);
        s.setMaxHitPoints(6);
        assertEquals(6, s.currentHitPoints());
        assertThrows(IllegalArgumentException.class, () -> s.setMaxHitPoints(0));
    }

    // ---- death saving throws ----

    private static CharacterSheet dying() {
        CharacterSheet s = sheet(10);
        s.applyDamage(10, "slashing");
        return s;
    }

    @Test
    void deathSaveSuccessAndFailureThresholds() {
        CharacterSheet s = dying();
        assertEquals(DeathSaveResult.Outcome.SUCCESS, s.deathSave(10).outcome());
        assertEquals(DeathSaveResult.Outcome.FAILURE, s.deathSave(9).outcome());
        assertEquals(1, s.deathSaveSuccesses());
        assertEquals(1, s.deathSaveFailures());
    }

    @Test
    void threeSuccessesStabilize() {
        CharacterSheet s = dying();
        s.deathSave(12);
        s.deathSave(19);
        DeathSaveResult r = s.deathSave(10);
        assertEquals(DeathSaveResult.Outcome.STABILIZED, r.outcome());
        assertEquals(LifeState.STABLE, s.lifeState());
        assertEquals(0, s.currentHitPoints());
        assertEquals(0, s.deathSaveSuccesses());
    }

    @Test
    void threeFailuresKill() {
        CharacterSheet s = dying();
        s.deathSave(2);
        s.deathSave(9);
        DeathSaveResult r = s.deathSave(5);
        assertEquals(DeathSaveResult.Outcome.DIED, r.outcome());
        assertEquals(3, r.failures());
        assertTrue(s.isDead());
        assertThrows(IllegalStateException.class, () -> s.deathSave(10));
    }

    @Test
    void naturalOneCountsTwice() {
        CharacterSheet s = dying();
        DeathSaveResult r = s.deathSave(1);
        assertEquals(DeathSaveResult.Outcome.FAILURE, r.outcome());
        assertEquals(2, r.failures());
        r = s.deathSave(1);
        assertEquals(DeathSaveResult.Outcome.DIED, r.outcome());
        assertEquals(3, r.failures());
    }

    @Test
    void naturalTwentyRegainsOneHitPoint() {
        CharacterSheet s = dying();
        s.deathSave(3);
        DeathSaveResult r = s.deathSave(20);
        assertEquals(DeathSaveResult.Outcome.REVIVED, r.outcome());
        assertEquals(1, s.currentHitPoints());
        assertEquals(LifeState.CONSCIOUS, s.lifeState());
        assertEquals(0, s.deathSaveFailures());
    }

    @Test
    void deathSaveValidation() {
        assertThrows(IllegalStateException.class, () -> sheet(10).deathSave(10));
        CharacterSheet s = dying();
        assertThrows(IllegalArgumentException.class, () -> s.deathSave(0));
        assertThrows(IllegalArgumentException.class, () -> s.deathSave(21));
        assertThrows(IllegalStateException.class, () -> sheet(10).stabilize());
    }

    @Test
    void droppingAgainResetsOldCounters() {
        CharacterSheet s = dying();
        s.deathSave(5);
        s.deathSave(20); // revived at 1 HP
        s.applyDamage(1, "slashing");
        assertEquals(LifeState.DYING, s.lifeState());
        assertEquals(0, s.deathSaveFailures());
    }
}
