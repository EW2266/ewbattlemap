package io.github.ew2266.battlemap.rules.dice;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Test Rng returning scripted faces in order; records the sides requested. */
final class QueueRng implements Rng {
    private final Deque<Integer> faces = new ArrayDeque<>();
    final List<Integer> sidesAsked = new ArrayList<>();

    QueueRng(int... faces) {
        for (int f : faces) this.faces.add(f);
    }

    @Override
    public int roll(int sides) {
        sidesAsked.add(sides);
        if (faces.isEmpty()) throw new IllegalStateException("QueueRng exhausted");
        return faces.poll();
    }

    boolean exhausted() {
        return faces.isEmpty();
    }
}
