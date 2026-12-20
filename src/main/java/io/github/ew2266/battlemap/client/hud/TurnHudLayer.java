package io.github.ew2266.battlemap.client.hud;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.client.tactical.ActionSelection;
import io.github.ew2266.battlemap.client.tactical.TacticalState;
import io.github.ew2266.battlemap.server.action.ActionBarPayload;
import io.github.ew2266.battlemap.server.action.SyncedActionBar;
import io.github.ew2266.battlemap.server.movement.SyncedMovementState;
import io.github.ew2266.battlemap.server.sync.SyncedTurnState;
import io.github.ew2266.battlemap.server.sync.TurnHudPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/**
 * Turn HUD: turn list ({@link TurnListHud}, left), fight feed ({@link FightFeedHud}, right) and the turn panel (bottom-centre;
 * in first person above the hotbar, health/armor rows and the action bar message). Plain text on translucent rectangles; every string comes from the lang file.
 */
@EventBusSubscriber(modid = BattleMapMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TurnHudLayer {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(BattleMapMod.MODID, "turn_hud");
    private static final int PAD = 3;
    private static final int LINE = 10;
    private static final int BG = 0x90000000;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFAAAAAA;
    private static final int YELLOW = 0xFFFFFF55;
    private static final double FEET_PER_BLOCK = 5.0;

    /** Countdown baseline: payload version seen and the client game time it was first rendered. */
    private static int seenVersion = -1;
    private static long seenGameTime;
    private static boolean loggedError;

    private TurnHudLayer() { }

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        // Above all: drawn after the hotbar and status bars, so Gui.leftHeight/rightHeight are final for this frame.
        event.registerAboveAll(ID, TurnHudLayer::render);
    }

    private static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        TacticalHudLayers.setPanelHeight(0); // until drawn below
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()) {
            ActionBarHud.forget();
            return;
        }
        FightFeedHud.render(graphics, mc); // also after the fight: "Combat is over"
        TurnHudPayload state = SyncedTurnState.current();
        if (!state.inCombat()) {
            ActionBarHud.setTurnList(null);
            if (!ActionSelection.barLive()) { // only in the tactical view
                ActionBarHud.forget();
                return;
            }
        }
        try {
            if (state.inCombat()) TurnListHud.render(graphics, mc, state);
            renderTurnPanel(graphics, mc, state);
        } catch (RuntimeException e) {
            // A HUD bug must never take the game down; log it once.
            if (!loggedError) BattleMapMod.LOGGER.error("Turn HUD render failed", e);
            loggedError = true;
        }
    }

    // ---------------------------------------------------------------- bottom-centre: turn panel

    private static void renderTurnPanel(GuiGraphics g, Minecraft mc, TurnHudPayload state) {
        Font font = mc.font;
        List<Line> lines = new ArrayList<>();
        ActionBarHud.Layout bar = ActionBarHud.Layout.EMPTY;
        if (!state.inCombat()) {
            bar = ActionBarHud.layout(font, SyncedActionBar.current().entries(), g.guiWidth() - 2 * (PAD + 4));
            Component hint = ActionBarHud.targetingHint();
            if (hint != null) lines.add(new Line(hint, YELLOW));
        } else if (state.myTurn()) {
            MutableComponent title = Component.translatable("ewbattlemap.hud.your_turn").withStyle(ChatFormatting.GREEN);
            int seconds = secondsLeft(mc, state);
            if (seconds >= 0) {
                title.append(Component.literal("  ")).append(Component.translatable("ewbattlemap.hud.time_left", seconds)
                    .withStyle(seconds <= 10 ? ChatFormatting.RED : ChatFormatting.GRAY));
            }
            lines.add(new Line(title, WHITE));

            MutableComponent budget = Component.empty();
            double move = SyncedMovementState.isInTurn() ? SyncedMovementState.predictedRemaining()
                : SyncedMovementState.isLocked() ? 0 : Double.NaN;
            if (Double.isFinite(move)) {
                move = Math.max(0, move);
                budget.append(Component.translatable("ewbattlemap.hud.move",
                    String.format(Locale.ROOT, "%.1f", move), Math.round(move * FEET_PER_BLOCK)));
                budget.append("   ");
            }
            budget.append(slot("ewbattlemap.hud.action", state.actionAvailable())).append("   ")
                .append(slot("ewbattlemap.hud.bonus_action", state.bonusActionAvailable()));
            lines.add(new Line(budget, WHITE));

            List<ActionBarPayload.Entry> entries = SyncedActionBar.current().entries();
            if (entries.isEmpty()) {
                lines.add(new Line(Component.translatable("ewbattlemap.hud.keys",
                    TurnKeyBindings.END_TURN.getTranslatedKeyMessage(), TurnKeyBindings.DASH.getTranslatedKeyMessage()), GRAY));
            } else {
                bar = ActionBarHud.layout(font, entries, g.guiWidth() - 2 * (PAD + 4));
                Component hint = ActionBarHud.targetingHint();
                if (hint != null) lines.add(new Line(hint, YELLOW));
            }
        } else {
            TurnHudPayload.Entry current = null;
            for (TurnHudPayload.Entry e : state.entries()) if (e.current()) current = e;
            Component text = current == null || current.name() == null
                ? Component.translatable("ewbattlemap.hud.waiting_next")
                : Component.translatable("ewbattlemap.hud.waiting", current.name());
            lines.add(new Line(text, GRAY));
        }

        int width = bar.width();
        for (Line l : lines) width = Math.max(width, font.width(l.text()));
        int barH = bar.height() > 0 ? bar.height() + PAD : 0;
        // Tactical view: at the bottom, vanilla's messages move above us (TacticalHudLayers). Otherwise above them:
        // vanilla's action bar message sits at guiHeight - max(68, max(left, right) + 9), text from -4 to +5
        // (Gui.renderOverlayMessage). Stay above it so failure replies remain readable.
        int barsTop = Math.max(mc.gui.leftHeight, mc.gui.rightHeight);
        int actionBarY = g.guiHeight() - Math.max(68, barsTop + 9);
        boolean tactical = TacticalState.cameraActive;
        int bottom = tactical ? g.guiHeight() - TacticalHudLayers.panelBottom() - PAD + 2 : actionBarY - 4 - 4;
        int top = bottom - lines.size() * LINE - 1 - barH;
        TacticalHudLayers.setPanelHeight(bottom + PAD - 2 - (top - PAD));
        int cx = g.guiWidth() / 2;
        g.fill(cx - width / 2 - PAD, top - PAD, cx + (width + 1) / 2 + PAD, bottom + PAD - 2, BG);
        int y = top;
        for (Line l : lines) {
            g.drawString(font, l.text(), cx - font.width(l.text()) / 2, y, l.color());
            y += LINE;
        }
        if (bar.height() > 0) {
            ActionBarHud.setPanel(cx - width / 2 - PAD, top - PAD, cx + (width + 1) / 2 + PAD, bottom + PAD - 2);
            int hovered = ActionBarHud.render(g, mc, bar, cx - bar.width() / 2, y + PAD - 1);
            ActionBarHud.renderTooltip(g, mc, bar, hovered);
        } else {
            ActionBarHud.forget();
        }
    }

    private static Component slot(String key, boolean available) {
        ChatFormatting labelColor = "ewbattlemap.hud.bonus_action".equals(key) ? ChatFormatting.AQUA : ChatFormatting.GOLD;
        // Label colours match the cost strip on the action bar buttons (ActionBarHud).
        return Component.translatable(key).withStyle(labelColor).append(" ")
            .append(Component.literal(available ? "●" : "○")
                .withStyle(available ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
    }

    /** Seconds left on my turn, or -1 if no timeout applies. Counts down locally between server resends. */
    private static int secondsLeft(Minecraft mc, TurnHudPayload state) {
        if (state.ticksLeft() < 0) return -1;
        long gameTime = mc.level.getGameTime();
        int version = SyncedTurnState.version();
        if (version != seenVersion) {
            seenVersion = version;
            seenGameTime = gameTime;
        }
        long left = state.ticksLeft() - Math.max(0, gameTime - seenGameTime);
        return (int) Math.max(0, (left + 19) / 20);
    }

    private record Line(Component text, int color) { }
}
