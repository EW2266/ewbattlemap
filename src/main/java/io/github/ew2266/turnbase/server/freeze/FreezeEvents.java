package io.github.ew2266.turnbase.server.freeze;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.ew2266.turnbase.TurnbaseEngine;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobDespawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Game-bus listeners for the server half of the freeze (S1 recommendation steps 1-6). */
@EventBusSubscriber(modid = TurnbaseEngine.MODID)
public final class FreezeEvents {
    private static final EncounterFreezeService SERVICE = EncounterFreezeService.INSTANCE;

    private FreezeEvents() { }

    /**
     * Pre fires from ServerLevel.tickNonPassenger L776 and Entity.rideTick L2050, after setOldPosAndRot and
     * tickCount++ (ServerLevel L770-772 / L790-791). Cancelling skips Entity#tick (EntityTickEvent.java L28-42).
     */
    @SubscribeEvent
    public static void onEntityTickPre(EntityTickEvent.Pre event) {
        Entity entity = event.getEntity();
        if (SERVICE.isEmpty() || entity.level().isClientSide() || !SERVICE.isFrozen(entity)) {
            return;
        }
        if (!EncounterFreezeService.canFreeze(entity)) {
            // Died, got a player passenger, ...: release it so death/removal and riding work normally.
            SERVICE.unfreezeOne(entity);
            return;
        }
        event.setCanceled(true);
        entity.tickCount--; // vanilla /tick freeze semantics: the loop already incremented it
        entity.setDeltaMovement(Vec3.ZERO); // knockback/pushes must not accumulate while frozen
    }

    /** Frozen entities never decay i-frames, so hits must not grant any (LivingEntity L1190-1203). */
    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (SERVICE.isFrozen(event.getEntity())) {
            event.setInvulnerabilityTicks(0);
        }
    }

    /** Mob.checkDespawn still runs for frozen mobs (ServerLevel L409); DENY skips it (EventHooks L393-403). */
    @SubscribeEvent
    public static void onDespawn(MobDespawnEvent event) {
        if (SERVICE.isFrozen(event.getEntity())) {
            event.setResult(MobDespawnEvent.Result.DENY);
        }
    }

    @SubscribeEvent
    public static void onLeaveLevel(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide()) {
            SERVICE.forget(event.getEntity());
        }
    }

    /** Late trackers: fired after the spawn bundle is sent (ServerEntity.addPairing L239-245). */
    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        Entity target = event.getTarget();
        if (event.getEntity() instanceof ServerPlayer player && SERVICE.isFrozen(target)) {
            EncounterFreezeService.send(player, new FreezeSyncPayload(true, List.of(target.getId())));
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            SERVICE.unfreezeAll(level);
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        SERVICE.unfreezeEverything();
    }

    // ---- debug command: /ewturnbase freeze|unfreeze <targets> (op level 2) ----

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        // The permission check sits on our sub-literals, not on the shared "ewturnbase" root: other workers
        // register the same root and Brigadier keeps only one node per literal when merging.
        dispatcher.register(Commands.literal(TurnbaseEngine.MODID)
                .then(Commands.literal("freeze")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .executes(ctx -> run(ctx, true))))
                .then(Commands.literal("unfreeze")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .executes(ctx -> run(ctx, false)))));
    }

    private static int run(CommandContext<CommandSourceStack> ctx, boolean freeze) throws CommandSyntaxException {
        Collection<? extends Entity> targets = EntityArgument.getEntities(ctx, "targets");
        Map<ServerLevel, List<Entity>> byLevel = new LinkedHashMap<>();
        for (Entity entity : targets) {
            if (entity.level() instanceof ServerLevel level) {
                byLevel.computeIfAbsent(level, l -> new ArrayList<>()).add(entity);
            }
        }
        byLevel.forEach((level, list) -> {
            if (freeze) {
                SERVICE.freeze(level, list);
            } else {
                SERVICE.unfreeze(level, list);
            }
        });
        int changed = 0;
        for (Entity entity : targets) {
            if (SERVICE.isFrozen(entity) == freeze) {
                changed++;
            }
        }
        int count = changed;
        String verb = freeze ? "Frozen" : "Unfrozen";
        ctx.getSource().sendSuccess(() -> Component.literal(verb + ": " + count + " of " + targets.size()
                + " entities" + (freeze && count < targets.size() ? " (players, riders' mounts and dying entities are never frozen)" : "")), true);
        return count;
    }
}
