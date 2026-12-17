package io.github.ew2266.battlemap.server.service;

import java.util.Collection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/**
 * Freezes encounter participants between their turns (spike S1). Lead-owned contract; implemented in
 * {@code server.freeze}. Must be safe to call with players (they are never tick-frozen; see S1/S2).
 */
public interface FreezeService {
    /** Freeze these entities (server + synced to clients). Already-frozen entities are ignored. */
    void freeze(ServerLevel level, Collection<? extends Entity> entities);

    /** Unfreeze these entities, restoring stored velocity. Not-frozen entities are ignored. */
    void unfreeze(ServerLevel level, Collection<? extends Entity> entities);

    boolean isFrozen(Entity entity);

    /** Unfreeze everything this service froze in the level (encounter end, server stop). */
    void unfreezeAll(ServerLevel level);

    FreezeService NO_OP = new FreezeService() {
        @Override public void freeze(ServerLevel level, Collection<? extends Entity> entities) { }
        @Override public void unfreeze(ServerLevel level, Collection<? extends Entity> entities) { }
        @Override public boolean isFrozen(Entity entity) { return false; }
        @Override public void unfreezeAll(ServerLevel level) { }
    };
}
