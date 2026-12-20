package io.github.ew2266.battlemap.client.hud;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.client.tactical.ActionSelection;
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
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/**
 * Turn HUD: turn list ({@link TurnListHud}, left), fight feed ({@link FightFeedHud}, right) and the turn panel (right side,
 * under the feed: time, budget and the action buttons from top to bottom). Plain text on translucent rectangles; every string comes from the lang file.
 */
@EventBusSubscriber(modid = BattleMapMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TurnHudLayer {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(BattleMapMod.MODID, "turn_hud");
    private static final int PAD = 3;
    private static final int MARGIN = 2;
    /** Half the hotbar and a little space. */
    private static final int HOTBAR_HALF = 95;
    private static final int CHAT_INPUT = 14;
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
    /** Space the fight feed leaves on the right for our panel. Kept for the whole fight so that it doesn't jump around. */
    private static int feedRight;

    private TurnHudLayer() { }

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        // Above all: drawn after the hotbar and status bars, so Gui.leftHeight/rightHeight are final for this frame.
        event.registerAboveAll(ID, TurnHudLayer::render);
    }

    private static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()) {
            ActionBarHud.forget();
            return;
        }
        TurnHudPayload state = SyncedTurnState.current();
        if (!state.inCombat()) feedRight = 0;
        FightFeedHud.render(graphics, mc, feedRight); // also after the fight: "Combat is over"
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

    // ---------------------------------------------------------------- right side: turn panel

    private static void renderTurnPanel(GuiGraphics g, Minecraft mc, TurnHudPayload state) {
        Font font = mc.font;
        List<Line> lines = new ArrayList<>();
        List<ActionBarPayload.Entry> entries = List.of();
        if (!state.inCombat()) {
            entries = SyncedActionBar.current().entries();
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
                lines.add(new Line(budget, WHITE));
            }
            lines.add(new Line(Component.empty().append(slot("ewbattlemap.hud.action", state.actionAvailable())).append("  ")
                .append(slot("ewbattlemap.hud.bonus_action", state.bonusActionAvailable())), WHITE));

            entries = SyncedActionBar.current().entries();
            if (entries.isEmpty()) {
                lines.add(new Line(Component.translatable("ewbattlemap.hud.keys",
                    TurnKeyBindings.END_TURN.getTranslatedKeyMessage(), TurnKeyBindings.DASH.getTranslatedKeyMessage()), GRAY));
            }
        } else {
            TurnHudPayload.Entry current = null;
            for (TurnHudPayload.Entry e : state.entries()) if (e.current()) current = e;
            Component text = current == null || current.name() == null
                ? Component.translatable("ewbattlemap.hud.waiting_next")
                : Component.translatable("ewbattlemap.hud.waiting", current.name());
            lines.add(new Line(text, GRAY));
        }

        int width = 0;
        for (Line l : lines) width = Math.max(width, font.width(l.text()));
        int bottom = g.guiHeight() - MARGIN - PAD - (mc.screen instanceof ChatScreen ? CHAT_INPUT : 0);
        int right = g.guiWidth() - MARGIN - PAD;
        ActionBarHud.Layout bar = layout(font, entries, width, bottom, lines.size());
        // Small window: beside the hotbar only the buttons have to fit, the text above them may be wider. If even they
        // don't fit, everything goes above the hotbar and status rows.
        int hotbar = g.guiWidth() / 2 + HOTBAR_HALF;
        if (right - Math.max(width, bar.width()) - PAD < hotbar) {
            bar = layout(font, entries, 0, bottom, lines.size());
            if (bar.height() == 0 || right - bar.width() - PAD < hotbar) {
                bottom = Math.min(bottom, g.guiHeight() - Math.max(mc.gui.leftHeight, mc.gui.rightHeight) - PAD);
                bar = layout(font, entries, width, bottom, lines.size());
            }
        }
        width = Math.max(width, bar.width());
        int left = right - width;
        int headTop = bottom - bar.height() - (bar.height() > 0 ? PAD : 0) - lines.size() * LINE;
        if (state.inCombat() && bar.height() > 0) feedRight = headTop < FightFeedHud.BOTTOM ? width + 2 * PAD + MARGIN : 0;

        // The hint goes on top, so that the buttons stay where they are when one is picked.
        Component hint = bar.height() > 0 ? ActionBarHud.targetingHint() : null;
        List<FormattedCharSequence> hintLines = hint == null ? List.of() : font.split(hint, width);
        int top = headTop - hintLines.size() * LINE;
        int barTop = bottom - bar.height();
        int barLeft = right - bar.width();
        int textBottom = bar.height() > 0 ? barTop - 1 : bottom + PAD;
        g.fill(left - PAD, top - PAD, right + PAD, textBottom, BG);
        if (bar.height() > 0) g.fill(barLeft - PAD, textBottom, right + PAD, bottom + PAD, BG);
        int y = top;
        for (FormattedCharSequence l : hintLines) {
            g.drawString(font, l, left, y, YELLOW);
            y += LINE;
        }
        for (Line l : lines) {
            g.drawString(font, l.text(), left, y, l.color());
            y += LINE;
        }
        if (bar.height() > 0) {
            ActionBarHud.setPanel(left - PAD, top - PAD, right + PAD, bottom + PAD);
            int hovered = ActionBarHud.render(g, mc, bar, barLeft, barTop);
            ActionBarHud.renderTooltip(g, mc, bar, hovered);
        } else {
            ActionBarHud.forget();
        }
    }

    /** The buttons, with room for the {@code lines} above them and a hint of up to 3 lines. */
    private static ActionBarHud.Layout layout(Font font, List<ActionBarPayload.Entry> entries, int width, int bottom, int lines) {
        return ActionBarHud.layout(font, entries, width, bottom - PAD - (lines + 3) * LINE);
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
