package io.github.ew2266.battlemap.client.hud;

import io.github.ew2266.battlemap.client.tactical.ActionSelection;
import io.github.ew2266.battlemap.client.tactical.TacticalState;
import io.github.ew2266.battlemap.server.action.ActionBarPayload;
import io.github.ew2266.battlemap.server.action.ActionKind;
import io.github.ew2266.battlemap.server.action.LeapAction;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The action buttons inside the turn panel on the right (docs/proposals/action-bar.md), top to bottom. One per synced
 * entry: cost strip (gold = action, aqua = bonus action), key (tactical view only), item icon, short name; greyed
 * with the reason as tooltip when disabled. Last frame's button rectangles are kept for click hit-testing.
 * Client thread only.
 */
public final class ActionBarHud {
    static final int ICON = 16;
    static final int BTN_H = 18;
    static final int GAP = 1;
    private static final int KEY_X = 4;
    private static final int KEY_W = 13;
    private static final int ICON_X = KEY_X + KEY_W + 1;
    private static final int NAME_X = ICON_X + ICON + 3;
    static final int COST_ACTION = 0xFFFFAA00;
    static final int COST_BONUS = 0xFF55FFFF;
    private static final int BTN_BG = 0xA0202020;
    private static final int BTN_BG_HOVER = 0xC0404040;
    private static final int BTN_BG_SELECTED = 0xC0305030;
    private static final int DISABLED_SHADE = 0xA0000000;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFF808080;
    private static final int KEY = 0xFFFFFF55;
    /** Shown for entries without an item (client-side icons only). */
    private static final ItemStack JUMP_ICON = new ItemStack(Items.RABBIT_FOOT);
    private static final ItemStack DASH_ICON = new ItemStack(Items.FEATHER);
    private static final ItemStack END_TURN_ICON = new ItemStack(Items.CLOCK);

    record Button(int index, int x, int y, int w, int h) {
        boolean contains(double px, double py) {
            return px >= x && px < x + w && py >= y && py < y + h;
        }
    }

    /** Laid-out bar, positions relative to its top-left corner. */
    record Layout(List<Button> buttons, List<ActionBarPayload.Entry> entries, int width, int height) {
        static final Layout EMPTY = new Layout(List.of(), List.of(), 0, 0);
    }

    /** Rectangles drawn last frame (absolute GUI coordinates), and the whole panel. */
    private static volatile List<Button> lastButtons = List.of();
    private static volatile int[] lastPanel;
    private static volatile int[] turnList;

    private ActionBarHud() { }

    // ---- hit testing (used by client.tactical) ----------------------------------------------------------------

    /** Index of the bar button at GUI coordinates, or -1. */
    public static int buttonAt(double guiX, double guiY) {
        for (Button b : lastButtons) if (b.contains(guiX, guiY)) return b.index();
        return -1;
    }

    /** True if the point is over the turn panel or turn list drawn last frame (so world hover can ignore it). */
    public static boolean overPanel(double guiX, double guiY) {
        return inside(lastPanel, guiX, guiY) || inside(turnList, guiX, guiY);
    }

    static boolean inside(int[] p, double guiX, double guiY) {
        return p != null && guiX >= p[0] && guiX < p[2] && guiY >= p[1] && guiY < p[3];
    }

