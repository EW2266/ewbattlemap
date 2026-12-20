package io.github.ew2266.battlemap.client.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Client config ({@code config/ewbattlemap-client.toml}). Registered by BattleMapMod. Plain spec (no client classes),
 * safe to load on a dedicated server. Read the values with {@code .get()} on the client after config load.
 */
public final class BattleMapClientConfig {
    private BattleMapClientConfig() { }

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue TACTICAL_AUTO_IN_COMBAT;
    public static final ModConfigSpec.DoubleValue CAMERA_PITCH;
    public static final ModConfigSpec.DoubleValue CAMERA_DISTANCE;
    public static final ModConfigSpec.DoubleValue CAMERA_MIN_DISTANCE;
    public static final ModConfigSpec.DoubleValue CAMERA_MAX_DISTANCE;
    public static final ModConfigSpec.BooleanValue CAMERA_CUTAWAY;
    public static final ModConfigSpec.BooleanValue SHOW_PATH_PREVIEW;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Top-down tactical camera").push("tactical");
        TACTICAL_AUTO_IN_COMBAT = b.comment("Switch to the tactical camera when combat starts, and back when it ends.")
            .define("autoInCombat", true);
        CAMERA_PITCH = b.comment("Starting camera angle looking down, in degrees (90 = straight down; right-drag tilts it).")
            .defineInRange("pitch", 60.0, 30.0, 90.0);
        CAMERA_DISTANCE = b.comment("Starting camera distance from the player, in blocks (scroll to zoom).")
            .defineInRange("distance", 12.0, 2.0, 64.0);
        CAMERA_MIN_DISTANCE = b.defineInRange("minDistance", 4.0, 2.0, 64.0);
        CAMERA_MAX_DISTANCE = b.defineInRange("maxDistance", 24.0, 2.0, 64.0);
        CAMERA_CUTAWAY = b.comment("Hide roofs, cave ceilings and treetops that cover the player.")
            .define("cutaway", true);
        SHOW_PATH_PREVIEW = b.comment("Draw the dotted path to the block under the cursor.")
            .define("showPathPreview", true);
        b.pop();
        SPEC = b.build();
    }
}
