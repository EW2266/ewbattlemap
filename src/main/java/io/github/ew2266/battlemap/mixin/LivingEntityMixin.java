package io.github.ew2266.battlemap.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.ew2266.battlemap.server.effect.RoundClock;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** In an encounter, effects don't tick in real time (RoundClock). There is no event before an effect ticks. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @ModifyExpressionValue(method = "tickEffects", at = @At(value = "INVOKE", target = "Ljava/util/Map;keySet()Ljava/util/Set;"))
    private Set<Holder<MobEffect>> ewbattlemap$tickableEffects(Set<Holder<MobEffect>> all) {
        return RoundClock.tickable((LivingEntity) (Object) this, all);
    }

    /** The upward speed per Levitation level: 0 in an encounter, which makes the entity hover. Client too (own player). */
    @ModifyExpressionValue(method = "travel", at = @At(value = "CONSTANT", args = "doubleValue=0.05"))
    private double ewbattlemap$levitationSpeed(double perLevel) {
        return RoundClock.hovers((LivingEntity) (Object) this) ? 0.0 : perLevel;
    }
}
