package io.github.ew2266.battlemap.client.camera;

import io.github.ew2266.battlemap.client.tactical.TacticalState;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/**
 * Mouse buttons in tactical mode. We cancel {@code InputEvent.MouseButton.Pre}, which returns before MouseHandler
 * records isLeftPressed/isRightPressed/isMiddlePressed (MouseHandler.java L87 vs L119-126), so button state is
 * tracked here. Left press = select (forwarded at once); right press+release without dragging = move click;
 * right or middle drag = rotate the camera.
 */
final class TacticalCameraMouse {
    /** Screen-coordinate distance a right press may travel and still count as a click. */
    private static final double CLICK_SLOP = 4.0;

    private static boolean rightDown;
    private static boolean middleDown;
    private static boolean rightDragging;
    private static double pressX;
    private static double pressY;
    private static double lastX;

    private TacticalCameraMouse() { }

    static void reset() {
        rightDown = false;
        middleDown = false;
        rightDragging = false;
    }

    /** Re-anchor after the cursor jumped (releaseMouse recentres it, MouseHandler.java L387-394). */
    static void reanchor() {
        Minecraft mc = Minecraft.getInstance();
        lastX = mc.mouseHandler.xpos();
        pressX = lastX;
        pressY = mc.mouseHandler.ypos();
        // A jump is not a drag: but if the button stays down, further movement still rotates.
    }

    /** A button event while active with no screen/overlay. The caller cancels the vanilla handling. */
    static void onButton(int button, int action) {
        Minecraft mc = Minecraft.getInstance();
        double x = mc.mouseHandler.xpos();
        double y = mc.mouseHandler.ypos();
        boolean press = action == GLFW.GLFW_PRESS;
        boolean release = action == GLFW.GLFW_RELEASE;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (press) {
                TacticalState.ClickListener listener = TacticalState.clickListener;
                if (listener != null) listener.leftClick();
            }
        } else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            if (press) {
                rightDown = true;
                rightDragging = false;
                pressX = x;
                pressY = y;
                lastX = x;
            } else if (release && rightDown) {
                boolean click = !rightDragging;
                rightDown = false;
                rightDragging = false;
                if (click) {
                    TacticalState.ClickListener listener = TacticalState.clickListener;
                    if (listener != null) listener.rightClick();
                }
            }
        } else if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
            if (press) {
                middleDown = true;
                lastX = x;
            } else if (release) {
                middleDown = false;
            }
        }
    }

    /** Once per frame while active and no screen is open: drag rotation. */
    static void frame() {
        Minecraft mc = Minecraft.getInstance();
        double x = mc.mouseHandler.xpos();
        double y = mc.mouseHandler.ypos();
        if (rightDown && !rightDragging) {
            double dx = x - pressX;
            double dy = y - pressY;
            if (dx * dx + dy * dy > CLICK_SLOP * CLICK_SLOP) {
                rightDragging = true;
                lastX = pressX; // include the slop so the rotation doesn't lag the hand
            }
        }
        if (rightDragging || middleDown) {
            TacticalCamera.rotateByPixels(x - lastX);
        }
        lastX = x;
    }
}
