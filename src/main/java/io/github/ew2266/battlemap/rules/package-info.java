/**
 * Pure-Java rules core: dice, character sheets, turns and action economy.
 * <p>
 * Contract for everything under this package: no {@code net.minecraft} / {@code net.neoforged} /
 * {@code com.mojang} imports, no static mutable state, all randomness through {@link io.github.ew2266.battlemap.rules.dice.Rng}.
 * Enforced by {@code RulesPurityTest}. Rules are compatible with fifth edition (SRD 5.2.1, CC-BY-4.0),
 * paraphrased; see docs/design.md.
 */
package io.github.ew2266.battlemap.rules;
