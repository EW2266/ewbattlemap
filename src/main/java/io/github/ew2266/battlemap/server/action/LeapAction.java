package io.github.ew2266.battlemap.server.action;

import io.github.ew2266.battlemap.api.event.ItemCostEvent;
import io.github.ew2266.battlemap.api.event.JumpDistanceEvent;
import io.github.ew2266.battlemap.rules.path.Cell;
import io.github.ew2266.battlemap.rules.path.Leap;
import io.github.ew2266.battlemap.server.encounter.CombatEncounter;
import io.github.ew2266.battlemap.server.movement.ServerMovementGate;
import io.github.ew2266.battlemap.server.service.BattleMapServices;
import io.github.ew2266.battlemap.tactical.LevelGridWorld;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Jump action: a big leap to a chosen cell (user decision 2026-12-19): a Bonus Action and {@link #MOVEMENT_COST}
 * blocks of movement, however far. {@link #plan} also runs on the client for the preview.
 */
public final class LeapAction {
    /** Movement spent by a leap, in blocks (10 ft). */
    public static final double MOVEMENT_COST = 2.0;
    /** How far a leap goes without a rules mod, in blocks. */
    public static final double DEFAULT_RANGE = 4.0;
    /** Blocks walked this turn since the last leap that count as a running start (SRD 5.2.1 Long Jump: 10 ft). */
    public static final double RUN_UP = 2.0;
    private static final double EPS = 1.0E-6;

    /** @param failure why the player can't leap there, or null when they can */
    public record Plan(Vec3 landing, int rise, @Nullable Component failure) {
        public boolean ok() { return failure == null; }
    }

    private LeapAction() { }

    /** How far the player leaps right now. */
    public static double range(@Nullable CombatEncounter enc, ServerPlayer player) {
        // Outside a fight there is always time for a run-up.
        boolean running = enc == null || BattleMapServices.movement().runUp(player) >= RUN_UP - 0.05;
        return NeoForge.EVENT_BUS.post(new JumpDistanceEvent(enc, player, running, DEFAULT_RANGE)).getBlocks();
    }

    /** Enough movement left for a leap. */
    public static boolean hasMovement(ServerPlayer player) {
        return BattleMapServices.movement().remaining(player) >= MOVEMENT_COST - EPS;
    }

    /** Checks a leap onto the feet cell {@code to}. Client and server. */
    public static Plan plan(Level level, Player player, BlockPos to, double range) {
        LevelGridWorld world = new LevelGridWorld(level);
        Cell from = new Cell(player.getBlockX(), LevelGridWorld.feetCellY(player.getY()), player.getBlockZ());
        Vec3 landing = new Vec3(to.getX() + 0.5, to.getY(), to.getZ() + 0.5);
        if (!player.onGround()) return fail(landing, "not_grounded", "You must stand on the ground to jump.");
        Leap.Result result = Leap.check(world, from, new Cell(to.getX(), to.getY(), to.getZ()), range);
        switch (result.status()) {
            case OK -> { }
            case TOO_FAR -> {
                return new Plan(landing, 0, Component.translatableWithFallback("ewbattlemap.action.jump_too_far",
                    "Too far: you can jump %s blocks.", blocks(range)));
            }
            case TOO_HIGH, TOO_DEEP -> {
                return fail(landing, "jump_height", "You can jump 1 block up or 3 blocks down.");
            }
            case BLOCKED -> {
                return fail(landing, "jump_blocked", "Something is in the way.");
            }
            case SAME_CELL, NO_FOOTING -> {
                return fail(landing, "jump_landing", "You can't land there.");
            }
        }
        landing = landing.add(0, world.floorHeight(to.getX(), to.getY(), to.getZ()), 0);
        AABB box = player.getDimensions(player.getPose()).makeBoundingBox(landing).deflate(1.0E-4);
        boolean occupied = !level.getEntitiesOfClass(LivingEntity.class, box,
            e -> e != player && e.isAlive() && !e.isSpectator()).isEmpty();
        if (occupied) return fail(landing, "jump_occupied", "Someone is standing there.");
        if (!level.noCollision(player, box)) return fail(landing, "jump_landing", "You can't land there.");
        return new Plan(landing, result.rise(), null);
    }

    /** "3" or "3.2". */
    public static String blocks(double range) {
        double tenths = Math.floor(range * 10 + EPS) / 10;
        return tenths == Math.rint(tenths) ? Integer.toString((int) tenths) : String.format(Locale.ROOT, "%.1f", tenths);
    }

    private static Plan fail(Vec3 landing, String key, String english) {
        return new Plan(landing, 0, Component.translatableWithFallback("ewbattlemap.action." + key, english));
    }

    /** Pays for the leap and moves the player. The caller has checked the plan, the Bonus Action and the movement. */
    static void leap(@Nullable CombatEncounter enc, ServerPlayer player, Plan plan) {
        Vec3 from = player.position();
        Vec3 to = plan.landing();
        if (enc != null) {
            enc.spend(player, ItemCostEvent.Cost.BONUS_ACTION, "jump");
            BattleMapServices.movement().chargeLeap(player, MOVEMENT_COST);
        }
        ServerMovementGate.INSTANCE.onExemptTeleport(player);
        LeapPayload payload = new LeapPayload(player.getId(), from, to, (float) Leap.arcHeight(plan.rise()));
        for (ServerPlayer viewer : player.serverLevel().players()) {
            if (viewer.distanceToSqr(player) < 128 * 128 && viewer.connection != null
                && viewer.connection.hasChannel(LeapPayload.TYPE)) {
                PacketDistributor.sendToPlayer(viewer, payload);
            }
        }
        float yaw = (float) (Mth.atan2(to.z - from.z, to.x - from.x) * Mth.RAD_TO_DEG) - 90.0F;
        player.teleportTo(player.serverLevel(), to.x, to.y, to.z, yaw, player.getXRot());
        player.resetFallDistance();
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_SMALL_FALL, SoundSource.PLAYERS, 1.0F, 1.0F);
    }
}
