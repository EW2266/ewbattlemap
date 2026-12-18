package io.github.ew2266.battlemap.client.hud;

import io.github.ew2266.battlemap.BattleMapMod;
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
 * Turn HUD: initiative list (top-left) and the turn panel (bottom-centre, above the hotbar, health/armor rows and
 * the action bar message). Plain text on translucent rectangles; every string comes from the lang file.
 */
@EventBusSubscriber(modid = BattleMapMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TurnHudLayer {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(BattleMapMod.MODID, "turn_hud");
    private static final int MAX_LINES = 10;
    private static final int MAX_NAME_WIDTH = 110;
    private static final int PAD = 3;
    private static final int LINE = 10;
    private static final int BG = 0x90000000;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GOLD = 0xFFFFAA00;
    private static final int AQUA = 0xFF55FFFF;
    private static final int GRAY = 0xFFAAAAAA;
    private static final int GREEN = 0xFF55FF55;
    private static final int YELLOW = 0xFFFFFF55;
    private static final int RED = 0xFFFF5555;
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
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()) {
            ActionBarHud.forget();
            return;
        }
        TurnHudPayload state = SyncedTurnState.current();
        if (!state.inCombat()) {
            ActionBarHud.forget();
            return;
        }
        try {
            renderInitiative(graphics, mc, state);
            renderTurnPanel(graphics, mc, state);
        } catch (RuntimeException e) {
            // A HUD bug must never take the game down; log it once.
            if (!loggedError) BattleMapMod.LOGGER.error("Turn HUD render failed", e);
            loggedError = true;
        }
    }

    // ---------------------------------------------------------------- top-left: initiative

    private static void renderInitiative(GuiGraphics g, Minecraft mc, TurnHudPayload state) {
        Font font = mc.font;
        int myId = mc.player.getId();
        List<TurnHudPayload.Entry> entries = state.entries();
        // Keep the current actor visible when the list is capped.
        int first = 0;
        if (entries.size() > MAX_LINES) {
            for (int i = 0; i < entries.size(); i++) {
                if (entries.get(i).current() && i >= MAX_LINES) first = Math.min(i - MAX_LINES + 1, entries.size() - MAX_LINES);
            }
        }
        int last = Math.min(entries.size(), first + MAX_LINES);

        Component header = Component.translatable("ewbattlemap.hud.round", state.round());
        String marker = "> ";
        int markerW = font.width(marker);
        int initW = 0;
        int nameW = 0;
        int hpW = 0;
        List<String> names = new ArrayList<>();
        for (int i = first; i < last; i++) {
            TurnHudPayload.Entry e = entries.get(i);
            initW = Math.max(initW, font.width(Integer.toString(e.initiative())));
            String name = clip(font, nameOf(e, myId).getString(), MAX_NAME_WIDTH);
            names.add(name);
            nameW = Math.max(nameW, font.width(name));
            hpW = Math.max(hpW, font.width(hpText(e)));
        }
        int hidden = entries.size() - (last - first);
        Component more = hidden > 0 ? Component.translatable("ewbattlemap.hud.more", hidden) : null;
        int rowW = markerW + initW + 6 + nameW + 8 + hpW;
        int width = Math.max(font.width(header), rowW);
        if (more != null) width = Math.max(width, font.width(more));
        int rows = 1 + (last - first) + (more != null ? 1 : 0);

        int x = 4;
        int y = 4;
        g.fill(x - PAD, y - PAD, x + width + PAD, y + rows * LINE - 1 + PAD - 2, BG);
        g.drawString(font, header, x, y, GOLD);
        y += LINE;
        for (int i = first; i < last; i++) {
            TurnHudPayload.Entry e = entries.get(i);
            boolean mine = e.entityId() == myId;
            int color = e.current() ? GOLD : mine ? AQUA : WHITE;
            if (e.current()) g.drawString(font, marker, x, y, GOLD);
            String init = Integer.toString(e.initiative());
            g.drawString(font, init, x + markerW + initW - font.width(init), y, color);
            g.drawString(font, names.get(i - first), x + markerW + initW + 6, y, color);
            String hp = hpText(e);
            g.drawString(font, hp, x + width - font.width(hp), y, hpColor(e));
            y += LINE;
        }
        if (more != null) g.drawString(font, more, x, y, GRAY);
    }

    private static Component nameOf(TurnHudPayload.Entry e, int myId) {
        Component name = e.name() == null ? Component.literal("?") : e.name();
        if (e.entityId() != myId) return name;
        return Component.empty().append(name).append(" ").append(Component.translatable("ewbattlemap.hud.you"));
    }

    private static String hpText(TurnHudPayload.Entry e) {
        return e.maxHp() <= 0 ? "" : Component.translatable("ewbattlemap.hud.hp", e.hp(), e.maxHp()).getString();
    }

    private static int hpColor(TurnHudPayload.Entry e) {
        if (e.maxHp() <= 0) return WHITE;
        double f = (double) e.hp() / e.maxHp();
        return f > 0.5 ? GREEN : f > 0.25 ? YELLOW : RED;
    }

    private static String clip(Font font, String s, int maxWidth) {
        if (font.width(s) <= maxWidth) return s;
        String ellipsis = "...";
        return font.plainSubstrByWidth(s, maxWidth - font.width(ellipsis)) + ellipsis;
    }

    // ---------------------------------------------------------------- bottom-centre: turn panel

    private static void renderTurnPanel(GuiGraphics g, Minecraft mc, TurnHudPayload state) {
        Font font = mc.font;
        List<Line> lines = new ArrayList<>();
        ActionBarHud.Layout bar = ActionBarHud.Layout.EMPTY;
        if (state.myTurn()) {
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
        // Vanilla's action bar message sits at guiHeight - max(68, max(left, right) + 9), text from -4 to +5
        // (Gui.renderOverlayMessage). Stay above it so failure replies remain readable.
        int barsTop = Math.max(mc.gui.leftHeight, mc.gui.rightHeight);
        int actionBarY = g.guiHeight() - Math.max(68, barsTop + 9);
        int bottom = actionBarY - 4 - 4;
        int top = bottom - lines.size() * LINE - 1 - barH;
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
