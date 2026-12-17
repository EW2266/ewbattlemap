package io.github.ew2266.battlemap.rules.sheet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AbilityAndProficiencyTest {

    @ParameterizedTest
    @CsvSource({"1,-5", "2,-4", "3,-4", "8,-1", "9,-1", "10,0", "11,0", "12,1", "15,2", "19,4", "20,5", "29,9", "30,10"})
    void modifierTable(int score, int expected) {
        assertEquals(expected, AbilityScores.modifierFor(score));
        assertEquals(expected, AbilityScores.AVERAGE.with(Ability.WIS, score).modifier(Ability.WIS));
    }

    @Test
    void scoresAreValidated() {
        assertThrows(IllegalArgumentException.class, () -> AbilityScores.of(0, 10, 10, 10, 10, 10));
        assertThrows(IllegalArgumentException.class, () -> AbilityScores.of(10, 10, 10, 10, 10, 31));
        assertThrows(IllegalArgumentException.class, () -> AbilityScores.modifierFor(0));
        assertThrows(IllegalArgumentException.class, () -> AbilityScores.AVERAGE.with(Ability.STR, 31));
    }

    @Test
    void scoresAreImmutableValues() {
        AbilityScores a = AbilityScores.of(8, 14, 12, 10, 13, 15);
        AbilityScores b = a.with(Ability.STR, 9);
        assertEquals(8, a.score(Ability.STR));
        assertEquals(9, b.score(Ability.STR));
        assertEquals(15, b.score(Ability.CHA));
        assertNotEquals(a, b);
        assertEquals(a, AbilityScores.of(8, 14, 12, 10, 13, 15));
        assertEquals(a.hashCode(), AbilityScores.of(8, 14, 12, 10, 13, 15).hashCode());
    }

    @ParameterizedTest
    @CsvSource({"1,2", "4,2", "5,3", "8,3", "9,4", "12,4", "13,5", "16,5", "17,6", "20,6"})
    void proficiencyByLevel(int level, int pb) {
        assertEquals(pb, ProficiencyBonus.forLevel(level));
    }

    @Test
    void proficiencyLevelValidated() {
        assertThrows(IllegalArgumentException.class, () -> ProficiencyBonus.forLevel(0));
        assertThrows(IllegalArgumentException.class, () -> ProficiencyBonus.forLevel(21));
    }

    @ParameterizedTest
    @CsvSource({"0,2", "0.125,2", "0.25,2", "0.5,2", "1,2", "4,2", "5,3", "8,3", "9,4", "20,6", "21,7",
        "24,7", "25,8", "28,8", "29,9", "30,9"})
    void proficiencyByChallengeRating(double cr, int pb) {
        assertEquals(pb, ProficiencyBonus.forChallengeRating(cr));
    }

    @Test
    void challengeRatingValidated() {
        assertThrows(IllegalArgumentException.class, () -> ProficiencyBonus.forChallengeRating(-1));
        assertThrows(IllegalArgumentException.class, () -> ProficiencyBonus.forChallengeRating(0.3));
        assertThrows(IllegalArgumentException.class, () -> ProficiencyBonus.forChallengeRating(1.5));
        assertThrows(IllegalArgumentException.class, () -> ProficiencyBonus.forChallengeRating(31));
        assertThrows(IllegalArgumentException.class, () -> ProficiencyBonus.forChallengeRating(Double.NaN));
    }

    @Test
    void skillDistribution() {
        assertEquals(18, Skill.values().length);
        Map<Ability, Integer> counts = new EnumMap<>(Ability.class);
        for (Skill s : Skill.values()) counts.merge(s.ability(), 1, Integer::sum);
        assertEquals(1, counts.get(Ability.STR));
        assertEquals(3, counts.get(Ability.DEX));
        assertEquals(null, counts.get(Ability.CON));
        assertEquals(5, counts.get(Ability.INT));
        assertEquals(5, counts.get(Ability.WIS));
        assertEquals(4, counts.get(Ability.CHA));
        assertEquals(Ability.WIS, Skill.PERCEPTION.ability());
        assertEquals(Ability.DEX, Skill.STEALTH.ability());
        assertEquals(Ability.STR, Skill.ATHLETICS.ability());
    }
}
