package io.github.ew2266.battlemap.server.action;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;

/** Receiving side of {@link ActionAnimPayload} and the clock of all drawn actions. No client classes. */
public final class SyncedActions {
    public record Active(ActionAnimPayload anim, long start) {
        public float age(float partialTick) {
            return clock - start + partialTick;
        }
    }

    private static final Map<Integer, Active> ACTIVE = new ConcurrentHashMap<>();
    private static volatile long clock;

    private SyncedActions() { }

    public static void accept(ActionAnimPayload anim) {
        if (anim.total() > 0) {
            ACTIVE.put(anim.entityId(), new Active(anim, clock));
        } else {
            ACTIVE.remove(anim.entityId());
            SyncedLeaps.stop(anim.entityId());
        }
    }

    @Nullable
    public static Active of(int entityId) {
        return ACTIVE.get(entityId);
    }

    public static Iterable<Active> all() {
        return ACTIVE.values();
    }

    static long clock() {
        return clock;
    }

    /** Once per client tick while the game is not paused. */
    public static void tick() {
        clock++;
        ACTIVE.values().removeIf(a -> clock - a.start() >= a.anim().total());
        SyncedLeaps.tick();
    }

    public static void clear() {
        ACTIVE.clear();
        SyncedLeaps.clear();
    }
}
