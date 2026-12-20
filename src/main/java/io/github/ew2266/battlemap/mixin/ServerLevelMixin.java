package io.github.ew2266.battlemap.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.github.ew2266.battlemap.server.effect.SpreadClock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Water, lava and fire near an encounter don't spread in real time (SpreadClock). There is no event for block ticks. */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
    @Inject(method = "tickFluid", at = @At("HEAD"), cancellable = true)
    private void ewbattlemap$holdFluid(BlockPos pos, Fluid fluid, CallbackInfo ci) {
        if (SpreadClock.hold((ServerLevel) (Object) this, pos, fluid)) ci.cancel();
    }

    @Inject(method = "tickBlock", at = @At("HEAD"), cancellable = true)
    private void ewbattlemap$holdFire(BlockPos pos, Block block, CallbackInfo ci) {
        if (SpreadClock.hold((ServerLevel) (Object) this, pos, block)) ci.cancel();
    }

    /** Lava setting things on fire around it. */
    @WrapWithCondition(method = "tickChunk", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/material/FluidState;randomTick(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"))
    private boolean ewbattlemap$lavaIgnites(FluidState state, Level level, BlockPos pos, RandomSource random) {
        return !SpreadClock.isFrozen((ServerLevel) (Object) this, pos);
    }
}
