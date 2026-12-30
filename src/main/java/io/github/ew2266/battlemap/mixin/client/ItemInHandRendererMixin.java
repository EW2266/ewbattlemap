package io.github.ew2266.battlemap.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ew2266.battlemap.client.tactical.ActionAnimation;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** First person: vanilla's own eating, drinking, drawing and blocking hands during a bar action. */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
    @Inject(method = "renderHandsWithItems", at = @At("HEAD"))
    private void ewbattlemap$begin(float partialTick, PoseStack pose, MultiBufferSource.BufferSource buffer, LocalPlayer player, int light, CallbackInfo ci) {
        ActionAnimation.beginDraw(player, partialTick);
    }

    @Inject(method = "renderHandsWithItems", at = @At("RETURN"))
    private void ewbattlemap$end(float partialTick, PoseStack pose, MultiBufferSource.BufferSource buffer, LocalPlayer player, int light, CallbackInfo ci) {
        ActionAnimation.endDraw();
    }
}
