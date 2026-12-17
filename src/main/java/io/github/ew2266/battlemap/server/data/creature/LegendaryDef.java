package io.github.ew2266.battlemap.server.data.creature;

/** The {@code legendary} object: Legendary Actions per round and Legendary Resistances per day (both >= 0). */
public record LegendaryDef(int actionsPerRound, int resistancesPerDay) {
    public LegendaryDef {
        if (actionsPerRound < 0 || resistancesPerDay < 0) {
            throw new IllegalArgumentException("legendary counts must be >= 0, got " + actionsPerRound + "/" + resistancesPerDay);
        }
    }
}
