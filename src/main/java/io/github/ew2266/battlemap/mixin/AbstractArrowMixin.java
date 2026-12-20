package io.github.ew2266.battlemap.mixin;

import io.github.ew2266.battlemap.server.encounter.EncounterManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Arrows and tridents stuck in the ground near a fight don't count down their 60 seconds: a turn can take longer. */
@Mixin(AbstractArrow.class)
public abstract class AbstractArrowMixin {
    @Inject(method = "tickDespawn", at = @At("HEAD"), cancellable = true)
    private void ewbattlemap$keepInFights(CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (self.level() instanceof ServerLevel level && EncounterManager.nearestTo(level, self.blockPosition()) != null) ci.cancel();
    }
}
