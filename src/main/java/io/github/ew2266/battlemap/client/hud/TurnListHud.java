package io.github.ew2266.battlemap.client.hud;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.client.tactical.LeapAnimation;
import io.github.ew2266.battlemap.server.sync.TurnHudPayload;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Turn list on the left: one card per creature with its head, health and effects. The acting creature is on top, the
 * others follow in the order they act; a line marks where the next round starts. Hovering a card names it.
 */
final class TurnListHud {
    private static final int HEAD = 22;
    private static final int CARD_W = 84;
    private static final int CARD_H = HEAD + 2;
    private static final int GAP = 2;
    private static final int INDENT = 6;
    private static final int DIVIDER_H = 10;
    private static final int EFFECT = 9;
    private static final int X = 4;
    private static final int Y = 4;
    /** Kept free below the list: chat, hotbar. */
    private static final int BOTTOM = 60;
    private static final int BG = 0x90000000;
    private static final int BG_CURRENT = 0xB0403000;
    private static final int GOLD = 0xFFFFAA00;
    private static final int BLUE = 0xFF55AAFF;
    private static final int RED = 0xFFD04040;
    private static final int GREY = 0xFF909090;
    private static final int WHITE = 0xFFFFFFFF;
    private static final ItemStack SHIELD = new ItemStack(Items.SHIELD);

    /** Mob types whose model can't be drawn here (a mod's renderer threw): a question mark instead. */
    private static final Set<EntityType<?>> BROKEN = new HashSet<>();

    private TurnListHud() { }

    static void render(GuiGraphics g, Minecraft mc, TurnHudPayload state) {
        Font font = mc.font;
        List<TurnHudPayload.Entry> entries = state.entries();
        int n = entries.size();
        int first = 0;
        for (int i = 0; i < n; i++) if (entries.get(i).current()) first = i;
        int room = g.guiHeight() - BOTTOM - Y - 11 - DIVIDER_H;
        int shown = Math.min(n, Math.max(1, room / (CARD_H + GAP)));
        double[] mouse = ActionBarHud.cursorFree(mc) ? ActionBarHud.mouseGui(mc) : null;
        TurnHudPayload.Entry hovered = null;

        int y = Y;
        g.drawString(font, Component.translatable("ewbattlemap.hud.round", state.round()), X, y, GOLD);
        y += 11;
        for (int k = 0; k < shown; k++) {
            int i = (first + k) % n;
            if (i == 0 && k > 0) {
                g.drawString(font, Component.translatable("ewbattlemap.hud.round", state.round() + 1), X, y, GREY);
                y += DIVIDER_H;
            }
            TurnHudPayload.Entry e = entries.get(i);
            int x = X + (e.current() ? INDENT : 0);
            card(g, mc, e, x, y);
            if (mouse != null && mouse[0] >= x && mouse[0] < x + CARD_W && mouse[1] >= y && mouse[1] < y + CARD_H) hovered = e;
            y += CARD_H + GAP;
        }
        if (shown < n) {
            g.drawString(font, Component.translatable("ewbattlemap.hud.more", n - shown), X, y, GREY);
            y += 10;
        }
        ActionBarHud.setTurnList(new int[] {X, Y, X + INDENT + CARD_W, y});
        if (hovered != null) tooltip(g, mc, hovered, mouse);
    }

    private static void card(GuiGraphics g, Minecraft mc, TurnHudPayload.Entry e, int x, int y) {
        LivingEntity entity = mc.level.getEntity(e.entityId()) instanceof LivingEntity l ? l : null;
        int border = e.current() ? GOLD : e.player() ? BLUE : entity instanceof Enemy ? RED : GREY;
        g.fill(x, y, x + CARD_W, y + CARD_H, e.current() ? BG_CURRENT : BG);
        head(g, mc, entity, x + 1, y + 1);
        g.renderOutline(x, y, HEAD + 2, CARD_H, border);
        if (e.dodging()) shield(g, x + HEAD - 8, y + CARD_H - 11);

        int tx = x + HEAD + 5, w = CARD_W - HEAD - 8;
        if (e.maxHp() > 0) {
            float part = Mth.clamp((float) e.hp() / e.maxHp(), 0.0F, 1.0F);
            int color = part > 0.5F ? 0xFF40C040 : part > 0.25F ? 0xFFE0C030 : 0xFFE04040;
            g.drawString(mc.font, Component.translatable("ewbattlemap.hud.hp", e.hp(), e.maxHp()), tx, y + 2, WHITE);
            g.fill(tx, y + 11, tx + w, y + 13, 0xFF303030);
            g.fill(tx, y + 11, tx + Mth.ceil(w * part), y + 13, color);
        }
        int fit = w / (EFFECT + 1);
        for (int i = 0; i < Math.min(fit, e.effects().size()); i++) {
            TurnHudPayload.Effect effect = e.effects().get(i);
            int ex = tx + i * (EFFECT + 1), ey = y + 14;
            if (i == fit - 1 && e.effects().size() > fit) {
                g.drawString(mc.font, "+" + (e.effects().size() - i), ex, ey + 1, WHITE);
                break;
            }
            g.fill(ex, ey, ex + EFFECT, ey + EFFECT, effect.effect().value().getCategory() == MobEffectCategory.HARMFUL ? 0xC0802020 : 0xC0205080);
            g.blit(ex, ey, 0, EFFECT, EFFECT, mc.getMobEffectTextures().get(effect.effect()));
        }
    }

