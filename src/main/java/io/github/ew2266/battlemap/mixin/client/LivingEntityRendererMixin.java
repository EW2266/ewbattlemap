package io.github.ew2266.battlemap.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.ew2266.battlemap.client.tactical.LeapAnimation;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** No shadow left behind by a leaping or pulled creature. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @ModifyReturnValue(method = "getShadowRadius(Lnet/minecraft/world/entity/LivingEntity;)F", at = @At("RETURN"))
    private float ewbattlemap$shadow(float radius, LivingEntity entity) {
        return LeapAnimation.hidesShadow(entity) ? 0 : radius;
    }
}
