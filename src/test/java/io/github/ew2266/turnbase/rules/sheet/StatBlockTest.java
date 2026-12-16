package io.github.ew2266.turnbase.rules.sheet;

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
}
