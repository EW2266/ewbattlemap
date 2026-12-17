package io.github.ew2266.battlemap.server.freeze;

import io.github.ew2266.battlemap.server.service.FreezeService;
import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server-side freeze state (spike S1, option B). Frozen entities have their {@code EntityTickEvent.Pre}
 * cancelled on both logical sides (see {@link FreezeEvents} and {@code client.freeze.ClientFreezeState}).
 * All methods run on the server thread.
 */
public final class EncounterFreezeService implements FreezeService {
    public static final EncounterFreezeService INSTANCE = new EncounterFreezeService();

    /** Frozen entity → velocity it had when frozen. Identity map: one entry per live Entity object. */
    private final Map<Entity, Vec3> frozen = new IdentityHashMap<>();

    private EncounterFreezeService() { }

    /**
     * Mirrors vanilla {@code TickRateManager.isEntityFrozen} exemptions (TickRateManager.java L63-65):
     * never players, never anything carrying a player; plus never dying/removed entities (S1 §4: a frozen
     * dying mob would never run tickDeath, LivingEntity.java L480-481).
     */
    static boolean canFreeze(Entity entity) {
        if (entity instanceof Player || entity.isRemoved() || entity.countPlayerPassengers() > 0) {
            return false;
        }
        return !(entity instanceof LivingEntity living && living.isDeadOrDying());
    }

    @Override
    public void freeze(ServerLevel level, Collection<? extends Entity> entities) {
        for (Entity entity : entities) {
            if (entity.level() != level || frozen.containsKey(entity) || !canFreeze(entity)) {
                continue;
            }
            frozen.put(entity, entity.getDeltaMovement());
            entity.setDeltaMovement(Vec3.ZERO);
            // A hit just before the freeze would otherwise leave i-frames that never decay
            // (decrement is in LivingEntity.baseTick L476-478, skipped while frozen).
            entity.invulnerableTime = 0;
            sendToTrackers(level, entity, true);
        }
    }

    @Override
    public void unfreeze(ServerLevel level, Collection<? extends Entity> entities) {
        for (Entity entity : entities) {
            if (entity.level() == level) {
                unfreezeOne(entity);
            }
        }
    }

    /** Unfreezes regardless of level; restores the stored velocity and pushes it to clients. */
    void unfreezeOne(Entity entity) {
        Vec3 velocity = frozen.remove(entity);
        if (velocity == null) {
            return;
        }
        entity.setDeltaMovement(velocity);
        // Forces a ClientboundSetEntityMotionPacket on the next tracker update (ServerEntity.java L222-225);
        // otherwise arrows would only resync every 20 ticks (EntityType.java L202).
        entity.hurtMarked = true;
        if (!entity.isRemoved() && entity.level() instanceof ServerLevel level) {
            sendToTrackers(level, entity, false);
        }
    }

    private static void sendToTrackers(ServerLevel level, Entity entity, boolean frozen) {
        FreezeSyncPayload payload = new FreezeSyncPayload(frozen, List.of(entity.getId()));
        // NeoForge getter, ChunkMap.java L1241-1252.
        for (ServerPlayer player : level.getChunkSource().chunkMap.getPlayersWatching(entity)) {
            send(player, payload);
        }
    }

    /**
     * Sends only to connections that negotiated our channel: sending to one that didn't throws
     * (NetworkRegistry.checkPacket L440-451, called from ServerCommonPacketListenerImpl L178). GameTest mock
     * players (GameTestHelper.makeMockServerPlayerInLevel L291+) have no negotiated channels.
     */
    static void send(ServerPlayer player, FreezeSyncPayload payload) {
        if (player.connection != null && player.connection.hasChannel(payload)) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    /** Drops the entry without restoring anything (entity left the level). */
    void forget(Entity entity) {
        frozen.remove(entity);
    }

    @Override
    public boolean isFrozen(Entity entity) {
        return !frozen.isEmpty() && frozen.containsKey(entity);
    }

    boolean isEmpty() {
        return frozen.isEmpty();
    }

    @Override
    public void unfreezeAll(ServerLevel level) {
        List<Entity> inLevel = new ArrayList<>();
        for (Entity entity : frozen.keySet()) {
            if (entity.level() == level) {
                inLevel.add(entity);
            }
        }
        inLevel.forEach(this::unfreezeOne);
    }

    /** Server stop: unfreeze everything. */
    void unfreezeEverything() {
        new ArrayList<>(frozen.keySet()).forEach(this::unfreezeOne);
    }
}
