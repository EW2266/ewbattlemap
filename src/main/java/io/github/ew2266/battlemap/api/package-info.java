/**
 * Public API of EW's Battle Map for other mods and KubeJS.
 * <p>
 * Contract: nothing here exposes server internals ({@code server.*}) or rules content that is moving to EW's D20
 * (stat blocks, character sheets). Encounters are seen through {@link io.github.ew2266.battlemap.api.EncounterView};
 * extension points are NeoForge events on {@code NeoForge.EVENT_BUS} (package {@code api.event}), all posted on the
 * server thread. Without listeners, the engine uses vanilla values (vanilla damage, speed from the movement speed
 * attribute, initiative bonus 0).
 */
package io.github.ew2266.battlemap.api;
