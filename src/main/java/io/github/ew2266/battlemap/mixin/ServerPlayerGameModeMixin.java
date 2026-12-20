package io.github.ew2266.battlemap.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.ew2266.battlemap.server.action.ItemCosts;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Placing, buckets, fire and fishing rods cost the action in an encounter (ItemCosts): events don't tell if it worked. */
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {
    @WrapOperation(method = "useItemOn", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/ItemStack;useOn(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;"))
    private InteractionResult ewbattlemap$useOn(ItemStack stack, UseOnContext context, Operation<InteractionResult> original) {
        return ItemCosts.useOn(context.getPlayer(), stack, InteractionResult.FAIL, () -> original.call(stack, context),
            InteractionResult::consumesAction);
    }

    @WrapOperation(method = "useItemOn", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/state/BlockState;useItemOn(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/ItemInteractionResult;"))
    private ItemInteractionResult ewbattlemap$lightTnt(BlockState state, ItemStack stack, Level level, Player player,
                                                       InteractionHand hand, BlockHitResult hit, Operation<ItemInteractionResult> original) {
        return ItemCosts.useItemOnBlock(player, state, stack, ItemInteractionResult.FAIL,
            () -> original.call(state, stack, level, player, hand, hit), ItemInteractionResult::consumesAction);
    }

    @WrapOperation(method = "useItem", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/ItemStack;use(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResultHolder;"))
    private InteractionResultHolder<ItemStack> ewbattlemap$use(ItemStack stack, Level level, Player player, InteractionHand hand,
                                                              Operation<InteractionResultHolder<ItemStack>> original) {
        return ItemCosts.use(player, stack, InteractionResultHolder.fail(stack), () -> original.call(stack, level, player, hand),
            r -> r.getResult().consumesAction());
    }
}
