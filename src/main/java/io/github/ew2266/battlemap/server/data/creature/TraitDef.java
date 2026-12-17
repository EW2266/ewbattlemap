package io.github.ew2266.battlemap.server.data.creature;

import java.util.Objects;

/** A trait as written in the file: an id and a free-text summary (opaque, not interpreted). */
public record TraitDef(String id, String summary) {
    public TraitDef {
        Objects.requireNonNull(id, "id");
    }
}
