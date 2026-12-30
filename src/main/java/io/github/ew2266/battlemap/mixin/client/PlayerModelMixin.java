package io.github.ew2266.battlemap.mixin.client;

import io.github.ew2266.battlemap.client.tactical.ActionAnimation;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Poses of the bar actions. */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    private static final String SETUP = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V";

    @Inject(method = SETUP, at = @At("HEAD"))
    private void ewbattlemap$noSwing(LivingEntity entity, float swing, float amount, float age, float yaw, float pitch, CallbackInfo ci) {
        if (ActionAnimation.hidesSwing(entity)) ((PlayerModel<?>) (Object) this).attackTime = 0;
    }

    @Inject(method = SETUP, at = @At("TAIL"))
    private void ewbattlemap$pose(LivingEntity entity, float swing, float amount, float age, float yaw, float pitch, CallbackInfo ci) {
        ActionAnimation.pose((PlayerModel<?>) (Object) this, entity);
    }
}
