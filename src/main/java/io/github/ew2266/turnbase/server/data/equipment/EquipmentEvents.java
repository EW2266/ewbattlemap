package io.github.ew2266.turnbase.server.data.equipment;

import io.github.ew2266.turnbase.TurnbaseEngine;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/** Registers the weapon and armor reload listeners (AddReloadListenerEvent is on the game bus). */
@EventBusSubscriber(modid = TurnbaseEngine.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class EquipmentEvents {
    private EquipmentEvents() { }

    @SubscribeEvent
    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(EquipmentReloadListener.weapons());
        event.addListener(EquipmentReloadListener.armor());
    }
}
