package io.github.ew2266.battlemap.server.service;

import io.github.ew2266.battlemap.rules.data.equipment.WeaponDefinition;
import io.github.ew2266.battlemap.rules.sheet.AbilityScores;
import io.github.ew2266.battlemap.rules.sheet.CharacterSheet;
import net.minecraft.server.level.ServerPlayer;

/**
 * Player character sheets on the server. Implemented by {@code server.sheet} (persistent ability scores + derived
 * values); used by {@code server.combat} for attack rolls and AC. Lead-owned contract.
 */
public interface PlayerSheets {
    /**
     * A fresh sheet for the player as they are right now: level 1, their ability scores, proficiency bonus, Armor
     * Class from worn armor/shield and DEX ({@code EquipmentRegistry.armorFor}), speed in feet (30 minus any heavy
     * armor Str penalty), max HP = vanilla max health (design.md "HP and levels"), damage modifiers (none for now).
     */
    CharacterSheet sheetFor(ServerPlayer player);

    /**
     * Weapon proficiency. Provisional lead decision 2026-12-16 (no classes yet, to confirm with the user): every
     * player is proficient with all Simple and Martial weapons; improvised weapons never get the proficiency bonus.
     */
    boolean isProficient(ServerPlayer player, WeaponDefinition weapon);

    PlayerSheets NO_OP = new PlayerSheets() {
        @Override
        public CharacterSheet sheetFor(ServerPlayer player) {
            return CharacterSheet.builder().level(1).abilities(AbilityScores.AVERAGE).armorClass(10).speedFeet(30)
                .maxHitPoints(Math.max(1, (int) Math.ceil(player.getMaxHealth()))).build();
        }

        @Override
        public boolean isProficient(ServerPlayer player, WeaponDefinition weapon) { return false; }
    };
}
