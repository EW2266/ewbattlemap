package io.github.ew2266.battlemap.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.ew2266.battlemap.client.tactical.ActionAnimation;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** {@link ItemUseMixin} for the two methods my own player overrides. */
@Mixin(LocalPlayer.class)
public abstract class LocalItemUseMixin {
    @ModifyReturnValue(method = "isUsingItem", at = @At("RETURN"))
    private boolean ewbattlemap$isUsingItem(boolean using) {
        return using || ActionAnimation.useNow((LocalPlayer) (Object) this) != null;
    }

    @ModifyReturnValue(method = "getUsedItemHand", at = @At("RETURN"))
    private InteractionHand ewbattlemap$hand(InteractionHand hand) {
        ActionAnimation.Use use = ActionAnimation.useNow((LocalPlayer) (Object) this);
        return use == null ? hand : use.hand();
    }
}
