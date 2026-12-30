package io.github.ew2266.battlemap.client.tactical;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.rules.path.Leap;
import io.github.ew2266.battlemap.server.action.SyncedLeaps;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/**
 * Draws leaps (Jump, Mace Smash) as an arc and a fishing rod's pull as a slide. The server moves the creature at once;
 * only the model and, for my own player, the camera are shifted to where the movement has come to.
 */
@EventBusSubscriber(modid = BattleMapMod.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class LeapAnimation {
    private static Vec3 shift = Vec3.ZERO;
    /** Set while a head is drawn in the turn list. */
    public static boolean paused;

    private LeapAnimation() { }

    /** Where to draw {@code entity} relative to its real position; zero when it is not being moved. */
    public static Vec3 offset(Entity entity, float partialTick) {
        SyncedLeaps.Active a = SyncedLeaps.of(entity.getId());
        if (a == null) return Vec3.ZERO;
        double t = a.progress(partialTick);
        Vec3 at = a.leap().from().lerp(a.leap().to(), t).add(0, Leap.arcLift(t, a.leap().height()), 0);
        return at.subtract(entity.getPosition(partialTick));
    }

    /** Vanilla draws the shadow at the real position: none while the model is somewhere else. */
    public static boolean hidesShadow(Entity entity) {
        return SyncedLeaps.of(entity.getId()) != null && offset(entity, 0).lengthSqr() > 0.01;
    }

    /** Lowest priority: not called when another mod cancels the render, so Post always undoes it. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderPre(RenderLivingEvent.Pre<?, ?> event) {
        shift = paused ? Vec3.ZERO : offset(event.getEntity(), event.getPartialTick());
        event.getPoseStack().translate(shift.x, shift.y, shift.z);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderPost(RenderLivingEvent.Post<?, ?> event) {
        event.getPoseStack().translate(-shift.x, -shift.y, -shift.z);
        shift = Vec3.ZERO;
    }
}
