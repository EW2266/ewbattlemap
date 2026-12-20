package io.github.ew2266.battlemap.client.movement;

import io.github.ew2266.battlemap.tactical.LevelGridWorld;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;

/** Deep water: the player has to keep swimming up (vanilla: hold jump) to stay at the surface. */
public final class Floating {
    private Floating() { }

    /** In water with the head under it or nothing to stand on. False while wading through water 1 block deep. */
    public static boolean inDeepWater(LocalPlayer player) {
        if (!player.isInWater() || player.getAbilities().flying || player.isPassenger()) return false;
        if (player.isUnderWater()) return true;
        BlockPos below = new BlockPos(player.getBlockX(), LevelGridWorld.feetCellY(player.getY()) - 1, player.getBlockZ());
        return player.level().getBlockState(below).getCollisionShape(player.level(), below).isEmpty();
    }
}
