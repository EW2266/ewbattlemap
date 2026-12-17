package io.github.ew2266.battlemap.server.data.creature;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.server.service.BattleMapServices;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/** Mod-bus setup: registers the stat block registry as the {@code CreatureData} service. */
@EventBusSubscriber(modid = BattleMapMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class CreatureDataSetup {
    private CreatureDataSetup() { }

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        BattleMapServices.registerCreatures(CreatureRegistry.INSTANCE);
    }
}
