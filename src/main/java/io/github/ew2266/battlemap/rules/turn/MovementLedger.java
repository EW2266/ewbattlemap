package io.github.ew2266.battlemap.rules.turn;

/**
 * Movement accounting for one turn (spike S2): the horizontal path length walked, plus a flat cost per jump,
 * measured against a budget in blocks. Vertical movement is ignored (falling is free).
 * <p>
 * Feed it successive accepted positions with {@link #moveTo}. Deltas shorter than {@link #MIN_STEP} are
 * ignored without moving the baseline, so slow creeping still adds up. Knockback, teleports and other
 * movement the mover didn't choose go through {@link #recordExempt}, which re-baselines without charging.
 * The ledger records overruns (spent may exceed the budget) so the server can detect them; {@link #remaining()}
 * never goes below 0. Not thread-safe.
 */
public final class MovementLedger {
    /** Default tolerance over budget before a correction, in blocks (S2: about 0.3-0.5). */
    public static final double DEFAULT_TOLERANCE = 0.5;
    /** Horizontal deltas below this are treated as jitter and not charged (yet). */
    public static final double MIN_STEP = 0.01;

    private final double jumpCost;
    private double budget;
    private double spent;
    private double runUp;
    private boolean hasPosition;
    private double lastX;
    private double lastZ;

    /**
     * @param budgetBlocks movement allowed this turn, >= 0
     * @param jumpCostBlocks flat cost charged per jump, >= 0
     */
    public MovementLedger(double budgetBlocks, double jumpCostBlocks) {
        this.budget = requireNonNegative(budgetBlocks, "budgetBlocks");
        this.jumpCost = requireNonNegative(jumpCostBlocks, "jumpCostBlocks");
    }

    /** Sets the baseline position (e.g. at turn start) without charging anything. */
    public void start(double x, double z) {
        setBaseline(x, z);
    }

    /**
     * Records a new position and charges the horizontal distance from the last one. The first position
     * ever recorded only sets the baseline. Returns the amount charged.
     */
    public double moveTo(double x, double z) {
        return moveTo(x, z, 1);
    }

    /** Like {@link #moveTo(double, double)}, at {@code factor} times the distance (swimming). */
    public double moveTo(double x, double z, double factor) {
        requireNonNegative(factor, "factor");
        requireFinite(x, "x");
        requireFinite(z, "z");
        if (!hasPosition) {
            setBaseline(x, z);
            return 0;
        }
        double delta = Math.hypot(x - lastX, z - lastZ);
        if (delta < MIN_STEP) return 0;
        spent += delta * factor;
        runUp += delta;
        lastX = x;
        lastZ = z;
        return delta * factor;
    }

    /** Records a movement that costs nothing (knockback, teleport, command) and re-baselines to it. */
    public void recordExempt(double x, double z) {
        setBaseline(x, z);
    }

    /** Charges the flat jump cost. Horizontal distance during the jump is still charged via {@link #moveTo}. */
    public void recordJump() {
        spent += jumpCost;
    }

    /** Charges a flat amount of movement (e.g. standing up), even past the budget. */
    public void charge(double blocks) {
        spent += requireNonNegative(blocks, "blocks");
    }

    /** Charges {@code blocks} only if that fits in the remaining budget. */
    public boolean tryCharge(double blocks) {
        requireNonNegative(blocks, "blocks");
        if (blocks > remaining()) return false;
        spent += blocks;
        return true;
    }

    /** Blocks walked since the start or the last {@link #resetRunUp()}; flat charges and exempt moves don't count. */
    public double runUp() {
        return runUp;
    }

    public void resetRunUp() {
        runUp = 0;
    }

    /** Raises the budget (e.g. Dash). */
    public void addBudget(double blocks) {
        budget += requireNonNegative(blocks, "blocks");
    }

    /** Raises or lowers the budget (never below 0); distance already spent stays spent. */
    public void adjustBudget(double delta) {
        if (!Double.isFinite(delta)) throw new IllegalArgumentException("delta must be finite");
        budget = Math.max(0, budget + delta);
    }

    public double budget() {
        return budget;
    }

    public double spent() {
        return spent;
    }

    public double jumpCost() {
        return jumpCost;
    }

    /** Budget left, never negative. */
    public double remaining() {
        return Math.max(0, budget - spent);
    }

    /** True if spent exceeds the budget by more than {@link #DEFAULT_TOLERANCE}. */
    public boolean isOverBudget() {
        return isOverBudget(DEFAULT_TOLERANCE);
    }

    /** True if spent exceeds the budget by more than {@code tolerance} blocks. */
    public boolean isOverBudget(double tolerance) {
        requireNonNegative(tolerance, "tolerance");
        return spent > budget + tolerance;
    }

    private void setBaseline(double x, double z) {
        requireFinite(x, "x");
        requireFinite(z, "z");
        lastX = x;
        lastZ = z;
        hasPosition = true;
    }

    private static double requireFinite(double v, String name) {
        if (!Double.isFinite(v)) throw new IllegalArgumentException(name + " must be finite, got " + v);
        return v;
    }

    private static double requireNonNegative(double v, String name) {
        requireFinite(v, name);
        if (v < 0) throw new IllegalArgumentException(name + " must be >= 0, got " + v);
        return v;
    }
}
