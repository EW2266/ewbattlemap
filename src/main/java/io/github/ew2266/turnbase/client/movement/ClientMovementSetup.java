package io.github.ew2266.turnbase.client.movement;

import io.github.ew2266.turnbase.TurnbaseEngine;
import io.github.ew2266.turnbase.server.movement.SyncedMovementState;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/** Registers the minimal movement HUD text ("Move: X.X blocks"). M4 replaces this with real UI. */
@EventBusSubscriber(modid = TurnbaseEngine.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientMovementSetup {
    private static final ResourceLocation HUD_ID = ResourceLocation.fromNamespaceAndPath(TurnbaseEngine.MODID, "movement_hud");

    private ClientMovementSetup() { }

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(HUD_ID, (graphics, deltaTracker) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.options.hideGui) return;
            String text;
            if (SyncedMovementState.isLocked()) {
                text = "Move: locked";
            } else if (SyncedMovementState.isInTurn()) {
                text = String.format("Move: %.1f blocks", SyncedMovementState.predictedRemaining());
            } else {
                return;
            }
            int x = (graphics.guiWidth() - mc.font.width(text)) / 2;
            int y = graphics.guiHeight() - 72;
            graphics.drawString(mc.font, text, x, y, 0xFFFFFF);
        });
    }
}
