package io.github.ew2266.battlemap.rules.sheet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CharacterSheetStateTest {

    private static CharacterSheet sheet() {
        return CharacterSheet.builder().maxHitPoints(20).build();
    }

    /** Restores into a fresh, differently configured sheet and checks the snapshot comes back equal. */
    private static CharacterSheet roundTrip(CharacterSheet source) {
        CharacterSheet.State s = source.snapshot();
        CharacterSheet target = CharacterSheet.builder().maxHitPoints(5).level(3).armorClass(12)
            .saveProficiency(Ability.WIS).skillProficiency(Skill.ARCANA).build();
        target.restore(s);
        assertEquals(s, target.snapshot());
        return target;
    }

    private static CharacterSheet.State state(int current, LifeState life, int successes, int failures) {
        return new CharacterSheet.State(1, AbilityScores.AVERAGE, 10, 30, DamageModifiers.NONE, Set.of(), Map.of(),
            20, current, 0, life, successes, failures);
    }

    // ---- round trips from every reachable state ----

    @Test
    void roundTripConsciousWithEverything() {
        CharacterSheet s = CharacterSheet.builder()
            .level(5).abilities(AbilityScores.of(16, 14, 12, 8, 13, 10)).armorClass(16).speedFeet(25)
            .maxHitPoints(44).damageModifiers(new DamageModifiers(Set.of("fire"), Set.of(), Set.of()))
            .saveProficiency(Ability.STR, Ability.CON).skillProficiency(Skill.ATHLETICS).expertise(Skill.STEALTH)
            .build();
        s.applyDamage(10, "slashing");
        s.grantTemporaryHitPoints(5);
        CharacterSheet t = roundTrip(s);
        assertEquals(5, t.level());
        assertEquals(16, t.armorClass());
        assertEquals(25, t.speedFeet());
        assertEquals(44, t.maxHitPoints());
        assertEquals(34, t.currentHitPoints());
        assertEquals(5, t.temporaryHitPoints());
        assertTrue(t.isSaveProficient(Ability.CON));
        assertFalse(t.isSaveProficient(Ability.WIS));
        assertEquals(SkillProficiency.EXPERTISE, t.skillProficiency(Skill.STEALTH));
        assertEquals(SkillProficiency.NONE, t.skillProficiency(Skill.ARCANA));
        assertEquals(s.skillBonus(Skill.STEALTH), t.skillBonus(Skill.STEALTH));
        assertEquals(5, t.applyDamage(10, "fire").adjustedAmount());
    }

    @Test
    void roundTripDyingWithCountersAndTemporaryHp() {
        CharacterSheet s = sheet();
        s.applyDamage(25, "slashing");
        s.deathSave(12);
        s.deathSave(5);
        s.grantTemporaryHitPoints(4);
        CharacterSheet t = roundTrip(s);
        assertEquals(LifeState.DYING, t.lifeState());
        assertEquals(1, t.deathSaveSuccesses());
        assertEquals(1, t.deathSaveFailures());
        assertEquals(4, t.temporaryHitPoints());
        assertEquals(DeathSaveResult.Outcome.STABILIZED, rollTwoSuccesses(t));
    }

    private static DeathSaveResult.Outcome rollTwoSuccesses(CharacterSheet t) {
        t.deathSave(15);
        return t.deathSave(15).outcome();
    }

    @Test
    void roundTripStable() {
        CharacterSheet s = sheet();
        s.applyDamage(20, "slashing");
        s.stabilize();
        CharacterSheet t = roundTrip(s);
        assertEquals(LifeState.STABLE, t.lifeState());
        assertTrue(t.isUnconscious());
    }

    @Test
    void roundTripDeadFromFailedSaves() {
        CharacterSheet s = sheet();
        s.applyDamage(20, "slashing");
        s.deathSave(1);
        s.deathSave(2);
        CharacterSheet t = roundTrip(s);
        assertTrue(t.isDead());
        assertEquals(3, t.deathSaveFailures());
        assertEquals(0, t.heal(10));
    }

    @Test
    void roundTripDeadFromMassiveDamage() {
        CharacterSheet s = sheet();
        s.applyDamage(45, "slashing");
        CharacterSheet t = roundTrip(s);
        assertTrue(t.isDead());
        assertEquals(0, t.deathSaveFailures());
    }

    @Test
    void restoreRewindsLiveSheet() {
        CharacterSheet s = sheet();
        CharacterSheet.State full = s.snapshot();
        s.applyDamage(45, "slashing");
        s.setLevel(7);
        s.setSkillProficiency(Skill.HISTORY, SkillProficiency.PROFICIENT);
        s.restore(full);
        assertEquals(LifeState.CONSCIOUS, s.lifeState());
        assertEquals(20, s.currentHitPoints());
        assertEquals(1, s.level());
        assertEquals(SkillProficiency.NONE, s.skillProficiency(Skill.HISTORY));
        assertEquals(full, s.snapshot());
    }

    // ---- validation ----

    @Test
    void stateRejectsInconsistentLifeStates() {
        assertThrows(IllegalArgumentException.class, () -> state(5, LifeState.DEAD, 0, 3));
        assertThrows(IllegalArgumentException.class, () -> state(5, LifeState.DYING, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> state(5, LifeState.STABLE, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> state(0, LifeState.CONSCIOUS, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> state(5, LifeState.CONSCIOUS, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> state(0, LifeState.STABLE, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> state(0, LifeState.DYING, 3, 0));
        assertThrows(IllegalArgumentException.class, () -> state(0, LifeState.DYING, 0, 3));
        assertThrows(IllegalArgumentException.class, () -> state(0, LifeState.DEAD, 0, 4));
        assertThrows(IllegalArgumentException.class, () -> state(0, LifeState.DEAD, 3, 0));
        assertThrows(IllegalArgumentException.class, () -> state(0, LifeState.DYING, -1, 0));
        // the legal edges
        state(0, LifeState.DYING, 2, 2);
        state(0, LifeState.DEAD, 2, 3);
        state(0, LifeState.DEAD, 0, 0);
    }

    @Test
    void stateRejectsInvalidValues() {
        Set<Ability> saves = Set.of();
        Map<Skill, SkillProficiency> skills = Map.of();
        AbilityScores a = AbilityScores.AVERAGE;
        DamageModifiers d = DamageModifiers.NONE;
        LifeState c = LifeState.CONSCIOUS;
        assertThrows(IllegalArgumentException.class, () -> new CharacterSheet.State(0, a, 10, 30, d, saves, skills, 20, 20, 0, c, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new CharacterSheet.State(21, a, 10, 30, d, saves, skills, 20, 20, 0, c, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new CharacterSheet.State(1, a, -1, 30, d, saves, skills, 20, 20, 0, c, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new CharacterSheet.State(1, a, 10, -5, d, saves, skills, 20, 20, 0, c, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new CharacterSheet.State(1, a, 10, 30, d, saves, skills, 0, 0, 0, LifeState.DEAD, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new CharacterSheet.State(1, a, 10, 30, d, saves, skills, 20, 21, 0, c, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new CharacterSheet.State(1, a, 10, 30, d, saves, skills, 20, 20, -1, c, 0, 0));
        assertThrows(NullPointerException.class, () -> new CharacterSheet.State(1, null, 10, 30, d, saves, skills, 20, 20, 0, c, 0, 0));
        assertThrows(NullPointerException.class, () -> new CharacterSheet.State(1, a, 10, 30, null, saves, skills, 20, 20, 0, c, 0, 0));
        assertThrows(NullPointerException.class, () -> new CharacterSheet.State(1, a, 10, 30, d, null, skills, 20, 20, 0, c, 0, 0));
        assertThrows(NullPointerException.class, () -> new CharacterSheet.State(1, a, 10, 30, d, saves, null, 20, 20, 0, c, 0, 0));
        assertThrows(NullPointerException.class, () -> new CharacterSheet.State(1, a, 10, 30, d, saves, skills, 20, 20, 0, null, 0, 0));
        assertThrows(NullPointerException.class, () -> sheet().restore(null));
    }

    @Test
    void stateIsImmutableAndDropsNoneSkills() {
        EnumSet<Ability> saves = EnumSet.of(Ability.DEX);
        EnumMap<Skill, SkillProficiency> skills = new EnumMap<>(Skill.class);
        skills.put(Skill.STEALTH, SkillProficiency.PROFICIENT);
        skills.put(Skill.ARCANA, SkillProficiency.NONE);
        CharacterSheet.State st = new CharacterSheet.State(1, AbilityScores.AVERAGE, 10, 30, DamageModifiers.NONE,
            saves, skills, 20, 20, 0, LifeState.CONSCIOUS, 0, 0);
        saves.add(Ability.STR);
        skills.put(Skill.HISTORY, SkillProficiency.EXPERTISE);
        assertEquals(Set.of(Ability.DEX), st.saveProficiencies());
        assertEquals(Map.of(Skill.STEALTH, SkillProficiency.PROFICIENT), st.skills());
        assertThrows(UnsupportedOperationException.class, () -> st.saveProficiencies().add(Ability.CON));

        CharacterSheet s = sheet();
        CharacterSheet.State snap = s.snapshot();
        s.setSaveProficient(Ability.CHA, true);
        s.setSkillProficiency(Skill.MEDICINE, SkillProficiency.EXPERTISE);
        assertFalse(snap.saveProficiencies().contains(Ability.CHA));
        assertFalse(snap.skills().containsKey(Skill.MEDICINE));
    }
}
