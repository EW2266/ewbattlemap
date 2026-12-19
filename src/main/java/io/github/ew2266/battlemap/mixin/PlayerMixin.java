package io.github.ew2266.battlemap.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.github.ew2266.battlemap.server.effect.RoundClock;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** In an encounter, hunger healing and starving don't run in real time (RoundClock). */
@Mixin(Player.class)
public abstract class PlayerMixin {
    @WrapWithCondition(method = "tick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/food/FoodData;tick(Lnet/minecraft/world/entity/player/Player;)V"))
    private boolean ewbattlemap$foodTicks(FoodData food, Player player) {
        return !RoundClock.isPaused(player);
    }
}
