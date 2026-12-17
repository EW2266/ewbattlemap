package io.github.ew2266.battlemap.tactical;

import net.minecraft.core.BlockPos;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.DaylightDetectorBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Classifies blocks for the tactical hover (common code: GameTest-checkable). */
public final class TacticalBlocks {
    private TacticalBlocks() { }

    /**
     * Whether a bare-hand use of this block does something visible: opens a menu (chests, furnaces, crafting table,
     * anvils... via {@code getMenuProvider} or a {@link MenuProvider} block entity) or toggles it (doors, trapdoors,
     * fence gates, levers, buttons, bells, ...). Iron doors/trapdoors are excluded (not openable by hand).
     */
    public static boolean isInteractable(Level level, BlockPos pos, BlockState state) {
        if (state.isAir()) return false;
        Block block = state.getBlock();
        if (block instanceof DoorBlock door) return door.type().canOpenByHand();
        if (block instanceof TrapDoorBlock) return !state.is(net.minecraft.world.level.block.Blocks.IRON_TRAPDOOR);
        if (block instanceof FenceGateBlock || block instanceof LeverBlock || block instanceof ButtonBlock
            || block instanceof BellBlock || block instanceof EnderChestBlock || block instanceof NoteBlock
            || block instanceof RepeaterBlock || block instanceof ComparatorBlock || block instanceof DaylightDetectorBlock
            || block instanceof LecternBlock || block instanceof JukeboxBlock || block instanceof CakeBlock) {
            return true;
        }
        try {
            if (state.getMenuProvider(level, pos) != null) return true;
        } catch (RuntimeException ignored) {
            // A block's menu lookup may expect server-side data; treat as not interactable.
        }
        if (state.hasBlockEntity()) {
            BlockEntity be = level.getBlockEntity(pos);
            return be instanceof MenuProvider;
        }
        return false;
    }
}
