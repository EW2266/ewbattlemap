package io.github.ew2266.battlemap.server.action;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;

/** Receiving side of {@link LeapPayload}: leaps being drawn. No client classes, so common code can register the handler. */
public final class SyncedLeaps {
    /** @param startNanos when it arrived ({@link System#nanoTime}) */
    public record Active(LeapPayload leap, long startNanos, long durationNanos) {
        /** 0..1, or more when it is over. */
        public double progress() {
            return (double) (System.nanoTime() - startNanos) / durationNanos;
        }
    }

    private static final Map<Integer, Active> ACTIVE = new ConcurrentHashMap<>();

    private SyncedLeaps() { }

    public static void accept(LeapPayload leap) {
        double blocks = leap.from().distanceTo(leap.to());
        ACTIVE.put(leap.entityId(), new Active(leap, System.nanoTime(), (long) ((0.3 + 0.07 * blocks) * 1.0E9)));
    }

    /** The leap this entity is in the middle of, or null. */
    @Nullable
    public static Active of(int entityId) {
        Active a = ACTIVE.get(entityId);
        if (a != null && a.progress() >= 1) {
            ACTIVE.remove(entityId, a);
            return null;
        }
        return a;
    }

    public static void clear() {
        ACTIVE.clear();
    }
}
