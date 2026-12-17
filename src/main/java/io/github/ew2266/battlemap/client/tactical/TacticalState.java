package io.github.ew2266.battlemap.client.tactical;

import net.minecraft.world.phys.Vec3;

/**
 * Shared client state between the tactical camera (client.camera) and tactical interaction (client.tactical).
 * Lead-owned contract. Client thread only.
 */
public final class TacticalState {
    private TacticalState() { }

    /** Written by the camera: tactical (top-down) mode is on; the mouse cursor is free. */
    public static volatile boolean cameraActive;

    /**
     * Written by the camera every frame while active: the world-space ray under the mouse cursor (origin at the
     * camera, normalized direction). Null when inactive or not yet computed.
     */
    public static volatile Vec3 cursorRayOrigin;
    public static volatile Vec3 cursorRayDirection;

    /**
     * Written by interaction: the player is walking a clicked path. While true the camera's camera-relative WASD
     * handler leaves the movement input alone (pressing WASD should cancel the path: interaction checks that).
     */
    public static volatile boolean followingPath;

    /**
     * Click hand-off. The camera owns the mouse while active: it cancels vanilla's button handling, uses right/middle
     * drag to rotate, and forwards a left click and a right click WITHOUT drag here. Interaction registers itself.
     */
    public interface ClickListener {
        /** Left button pressed in tactical mode (the cursor ray is current). */
        void leftClick();

        /** Right button clicked (pressed and released without dragging) in tactical mode. */
        void rightClick();
    }

    public static volatile ClickListener clickListener;
}
