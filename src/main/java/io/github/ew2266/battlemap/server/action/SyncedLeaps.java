package io.github.ew2266.battlemap.server.action;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;

/** Receiving side of {@link LeapPayload}: movements being drawn. No client classes, so common code can register the handler. */
public final class SyncedLeaps {
    /** A leap is held at its landing spot this long: the server moves the player there about when it is over. */
    private static final int HOLD_TICKS = 8;

    public record Active(LeapPayload leap, long start) {
        /** 0..1 */
        public double progress(float partialTick) {
            return Math.clamp((SyncedActions.clock() - start + partialTick - leap.delay()) / (double) Math.max(1, leap.ticks()), 0.0, 1.0);
        }

        private boolean over() {
            int hold = leap.delay() > 0 ? HOLD_TICKS : 0;
            return SyncedActions.clock() - start >= leap.delay() + leap.ticks() + hold;
        }
    }

    private static final Map<Integer, Active> ACTIVE = new ConcurrentHashMap<>();

    private SyncedLeaps() { }

    public static void accept(LeapPayload leap) {
        ACTIVE.put(leap.entityId(), new Active(leap, SyncedActions.clock()));
    }

    /** The movement this entity is in the middle of, or null. */
    @Nullable
    public static Active of(int entityId) {
        return ACTIVE.get(entityId);
    }

    static void tick() {
        ACTIVE.values().removeIf(Active::over);
    }

    static void stop(int entityId) {
        ACTIVE.remove(entityId);
    }

    static void clear() {
        ACTIVE.clear();
    }
}
