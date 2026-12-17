package io.github.ew2266.battlemap.rules.sheet;

/**
 * Life state of a player character (SRD 5.2.1 "Damage and Healing").
 * <ul>
 *   <li>CONSCIOUS: above 0 HP.</li>
 *   <li>DYING: at 0 HP, Unconscious, making death saving throws.</li>
 *   <li>STABLE: at 0 HP, Unconscious, no longer making death saving throws.</li>
 *   <li>DEAD: died from failed death saves or massive damage.</li>
 * </ul>
 */
public enum LifeState {
    CONSCIOUS, DYING, STABLE, DEAD
}
