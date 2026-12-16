package io.github.ew2266.turnbase.server.data.creature;

import io.github.ew2266.turnbase.TurnbaseEngine;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/**
 * Game-bus listener: adds the stat block reload listener on every server resource (re)load. AddReloadListenerEvent is
 * fired on NeoForge.EVENT_BUS (neoforge/event/AddReloadListenerEvent.java:26-31, addListener :44).
 */
@EventBusSubscriber(modid = TurnbaseEngine.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class CreatureReloadEvents {
    private CreatureReloadEvents() { }

    @SubscribeEvent
    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new StatBlockReloadListener());
    }
}
