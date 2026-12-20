package io.github.ew2266.battlemap.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
    @Invoker("tickEffects")
    void ewbattlemap$tickEffects();

    @Invoker("decreaseAirSupply")
    int ewbattlemap$decreaseAirSupply(int air);

    @Invoker("increaseAirSupply")
    int ewbattlemap$increaseAirSupply(int air);
}
