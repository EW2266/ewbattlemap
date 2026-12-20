package io.github.ew2266.battlemap.rules.turn;

import java.util.Objects;

/**
 * Action economy of one participant for a whole encounter (not a throwaway per-turn object, because reactions
 * are spent on other creatures' turns and Dodge lasts until the owner's next turn).
 * <p>
 * Each own turn ({@link #startTurn}) grants: movement equal to Speed, one action, a bonus action only if
 * something grants one this turn, one free object interaction (pick up or swap an item), and refreshes the
 * reaction. Dodge and Disengage stay active until the start of the owner's next turn. Off-turn, only the
 * reaction can be spent. Spend methods return false instead of going negative.
 * <p>
 * Surprise (classic rule): during the first own turn the creature has no movement, action, bonus action or
 * free interaction, and its reaction stays unavailable from the start of the encounter until that turn ends.
 * Not thread-safe.
 */
public final class TurnBudget {
    /** Which part of the action economy pays for an action option such as Dash, Disengage or Dodge. */
    public enum Slot { ACTION, BONUS_ACTION }

    private final double jumpCostBlocks;
    private boolean surprisePending;
    private boolean inTurn;
    private boolean surprisedTurn;
    private double speedThisTurn;
    private MovementLedger movement;
    private boolean action;
    private boolean bonusAction;
    private boolean bonusGrantedThisTurn;
    private boolean reaction;
    private boolean freeInteraction;
    private boolean disengaging;
    private boolean dodging;

    /**
     * @param jumpCostBlocks       flat movement cost per jump, >= 0
     * @param surprisedFirstTurn   true if the classic surprise restrictions apply to this creature's first turn
     */
    public TurnBudget(double jumpCostBlocks, boolean surprisedFirstTurn) {
        this.jumpCostBlocks = jumpCostBlocks;
        this.movement = new MovementLedger(0, jumpCostBlocks); // validates jumpCostBlocks
        this.surprisePending = surprisedFirstTurn;
        this.reaction = !surprisedFirstTurn;
    }

    /**
     * Starts this participant's own turn: refreshes everything, ends Dodge/Disengage, and opens a fresh
     * movement ledger with {@code speedBlocks} (0 during a surprised first turn).
     *
     * @throws IllegalStateException if a turn is already in progress
     */
    public void startTurn(double speedBlocks, boolean bonusActionGranted) {
        if (inTurn) throw new IllegalStateException("turn already started");
        if (!Double.isFinite(speedBlocks) || speedBlocks < 0) {
            throw new IllegalArgumentException("speedBlocks must be finite and >= 0, got " + speedBlocks);
        }
        inTurn = true;
        disengaging = false;
        dodging = false;
        surprisedTurn = surprisePending;
        if (surprisedTurn) {
            speedThisTurn = 0;
            action = false;
            bonusAction = false;
            bonusGrantedThisTurn = false;
            freeInteraction = false;
            reaction = false;
        } else {
            speedThisTurn = speedBlocks;
            action = true;
            bonusAction = bonusActionGranted;
            bonusGrantedThisTurn = bonusActionGranted;
            freeInteraction = true;
            reaction = true;
        }
        movement = new MovementLedger(speedThisTurn, jumpCostBlocks);
    }

    /** Ends the own turn: unused action, bonus action and interaction are lost; a surprise wears off. */
    public void endTurn() {
        if (!inTurn) throw new IllegalStateException("no turn in progress");
        inTurn = false;
        action = false;
        bonusAction = false;
        freeInteraction = false;
        if (surprisedTurn) {
            surprisedTurn = false;
            surprisePending = false;
            reaction = true;
        }
    }

    public boolean inTurn() {
        return inTurn;
    }

    /** True during a first turn restricted by classic surprise, and before it while it is still pending. */
    public boolean isSurprised() {
        return surprisePending;
    }

    /** The current turn's movement ledger (feed it positions, jumps, exemptions). */
    public MovementLedger movement() {
        return movement;
    }

    public double remainingMovement() {
        return movement.remaining();
    }

    /** Spends a flat amount of movement (e.g. standing up) if it fits in the remaining budget. */
    public boolean spendMovement(double blocks) {
        return inTurn && movement.tryCharge(blocks);
    }

    public boolean hasAction() {
        return action;
    }

    /**
     * Grants the bonus action for the current turn (something, e.g. an item or feature, offers a bonus action
     * option). At most one bonus action per turn: returns false if one was already granted this turn, if no own
     * turn is in progress, or during a surprised turn.
     */
    public boolean grantBonusAction() {
        if (!inTurn || surprisedTurn || bonusGrantedThisTurn) return false;
        bonusGrantedThisTurn = true;
        bonusAction = true;
        return true;
    }

    /** True if a bonus action option could be taken now: one is granted and unspent, or can still be granted this turn. */
    public boolean canTakeBonusAction() {
        return bonusAction || inTurn && !surprisedTurn && !bonusGrantedThisTurn;
    }

    /** Takes a bonus action option: grants the bonus action if nothing did yet this turn, and spends it. */
    public boolean takeBonusAction() {
        if (!bonusAction) grantBonusAction();
        return spendBonusAction();
    }

    public boolean hasBonusAction() {
        return bonusAction;
    }

    public boolean hasReaction() {
        return reaction;
    }

    public boolean hasFreeInteraction() {
        return freeInteraction;
    }

    /** Spends the action or the bonus action. */
    public boolean spend(Slot slot) {
        Objects.requireNonNull(slot, "slot");
        if (slot == Slot.ACTION) {
            if (!action) return false;
            action = false;
        } else {
            if (!bonusAction) return false;
            bonusAction = false;
        }
        return true;
    }

    public boolean spendAction() {
        return spend(Slot.ACTION);
    }

    public boolean spendBonusAction() {
        return spend(Slot.BONUS_ACTION);
    }

    /** Spends the reaction (allowed on anyone's turn). */
    public boolean spendReaction() {
        if (!reaction) return false;
        reaction = false;
        return true;
    }

    /** Uses the one free object interaction of this turn (pick up or swap an item). */
    public boolean useFreeInteraction() {
        if (!freeInteraction) return false;
        freeInteraction = false;
        return true;
    }

    /** Dash: pays with {@code slot} and adds this turn's Speed to the movement budget again. */
    public boolean dash(Slot slot) {
        if (!spend(slot)) return false;
        movement.addBudget(speedThisTurn);
        return true;
    }

    /** Disengage: pays with {@code slot}; movement provokes no opportunity attacks until the next own turn. */
    public boolean disengage(Slot slot) {
        if (!spend(slot)) return false;
        disengaging = true;
        return true;
    }

    /** Dodge: pays with {@code slot}; active until the start of the next own turn. */
    public boolean dodge(Slot slot) {
        if (!spend(slot)) return false;
        dodging = true;
        return true;
    }

    public boolean isDisengaging() {
        return disengaging;
    }

    public boolean isDodging() {
        return dodging;
    }
}
