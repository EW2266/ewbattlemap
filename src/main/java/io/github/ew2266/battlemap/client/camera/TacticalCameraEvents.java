package io.github.ew2266.battlemap.client.camera;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.client.hud.TurnKeyBindings;
import io.github.ew2266.battlemap.client.tactical.TacticalState;
import io.github.ew2266.battlemap.server.sync.SyncedTurnState;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Listeners of the tactical camera (spike S3, Tier 1). Client only. */
public final class TacticalCameraEvents {
    /** Toggle key, default V (unbound in vanilla: Options.java L506-541 key list). */
    public static final KeyMapping TOGGLE = new KeyMapping("key.ewbattlemap.tactical_camera", KeyConflictContext.IN_GAME,
        InputConstants.Type.KEYSYM, InputConstants.KEY_V, TurnKeyBindings.CATEGORY);

    private TacticalCameraEvents() { }

    @EventBusSubscriber(modid = BattleMapMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModEvents {
        private ModEvents() { }

        @SubscribeEvent
        public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
            event.register(TOGGLE);
        }
    }

    @EventBusSubscriber(modid = BattleMapMod.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
    public static final class GameEvents {
        private static boolean lastInCombat;
        private static boolean lastMyTurn;

        private GameEvents() { }

        // ---- lifecycle, toggle, auto mode ----

        /** Post: vanilla's F5 handling (handleKeybinds, Minecraft.java L1849) runs between Pre and Post. */
        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            if (player == null || mc.level == null) {
                while (TOGGLE.consumeClick()) { }
                if (TacticalCamera.isActive()) TacticalCamera.deactivate(false);
                Cutaway.tick(false);
                lastInCombat = false;
                return;
            }
            boolean inCombat = SyncedTurnState.inCombat();
            if (mc.screen instanceof DeathScreen || player.isDeadOrDying()) {
                while (TOGGLE.consumeClick()) { }
                if (TacticalCamera.isActive()) TacticalCamera.deactivate(false);
                Cutaway.tick(false);
                lastInCombat = inCombat;
                return;
            }

            while (TOGGLE.consumeClick()) TacticalCamera.toggleManual();

            if (inCombat && !lastInCombat) {
                if (!TacticalCamera.isActive() && TacticalCamera.autoInCombat()) TacticalCamera.activate(true);
            } else if (!inCombat && lastInCombat) {
                if (TacticalCamera.isActive() && TacticalCamera.isAutoActivated()) TacticalCamera.deactivate(true);
            }
            lastInCombat = inCombat;

            TacticalCamera.reassertCameraType();
            TacticalCamera.payOwedGrab();

            // Back to the player when their turn starts and while they walk.
            boolean myTurn = inCombat && SyncedTurnState.current().myTurn();
            Input input = player.input;
            if (myTurn && !lastMyTurn || TacticalState.followingPath || input.up || input.down || input.left || input.right) {
                TacticalCamera.recenter();
            }
            lastMyTurn = myTurn;
            Cutaway.tick(TacticalCamera.isActive());
        }

        @SubscribeEvent
        public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
            TacticalCamera.deactivate(false);
            TacticalCamera.forgetTilt();
            lastInCombat = false;
        }

        /** Respawn and dimension change create a new LocalPlayer (ClientPlayerNetworkEvent.Clone). */
        @SubscribeEvent
        public static void onClone(ClientPlayerNetworkEvent.Clone event) {
            TacticalCamera.deactivate(true);
            lastInCombat = SyncedTurnState.inCombat();
        }

        // ---- per frame: mouse release, drag, smoothing ----

