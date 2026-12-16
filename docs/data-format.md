# Data formats (lead-owned contract, v0 — drafts until loaders exist in M3)

All files are datapack JSON under `src/main/resources/data/ewturnbase/ewturnbase/<kind>/<name>.json`
(namespace `ewturnbase`, folder `ewturnbase/<kind>` so packs can override or add files).
Units: distances in **feet** (engine converts 5 ft = 1 block), dice as strings parsed by `DiceExpression`
(e.g. `"1d8"`, `"2d6+3"`), damage types lowercase SRD names (`"slashing"`, `"piercing"`, `"bludgeoning"`,
`"fire"`, `"poison"`, …), ability keys `"str" "dex" "con" "int" "wis" "cha"`.
Every file carries `"source"`: where each SRD number came from (`"SRD 5.2.1, Weapons table, srd-5.2.1.txt L20739"`),
or `"ewturnbase original"` for values we designed. Vanilla ids must exist in `build/mcsrc` (Items.java, EntityType.java).

## weapon/<srd_name>.json
```json
{
  "srd_name": "Longsword",
  "category": "martial_melee",            // simple_melee | simple_ranged | martial_melee | martial_ranged
  "damage": "1d8",
  "damage_type": "slashing",
  "properties": ["versatile"],            // finesse, light, heavy, two_handed, versatile, thrown, reach, ammunition, loading
  "versatile_damage": "1d10",             // only with versatile
  "range_ft": null,                        // {"normal": 150, "long": 600} for ranged / thrown
  "mastery": "sap",                        // cleave | graze | nick | push | sap | slow | topple | vex
  "items": ["minecraft:iron_sword"],       // vanilla item ids and/or item tags ("#minecraft:swords")
  "source": "..."
}
```

## armor/<name>.json
```json
{
  "srd_name": "Chain Mail",
  "category": "heavy",                     // light | medium | heavy | shield
  "base_ac": 16,
  "dex_cap": 0,                            // null = full Dex modifier (light), 2 (medium), 0 (heavy)
  "strength_requirement": 13,              // null if none; below it: speed -10 ft
  "stealth_disadvantage": true,
  "ac_bonus": null,                        // shields: 2
  "items": ["minecraft:chainmail_chestplate"],
  "source": "..."
}
```
How vanilla's 4 armor pieces combine into one SRD armor is an open design question (see proposal doc).

## stat_block/<entity_path>.json
```json
{
  "entity": "minecraft:zombie",
  "srd_creature": "Zombie",                // null when the block is ewturnbase original
  "level": 1,
  "max_hp_level1": "vanilla",              // level 1 HP = the entity's vanilla max_health (user decision)
  "ac": 8,
  "speed_ft": 20,
  "abilities": {"str": 13, "dex": 6, "con": 16, "int": 3, "wis": 6, "cha": 5},
  "proficiency_bonus": 2,
  "challenge_rating": "1/4",
  "initiative_bonus": -2,
  "saving_throw_proficiencies": ["wis"],
  "skills": {"perception": 0},             // optional bonuses as printed
  "passive_perception": 8,
  "resistances": [], "vulnerabilities": [], "immunities": ["poison"], "condition_immunities": ["exhaustion", "poisoned"],
  "attacks_per_action": 1,                 // multiattack count
  "attacks": [
    {"name": "Slam", "kind": "melee", "to_hit": 3, "reach_ft": 5, "range_ft": null,
     "damage": "1d6+1", "damage_type": "bludgeoning", "extra": null}
  ],
  "traits": [{"id": "undead_fortitude", "summary": "paraphrased one-liner"}],
  "legendary": null,                       // {"actions_per_round": 3, "resistances_per_day": 3} for bosses
  "notes": "...",
  "source": "..."
}
```
