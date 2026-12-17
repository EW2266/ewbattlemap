package io.github.ew2266.battlemap.rules.turn;

/**
 * Callbacks from an {@link Encounter}. All methods default to no-ops. Called synchronously on the thread
 * that drives the encounter (the server thread), after the encounter state is consistent.
 * Example: boss legendary actions will hook {@link #turnEnded} of other creatures.
 */
public interface EncounterListener {
    /**
     * A new round begins (also fired for round 1). Fired from {@link Encounter#beginTurn()} just before
     * {@link #turnStarted} of the round's first participant; the encounter is already in phase START_OF_TURN.
     */
    default void roundStarted(Encounter encounter, int round) {
    }

    /**
     * A participant's turn started; the encounter is in phase START_OF_TURN and the budget is already
     * refreshed (a listener may, for example, call {@link TurnBudget#grantBonusAction()}).
     */
    default void turnStarted(Encounter encounter, Participant participant, TurnBudget budget) {
    }

    /** A participant's turn ended; the encounter is in phase END_OF_TURN. */
    default void turnEnded(Encounter encounter, Participant participant) {
    }

    /** The encounter ended. */
    default void encounterEnded(Encounter encounter) {
    }
}
