package io.github.ew2266.battlemap.client.hud;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.mixin.MobEffectInstanceAccessor;
import io.github.ew2266.battlemap.server.sync.SyncedTurnState;
import net.minecraft.client.Minecraft;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * In a fight effects last in rounds (server.effect.RoundClock), so the shown timers stand still: each tick's countdown is
 * undone. The server sends the new times after each round. The fade-in (blend) of an effect still runs.
 */
@EventBusSubscriber(modid = BattleMapMod.MODID, value = Dist.CLIENT)
public final class EffectTimerPause {
    private EffectTimerPause() { }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() != Minecraft.getInstance().player || !SyncedTurnState.inCombat()) return;
        for (MobEffectInstance effect : event.getEntity().getActiveEffects()) {
            if (effect.isInfiniteDuration() || effect.is(MobEffects.LEVITATION)) continue;
            ((MobEffectInstanceAccessor) effect).ewbattlemap$setDuration(effect.getDuration() + 1);
        }
    }
}
