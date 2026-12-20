package io.github.ew2266.battlemap.server.sync;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import net.minecraft.network.chat.Component;

/** Receiving side of {@link FightFeedPayload}: the latest lines, oldest first. No client classes. */
public final class SyncedFightFeed {
    public static final int MAX_LINES = 50;

    public record Line(Component message, long nanos) { }

    private static final Deque<Line> LINES = new ArrayDeque<>();

    private SyncedFightFeed() { }

    static synchronized void accept(FightFeedPayload payload) {
        if (LINES.size() >= MAX_LINES) LINES.removeFirst();
        LINES.addLast(new Line(payload.message(), System.nanoTime()));
    }

    public static synchronized List<Line> lines() {
        return List.copyOf(LINES);
    }

    public static synchronized void clear() {
        LINES.clear();
    }
}
