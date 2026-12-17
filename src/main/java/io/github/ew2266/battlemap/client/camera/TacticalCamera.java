package io.github.ew2266.battlemap.client.camera;

import io.github.ew2266.battlemap.client.config.BattleMapClientConfig;
import io.github.ew2266.battlemap.client.tactical.TacticalState;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.util.Mth;

/**
 * State and logic of the top-down tactical camera, spike S3 "Tier 1: events only" (third-person-back camera driven
 * by NeoForge events, no mixin/AT). Client thread only. Listeners live in {@link TacticalCameraEvents}.
 *
 * <p>The camera orbits the player's eye: our own yaw (free, rotated by right/middle drag), the configured pitch and
 * our own zoom distance. Vanilla's collision clamp (private {@code Camera.getMaxZoom}, Camera.java L83-102) still
 * pulls it in under roofs and trees.
 */
public final class TacticalCamera {
    /** Fallbacks if the client config is not loaded yet (same as the spec defaults). */
    private static final double DEFAULT_PITCH = 60.0;
    private static final double DEFAULT_DISTANCE = 12.0;
    private static final double DEFAULT_MIN = 4.0;
    private static final double DEFAULT_MAX = 24.0;

    /** Smoothing rates (per second) for the frame lerp of zoom and yaw. */
    private static final double ZOOM_RATE = 12.0;
    private static final double YAW_RATE = 20.0;
    /** Degrees of camera yaw per screen pixel of drag. */
    private static final double DRAG_DEGREES_PER_PIXEL = 0.4;

    private static boolean active;
    /** Turned on by combat start (not by the player): only then does combat end turn it off. */
    private static boolean autoActivated;
    private static CameraType previousType = CameraType.FIRST_PERSON;

    private static double targetYaw;
    private static double yaw;
    private static double targetDistance = DEFAULT_DISTANCE;
    private static double distance = DEFAULT_DISTANCE;
    private static long lastFrameNanos;

    /** The mouse should be grabbed again as soon as possible (deactivated while the window was unfocused). */
    private static boolean owedGrab;

    private TacticalCamera() { }

    public static boolean isActive() {
        return active;
    }

    public static boolean isAutoActivated() {
        return autoActivated;
    }

    // ---- on / off ----

    /** Turns the camera on. {@code auto}: by combat start rather than the key. No-op when already on. */
    static void activate(boolean auto) {
        Minecraft mc = Minecraft.getInstance();
        if (active || mc.player == null || mc.level == null) return;
        Options options = mc.options;
        previousType = options.getCameraType();
        active = true;
        autoActivated = auto;
        owedGrab = false;

        yaw = targetYaw = Mth.wrapDegrees(mc.player.getYRot());
        double[] range = distanceRange();
        distance = targetDistance = Mth.clamp(configDistance(), range[0], range[1]);
        lastFrameNanos = 0;

        // A vanilla mouse key held when we turn on would stay down: we cancel its release. keyUse.isDown() is not
        // gated on a grabbed mouse (Minecraft.java L2043), so a stuck use key would keep using the item.
        options.keyAttack.setDown(false);
        options.keyUse.setDown(false);
        options.keyPickItem.setDown(false);

        setCameraType(mc, CameraType.THIRD_PERSON_BACK);
        TacticalState.cameraActive = true;
        TacticalCameraMouse.reset();
        if (mc.screen == null) mc.mouseHandler.releaseMouse();
    }

    /**
     * Turns the camera off and restores the previous camera type. {@code regrab}: grab the mouse again (only when no
     * screen is open; MouseHandler.grabMouse calls setScreen(null), MouseHandler.java L369-385). Logout and death
     * paths pass false.
     */
    static void deactivate(boolean regrab) {
        Minecraft mc = Minecraft.getInstance();
        TacticalState.cameraActive = false;
        TacticalState.cursorRayOrigin = null;
        TacticalState.cursorRayDirection = null;
        TacticalCameraMouse.reset();
        if (!active) return;
        active = false;
        autoActivated = false;
        if (mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK) {
            setCameraType(mc, previousType);
        }
        if (regrab && mc.level != null && mc.screen == null && mc.getOverlay() == null) {
            mc.mouseHandler.grabMouse(); // does nothing while the window is unfocused (MouseHandler L369-370)
        }
        // Still released (unfocused window, death without a death screen, ...): grab later, see payOwedGrab.
        owedGrab = !mc.mouseHandler.isMouseGrabbed();
    }

