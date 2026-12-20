package io.github.ew2266.battlemap.client.tactical;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.rules.path.Leap;
import io.github.ew2266.battlemap.server.action.SyncedLeaps;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/**
 * Draws a Jump as an arc. The player is already at the landing spot; only the model and, for my own player, the camera
 * are shifted back along the arc while the leap lasts.
 */
@EventBusSubscriber(modid = BattleMapMod.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class LeapAnimation {
    private LeapAnimation() { }

    /** Where to draw {@code entity} relative to its real position; zero when it is not leaping. */
    public static Vec3 offset(Entity entity, float partialTick) {
        SyncedLeaps.Active a = SyncedLeaps.of(entity.getId());
        if (a == null) return Vec3.ZERO;
        double t = Math.clamp(a.progress(), 0.0, 1.0);
        Vec3 at = a.leap().from().lerp(a.leap().to(), t).add(0, Leap.arcLift(t, a.leap().height()), 0);
        // Other players glide to their new position over a few ticks; my own is there at once and may walk on.
        return at.subtract(entity == Minecraft.getInstance().player ? a.leap().to() : entity.getPosition(partialTick));
    }

    /** Lowest priority: not called when another mod cancels the render, so Post always undoes it. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderPre(RenderPlayerEvent.Pre event) {
        shift = paused ? Vec3.ZERO : offset(event.getEntity(), event.getPartialTick());
        event.getPoseStack().translate(shift.x, shift.y, shift.z);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderPost(RenderPlayerEvent.Post event) {
        event.getPoseStack().translate(-shift.x, -shift.y, -shift.z);
        shift = Vec3.ZERO;
    }

    private static Vec3 shift = Vec3.ZERO;
    /** Set while a player's head is drawn in the turn list. */
    public static boolean paused;

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        SyncedLeaps.clear();
    }
}
