package io.github.ew2266.battlemap.client.tactical;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.client.camera.TacticalCameraEvents;
import io.github.ew2266.battlemap.client.hud.ActionBarHud;
import io.github.ew2266.battlemap.client.hud.ActionKeys;
import io.github.ew2266.battlemap.server.action.ActionBarPayload;
import io.github.ew2266.battlemap.server.action.ActionKind;
import io.github.ew2266.battlemap.server.action.RocketBlast;
import io.github.ew2266.battlemap.server.action.SyncedActionBar;
import io.github.ew2266.battlemap.server.action.UseActionPayload;
import io.github.ew2266.battlemap.server.sync.SyncedTurnState;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The action picked on the action bar (docs/proposals/action-bar.md, plan decision 2). Client thread only.
 * <ul>
 *   <li>Picking: click a bar button (tactical view, or with chat open), or its key ({@link ActionKeys}) in the tactical
 *       view on my turn.</li>
 *   <li>SELF/NONE actions are sent at once. CREATURE/CREATURE_OR_BLOCK actions enter targeting: the next left click
 *       in the tactical view picks the target ({@link TacticalInteraction}); right click or Esc cancels.</li>
 *   <li>The selection is kept as (kind, off hand), looked up again in the synced bar every tick, and dropped when the
 *       entry vanishes or is disabled, the turn ends, the tactical view closes or a screen other than chat opens.</li>
 * </ul>
 */
