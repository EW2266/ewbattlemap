package io.github.ew2266.battlemap.rules.data.equipment;

import java.util.Collection;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * The Armor rule (docs/data-format.md "Armor rule", user decisions 2026-12-16):
 * <ul>
 *   <li>Only worn armor slots count; empty slots are ignored; all empty = unarmored (10 + DEX).</li>
 *   <li>The lowest rank among the worn pieces decides the armor used.</li>
 *   <li>Elytra in the chest slot: (lowest rank of the other worn pieces) - 1, minimum unarmored.</li>
 *   <li>Shield: +ac_bonus, lost while a bow or crossbow is being drawn/loaded.</li>
 *   <li>Below the used armor's Strength requirement: -10 ft speed (SRD 5.2.1 srd-5.2.1.txt L20967-20970).</li>
 * </ul>
 * AC per armor: base + Dex; Dex is capped by {@code dexCap}; {@code dexCap == 0} adds no Dex at all, not even a
 * negative one (SRD heavy armor: "your AC is 16 in Chain Mail", srd-5.2.1.txt L20963-20965).
 * Turtle shell ranks like iron through the data (iron.json lists minecraft:turtle_helmet).
 */
public final class ArmorClassRule {
    public static final int STRENGTH_SPEED_PENALTY_FT = 10;

    private final NavigableMap<Integer, ArmorDefinition> byRank;

    /** @param bodyArmor all loaded non-shield armor definitions (ranks should be unique; the first one wins) */
    public ArmorClassRule(Collection<ArmorDefinition> bodyArmor) {
        TreeMap<Integer, ArmorDefinition> map = new TreeMap<>();
        for (ArmorDefinition def : bodyArmor) {
            if (def.isShield()) continue;
            map.putIfAbsent(def.rank(), def);
        }
        map.putIfAbsent(0, ArmorDefinition.BUILT_IN_UNARMORED);
        this.byRank = map;
    }

    /** The armor used for a rank: the exact rank, else the next lower defined rank, else unarmored. */
    public ArmorDefinition forRank(int rank) {
        Map.Entry<Integer, ArmorDefinition> e = byRank.floorEntry(Math.max(0, rank));
        return e != null ? e.getValue() : byRank.firstEntry().getValue();
    }

    /**
     * @param worn            body armor per worn slot; missing/null = empty. Shields here are ignored.
     *                        With {@code elytraInChest} any CHEST entry is ignored (the elytra occupies it).
     * @param elytraInChest   an elytra is worn in the chest slot
     * @param shield          the shield definition held in either hand, or null
     * @param drawingOrLoading a bow or crossbow is being drawn/loaded (either hand)
     */
    public ArmorResult compute(Map<ArmorSlot, ArmorDefinition> worn, boolean elytraInChest, ArmorDefinition shield,
                               boolean drawingOrLoading, int dexMod, int strScore) {
        Integer lowest = null;
        for (ArmorSlot slot : ArmorSlot.values()) {
            if (elytraInChest && slot == ArmorSlot.CHEST) continue;
            ArmorDefinition def = worn == null ? null : worn.get(slot);
            if (def == null || def.isShield()) continue;
            if (lowest == null || def.rank() < lowest) lowest = def.rank();
        }
        int rank = lowest == null ? 0 : lowest;
        if (elytraInChest) rank = Math.max(0, rank - 1);
        ArmorDefinition used = forRank(rank);

        int ac = used.baseAc() + dexPart(used.dexCap(), dexMod);
        int speedPenalty = used.strengthRequirement() != null && strScore < used.strengthRequirement()
                ? STRENGTH_SPEED_PENALTY_FT : 0;
        boolean shieldHeld = shield != null && shield.isShield();
        int shieldBonus = shieldHeld && !drawingOrLoading ? shield.acBonus() : 0;
        return new ArmorResult(ac + shieldBonus, speedPenalty, used.stealthDisadvantage(), used, shieldBonus,
                shieldHeld);
    }

    static int dexPart(Integer dexCap, int dexMod) {
        if (dexCap == null) return dexMod;
        if (dexCap == 0) return 0;
        return Math.min(dexMod, dexCap);
    }
}
