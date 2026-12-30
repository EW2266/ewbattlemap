package io.github.ew2266.battlemap.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.ew2266.battlemap.client.tactical.ActionAnimation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** While a player is drawn in the middle of a bar action, their item looks used ({@link ActionAnimation#useNow}). */
@Mixin(LivingEntity.class)
public abstract class ItemUseMixin {
    @ModifyReturnValue(method = "isUsingItem", at = @At("RETURN"))
    private boolean ewbattlemap$isUsingItem(boolean using) {
        return using || ActionAnimation.useNow((LivingEntity) (Object) this) != null;
    }

    @ModifyReturnValue(method = "getUsedItemHand", at = @At("RETURN"))
    private net.minecraft.world.InteractionHand ewbattlemap$hand(net.minecraft.world.InteractionHand hand) {
        ActionAnimation.Use use = ActionAnimation.useNow((LivingEntity) (Object) this);
        return use == null ? hand : use.hand();
    }

    @ModifyReturnValue(method = "getUseItem", at = @At("RETURN"))
    private ItemStack ewbattlemap$item(ItemStack stack) {
        LivingEntity self = (LivingEntity) (Object) this;
        ActionAnimation.Use use = ActionAnimation.useNow(self);
        return use == null ? stack : self.getItemInHand(use.hand());
    }

    @ModifyReturnValue(method = "getUseItemRemainingTicks", at = @At("RETURN"))
    private int ewbattlemap$remaining(int ticks) {
        LivingEntity self = (LivingEntity) (Object) this;
        ActionAnimation.Use use = ActionAnimation.useNow(self);
        return use == null ? ticks : Math.max(1, self.getItemInHand(use.hand()).getUseDuration(self) - use.ticks());
    }

    @ModifyReturnValue(method = "getTicksUsingItem", at = @At("RETURN"))
    private int ewbattlemap$used(int ticks) {
        ActionAnimation.Use use = ActionAnimation.useNow((LivingEntity) (Object) this);
        return use == null ? ticks : use.ticks();
    }
}
