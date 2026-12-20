package io.github.ew2266.battlemap.mixin;

import io.github.ew2266.battlemap.server.action.RodPull;
import io.github.ew2266.battlemap.server.encounter.EncounterManager;
import io.github.ew2266.battlemap.server.sync.SyncedTurnState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** In an encounter a fishing rod moves the hooked creature instead of changing its speed (RodPull). */
@Mixin(FishingHook.class)
public abstract class FishingHookMixin {
    @Inject(method = "pullEntity", at = @At("HEAD"), cancellable = true)
    private void ewbattlemap$pull(Entity hooked, CallbackInfo ci) {
        if (!(hooked instanceof LivingEntity target)) return;
        if (target.level().isClientSide) { // the pulled player's own client (entity event 31)
            if (SyncedTurnState.inCombat()) ci.cancel();
        } else if (((FishingHook) (Object) this).getPlayerOwner() instanceof ServerPlayer owner) {
            EncounterManager.find(owner).ifPresent(enc -> {
                RodPull.pull(enc, owner, target);
                ci.cancel();
            });
        }
    }
}
