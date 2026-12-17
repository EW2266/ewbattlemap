package io.github.ew2266.battlemap.rules.turn;

import io.github.ew2266.battlemap.rules.dice.RollMode;
import io.github.ew2266.battlemap.rules.dice.Rng;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Turn order of an encounter, highest initiative first, with a cursor on the participant whose turn it is.
 * <p>
 * Ordering: higher total; then higher Dexterity modifier; then players before non-players; then a random
 * tie-break key; finally insertion order (so the order is always total and stable).
 * <p>
 * Rng consumption (fixed, tests depend on it): each {@link #add} rolls the d20 (twice with advantage or
 * disadvantage, keeping the higher/lower), then one tie-break key {@code roll(TIE_BREAK_SIDES)}.
 * {@link #addWithTotal} rolls only the tie-break key. Keys are rolled once at insertion and never re-rolled.
 * <p>
 * Cursor: before the first {@link #advance()} there is no current participant and {@link #round()} is 0.
 * Late joiners are inserted at their sorted position without changing the current participant: a joiner
 * placed after the cursor acts later this round, one placed before it first acts next round. Removing the
 * current participant leaves {@link #current()} empty until the next {@link #advance()}, which returns the
 * participant that would have followed it. Not thread-safe (server thread only).
 */
public final class InitiativeOrder {
    /** Sides of the die used for the random tie-break key. */
    public static final int TIE_BREAK_SIDES = 1_000_000;

    /**
     * One slot in the order.
     *
     * @param participant the participant
     * @param total       initiative total (d20 + bonus, or a pre-rolled total)
     * @param tieBreak    random tie-break key (higher wins), rolled at insertion
     * @param sequence    insertion counter, last-resort tie-break (lower wins)
     */
    public record Entry(Participant participant, int total, int tieBreak, long sequence) {
        public String id() {
            return participant.id();
        }
    }

    private static final Comparator<Entry> ORDER = Comparator
        .comparingInt(Entry::total).reversed()
        .thenComparing(Comparator.comparingInt((Entry e) -> e.participant().dexModifier()).reversed())
        .thenComparing((Entry e) -> !e.participant().isPlayer())
        .thenComparing(Comparator.comparingInt(Entry::tieBreak).reversed())
        .thenComparingLong(Entry::sequence);

    private final Rng rng;
    private final List<Entry> entries = new ArrayList<>();
    private long nextSequence;
    /** Index of the current entry; -1 before the first advance. If the current was removed, the entry before it. */
    private int cursor = -1;
    private boolean currentRemoved;
    /** The removed current entry while {@code currentRemoved}, so late joiners can be placed relative to it. */
    private Entry removedCurrent;
    private int round;

    public InitiativeOrder(Rng rng) {
        this.rng = Objects.requireNonNull(rng, "rng");
    }

    /** Rolls a d20 with the given mode (two dice for advantage/disadvantage). */
    public static int rollD20(Rng rng, RollMode mode) {
        Objects.requireNonNull(mode, "mode");
        int first = checkD20(rng.roll(20));
        if (mode == RollMode.NORMAL) return first;
        int second = checkD20(rng.roll(20));
        return mode == RollMode.ADVANTAGE ? Math.max(first, second) : Math.min(first, second);
    }

    private static int checkD20(int value) {
        if (value < 1 || value > 20) throw new IllegalStateException("Rng returned " + value + " for a d20");
        return value;
    }

    /** Rolls initiative (d20 + bonus, mode from the surprise rule) and inserts the participant. Returns the total. */
    public int add(Participant participant, SurpriseRule rule) {
        Objects.requireNonNull(rule, "rule");
        return add(participant, rule.initiativeMode(participant));
    }

    /** Rolls initiative (d20 + bonus with the given mode) and inserts the participant. Returns the total. */
    public int add(Participant participant, RollMode mode) {
        requireNew(participant);
        int total = rollD20(rng, mode) + participant.initiativeBonus();
        insert(participant, total);
        return total;
    }

    /** Inserts a participant with a pre-rolled or static initiative total (already including bonuses). */
    public void addWithTotal(Participant participant, int total) {
        requireNew(participant);
        insert(participant, total);
    }

    private void requireNew(Participant participant) {
        Objects.requireNonNull(participant, "participant");
        if (contains(participant.id())) {
            throw new IllegalArgumentException("duplicate participant id: " + participant.id());
        }
    }

    private void insert(Participant participant, int total) {
        int key = rng.roll(TIE_BREAK_SIDES);
        Entry entry = new Entry(participant, total, key, nextSequence++);
        int index = 0;
        while (index < entries.size() && ORDER.compare(entries.get(index), entry) <= 0) index++;
        entries.add(index, entry);
        // A joiner that sorts before the removed current entry would have been before the cursor: it waits for
        // next round, like any joiner placed before the current participant.
        boolean beforeRemovedCurrent = currentRemoved && index == cursor + 1
            && ORDER.compare(entry, removedCurrent) < 0;
        if (index <= cursor || beforeRemovedCurrent) cursor++;
    }

    /** Removes a participant by id. Returns false if it was not in the order. */
    public boolean remove(String id) {
        int index = indexOf(id);
        if (index < 0) return false;
        Entry removed = entries.remove(index);
        if (index <= cursor) {
            // When the current entry is removed, the cursor parks on the entry before it so that advance()
            // lands on the one that followed. If the cursor already parks there, removing it just moves back.
            if (index == cursor && !currentRemoved) {
                currentRemoved = true;
                removedCurrent = removed;
            }
            cursor--;
        }
        return true;
    }

    /**
     * Moves the cursor to the next participant and returns it. Wrapping past the end (or the very first call)
     * starts a new round.
     *
     * @throws IllegalStateException if the order is empty
     */
    public Participant advance() {
        if (entries.isEmpty()) throw new IllegalStateException("initiative order is empty");
        int next = cursor + 1;
        if (round == 0) {
            round = 1;
        } else if (next >= entries.size()) {
            next = 0;
            round++;
        }
        cursor = next;
        currentRemoved = false;
        removedCurrent = null;
        return entries.get(cursor).participant();
    }

    /** True if the next {@link #advance()} will start a new round. */
    public boolean nextAdvanceStartsRound() {
        return round == 0 || cursor + 1 >= entries.size();
    }

    /** The participant whose turn it is; empty before the first advance or after the current was removed. */
    public Optional<Participant> current() {
        if (cursor < 0 || currentRemoved) return Optional.empty();
        return Optional.of(entries.get(cursor).participant());
    }

    /** Current round, starting at 1 on the first advance; 0 before. */
    public int round() {
        return round;
    }

    /** Read-only snapshot of the order, highest first. */
    public List<Entry> entries() {
        return Collections.unmodifiableList(new ArrayList<>(entries));
    }

    public Optional<Entry> entry(String id) {
        int index = indexOf(id);
        return index < 0 ? Optional.empty() : Optional.of(entries.get(index));
    }

    public boolean contains(String id) {
        return indexOf(id) >= 0;
    }

    public int size() {
        return entries.size();
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    private int indexOf(String id) {
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).id().equals(id)) return i;
        }
        return -1;
    }
}