    /**
     * Hotbar slot (0-8) at GUI coordinates, or -1. Geometry of Gui.renderItemHotbar (Gui.java L636-643, L657-658):
     * the 182x22 bar starts at guiWidth/2 - 91, guiHeight - 22; slots are 20 px apart, first slot 1 px in.
     */
    public static int hotbarSlotAt(double guiX, double guiY) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui) return -1;
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        int left = w / 2 - 91;
        if (guiY < h - 22 || guiY >= h || guiX < left + 1 || guiX >= left + 181) return -1;
        int slot = (int) ((guiX - left - 1) / 20);
        return slot >= 0 && slot < 9 ? slot : -1;
    }

    /** Mouse in GUI coordinates (MouseHandler.java L94-95), or null while the mouse is grabbed (no cursor). */
    public static double[] mouseGui(Minecraft mc) {
        if (mc.mouseHandler.isMouseGrabbed()) return null;
        int sw = mc.getWindow().getScreenWidth();
        int sh = mc.getWindow().getScreenHeight();
        if (sw <= 0 || sh <= 0) return null;
        return new double[] {
            mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / sw,
            mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / sh};
    }

    static void forget() {
        lastButtons = List.of();
        lastPanel = null;
    }

    /** The turn list drawn last frame, or null: clicks there don't reach the world either. */
    static void setTurnList(int[] rect) {
        turnList = rect;
    }

    static void setPanel(int x0, int y0, int x1, int y1) {
        lastPanel = new int[] {x0, y0, x1, y1};
    }

    // ---- layout and drawing -----------------------------------------------------------------------------------

    /** Lays the entries out top to bottom, at least {@code minWidth} wide; more columns if they don't fit {@code maxHeight}. */
    static Layout layout(Font font, List<ActionBarPayload.Entry> entries, int minWidth, int maxHeight) {
        if (entries.isEmpty()) return Layout.EMPTY;
        int rows = Math.clamp((maxHeight + GAP) / (BTN_H + GAP), 1, entries.size());
        int columns = (entries.size() + rows - 1) / rows;
        int w = (minWidth - GAP * (columns - 1) + columns - 1) / columns;
        for (ActionBarPayload.Entry e : entries) w = Math.max(w, NAME_X + font.width(name(e.kind())) + 4);
        List<Button> buttons = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            buttons.add(new Button(i, i / rows * (w + GAP), i % rows * (BTN_H + GAP), w, BTN_H));
        }
        return new Layout(buttons, entries, columns * (w + GAP) - GAP, rows * (BTN_H + GAP) - GAP);
    }

    /** Draws the bar with its top-left at (ox, oy); returns the index of the hovered button, or -1. */
    static int render(GuiGraphics g, Minecraft mc, Layout layout, int ox, int oy) {
        Font font = mc.font;
        double[] mouse = cursorFree(mc) ? mouseGui(mc) : null;
        boolean keysLive = TacticalState.cameraActive;
        int hovered = -1;
        List<Button> absolute = new ArrayList<>(layout.buttons().size());
        for (Button rel : layout.buttons()) {
            Button b = new Button(rel.index(), ox + rel.x(), oy + rel.y(), rel.w(), rel.h());
            absolute.add(b);
            ActionBarPayload.Entry e = layout.entries().get(b.index());
            boolean hover = mouse != null && b.contains(mouse[0], mouse[1]);
            if (hover) hovered = b.index();
            boolean selected = ActionSelection.isSelected(e);
            g.fill(b.x(), b.y(), b.x() + b.w(), b.y() + b.h(), selected ? BTN_BG_SELECTED : hover ? BTN_BG_HOVER : BTN_BG);
            if (selected) g.renderOutline(b.x() - 1, b.y() - 1, b.w() + 2, b.h() + 2, WHITE);

            ItemStack icon = icon(e);
            int ix = b.x() + ICON_X;
            int iy = b.y() + 1;
            if (!icon.isEmpty()) g.renderItem(icon, ix, iy);
            // renderItem draws at z 150+ (GuiGraphics.java L1255): overlays go above it.
            g.pose().pushPose();
            g.pose().translate(0.0F, 0.0F, 250.0F);
            if (!e.enabled()) g.fill(b.x(), b.y(), b.x() + b.w(), b.y() + b.h(), DISABLED_SHADE);
            KeyMapping key = keysLive ? ActionKeys.of(b.index(), e.kind() == ActionKind.END_TURN) : null;
            if (key != null) drawKey(g, font, key.getTranslatedKeyMessage(), b, e.enabled() ? KEY : GRAY);
            Component name = name(e.kind());
            g.drawString(font, name, b.x() + NAME_X, b.y() + 5,
                e.enabled() ? WHITE : GRAY);
            int cost = costColor(e.cost());
            if (cost != 0) g.fill(b.x(), b.y(), b.x() + 2, b.y() + b.h(), cost);
            g.pose().popPose();
        }
        lastButtons = List.copyOf(absolute);
        return hovered;
    }

    /** Tooltip for the hovered button; call after everything else of the panel is drawn. */
    static void renderTooltip(GuiGraphics g, Minecraft mc, Layout layout, int index) {
        if (index < 0 || index >= layout.entries().size()) return;
        double[] mouse = cursorFree(mc) ? mouseGui(mc) : null;
        if (mouse == null) return;
        ActionBarPayload.Entry e = layout.entries().get(index);
        List<Component> lines = new ArrayList<>();
        lines.add(name(e.kind()).copy().withStyle(ChatFormatting.WHITE));
        if (!e.icon().isEmpty()) {
            lines.add(e.icon().getHoverName().copy().withStyle(ChatFormatting.GRAY)
                .append(e.offHand() ? Component.literal(" ").append(Component.translatable("ewbattlemap.actionbar.from_off_hand")) : Component.empty()));
        } else if (e.kind() == ActionKind.ATTACK) {
            lines.add(Component.translatable("ewbattlemap.actionbar.unarmed").withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable(descKey(e.kind())).withStyle(ChatFormatting.GRAY));
        switch (e.cost()) {
            case ACTION -> lines.add(Component.translatable("ewbattlemap.actionbar.cost.action").withStyle(ChatFormatting.GOLD));
            case BONUS_ACTION -> lines.add(Component.translatable("ewbattlemap.actionbar.cost.bonus_action").withStyle(ChatFormatting.AQUA));
            case NONE -> lines.add(Component.translatable("ewbattlemap.actionbar.cost.none").withStyle(ChatFormatting.GRAY));
        }
        if (e.kind() == ActionKind.JUMP) {
            lines.add(Component.translatable("ewbattlemap.actionbar.jump.range", LeapAction.blocks(e.range())).withStyle(ChatFormatting.GRAY));
        }
        if (!e.enabled()) {
            Component reason = e.reason() == null || e.reason().getString().isEmpty()
                ? Component.translatable("ewbattlemap.actionbar.unavailable") : e.reason();
            lines.add(reason.copy().withStyle(ChatFormatting.RED));
        }
        KeyMapping key = TacticalState.cameraActive ? ActionKeys.of(index, e.kind() == ActionKind.END_TURN) : null;
        if (key != null) {
            lines.add(Component.translatable("ewbattlemap.actionbar.key", key.getTranslatedKeyMessage()).withStyle(ChatFormatting.YELLOW));
        }
        g.pose().pushPose();
        g.pose().translate(0.0F, 0.0F, 300.0F);
        g.renderTooltip(mc.font, lines, Optional.empty(), (int) mouse[0], (int) mouse[1]);
        g.pose().popPose();
    }

    /** Targeting hint line, or null when nothing is selected. */
    static Component targetingHint() {
        ActionSelection.Selected s = ActionSelection.selected();
        if (s == null) return null;
        String what = s.takesCell() ? "ewbattlemap.actionbar.target.cell" : !s.takesCreature() ? "ewbattlemap.actionbar.target.block" : s.takesBlock()
            ? "ewbattlemap.actionbar.target.creature_or_block" : "ewbattlemap.actionbar.target.creature";
        return Component.translatable("ewbattlemap.actionbar.targeting", name(s.kind()), Component.translatable(what));
    }

    static boolean cursorFree(Minecraft mc) {
        return mc.screen == null ? TacticalState.cameraActive : mc.screen instanceof ChatScreen;
    }

    public static Component name(ActionKind kind) {
        return Component.translatable("ewbattlemap.actionbar." + kind.name().toLowerCase(Locale.ROOT));
    }

    private static String descKey(ActionKind kind) {
        return "ewbattlemap.actionbar." + kind.name().toLowerCase(Locale.ROOT) + ".desc";
    }

    private static int costColor(ActionKind.Cost cost) {
        return switch (cost) {
            case ACTION -> COST_ACTION;
            case BONUS_ACTION -> COST_BONUS;
            case NONE -> 0;
        };
    }

    private static ItemStack icon(ActionBarPayload.Entry e) {
        if (e.icon() != null && !e.icon().isEmpty()) return e.icon();
        return switch (e.kind()) {
            case JUMP -> JUMP_ICON;
            case DASH -> DASH_ICON;
            case END_TURN -> END_TURN_ICON;
            default -> ItemStack.EMPTY;
        };
    }

    /** Left of the icon; long names (Space) are shrunk to fit. */
    private static void drawKey(GuiGraphics g, Font font, Component key, Button b, int color) {
        float scale = Math.clamp((float) KEY_W / Math.max(1, font.width(key)), 0.4F, 1.0F);
        g.pose().pushPose();
        g.pose().translate(b.x() + KEY_X, b.y() + (b.h() - 8 * scale) / 2, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(font, key, 0, 0, color);
        g.pose().popPose();
    }
}
