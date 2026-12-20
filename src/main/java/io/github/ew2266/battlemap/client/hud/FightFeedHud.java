package io.github.ew2266.battlemap.client.hud;

import io.github.ew2266.battlemap.server.sync.SyncedFightFeed;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.util.FormattedCharSequence;

/** Fight messages on the right side, newest at the bottom. They fade; opening chat shows the older ones again. */
final class FightFeedHud {
    private static final int LINES = 6;
    private static final int LINES_CHAT = 14;
    private static final int LINE = 11;
    /** Below vanilla's effect icons in the top-right corner. */
    private static final int TOP = 58;
    /** Where a full feed ends. */
    static final int BOTTOM = TOP + LINES * LINE;
    private static final double SHOW_SECONDS = 7;
    private static final double FADE_SECONDS = 1;

    private FightFeedHud() { }

    /** {@code space}: left free at the right edge, for the turn panel. */
    static void render(GuiGraphics g, Minecraft mc, int space) {
        boolean chat = mc.screen instanceof ChatScreen;
        if (mc.screen != null && !chat) return;
        List<SyncedFightFeed.Line> lines = SyncedFightFeed.lines();
        int y = TOP;
        int right = g.guiWidth() - 2 - space;
        int maxWidth = g.guiWidth() / 3;
        for (int i = Math.max(0, lines.size() - (chat ? LINES_CHAT : LINES)); i < lines.size(); i++) {
            SyncedFightFeed.Line line = lines.get(i);
            double age = (System.nanoTime() - line.nanos()) / 1.0E9;
            double alpha = chat ? 1 : Math.clamp((SHOW_SECONDS + FADE_SECONDS - age) / FADE_SECONDS, 0.0, 1.0);
            if (alpha < 0.05) continue; // the font draws nearly transparent text opaque
            for (FormattedCharSequence part : mc.font.split(line.message(), maxWidth)) {
                int x = right - 4 - mc.font.width(part);
                g.fill(x - 4, y, right, y + LINE, (int) (0x90 * alpha) << 24);
                g.drawString(mc.font, part, x, y + 2, (int) (0xFF * alpha) << 24 | 0xFFFFFF);
                y += LINE;
            }
        }
    }
}
