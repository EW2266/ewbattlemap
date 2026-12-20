package io.github.ew2266.battlemap.mixin.client;

import io.github.ew2266.battlemap.client.camera.TacticalCamera;
import io.github.ew2266.battlemap.client.tactical.LeapAnimation;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The tactical camera passes through blocks and can be dragged away from the player. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow private Vec3 position;

    @Shadow protected abstract void setPosition(Vec3 pos);

    @Inject(method = "getMaxZoom", at = @At("HEAD"), cancellable = true)
    private void ewbattlemap$noCollision(float maxZoom, CallbackInfoReturnable<Float> cir) {
        if (TacticalCamera.isActive()) cir.setReturnValue(maxZoom);
    }

    @Inject(method = "setup", at = @At("TAIL"))
    private void ewbattlemap$pan(BlockGetter level, Entity entity, boolean detached, boolean reverse, float partialTick, CallbackInfo ci) {
        Vec3 shift = entity == null ? Vec3.ZERO : LeapAnimation.offset(entity, partialTick); // follow a leap's arc
        if (detached && TacticalCamera.isActive()) shift = shift.add(TacticalCamera.pan());
        if (shift != Vec3.ZERO) this.setPosition(this.position.add(shift));
    }
}
