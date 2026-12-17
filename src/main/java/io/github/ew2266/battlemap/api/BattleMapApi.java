package io.github.ew2266.battlemap.api;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.world.entity.Entity;

/** Entry point for queries. Extension points are the events in {@code api.event}. Server thread only. */
public final class BattleMapApi {
    private static volatile Function<Entity, Optional<? extends EncounterView>> lookup = e -> Optional.empty();

    private BattleMapApi() { }

    /** The encounter this entity takes part in, if any. */
    public static Optional<EncounterView> encounterOf(Entity entity) {
        return lookup.apply(entity).map(e -> e);
    }

    /** True if it is this entity's turn in its encounter right now. */
    public static boolean isActing(Entity entity) {
        return encounterOf(entity).flatMap(EncounterView::currentActor).map(a -> a.getUUID().equals(entity.getUUID()))
            .orElse(false);
    }

    /** Engine internal: the server's encounter manager installs its lookup here (keeps {@code api} free of server imports). */
    public static void installLookup(Function<Entity, Optional<? extends EncounterView>> encounterLookup) {
        lookup = Objects.requireNonNull(encounterLookup);
    }
}
