package io.github.ew2266.battlemap.client.hud;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.client.tactical.ActionSelection;
import io.github.ew2266.battlemap.client.tactical.TacticalState;
import io.github.ew2266.battlemap.server.sync.SyncedTurnState;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import org.lwjgl.glfw.GLFW;

/**
 * Keys of the action bar (user decision 2026-12-19): Q W E R, then A S D F, and Space for End turn. They only work in the
 * tactical view, on my turn or outside a fight, and take the keys from whatever else uses them (drop, walk, inventory, ...) then; holding
 * Shift gives the normal keys back.
 */
public final class ActionKeys {
    /** Own context, so the controls screen doesn't show conflicts with the vanilla keys. */
    private static final IKeyConflictContext CONTEXT = new IKeyConflictContext() {
        @Override public boolean isActive() { return live(); }
        @Override public boolean conflicts(IKeyConflictContext other) { return this == other; }
    };

    private static final List<KeyMapping> ACTIONS = List.of(
        key(1, InputConstants.KEY_Q), key(2, InputConstants.KEY_W), key(3, InputConstants.KEY_E), key(4, InputConstants.KEY_R),
        key(5, InputConstants.KEY_A), key(6, InputConstants.KEY_S), key(7, InputConstants.KEY_D), key(8, InputConstants.KEY_F));
    private static final KeyMapping END_TURN = new KeyMapping("key.ewbattlemap.end_turn_tactical", CONTEXT,
        InputConstants.Type.KEYSYM, InputConstants.KEY_SPACE, TurnKeyBindings.CATEGORY);

    private ActionKeys() { }

    private static KeyMapping key(int number, int code) {
        return new KeyMapping("key.ewbattlemap.action_" + number, CONTEXT, InputConstants.Type.KEYSYM, code, TurnKeyBindings.CATEGORY);
    }

    /** Tactical view, my turn or no fight, no screen open and Shift not held. */
    public static boolean live() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || mc.getOverlay() != null) return false;
        if (!TacticalState.cameraActive || !ActionSelection.barLive()) return false;
        long window = mc.getWindow().getWindow();
        return !InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_SHIFT) && !InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_SHIFT);
    }

    /** The key of a bar button, or null if it has none. */
    static KeyMapping of(int index, boolean endTurn) {
        KeyMapping key = endTurn ? END_TURN : index < ACTIONS.size() ? ACTIONS.get(index) : null;
        return key == null || key.isUnbound() ? null : key;
    }

    /**
     * Before Minecraft.handleKeybinds and the player's movement: picks the pressed buttons and swallows the presses for
     * the other bindings of the same keys.
     */
    public static void tick() {
        if (!live()) {
            for (KeyMapping k : ACTIONS) while (k.consumeClick()) { }
            while (END_TURN.consumeClick()) { }
            return;
        }
        for (KeyMapping other : Minecraft.getInstance().options.keyMappings) {
            if (other == END_TURN || ACTIONS.contains(other)) continue;
            if (!(SyncedTurnState.inCombat() && sameKey(other, END_TURN)) && ACTIONS.stream().noneMatch(k -> sameKey(other, k))) continue;
            while (other.consumeClick()) { }
            other.setDown(false);
        }
        for (int i = 0; i < ACTIONS.size(); i++) {
            boolean pressed = false;
            while (ACTIONS.get(i).consumeClick()) pressed = true;
            if (pressed) ActionSelection.pickAction(i);
        }
        boolean end = false;
        while (END_TURN.consumeClick()) end = true;
        if (end) ActionSelection.pickEndTurn();
    }

    private static boolean sameKey(KeyMapping a, KeyMapping b) {
        return !b.isUnbound() && a.getKey().equals(b.getKey());
    }

    @EventBusSubscriber(modid = BattleMapMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModEvents {
        private ModEvents() { }

        @SubscribeEvent
        public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
            ACTIONS.forEach(event::register);
            event.register(END_TURN);
        }
    }
}