@EventBusSubscriber(modid = BattleMapMod.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class ActionSelection {
    /** The picked action waiting for a target. */
    public record Selected(ActionKind kind, boolean offHand) {
        boolean matches(ActionBarPayload.Entry e) {
            return e.kind() == kind && e.offHand() == offHand;
        }

        /** Shoot with a firework rocket that explodes: it has a blast preview. */
        public boolean rocketBlast() {
            LocalPlayer player = Minecraft.getInstance().player;
            return kind == ActionKind.SHOOT && player != null && RocketBlast.explodes(player,
                player.getItemInHand(offHand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND));
        }

        /** A block is a valid target too. */
        public boolean takesBlock() {
            return kind.target() == ActionKind.Target.CREATURE_OR_BLOCK || kind.target() == ActionKind.Target.BLOCK || rocketBlast();
        }

        public boolean takesCreature() {
            return kind.target() != ActionKind.Target.BLOCK && !takesCell();
        }

        /** A cell to stand on (Jump). */
        public boolean takesCell() {
            return kind.target() == ActionKind.Target.CELL;
        }
    }

    private static Selected selected;
    /** Esc was swallowed this key press: undo the sound pause pauseGame does after the cancelled setScreen. */
    private static boolean resumeSoundAfterEsc;

    private ActionSelection() { }

    /** The action waiting for a target, or null. */
    public static Selected selected() {
        return selected;
    }

    public static boolean isSelected(ActionBarPayload.Entry e) {
        Selected s = selected;
        return s != null && s.matches(e);
    }

    public static void cancel() {
        selected = null;
    }

    /** Bar keys and clicks are live: bar not empty, and my turn or (outside combat) the tactical view. */
    public static boolean barLive() {
        return (SyncedTurnState.inCombat() ? SyncedTurnState.current().myTurn() : TacticalState.cameraActive)
            && !SyncedActionBar.current().entries().isEmpty();
    }

    /** Button {@code index} of the synced bar was clicked or its key pressed. */
    public static void pick(int index) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        List<ActionBarPayload.Entry> entries = SyncedActionBar.current().entries();
        if (player == null || index < 0 || index >= entries.size() || !barLive()) return;
        ActionBarPayload.Entry e = entries.get(index);
        if (selected != null && selected.matches(e)) { // same button again: deselect
            selected = null;
            return;
        }
        if (!e.enabled()) {
            Component reason = e.reason() == null || e.reason().getString().isEmpty()
                ? Component.translatable("ewbattlemap.actionbar.unavailable") : e.reason();
            player.displayClientMessage(reason, true);
            return;
        }
        switch (e.kind().target()) {
            case SELF, NONE -> {
                selected = null;
                send(e.kind(), e.offHand(), UseActionPayload.NO_ENTITY, Optional.empty());
            }
            case CREATURE, CREATURE_OR_BLOCK, BLOCK, CELL -> {
                if (!TacticalState.cameraActive) {
                    // Only reachable with chat open in first person: no target picking there.
                    player.displayClientMessage(Component.translatable("ewbattlemap.actionbar.need_tactical",
                        TacticalCameraEvents.TOGGLE.getTranslatedKeyMessage()), true);
                    return;
                }
                TacticalInteraction.stop(); // a walk in progress would otherwise end in its old attack/use
                selected = new Selected(e.kind(), e.offHand());
            }
        }
    }

    /** How far the synced bar says I can jump, in blocks. */
    static double jumpRange() {
        for (ActionBarPayload.Entry e : SyncedActionBar.current().entries()) {
            if (e.kind() == ActionKind.JUMP) return e.range();
        }
        return 0;
    }

    /** Key of the {@code index}-th button; End turn has its own key. */
    public static void pickAction(int index) {
        List<ActionBarPayload.Entry> entries = SyncedActionBar.current().entries();
        if (index < entries.size() && entries.get(index).kind() != ActionKind.END_TURN) pick(index);
    }

    public static void pickEndTurn() {
        List<ActionBarPayload.Entry> entries = SyncedActionBar.current().entries();
        for (int i = 0; i < entries.size(); i++) if (entries.get(i).kind() == ActionKind.END_TURN) pick(i);
    }

    /** Sends the action to the server (it checks everything again). False if the server does not have the mod. */
    static boolean send(ActionKind kind, boolean offHand, int entityId, Optional<BlockPos> block) {
        Minecraft mc = Minecraft.getInstance();
        ClientPacketListener connection = mc.getConnection();
        if (mc.player == null || connection == null) return false;
        if (!connection.hasChannel(UseActionPayload.TYPE)) return false;
        PacketDistributor.sendToServer(new UseActionPayload(kind, offHand, entityId, block));
        return true;
    }

    // ---- events -----------------------------------------------------------------------------------------------

    /** Pre: before handleKeybinds (Minecraft.java L1799 / L1849), so the action keys are ours this tick. */
    @SubscribeEvent
    public static void onClientTickPre(ClientTickEvent.Pre event) {
        ActionKeys.tick();
    }

    @SubscribeEvent
    public static void onClientTickPost(ClientTickEvent.Post event) {
        if (selected == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !TacticalState.cameraActive || !barLive()
            || (mc.screen != null && !(mc.screen instanceof ChatScreen))) {
            selected = null;
            return;
        }
        for (ActionBarPayload.Entry e : SyncedActionBar.current().entries()) {
            if (selected.matches(e)) {
                if (!e.enabled()) selected = null;
                return;
            }
        }
        selected = null; // hands changed: the entry is gone
    }

    /**
     * Esc while targeting cancels the targeting instead of opening the pause menu. Esc calls Minecraft.pauseGame
     * directly (KeyboardHandler.java L460-461), before any key event (L485), so the PauseScreen opening is cancelled
     * (ScreenEvent.Opening is posted in setScreen, Minecraft.java L1043-1045). Only when Esc is physically down:
     * losing window focus also pauses (GameRenderer.java L1009).
     */
    @SubscribeEvent
    public static void onScreenOpening(ScreenEvent.Opening event) {
        if (selected == null || !(event.getNewScreen() instanceof PauseScreen) || event.getCurrentScreen() != null) return;
        Minecraft mc = Minecraft.getInstance();
        if (!InputConstants.isKeyDown(mc.getWindow().getWindow(), GLFW.GLFW_KEY_ESCAPE)) return;
        event.setCanceled(true);
        selected = null;
        resumeSoundAfterEsc = true;
    }

    /** Posted after pauseGame returned (KeyboardHandler.java L485): pauseGame pauses sounds in singleplayer even when
     * the screen was refused (Minecraft.java L1624-1625); resume them. */
    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        if (!resumeSoundAfterEsc) return;
        resumeSoundAfterEsc = false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen == null) mc.getSoundManager().resume();
    }

    /** With chat open the cursor is free in any view: bar buttons are clickable there too. */
    @SubscribeEvent
    public static void onChatClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!(event.getScreen() instanceof ChatScreen) || event.getButton() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return;
        int index = ActionBarHud.buttonAt(event.getMouseX(), event.getMouseY());
        if (index < 0) return;
        event.setCanceled(true);
        pick(index);
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        selected = null;
        resumeSoundAfterEsc = false;
        SyncedActionBar.accept(ActionBarPayload.EMPTY);
    }
}
