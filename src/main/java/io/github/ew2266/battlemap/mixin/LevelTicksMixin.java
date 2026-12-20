package io.github.ew2266.battlemap.mixin;

import io.github.ew2266.battlemap.server.effect.SpreadClock;
import net.minecraft.world.ticks.LevelTicks;
import net.minecraft.world.ticks.ScheduledTick;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While a round of spreading is played, the follow-up ticks belong to that round (SpreadClock). */
@Mixin(LevelTicks.class)
public abstract class LevelTicksMixin<T> {
    @Inject(method = "schedule", at = @At("HEAD"), cancellable = true)
    private void ewbattlemap$capture(ScheduledTick<T> tick, CallbackInfo ci) {
        if (SpreadClock.capture((LevelTicks<?>) (Object) this, tick)) ci.cancel();
    }
}
