package io.github.ew2266.battlemap.rules.data.equipment;

/** A held item resolved to a weapon and its tier bonus. */
public record WeaponMatch(WeaponDefinition weapon, int tier) { }
