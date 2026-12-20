package io.github.ew2266.battlemap.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.ew2266.battlemap.client.camera.Cutaway;
import net.minecraft.client.renderer.chunk.RenderChunkRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Leaves the blocks above the cut out of the chunk meshes (Cutaway). Runs on the mesh threads. */
@Mixin(RenderChunkRegion.class)
public abstract class RenderChunkRegionMixin {
    @ModifyReturnValue(method = "getBlockState", at = @At("RETURN"))
    private BlockState ewbattlemap$cutBlocks(BlockState state, BlockPos pos) {
        return Cutaway.hides(pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @ModifyReturnValue(method = "getFluidState", at = @At("RETURN"))
    private FluidState ewbattlemap$cutFluids(FluidState state, BlockPos pos) {
        return Cutaway.hides(pos) ? Fluids.EMPTY.defaultFluidState() : state;
    }
}