    /** Mark of a dodging creature. */
    private static void shield(GuiGraphics g, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x, y, 200.0F); // above the head
        g.fill(0, 0, 10, 10, 0xE0205080);
        g.pose().scale(0.625F, 0.625F, 1.0F);
        g.renderItem(SHIELD, 0, 0);
        g.pose().popPose();
    }

    /** The creature's own model, cut to the area around its eyes. Invisible creatures stay invisible here too. */
    private static void head(GuiGraphics g, Minecraft mc, LivingEntity e, int x, int y) {
        g.fill(x, y, x + HEAD, y + HEAD, 0xFF2A2A34);
        if (e == null || BROKEN.contains(e.getType())) {
            g.drawString(mc.font, "?", x + HEAD / 2 - 2, y + HEAD / 2 - 4, GREY);
            return;
        }
        float size = Mth.clamp(Math.min(e.getBbWidth(), e.getBbHeight()) * 0.85F, 0.4F, 6.0F);
        float scale = HEAD * 0.75F / size;
        float body = e.yBodyRot, bodyO = e.yBodyRotO, yaw = e.getYRot(), yawO = e.yRotO, pitch = e.getXRot(), pitchO = e.xRotO;
        float headYaw = e.yHeadRot, headO = e.yHeadRotO;
        g.enableScissor(x, y, x + HEAD, y + HEAD);
        LeapAnimation.paused = true;
        try {
            float facing = 180.0F + 25.0F; // a bit from the side
            e.yBodyRot = e.yBodyRotO = e.yHeadRot = e.yHeadRotO = e.yRotO = facing;
            e.setYRot(facing);
            e.setXRot(0);
            e.xRotO = 0;
            InventoryScreen.renderEntityInInventory(g, x + HEAD / 2.0F, y + HEAD / 2.0F, scale,
                new Vector3f(0, e.getEyeHeight(), 0), new Quaternionf().rotateZ(Mth.PI), null, e);
        } catch (RuntimeException ex) {
            BROKEN.add(e.getType());
            BattleMapMod.LOGGER.warn("Can't draw {} in the turn list", e.getType(), ex);
        } finally {
            LeapAnimation.paused = false;
            e.yBodyRot = body;
            e.yBodyRotO = bodyO;
            e.setYRot(yaw);
            e.yRotO = yawO;
            e.setXRot(pitch);
            e.xRotO = pitchO;
            e.yHeadRot = headYaw;
            e.yHeadRotO = headO;
            g.disableScissor();
        }
    }

    private static void tooltip(GuiGraphics g, Minecraft mc, TurnHudPayload.Entry e, double[] mouse) {
        List<Component> lines = new ArrayList<>();
        MutableComponent name = Component.empty().append(e.name());
        if (e.entityId() == mc.player.getId()) name.append(" ").append(Component.translatable("ewbattlemap.hud.you"));
        lines.add(name);
        lines.add(Component.translatable("ewbattlemap.hud.initiative", e.initiative()).withStyle(ChatFormatting.GRAY));
        if (e.dodging()) lines.add(Component.translatable("ewbattlemap.hud.dodging").withStyle(ChatFormatting.BLUE));
        for (TurnHudPayload.Effect effect : e.effects()) {
            MutableComponent line = Component.empty().append(effect.effect().value().getDisplayName());
            if (effect.amplifier() > 0) line.append(" ").append(Component.translatable("potion.potency." + effect.amplifier()));
            if (effect.rounds() >= 0) line.append(" ").append(Component.translatable("ewbattlemap.hud.rounds_left", effect.rounds()));
            lines.add(line.withStyle(effect.effect().value().getCategory().getTooltipFormatting()));
        }
        g.pose().pushPose();
        g.pose().translate(0.0F, 0.0F, 300.0F);
        g.renderTooltip(mc.font, lines, Optional.empty(), (int) mouse[0], (int) mouse[1] + 12);
        g.pose().popPose();
    }
}
