package io.github.ew2266.battlemap.client.camera;

import io.github.ew2266.battlemap.client.config.BattleMapClientConfig;
import io.github.ew2266.battlemap.client.tactical.TacticalState;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * State and logic of the top-down tactical camera, spike S3 "Tier 1: events only" (third-person-back camera driven
 * by NeoForge events). Client thread only. Listeners live in {@link TacticalCameraEvents}.
 *
 * <p>The camera orbits the player's eye: our own yaw and pitch (right drag) and our own
 * zoom distance, moved sideways by middle drag ({@link #pan}). {@code CameraMixin} applies the pan and turns off vanilla's
 * collision; {@link Cutaway} hides what is in the way.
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
    /** Looking down, degrees. Starts at the configured pitch; a tilt by the player is kept until they leave the game. */
    private static double targetPitch = Double.NaN;
    private static double pitch = DEFAULT_PITCH;
    private static final double MIN_PITCH = 25.0;
    private static final double MAX_PITCH = 90.0;
    private static double targetDistance = DEFAULT_DISTANCE;
    private static double distance = DEFAULT_DISTANCE;
    /** How far the view is dragged away from the player, horizontally, in blocks: wanted and smoothed. */
    private static final double MAX_PAN = 32.0;
    private static Vec3 targetPan = Vec3.ZERO;
    private static Vec3 pan = Vec3.ZERO;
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
        if (Double.isNaN(targetPitch)) targetPitch = configPitch();
        pitch = targetPitch;
        double[] range = distanceRange();
        distance = targetDistance = Mth.clamp(configDistance(), range[0], range[1]);
        lastFrameNanos = 0;
        pan = targetPan = Vec3.ZERO;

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
        TacticalState.cameraRayOrigin = null;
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
        pitch += (targetPitch - pitch) * yawAlpha;
        pan = pan.add(targetPan.subtract(pan).scale(zoomAlpha));
        yaw = Mth.wrapDegrees(yaw);
        targetYaw = Mth.wrapDegrees(targetYaw);
    }

    /** Sideways turns the camera, up and down tilts it (down = look more from above), like looking around. */
    static void rotateByPixels(double dx, double dy) {
        targetYaw += dx * DRAG_DEGREES_PER_PIXEL;
        if (Minecraft.getInstance().options.invertYMouse().get()) dy = -dy;
        targetPitch = Mth.clamp(targetPitch + dy * DRAG_DEGREES_PER_PIXEL, MIN_PITCH, MAX_PITCH);
    }

    /** Back to the configured tilt (logout). */
    static void forgetTilt() {
        targetPitch = Double.NaN;
    }

    /** Moves the view so that the ground stays under the cursor: {@code dx}, {@code dy} in screen pixels, y down. */
    static void panByPixels(double dx, double dy) {
        Minecraft mc = Minecraft.getInstance();
        int height = mc.getWindow().getScreenHeight();
        if (height <= 0) return;
        double blocks = 2 * distance * Math.tan(Math.toRadians(mc.options.fov().get()) / 2) / height;
        double rad = Math.toRadians(yaw);
        double right = -dx * blocks;
        double forward = dy * blocks / Math.sin(Math.toRadians(pitch()));
        Vec3 next = targetPan.add(-Math.cos(rad) * right - Math.sin(rad) * forward, 0,
            -Math.sin(rad) * right + Math.cos(rad) * forward);
        targetPan = next.length() > MAX_PAN ? next.normalize().scale(MAX_PAN) : next;
        pan = targetPan; // no lag behind the hand
    }

    /** Glides back to the player. */
    static void recenter() {
        targetPan = Vec3.ZERO;
    }

    public static Vec3 pan() {
        return pan;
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

    /** Current (smoothed) angle looking down, in degrees. */
    public static float pitch() {
        return (float) pitch;
    }

    private static double configPitch() {
        try {
            return BattleMapClientConfig.CAMERA_PITCH.get();
        } catch (IllegalStateException notLoaded) {
            return DEFAULT_PITCH;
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
