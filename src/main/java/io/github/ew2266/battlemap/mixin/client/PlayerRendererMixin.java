package io.github.ew2266.battlemap.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ew2266.battlemap.client.tactical.ActionAnimation;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells {@link ActionAnimation} which player is being drawn. */
@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {
    private static final String RENDER = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";

    @Inject(method = RENDER, at = @At("HEAD"))
    private void ewbattlemap$begin(AbstractClientPlayer player, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light, CallbackInfo ci) {
        ActionAnimation.beginDraw(player, partialTick);
    }

    @Inject(method = RENDER, at = @At("RETURN"))
    private void ewbattlemap$end(AbstractClientPlayer player, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light, CallbackInfo ci) {
        ActionAnimation.endDraw();
    }
}
