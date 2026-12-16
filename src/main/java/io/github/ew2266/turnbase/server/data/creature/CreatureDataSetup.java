package io.github.ew2266.turnbase.server.data.creature;

import io.github.ew2266.turnbase.TurnbaseEngine;
import io.github.ew2266.turnbase.server.service.TurnbaseServices;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/** Mod-bus setup: registers the stat block registry as the {@code CreatureData} service. */
@EventBusSubscriber(modid = TurnbaseEngine.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class CreatureDataSetup {
    private CreatureDataSetup() { }

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        TurnbaseServices.registerCreatures(CreatureRegistry.INSTANCE);
    }
}
