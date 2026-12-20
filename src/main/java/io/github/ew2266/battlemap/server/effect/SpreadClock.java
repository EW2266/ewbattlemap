package io.github.ew2266.battlemap.server.effect;

import io.github.ew2266.battlemap.server.encounter.CombatEncounter;
import io.github.ew2266.battlemap.server.encounter.EncounterManager;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.ticks.LevelTicks;
import net.minecraft.world.ticks.ScheduledTick;

/**
 * Water, lava and fire near a fight stand still and spread once per round (user decision 2026-12-19): when a new round
 * starts, 6 seconds of their scheduled ticks run at once ({@link #advanceRound}).
 * <p>
 * A tick that comes due near an encounter is held here and scheduled again a second later. The level's own (saved)
 * schedule therefore always knows the block, and it simply goes on after the fight, also after a crash. During
 * advanceRound the ticks the blocks schedule are captured ({@link #capture}) and run at their time within the round.
 * Server thread only.
 */
public final class SpreadClock {
    private static final int RECHECK_TICKS = 20;
    /** Safety limit of ticks per encounter and round. */
    private static final int MAX_RUNS = 20_000;

    /** A block or fluid (type) waiting at a position. */
    private record Spot(BlockPos pos, Object type) { }

    private record Due(Spot spot, long time, long order) { }

    /** Held spots and the ticks they still have to wait at the start of the next round. */
    private static final Map<ServerLevel, Map<Spot, Integer>> HELD = new WeakHashMap<>();
    @Nullable private static Run running;

    private SpreadClock() { }

    /** Whether time stands still for the blocks here. */
    public static boolean isFrozen(ServerLevel level, BlockPos pos) {
        return EncounterManager.nearestTo(level, pos) != null;
    }

    /** A scheduled tick is due in the level. Returns true if it must not run now. */
    public static boolean hold(ServerLevel level, BlockPos pos, Object type) {
        boolean fluid = type instanceof Fluid;
        if (!fluid && !(type instanceof BaseFireBlock)) return false;
        Map<Spot, Integer> held = HELD.get(level);
        if (!isFrozen(level, pos)) {
            if (held != null) held.remove(new Spot(pos, type));
            return false;
        }
        boolean present = fluid ? level.getFluidState(pos).is((Fluid) type) : level.getBlockState(pos).is((Block) type);
        if (!present) return true; // gone: the tick would do nothing
        HELD.computeIfAbsent(level, l -> new HashMap<>()).putIfAbsent(new Spot(pos.immutable(), type), 0);
        reschedule(level, pos, type);
        return true;
    }

    private static void reschedule(ServerLevel level, BlockPos pos, Object type) {
        if (type instanceof Fluid fluid) level.scheduleTick(pos, fluid, RECHECK_TICKS);
        else level.scheduleTick(pos, (Block) type, RECHECK_TICKS);
    }

    /** One round passes for the held blocks around this encounter. */
    public static void advanceRound(CombatEncounter encounter) {
        ServerLevel level = encounter.level();
        Map<Spot, Integer> held = HELD.get(level);
        if (held == null || held.isEmpty() || running != null) return;
        Run run = new Run(level);
        for (Iterator<Map.Entry<Spot, Integer>> it = held.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Spot, Integer> e = it.next();
            CombatEncounter owner = EncounterManager.nearestTo(level, e.getKey().pos());
            if (owner != null && owner != encounter) continue;
            it.remove();
            if (owner == encounter) run.add(e.getKey(), e.getValue());
        }
        running = run;
        try {
            for (int i = 0; i < MAX_RUNS && run.next(); i++) { }
        } finally {
            running = null;
        }
        for (Due due : run.queue) {
            held.put(due.spot(), (int) Math.max(0, due.time() - RoundClock.ROUND_TICKS));
            reschedule(level, due.spot().pos(), due.spot().type());
        }
    }

    /** A tick is being scheduled in some level. Returns true if it was taken over by the round being played. */
    public static boolean capture(LevelTicks<?> ticks, ScheduledTick<?> tick) {
        Run run = running;
        if (run == null || ticks != run.level.getFluidTicks() && ticks != run.level.getBlockTicks()) return false;
        if (!(tick.type() instanceof Fluid) && !(tick.type() instanceof BaseFireBlock)) return false;
        if (!isFrozen(run.level, tick.pos())) return false; // spread out of the fight: goes on in real time
        run.add(new Spot(tick.pos().immutable(), tick.type()), run.now + Math.max(1, tick.triggerTick() - run.level.getGameTime()));
        return true;
    }

    private static final class Run {
        final ServerLevel level;
        final PriorityQueue<Due> queue = new PriorityQueue<>(Comparator.comparingLong(Due::time).thenComparingLong(Due::order));
        private final java.util.Set<Spot> queued = new java.util.HashSet<>();
        private long order;
        long now;

        Run(ServerLevel level) {
            this.level = level;
        }

        void add(Spot spot, long time) {
            if (queued.add(spot)) queue.add(new Due(spot, time, order++)); // one per spot, as LevelChunkTicks
        }

        /** Runs the next tick of this round, as ServerLevel.tickFluid / tickBlock. False when the round is over. */
        boolean next() {
            Due due = queue.peek();
            if (due == null || due.time() >= RoundClock.ROUND_TICKS) return false;
            queue.remove();
            queued.remove(due.spot());
            now = due.time();
            BlockPos pos = due.spot().pos();
            if (!level.isLoaded(pos)) return true;
            if (due.spot().type() instanceof Fluid fluid) {
                FluidState state = level.getFluidState(pos);
                if (state.is(fluid)) state.tick(level, pos);
            } else {
                BlockState state = level.getBlockState(pos);
                if (state.is((Block) due.spot().type())) state.tick(level, pos, level.random);
            }
            return true;
        }
    }
}