        @SubscribeEvent
        public static void onFrame(RenderFrameEvent.Pre event) {
            if (!TacticalCamera.isActive()) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) return;
            if (mc.screen == null && mc.getOverlay() == null) {
                // Something re-grabbed the mouse (a closed screen: Minecraft.setScreen L1066-1067; pause screen ...).
                if (mc.mouseHandler.isMouseGrabbed()) {
                    mc.mouseHandler.releaseMouse();
                    TacticalCameraMouse.reanchor();
                }
                TacticalCameraMouse.frame();
            } else {
                TacticalCameraMouse.reset();
            }
            TacticalCamera.frame();
        }

        // ---- camera ----

        @SubscribeEvent
        public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
            if (!TacticalCamera.isActive()) return;
            event.setYaw(TacticalCamera.yaw());
            event.setPitch(TacticalCamera.pitch());
            event.setRoll(0.0F);
        }

        @SubscribeEvent
        public static void onCameraDistance(CalculateDetachedCameraDistanceEvent event) {
            if (!TacticalCamera.isActive()) return;
            // Camera.setup multiplies the result by the entity scale (Camera.java L68): undo it, zoom is in blocks.
            float scale = Math.max(0.05F, event.getEntityScalingFactor());
            event.setDistance(TacticalCamera.distance() / scale);
        }

        @SubscribeEvent
        public static void onScroll(InputEvent.MouseScrollingEvent event) {
            if (!TacticalCamera.isActive()) return;
            // Only posted with no screen open (MouseHandler.java L182); cancelling keeps the hotbar slot.
            if (event.getScrollDeltaY() != 0) TacticalCamera.zoom(event.getScrollDeltaY());
            event.setCanceled(true);
        }

        @SubscribeEvent
        public static void onMouseButton(InputEvent.MouseButton.Pre event) {
            if (!TacticalCamera.isActive()) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen != null || mc.getOverlay() != null || mc.player == null) return;
            // Cancelling returns before grabMouse and before KeyMapping.set/click (MouseHandler.java L87-135).
            event.setCanceled(true);
            TacticalCameraMouse.onButton(event.getButton(), event.getAction());
        }

        @SubscribeEvent
        public static void onBlockHighlight(RenderHighlightEvent.Block event) {
            if (TacticalCamera.isActive()) event.setCanceled(true);
        }

        // ---- cursor ray ----

        /**
         * AFTER_SKY is the first stage of the frame (LevelRenderer.java L964), so every later stage sees this frame's
         * ray. Its model-view matrix is the camera rotation only (GameRenderer.java L1272-1277) and the projection
         * already contains view bobbing, hurt shake and nausea (L1250-1271), so the ray matches what is drawn.
         */
        @SubscribeEvent
        public static void onRenderStage(RenderLevelStageEvent event) {
            if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY || !TacticalCamera.isActive()) return;
            Minecraft mc = Minecraft.getInstance();
            Window window = mc.getWindow();
            int w = window.getScreenWidth();
            int h = window.getScreenHeight();
            if (w <= 0 || h <= 0) return;
            // Cursor in window (screen) coordinates, origin top-left; GL viewport origin is bottom-left.
            float mx = (float) mc.mouseHandler.xpos();
            float my = (float) (h - mc.mouseHandler.ypos());
            Matrix4f viewProj = new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix());
            Vector3f origin = new Vector3f();
            Vector3f dir = new Vector3f();
            viewProj.unprojectRay(mx, my, new int[] {0, 0, w, h}, origin, dir);
            if (!Float.isFinite(dir.x) || !Float.isFinite(dir.y) || !Float.isFinite(dir.z) || dir.lengthSquared() < 1.0e-12F) {
                return;
            }
            dir.normalize();
            Vec3 cam = event.getCamera().getPosition();
            Vec3 from = new Vec3(cam.x + origin.x, cam.y + origin.y, cam.z + origin.z);
            TacticalState.cursorRayDirection = new Vec3(dir.x, dir.y, dir.z);
            TacticalState.cameraRayOrigin = from;
            TacticalState.cursorRayOrigin = Cutaway.leave(from, TacticalState.cursorRayDirection);
        }

        // ---- camera-relative WASD ----

        /** HIGH: the movement gate (client.movement, NORMAL) must clamp after us. */
        @SubscribeEvent(priority = EventPriority.HIGH)
        public static void onMovementInput(MovementInputUpdateEvent event) {
            if (!TacticalCamera.isActive() || TacticalState.followingPath) return;
            if (!(event.getEntity() instanceof LocalPlayer player) || player.isPassenger()) return;
            // Locked off-turn or out of movement: don't turn the player in place (the movement gate zeroes the input next).
            if (io.github.ew2266.battlemap.server.movement.SyncedMovementState.isLocked()
                || io.github.ew2266.battlemap.server.movement.SyncedMovementState.isInTurn()
                    && io.github.ew2266.battlemap.server.movement.SyncedMovementState.predictedRemaining() <= 0) return;
            Input input = event.getInput();
            float left = input.leftImpulse;
            float forward = input.forwardImpulse;
            double magnitude = Math.min(1.0, Math.sqrt(left * left + forward * forward));
            if (magnitude < 1.0e-4) return;
            // Same transform as Entity.getInputVector (Entity.java L1401-1410), with the camera's yaw.
            double rad = Math.toRadians(TacticalCamera.yaw());
            double sin = Math.sin(rad);
            double cos = Math.cos(rad);
            double dx = left * cos - forward * sin;
            double dz = forward * cos + left * sin;
            float target = (float) Math.toDegrees(Math.atan2(-dx, dz));
            // Relative to the previous-tick values so render interpolation takes the short way round.
            float yRot = player.yRotO + Mth.wrapDegrees(target - player.yRotO);
            player.setYRot(yRot);
            player.yHeadRot = player.yHeadRotO + Mth.wrapDegrees(target - player.yHeadRotO);
            player.yBodyRot = player.yBodyRotO + Mth.wrapDegrees(target - player.yBodyRotO);
            input.forwardImpulse = (float) magnitude;
            input.leftImpulse = 0.0F;
        }
    }
}
