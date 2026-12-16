package io.github.ew2266.turnbase.server.service;

import java.util.Objects;

/**
 * Lookup for server subsystems so packages stay decoupled. Implementations register themselves once during
 * mod setup (e.g. in their own {@code FMLCommonSetupEvent} listener); until then the NO_OP versions answer.
 * Lead-owned contract.
 */
public final class TurnbaseServices {
    private static volatile FreezeService freeze = FreezeService.NO_OP;
    private static volatile MovementGate movement = MovementGate.NO_OP;
    private static volatile CreatureData creatures = CreatureData.NO_OP;

    private TurnbaseServices() { }

    public static FreezeService freeze() { return freeze; }
    public static MovementGate movement() { return movement; }
    public static CreatureData creatures() { return creatures; }

    public static void registerFreeze(FreezeService service) { freeze = Objects.requireNonNull(service); }
    public static void registerMovement(MovementGate service) { movement = Objects.requireNonNull(service); }
    public static void registerCreatures(CreatureData service) { creatures = Objects.requireNonNull(service); }
}
