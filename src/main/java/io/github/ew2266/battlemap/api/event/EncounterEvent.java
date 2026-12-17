package io.github.ew2266.battlemap.api.event;

import io.github.ew2266.battlemap.api.EncounterView;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.Event;

/**
 * Encounter lifecycle events on {@code NeoForge.EVENT_BUS}, posted on the server thread after the encounter state is
 * consistent. They are notifications: none is cancellable except {@link EncounterAttackEvent}. Listen to this class to
 * receive every subclass (NeoForge refuses listeners on abstract event classes). Movement spent is not reported yet.
 */
public class EncounterEvent extends Event {
    private final EncounterView encounter;

    protected EncounterEvent(EncounterView encounter) {
        this.encounter = encounter;
    }

    public EncounterView getEncounter() { return encounter; }

    /** Initiative is rolled and every participant is frozen or locked; turns begin on the next tick. */
    public static final class Started extends EncounterEvent {
        public Started(EncounterView encounter) { super(encounter); }
    }

    /** The encounter is over; {@link EncounterView#members()} still lists the last participants. */
    public static final class Ended extends EncounterEvent {
        private final String reason;
        public Ended(EncounterView encounter, String reason) { super(encounter); this.reason = reason; }
        public String getReason() { return reason; }
    }

    /** A round begins (also round 1), just before the first turn of the round. */
    public static final class RoundStarted extends EncounterEvent {
        private final int round;
        public RoundStarted(EncounterView encounter, int round) { super(encounter); this.round = round; }
        public int getRound() { return round; }
    }

    /** An entity's turn starts: it is unfrozen (mob) or its movement budget is set (player). */
    public static final class TurnStarted extends EncounterEvent {
        private final Entity entity;
        public TurnStarted(EncounterView encounter, Entity entity) { super(encounter); this.entity = entity; }
        public Entity getEntity() { return entity; }
    }

    /** An entity's turn ended. */
    public static final class TurnEnded extends EncounterEvent {
        private final Entity entity;
        public TurnEnded(EncounterView encounter, Entity entity) { super(encounter); this.entity = entity; }
        public Entity getEntity() { return entity; }
    }

    /** An entity joined a running encounter (not fired for the starting participants; see {@link Started}). */
    public static final class ParticipantJoined extends EncounterEvent {
        private final Entity entity;
        private final int initiative;
        public ParticipantJoined(EncounterView encounter, Entity entity, int initiative) {
            super(encounter);
            this.entity = entity;
            this.initiative = initiative;
        }
        public Entity getEntity() { return entity; }
        public int getInitiative() { return initiative; }
    }

    /** An entity left the encounter (down, gone, out of range, logged out). Not fired when the encounter ends. */
    public static final class ParticipantLeft extends EncounterEvent {
        private final Entity entity;
        private final String reason;
        public ParticipantLeft(EncounterView encounter, Entity entity, String reason) {
            super(encounter);
            this.entity = entity;
            this.reason = reason;
        }
        public Entity getEntity() { return entity; }
        public String getReason() { return reason; }
    }

    /** The acting entity spent its action. {@code kind} names what for, e.g. {@code "attack"} or {@code "dash"}. */
    public static final class ActionSpent extends EncounterEvent {
        private final Entity entity;
        private final String kind;
        public ActionSpent(EncounterView encounter, Entity entity, String kind) {
            super(encounter);
            this.entity = entity;
            this.kind = kind;
        }
        public Entity getEntity() { return entity; }
        public String getKind() { return kind; }
    }
}
