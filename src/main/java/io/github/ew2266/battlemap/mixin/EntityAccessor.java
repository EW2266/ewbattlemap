package io.github.ew2266.battlemap.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Entity.class)
public interface EntityAccessor {
    @Invoker("checkInsideBlocks")
    void ewbattlemap$checkInsideBlocks();
}