    /** Manual toggle (key). A manual choice is never undone by combat end. */
    static void toggleManual() {
        if (active) {
            deactivate(true);
        } else {
            activate(false);
        }
    }

    /** Same as vanilla's F5 handler (Minecraft.handleKeybinds L1939-1947). */
    private static void setCameraType(Minecraft mc, CameraType type) {
        CameraType old = mc.options.getCameraType();
        if (old == type) return;
        mc.options.setCameraType(type);
        if (old.isFirstPerson() != type.isFirstPerson()) {
            mc.gameRenderer.checkEntityPostEffect(type.isFirstPerson() ? mc.getCameraEntity() : null);
        }
        mc.levelRenderer.needsUpdate();
    }

    /** Every client tick while active: keep THIRD_PERSON_BACK even if F5 changed it (handleKeybinds runs before Post). */
    static void reassertCameraType() {
        Minecraft mc = Minecraft.getInstance();
        if (active) setCameraType(mc, CameraType.THIRD_PERSON_BACK);
    }

    /** While inactive with no screen: grab the mouse we released, once the window has focus again. */
    static void payOwedGrab() {
        if (!owedGrab || active) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            owedGrab = false;
            return;
        }
        if (mc.mouseHandler.isMouseGrabbed()) {
            owedGrab = false;
        } else if (mc.screen == null && mc.getOverlay() == null && mc.isWindowActive()) {
            mc.mouseHandler.grabMouse();
            owedGrab = !mc.mouseHandler.isMouseGrabbed();
        }
    }

    // ---- per-frame smoothing ----

    /** Once per frame: lerp yaw and zoom towards their targets with a real-time delta. */
    static void frame() {
        long now = System.nanoTime();
        double dt = lastFrameNanos == 0 ? 0.0 : Math.min(0.1, (now - lastFrameNanos) / 1.0e9);
        lastFrameNanos = now;
        double[] range = distanceRange();
        targetDistance = Mth.clamp(targetDistance, range[0], range[1]);
        double zoomAlpha = 1.0 - Math.exp(-ZOOM_RATE * dt);
        double yawAlpha = 1.0 - Math.exp(-YAW_RATE * dt);
        distance += (targetDistance - distance) * zoomAlpha;
        yaw += Mth.wrapDegrees(targetYaw - yaw) * yawAlpha;
        yaw = Mth.wrapDegrees(yaw);
        targetYaw = Mth.wrapDegrees(targetYaw);
    }

    static void rotateByPixels(double dx) {
        targetYaw += dx * DRAG_DEGREES_PER_PIXEL;
    }

    /** Scroll up (positive) zooms in. Steps scale with the distance so zoom feels even near and far. */
    static void zoom(double scrollDelta) {
        double step = Math.max(1.0, targetDistance * 0.15);
        double[] range = distanceRange();
        targetDistance = Mth.clamp(targetDistance - Math.signum(scrollDelta) * step, range[0], range[1]);
    }

    /** Current (smoothed) camera yaw in degrees, Minecraft convention (0 = +Z, 90 = -X). */
    public static float yaw() {
        return (float) yaw;
    }

    public static float pitch() {
        try {
            return (float) (double) BattleMapClientConfig.CAMERA_PITCH.get();
        } catch (IllegalStateException notLoaded) {
            return (float) DEFAULT_PITCH;
        }
    }

    public static float distance() {
        return (float) distance;
    }

    private static double configDistance() {
        try {
            return BattleMapClientConfig.CAMERA_DISTANCE.get();
        } catch (IllegalStateException notLoaded) {
            return DEFAULT_DISTANCE;
        }
    }

    /** {min, max}, ordered (the config allows min > max). */
    private static double[] distanceRange() {
        double a;
        double b;
        try {
            a = BattleMapClientConfig.CAMERA_MIN_DISTANCE.get();
            b = BattleMapClientConfig.CAMERA_MAX_DISTANCE.get();
        } catch (IllegalStateException notLoaded) {
            a = DEFAULT_MIN;
            b = DEFAULT_MAX;
        }
        return new double[] {Math.min(a, b), Math.max(a, b)};
    }

    static boolean autoInCombat() {
        try {
            return BattleMapClientConfig.TACTICAL_AUTO_IN_COMBAT.get();
        } catch (IllegalStateException notLoaded) {
            return true;
        }
    }
}
