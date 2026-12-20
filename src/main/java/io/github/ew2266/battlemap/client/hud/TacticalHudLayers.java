package io.github.ew2266.battlemap.client.hud;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.client.tactical.TacticalState;
import io.github.ew2266.battlemap.server.sync.SyncedTurnState;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * Vanilla's HUD in the tactical view (user decision 2026-12-19). In a fight the hotbar, hearts, armor, food and experience
 * are hidden and the turn panel sits at the bottom of the screen (own health is in the turn list); switching slots shows
 * the hotbar above the panel for a moment. Vanilla's messages, item name and air bubbles move above the panel.
 */
@EventBusSubscriber(modid = BattleMapMod.MODID, value = Dist.CLIENT)
public final class TacticalHudLayers {
    private static final Set<ResourceLocation> HIDDEN = Set.of(VanillaGuiLayers.HOTBAR, VanillaGuiLayers.JUMP_METER,
        VanillaGuiLayers.EXPERIENCE_BAR, VanillaGuiLayers.EXPERIENCE_LEVEL, VanillaGuiLayers.PLAYER_HEALTH,
        VanillaGuiLayers.ARMOR_LEVEL, VanillaGuiLayers.FOOD_LEVEL, VanillaGuiLayers.VEHICLE_HEALTH);
    private static final long PEEK_MS = 2000;
    private static final int HOTBAR_HEIGHT = 24;
    /** Room for vanilla's selected item name, which is drawn downwards from the given height. */
    private static final int NAME = 10;

    /** Height of our panel, last frame (the panel is drawn after vanilla's layers). */
    private static int panelHeight;
    /** Top of vanilla's own rows this frame, from the bottom of the screen. */
    private static int rows;
    private static int lastSlot = -1;
    private static long peekUntil;

    private TacticalHudLayers() { }

    /** Hotbar and status rows are hidden: tactical view in a fight. */
    public static boolean hotbarHidden() {
        return TacticalState.cameraActive && SyncedTurnState.inCombat();
    }

    /** How far above the bottom of the screen the panel ends. */
    static int panelBottom() {
        return hotbarHidden() ? 2 : rows;
    }

    static void setPanelHeight(int height) {
        panelHeight = height;
    }

    /** LOWEST: a cancelled layer has no Post, so nobody may cancel after the hotbar was moved. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onLayer(RenderGuiLayerEvent.Pre event) {
        if (!TacticalState.cameraActive) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        ResourceLocation layer = event.getName();
        boolean hidden = hotbarHidden();
        if (layer.equals(VanillaGuiLayers.HOTBAR)) {
            int slot = mc.player.getInventory().selected;
            if (slot != lastSlot && lastSlot >= 0) peekUntil = Util.getMillis() + PEEK_MS;
            lastSlot = slot;
            if (hidden) {
                boolean peek = Util.getMillis() < peekUntil;
                mc.gui.leftHeight = mc.gui.rightHeight = panelBottom() + panelHeight + (peek ? HOTBAR_HEIGHT : 0) + NAME;
                if (peek) {
                    event.getGuiGraphics().pose().pushPose();
                    event.getGuiGraphics().pose().translate(0, -(panelBottom() + panelHeight), 0);
                    return; // shown; moved back in Post
                }
            }
        } else if (layer.equals(VanillaGuiLayers.SELECTED_ITEM_NAME) && !hidden) {
            rows = Math.max(mc.gui.leftHeight, mc.gui.rightHeight);
            if (panelHeight > 0) mc.gui.leftHeight = mc.gui.rightHeight = rows + panelHeight + NAME;
        }
        if (hidden && HIDDEN.contains(layer)) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onLayerDrawn(RenderGuiLayerEvent.Post event) {
        if (hotbarHidden() && event.getName().equals(VanillaGuiLayers.HOTBAR)) event.getGuiGraphics().pose().popPose();
    }
}
