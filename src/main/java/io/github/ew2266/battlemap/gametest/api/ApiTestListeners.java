package io.github.ew2266.battlemap.gametest.api;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.api.EncounterView;
import io.github.ew2266.battlemap.api.event.CombatantStatsEvent;
import io.github.ew2266.battlemap.api.event.EncounterAttackEvent;
import io.github.ew2266.battlemap.api.event.EncounterEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * Listeners for {@link ApiGameTests}. They act only on entities carrying one of the tags below, so they never touch
 * other tests (GameTests share one server) or normal play.
 */
@EventBusSubscriber(modid = BattleMapMod.MODID)
public final class ApiTestListeners {
    static final String STATS = "ewbattlemap.apitest.stats";
    static final String MISS = "ewbattlemap.apitest.miss";
    static final String ONE_DAMAGE = "ewbattlemap.apitest.onedamage";
    static final String LIFE = "ewbattlemap.apitest.life";

    /** Lifecycle event names seen for encounters with a {@link #LIFE}-tagged member, keyed by encounter id. */
    static final Map<Integer, List<String>> LIFECYCLE = new ConcurrentHashMap<>();
    /** Attack events seen for {@link #MISS} / {@link #ONE_DAMAGE} targets. */
    static final List<EncounterAttackEvent> ATTACKS = Collections.synchronizedList(new ArrayList<>());

    private ApiTestListeners() { }

    /** LOWEST priority: runs after the stat block listener, so these values win (later listener wins). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onStats(CombatantStatsEvent event) {
        if (!event.getEntity().getTags().contains(STATS)) return;
        event.setSpeedFeet(40);
        event.setInitiativeBonus(7);
        event.setTieBreaker(2);
    }

    @SubscribeEvent
    public static void onAttack(EncounterAttackEvent event) {
        var tags = event.getTarget().getTags();
        if (tags.contains(MISS)) {
            ATTACKS.add(event);
            event.setCanceled(true);
        } else if (tags.contains(ONE_DAMAGE)) {
            ATTACKS.add(event);
            event.setAmount(1);
        }
    }

    @SubscribeEvent
    public static void onLifecycle(EncounterEvent event) {
        if (event instanceof EncounterAttackEvent) return;
        EncounterView enc = event.getEncounter();
        boolean tagged = false;
        for (Entity e : enc.members()) tagged |= e.getTags().contains(LIFE);
        if (event instanceof EncounterEvent.ParticipantLeft left) tagged |= left.getEntity().getTags().contains(LIFE);
        if (!tagged) return;
        String name = event.getClass().getSimpleName();
        if (event instanceof EncounterEvent.ActionSpent a) name += ":" + a.getKind();
        LIFECYCLE.computeIfAbsent(enc.id(), k -> Collections.synchronizedList(new ArrayList<>())).add(name);
    }
}
