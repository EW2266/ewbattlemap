package io.github.ew2266.battlemap.client.tactical;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.server.action.ActionAnimPayload;
import io.github.ew2266.battlemap.server.action.ActionItems;
import io.github.ew2266.battlemap.server.action.ActionKind;
import io.github.ew2266.battlemap.server.action.ActionTiming;
import io.github.ew2266.battlemap.server.action.SyncedActions;
import io.github.ew2266.battlemap.server.sync.SyncedTurnState;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Draws players doing their bar action ({@link SyncedActions}): the bow is drawn, the mace swung, the food eaten. Two
 * parts, both only while the player is being drawn: vanilla is told the item is in use ({@link #useNow}), which gives its
 * own poses and item models (the player is not really using it: that would slow them and be released by the client), and
 * {@link #pose} turns arms, legs and body for everything vanilla has no pose for. A dodging player keeps the shield up and
 * crouches behind it until their next turn starts ({@link #guards}). Client thread.
 */
@EventBusSubscriber(modid = BattleMapMod.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class ActionAnimation {
    /** The item in {@code hand} looks used for {@code ticks}. */
    public record Use(InteractionHand hand, int ticks) { }

    private static final float HALF_PI = Mth.HALF_PI;
    @Nullable private static Entity drawing;
    private static float partialTick;
    /** Players behind their shield. */
    private static final Map<Integer, Guard> GUARDS = new HashMap<>();

    /** @param amount how far crouched, 0 to 1 */
    private record Guard(float before, float amount, int ticks) { }

    private ActionAnimation() { }

    // ---- hooks of the client mixins ---------------------------------------------------------------------------

    public static void beginDraw(Entity entity, float partial) {
        drawing = LeapAnimation.paused ? null : entity;
        partialTick = partial;
    }

    public static void endDraw() {
        drawing = null;
    }

    /** The pretended item use of an entity being drawn, or null. */
    @Nullable
    public static Use useNow(LivingEntity entity) {
        if (drawing != entity) return null;
        SyncedActions.Active active = SyncedActions.of(entity.getId());
        if (active == null || active.anim().kind() == ActionKind.DODGE) return shieldUp(entity);
        ActionAnimPayload anim = active.anim();
        InteractionHand hand = anim.offHand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack stack = entity.getItemInHand(hand);
        int age = (int) active.age(0);
        if (stack.isEmpty()) return null;
        return switch (anim.kind()) {
            case SHOOT -> {
                boolean crossbow = stack.getItem() instanceof CrossbowItem;
                int end = crossbow ? ActionTiming.loaded(stack, entity) : anim.impact();
                if (age < ActionTiming.RAISE || age >= end || crossbow && CrossbowItem.isCharged(stack)) yield null;
                yield new Use(hand, age - ActionTiming.RAISE);
            }
            case THROW -> stack.is(Items.TRIDENT) && age >= ActionTiming.RAISE && age < anim.impact()
                ? new Use(hand, age - ActionTiming.RAISE) : null;
            case USE -> {
                int duration = stack.getUseDuration(entity);
                yield duration <= 0 || age >= anim.total() ? null : new Use(hand, age * duration / anim.total());
            }
            default -> null;
        };
    }

    /** Dodging: from the click on Dodge until the player's next turn, but not while they do something else meanwhile. */
    private static boolean guards(int entityId) {
        SyncedActions.Active active = SyncedActions.of(entityId);
        return active != null ? active.anim().kind() == ActionKind.DODGE : SyncedTurnState.current().isDodging(entityId);
    }

    @Nullable
    private static Use shieldUp(LivingEntity entity) {
        Guard guard = GUARDS.get(entity.getId());
        if (guard == null || !guards(entity.getId())) return null;
        for (InteractionHand hand : new InteractionHand[] {InteractionHand.OFF_HAND, InteractionHand.MAIN_HAND}) {
            if (ActionItems.isShield(entity.getItemInHand(hand))) return new Use(hand, guard.ticks());
        }
        return null;
    }

    /** Vanilla's own swing would twist the body on top of ours. */
    public static boolean hidesSwing(LivingEntity entity) {
        return drawing == entity && SyncedActions.of(entity.getId()) != null;
    }

    /** After vanilla posed the model. Angles in radians; a negative xRot lifts an arm forwards, -PI is straight up. */
    public static void pose(PlayerModel<?> m, LivingEntity entity) {
        if (drawing != entity) return;
        Guard guard = GUARDS.get(entity.getId());
        if (guard != null) {
            crouch(m, Mth.lerp(partialTick, guard.before(), guard.amount()));
            copyOuterLayer(m);
        }
        SyncedActions.Active active = SyncedActions.of(entity.getId());
        if (active == null) return;
        ActionAnimPayload anim = active.anim();
        ItemStack stack = entity.getItemInHand(anim.offHand() || anim.kind() == ActionKind.OFFHAND_ATTACK
            ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        float age = Math.min(active.age(partialTick), anim.total());
        float hit = anim.impact(), end = anim.total();
        boolean right = (anim.offHand() || anim.kind() == ActionKind.OFFHAND_ATTACK) != (entity.getMainArm() == HumanoidArm.RIGHT);
        ModelPart arm = right ? m.rightArm : m.leftArm, other = right ? m.leftArm : m.rightArm;
        float side = right ? 1 : -1; // the arm's outward direction
        float in = key(age, 0, 0, 4, 1, end - 6, 1, end, 0); // in and out of the pose
        switch (anim.kind()) {
            case ATTACK, OFFHAND_ATTACK -> {
                twist(m, side * key(age, 0, 0, 13, 0.55F, hit - 5, 0.6F, hit + 1, -0.5F, end - 9, -0.4F, end, 0));
                turn(arm, in, key(age, 0, 0, 13, -2.7F, hit - 5, -2.85F, hit + 1, -0.55F, end - 9, -0.4F, end, 0),
                    -side * key(age, 0, 0, hit - 4, 0, hit + 1, 0.55F, end, 0), side * key(age, 0, 0, 13, 0.25F, hit, 0));
                turn(other, in, key(age, 0, 0, 13, -0.6F, hit - 5, -0.6F, hit + 1, 0.5F, end, 0), 0, -side * 0.15F);
                step(m, right, key(age, 0, 0, 13, 0.15F, hit - 5, 0.2F, hit + 1, 0.55F, end - 9, 0.45F, end, 0));
            }
            case MACE_SMASH -> {
                float swing = key(age, 0, 0, ActionTiming.TAKE_OFF, -0.6F, hit - 10, -3.0F, hit - 4, -3.1F, hit + 1, -0.7F, end - 6, -0.6F, end, 0);
                turn(arm, in, swing, -side * 0.35F, 0);
                turn(other, in, swing, side * 0.55F, 0);
                crouch(m, crouchOfLeap(age, hit, end));
                m.body.xRot += key(age, hit - 4, 0, hit + 1, 0.35F, end - 6, 0.3F, end, 0);
                tuck(m, airborne(age, hit));
            }
            case JUMP -> {
                float back = key(age, 0, 0, ActionTiming.TAKE_OFF - 1, 0.9F, ActionTiming.TAKE_OFF + 5, -2.4F, hit - 6, -1.7F, hit + 1, -0.3F, end, 0);
                turn(arm, in, back, 0, side * 0.35F);
                turn(other, in, back, 0, -side * 0.35F);
                crouch(m, crouchOfLeap(age, hit, end));
                tuck(m, airborne(age, hit));
            }
            case SHOOT -> {
                boolean crossbow = stack.getItem() instanceof CrossbowItem;
                boolean loading = crossbow && age >= ActionTiming.RAISE && age < ActionTiming.loaded(stack, entity) && !CrossbowItem.isCharged(stack);
                float kick = key(age, hit - 0.5F, 0, hit + 1, crossbow ? 0.35F : 0.12F, hit + 5, 0);
                if (!loading) { // vanilla's loading pose is right; before and after it and for the bow: the aiming one
                    float aim = -HALF_PI + m.head.xRot - kick;
                    turn(arm, in, aim, -side * (crossbow ? 0.3F : 0.1F) + m.head.yRot, 0);
                    // the string hand flies back when the arrow is gone
                    turn(other, in, crossbow ? aim + 0.1F : aim + key(age, hit, 0, hit + 2, 0.5F), side * (crossbow ? 0.6F : 0.5F) + m.head.yRot, 0);
                }
                twist(m, side * key(age, 0, 0, 6, crossbow ? 0 : 0.3F, end - 6, crossbow ? 0 : 0.3F, end, 0));
            }
            case THROW -> {
                boolean trident = stack.is(Items.TRIDENT) || stack.isEmpty();
                float raised = trident ? -3.1F : -2.7F;
                twist(m, side * key(age, 0, 0, 12, 0.5F, hit - 4, 0.6F, hit + 2, -0.45F, end - 8, -0.35F, end, 0));
                turn(arm, in, key(age, 0, 0, 10, raised, hit - 4, raised - 0.2F, hit + 2, -0.7F, end - 8, -0.5F, end, 0), 0, side * 0.1F);
                turn(other, in, key(age, 0, 0, 10, -1.3F, hit - 4, -1.4F, hit + 2, 0.4F, end, 0), 0, 0);
                step(m, right, key(age, 0, 0, 12, 0.15F, hit - 4, 0.2F, hit + 2, 0.5F, end - 8, 0.4F, end, 0));
            }
            case USE -> {
                UseAnim use = stack.getUseAnimation();
                if (use == UseAnim.EAT || use == UseAnim.DRINK) {
                    float chew = use == UseAnim.EAT && age > 7 ? Mth.sin(age * HALF_PI) * 0.12F : 0;
                    float tilt = use == UseAnim.DRINK ? key(age, 8, 0, end - 4, 0.45F) : 0;
                    in = key(age, 0, 0, 7, 1, end - 3, 1, end, 0);
                    turn(arm, in, -1.75F - tilt * 0.6F + chew, -side * 0.6F, 0);
                    m.head.xRot = Mth.lerp(in, m.head.xRot, -tilt + chew * 0.6F);
                    m.hat.copyFrom(m.head);
                } else if (use == UseAnim.NONE) {
                    turn(arm, in, key(age, 0, 0, 12, -1.6F, end - 6, -1.6F, end, 0), -side * 0.2F, 0);
                }
            }
            case PLACE -> {
                turn(arm, in, key(age, 0, 0, 13, -1.9F, hit - 5, -2.0F, hit, -1.0F, end - 9, -0.95F, end, 0), -side * 0.15F, 0);
                m.body.xRot += key(age, hit - 6, 0, hit, 0.25F, end - 9, 0.2F, end, 0);
                step(m, right, key(age, 0, 0, hit - 5, 0, hit, 0.4F, end - 9, 0.35F, end, 0));
            }
            case PULL -> {
                // back, cast at 9, hold while the line is out, then haul it in
                turn(arm, in, key(age, 0, 0, 7, -2.9F, 9, -2.9F, 13, -1.15F, hit - 1, -1.2F, hit + 6, -2.3F, hit + ActionTiming.PULL_TICKS - 1, -2.0F, end, 0),
                    -side * 0.15F, 0);
                turn(other, in, key(age, 13, -0.3F, hit - 1, -1.0F, hit + 6, -1.5F, end, -0.4F), side * 0.5F, 0);
                m.body.xRot += key(age, 9, 0, 13, 0.15F, hit - 1, 0.12F, hit + 6, -0.25F, end - 4, -0.2F, end, 0);
                step(m, right, key(age, 9, 0, 13, 0.3F, hit, 0.3F, hit + 6, -0.35F, end - 4, -0.3F, end, 0));
            }
            case DASH -> {
                float run = key(age, 0, 0, 10, 1, end - 8, 1, end, 0);
                float stride = Mth.cos(age * 0.9F) * run;
                turn(arm, run, stride * 1.2F, 0, 0);
                turn(other, run, -stride * 1.2F, 0, 0);
                m.rightLeg.xRot = stride * side * 1.1F;
                m.leftLeg.xRot = -stride * side * 1.1F;
                m.body.xRot += 0.15F * run;
            }
            case DODGE, END_TURN -> { }
        }
        copyOuterLayer(m);
    }

    private static void copyOuterLayer(PlayerModel<?> m) {
        m.leftPants.copyFrom(m.leftLeg);
        m.rightPants.copyFrom(m.rightLeg);
        m.leftSleeve.copyFrom(m.leftArm);
        m.rightSleeve.copyFrom(m.rightArm);
        m.jacket.copyFrom(m.body);
        m.hat.copyFrom(m.head);
    }

    // ---- posing -----------------------------------------------------------------------------------------------

    /** Smooth keyframes: pairs of (tick, value), held before the first and after the last. */
    private static float key(float age, float... frames) {
        if (age <= frames[0]) return frames[1];
        for (int i = 2; i < frames.length; i += 2) {
            if (age >= frames[i]) continue;
            float t = (age - frames[i - 2]) / (frames[i] - frames[i - 2]);
            return Mth.lerp(t * t * (3 - 2 * t), frames[i - 1], frames[i + 1]);
        }
        return frames[frames.length - 1];
    }

    private static void turn(ModelPart part, float weight, float x, float y, float z) {
        part.xRot = Mth.lerp(weight, part.xRot, x);
        part.yRot = Mth.lerp(weight, part.yRot, y);
        part.zRot = Mth.lerp(weight, part.zRot, z);
    }

    /** Turns the upper body; the shoulders go along (HumanoidModel.setupAttackAnimation). */
    private static void twist(PlayerModel<?> m, float angle) {
        m.body.yRot = angle;
        m.rightArm.z = Mth.sin(angle) * 5;
        m.rightArm.x = -Mth.cos(angle) * 5;
        m.leftArm.z = -Mth.sin(angle) * 5;
        m.leftArm.x = Mth.cos(angle) * 5;
    }

    /** The leg opposite to the striking arm steps forwards. */
    private static void step(PlayerModel<?> m, boolean rightArm, float amount) {
        (rightArm ? m.leftLeg : m.rightLeg).xRot -= amount;
        (rightArm ? m.rightLeg : m.leftLeg).xRot += amount * 0.7F;
    }

    /** Vanilla's sneaking pose, {@code amount} of the way. */
    private static void crouch(PlayerModel<?> m, float amount) {
        if (m.crouching) return;
        m.body.xRot += 0.5F * amount;
        m.body.y += 3.2F * amount;
        m.head.y += 4.2F * amount;
        m.rightArm.y += 3.2F * amount;
        m.leftArm.y += 3.2F * amount;
        m.rightLeg.z += 4 * amount;
        m.leftLeg.z += 4 * amount;
    }

    private static float crouchOfLeap(float age, float land, float end) {
        int off = ActionTiming.TAKE_OFF;
        return key(age, 0, 0, off - 2, 1, off + 2, 0, land - 1, 0, land + 2, 1, end - 5, 0.9F, end, 0);
    }

    private static float airborne(float age, float land) {
        return key(age, ActionTiming.TAKE_OFF - 1, 0, ActionTiming.TAKE_OFF + 5, 1, land - 5, 0.8F, land, 0);
    }

    /** Legs apart in the air. */
    private static void tuck(PlayerModel<?> m, float amount) {
        m.rightLeg.xRot -= 0.9F * amount;
        m.leftLeg.xRot += 0.6F * amount;
    }

    // ---- ticking and the fishing line -------------------------------------------------------------------------

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        SyncedActions.tick();
        for (Player player : mc.level.players()) {
            int id = player.getId();
            Guard old = GUARDS.getOrDefault(id, new Guard(0, 0, 0));
            boolean up = guards(id);
            float amount = Mth.approach(old.amount(), up ? 1 : 0, 0.17F);
            if (up || old.amount() > 0) GUARDS.put(id, new Guard(old.amount(), amount, up ? old.ticks() + 1 : 0));
            else GUARDS.remove(id);
        }
        GUARDS.keySet().removeIf(id -> mc.level.getEntity(id) == null);
        for (SyncedActions.Active active : SyncedActions.all()) {
            if (!(mc.level.getEntity(active.anim().entityId()) instanceof LivingEntity entity)) continue;
            entity.yBodyRot = Mth.approachDegrees(entity.yBodyRot, entity.getYHeadRot(), 30); // face the target
            if (active.anim().kind() == ActionKind.USE) crumbs(entity, active);
        }
    }

    /** Eating crumbs, as in LivingEntity.spawnItemParticles. */
    private static void crumbs(LivingEntity entity, SyncedActions.Active active) {
        ItemStack stack = entity.getItemInHand(active.anim().offHand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        int age = (int) active.age(0);
        if (stack.getUseAnimation() != UseAnim.EAT || age < 8 || age % 4 != 0) return;
        var random = entity.getRandom();
        for (int i = 0; i < 5; i++) {
            Vec3 speed = new Vec3((random.nextFloat() - 0.5) * 0.1, random.nextFloat() * 0.1 + 0.1, 0)
                .xRot(-entity.getXRot() * Mth.DEG_TO_RAD).yRot(-entity.getYRot() * Mth.DEG_TO_RAD);
            Vec3 at = new Vec3((random.nextFloat() - 0.5) * 0.3, -random.nextFloat() * 0.3 - 0.1, 0.5)
                .xRot(-entity.getXRot() * Mth.DEG_TO_RAD).yRot(-entity.getYRot() * Mth.DEG_TO_RAD)
                .add(entity.getX(), entity.getEyeY(), entity.getZ());
            entity.level().addParticle(new ItemParticleOption(ParticleTypes.ITEM, stack), at.x, at.y, at.z, speed.x, speed.y + 0.05, speed.z);
        }
    }

    /** The line of a Pull: flies to the target, then follows it in. */
    @SubscribeEvent
    public static void onRenderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(true);
        for (SyncedActions.Active active : SyncedActions.all()) {
            ActionAnimPayload anim = active.anim();
            float age = active.age(partial);
            int cast = 10;
            if (anim.kind() != ActionKind.PULL || age < cast || age > anim.impact() + ActionTiming.PULL_TICKS) continue;
            if (!(mc.level.getEntity(anim.entityId()) instanceof Player player)) continue;
            Entity target = mc.level.getEntity(anim.target());
            if (target == null) continue;
            boolean right = anim.offHand() != (player.getMainArm() == HumanoidArm.RIGHT);
            float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
            Vec3 forward = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw)), out = new Vec3(-forward.z, 0, forward.x).scale(right ? 1 : -1);
            float hauled = key(age, anim.impact(), 0, anim.impact() + 6, 1);
            Vec3 tip = player.getPosition(partial).add(out.scale(0.35)).add(forward.scale(0.95 - hauled * 0.5)).add(0, 1.75 + hauled * 0.6, 0);
            Vec3 body = target.getPosition(partial).add(LeapAnimation.offset(target, partial)).add(0, target.getBbHeight() * 0.6, 0);
            float reach = Mth.clamp((age - cast) / (anim.impact() - 1 - cast), 0, 1);
            Vec3 hook = tip.lerp(body, reach).add(0, Mth.sin(reach * Mth.PI) * 0.8, 0);
            drawLine(mc, event.getCamera().getPosition(), tip, hook, hauled > 0 ? 0 : 0.35);
        }
    }

    private static void drawLine(Minecraft mc, Vec3 camera, Vec3 from, Vec3 to, double sag) {
        PoseStack pose = new PoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        int steps = 16;
        Vec3 a = from.subtract(camera);
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps;
            Vec3 b = from.lerp(to, t).subtract(camera).add(0, -4 * sag * t * (1 - t), 0);
            Vec3 n = b.subtract(a).normalize();
            for (Vec3 v : new Vec3[] {a, b}) {
                lines.addVertex(pose.last(), (float) v.x, (float) v.y, (float) v.z).setColor(0.05F, 0.05F, 0.05F, 1)
                    .setNormal(pose.last(), (float) n.x, (float) n.y, (float) n.z);
            }
            a = b;
        }
        Vec3 bobber = to.subtract(camera);
        LevelRenderer.renderLineBox(pose, lines, AABB.ofSize(bobber, 0.14, 0.14, 0.14), 0.85F, 0.1F, 0.1F, 1);
        buffers.endBatch(RenderType.lines());
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        SyncedActions.clear();
        GUARDS.clear();
    }
}
