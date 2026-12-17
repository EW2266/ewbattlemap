package io.github.ew2266.battlemap.server.data.creature;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.api.event.CombatantStatsEvent;
import io.github.ew2266.battlemap.rules.sheet.Ability;
import io.github.ew2266.battlemap.rules.sheet.StatBlock;
import io.github.ew2266.battlemap.server.service.BattleMapServices;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * Stat block files as a {@link CombatantStatsEvent} listener: initiative bonus, DEX tie-breaker and speed
 * ({@code speed_by_held} or {@code speed_ft}) for mobs that have a file. Uses only the public API, so it moves to
 * EW's D20 unchanged in step 2 of docs/proposals/three-piece-split.md.
 */
@EventBusSubscriber(modid = BattleMapMod.MODID)
public final class StatBlockCombatantStats {
    private StatBlockCombatantStats() { }

    @SubscribeEvent
    public static void onCombatantStats(CombatantStatsEvent event) {
        if (event.getEntity() instanceof ServerPlayer) return;
        Optional<StatBlock> block = BattleMapServices.creatures().createStatBlock(event.getEntity());
        if (block.isEmpty()) return;
        StatBlock sb = block.get();
        OptionalInt feet = BattleMapServices.creatures().speedFeet(event.getEntity());
        event.setInitiativeBonus(sb.initiativeBonus());
        event.setTieBreaker(sb.abilityModifier(Ability.DEX));
        event.setSpeedFeet(feet.isPresent() ? feet.getAsInt() : sb.speedFeet());
    }
}
