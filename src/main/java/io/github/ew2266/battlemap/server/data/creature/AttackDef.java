package io.github.ew2266.battlemap.server.data.creature;

import io.github.ew2266.battlemap.rules.dice.DiceExpression;
import io.github.ew2266.battlemap.rules.sheet.Ability;
import java.util.Objects;

/**
 * One natural attack from a stat block file. {@code damage} is parsed at load time; {@code damageText} keeps the
 * file's spelling. Nullable: {@code ability} (to-hit = PB only), {@code toHit}, {@code reachFeet}, {@code range},
 * {@code damageType}, {@code extra} (free text, never parsed) and {@code riderSave}.
 */
public record AttackDef(String name, Kind kind, Ability ability, Integer toHit, Integer reachFeet, Range range,
                        DiceExpression damage, String damageText, String damageType, String extra, RiderSave riderSave) {
    public AttackDef {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(damage, "damage");
        Objects.requireNonNull(damageText, "damageText");
    }

    public enum Kind { MELEE, RANGED, SAVE }

    /** {@code range_ft}: normal and long range in feet; {@code longFeet} is {@code null} when the file gives none. */
    public record Range(int normalFeet, Integer longFeet) {
        public Range {
            if (normalFeet < 0 || (longFeet != null && longFeet < normalFeet)) {
                throw new IllegalArgumentException("range must be 0 <= normal <= long, got " + normalFeet + "/" + longFeet);
            }
        }
    }
}
