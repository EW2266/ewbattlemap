package io.github.ew2266.battlemap.api;

import java.util.Collection;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/** Read-only view of a running (or just ended) encounter. Server thread only; do not keep it past the event. */
public interface EncounterView {
    /** Encounter id, unique while the server runs. */
    int id();

    ServerLevel level();

    /** Current round, 0 before the first turn. */
    int round();

    boolean isEnded();

    /** Participants (players and mobs), in join order. Unmodifiable. */
    Collection<Entity> members();

    boolean contains(Entity entity);

    /** True for a non-player member that is fighting the players right now. */
    boolean isHostile(Entity entity);

    /** The entity whose turn it is, if a turn is in progress. */
    Optional<Entity> currentActor();

    /** Initiative total of a member, if it is in the order. */
    Optional<Integer> initiativeOf(Entity entity);

    /**
     * True while {@code entity} is Dodging: it took the Dodge action (shield) on its turn, until the start of its next
     * turn. The engine itself changes nothing for a Dodging creature; rules mods (EW's D20) give attacks against it
     * Disadvantage (SRD 5.2.1 Dodge).
     */
    boolean isDodging(Entity entity);

    /**
     * True during {@code attacker}'s off-hand attack (the Bonus Action attack with the off-hand weapon). The engine runs
     * it as a normal melee attack with the two hands swapped for that one hit, so the "main hand" is the off-hand
     * weapon while this is true. Rules mods use it for the two-weapon fighting damage rule.
     */
    boolean isOffHandAttack(Entity attacker);
}
