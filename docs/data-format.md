# Data formats (lead-owned contract, v1 — user tables of 2026-12-16; loaded by `server/data/` reload listeners)

> **Moved (2026-12-16, split step 3):** the data files and their loaders now live in EW's D20
> (`~/ew-mods/ewd20/docs/data-format.md`, `data/ewd20/ewd20/`). This copy is kept as history; the engine ships no
> rules data.

All files are datapack JSON under `src/main/resources/data/ewbattlemap/ewbattlemap/<kind>/<name>.json`
(namespace `ewbattlemap`, folder `ewbattlemap/<kind>` so packs can override or add files).
Units: distances in **feet** (engine converts 5 ft = 1 block), dice as strings parsed by `DiceExpression`
(e.g. `"1d8"`, `"2d6+3"`), damage types lowercase SRD names (`"slashing"`, `"piercing"`, `"bludgeoning"`,
`"fire"`, `"poison"`, …), ability keys `"str" "dex" "con" "int" "wis" "cha"`.
Every file carries `"source"`: where each SRD number came from (`"SRD 5.2.1, Weapons table, srd-5.2.1.txt L20739"`),
or `"ewbattlemap original"` for values we designed. Vanilla ids must exist in `build/mcsrc` (Items.java, EntityType.java).

## weapon/<srd_name>.json
```json
{
  "srd_name": "Longsword",
  "category": "martial_melee",            // simple_melee | simple_ranged | martial_melee | martial_ranged | unarmed | improvised (no proficiency)
  "damage": "1d8",
  "damage_type": "slashing",
  "properties": ["versatile"],            // finesse, light, heavy, two_handed, versatile, thrown, reach, ammunition, loading
  "versatile_damage": "1d10",             // only with versatile; never used while a shield is held (SRD versatile rule)
  "range_ft": null,                        // {"normal": 150, "long": 600} for ranged / thrown
  "mastery": "sap",                        // cleave | graze | nick | push | sap | slow | topple | vex | null (unarmed/improvised)
  "tiers": {"minecraft:wooden_sword": 0, "minecraft:golden_sword": 0, "minecraft:stone_sword": 1,
            "minecraft:iron_sword": 2, "minecraft:diamond_sword": 3, "minecraft:netherite_sword": 4},
  "riders": [],                            // extra on-hit text, e.g. "+1d6 bludgeoning per 5 ft fallen" (mace)
  "source": "..."
}
```
`tiers` maps every vanilla item of this weapon to its tier bonus (user decision 2026-12-16). Attack roll:
`d20 + ability mod + PB + tier`; damage: `die + ability mod + tier`. Damage strings may be constants (`"1"`).
`[]`/`{}` tiers for the unarmed strike.

## armor/<name>.json
```json
{
  "srd_name": "Chain Mail",
  "category": "heavy",                     // light | medium | heavy | shield | none (unarmored)
  "rank": 5,                               // armor tier order, see rule below
  "base_ac": 16,
  "dex_cap": 0,                            // null = full Dex modifier, 2 (medium), 0 (heavy)
  "strength_requirement": 13,              // null if none; below it: speed -10 ft
  "stealth_disadvantage": true,
  "ac_bonus": null,                        // shields: 2 (shields have base_ac/dex_cap/rank null)
  "notes": null,                           // optional free-text rules (e.g. the shield drawn-bow rule)
  "items": ["minecraft:iron_helmet", "minecraft:iron_chestplate", "minecraft:iron_leggings", "minecraft:iron_boots"],
  "source": "..."
}
```
**Armor rule (user decisions 2026-12-16):**
- Rank order: unarmored (0) < leather (1) < hide (2: carved pumpkin and mob heads in the head slot count as hide)
  < gold (3) < chainmail (4) < iron (5) < diamond (6) < netherite (7). No copper tier (not in 1.21.1; user: ignore copper).
- Only worn armor slots count (head, chest, legs, feet); empty slots are ignored. All empty = unarmored (10 + DEX).
- The LOWEST rank among the worn pieces decides the armor used.
- Turtle shell ranks like an iron helmet (rank 5), no extra AC.
- Elytra in the chest slot: use (lowest rank of the other worn pieces) − 1, minimum unarmored. Holding it changes nothing.
- Shield: +2 AC, lost while a bow or crossbow is being drawn/loaded (in main or off hand).

## stat_block/<entity_path>.json
```json
{
  "entity": "minecraft:zombie",
  "srd_creature": "Zombie",                // null when the block is ewbattlemap original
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
     "damage": "1d8+1", "damage_type": "bludgeoning", "extra": null}
  ],
  "traits": [{"id": "undead_fortitude", "summary": "paraphrased one-liner"}],
  "legendary": null,                       // {"actions_per_round": 3, "resistances_per_day": 3} for bosses
  "notes": "...",
  "source": "..."
}
```

Stat block encodings (added after the M2c mob run):
- `attacks[].kind`: `melee` | `ranged` | `save` (save effects: `to_hit` null, `extra` like
  `"SAVE DEX DC 11; 15-ft Emanation; half on success; Recharge 5-6"`; structured fields come with the loader).
- `speed_ft: 0` for fly/swim-only mobs; fly/swim/climb speeds are traits `{"id": "fly", "summary": "Fly 60 ft."}`.
- `attacks_per_action` is the count; which attacks a mixed multiattack uses is a `multiattack_rule` trait.
- `damage: "0"` where vanilla deals no damage; second damage types / riders live in `extra` text for now.
- Legendary action options are traits with id prefix `legendary_action_`.

**v1 stat block rules (user tables, docs/design-input/mob-tables-2026-12-16.md):**
- Every value comes from the user's tables, not from SRD creature blocks (user: "just use my table"). Exception:
  Polar Bear multiattack follows the SRD (two Rend attacks every turn). `srd_creature` is null everywhere.
- HP: `max_hp_level1: "vanilla"`; the table's HP goes to `notes` only.
- New fields: `"creature_type": "undead"`, `"tags": ["piglin"]` (the table's tag in parentheses, lowercase),
  `"ability_mods": {"str": 1, "dex": -2, "con": 3}` (the table gives modifiers, not scores; `abilities` is dropped).
- Attacks use `"ability": "str"|"dex"|"con"|null` (any ability key is allowed) plus `damage` without the modifier (`"1d4 + STR"` → `"damage": "1d4",
  "ability": "str"`); `to_hit` is null (engine computes PB + ability mod). `"1 + STR"` → `"damage": "1"`.
- The listed natural attack is used when the mob is unarmed; a mob holding a weapon uses the weapon instead
  (plus any chassis damage riders from its traits).
- Values the tables don't give (speed, INT/WIS/CHA, saves, skills) are `null` — open questions for the user.

**v1.1 additions (round 2 answers, 2026-12-16):**
- Variants: `stat_block/<entity_path>__<variant>.json` with `"variant": "<name>"` (e.g. `rabbit__killer`,
  `slime__size_1`, `panda__aggressive`, `goat__screaming`). The base file has `"variant": null`. The engine picks the
  variant from vanilla state (slime size, rabbit type, panda gene, goat screaming flag).
- `speed_ft` is required (never null, never 0); `initiative_bonus` = DEX mod; INT/WIS/CHA filled by the lead rule.
- Attacks: `damage_type` is always ONE type. `"ability": null` → to-hit = PB only. Ranged effects: attack roll first,
  then `"rider_save": {"ability": "con", "dc": 11, "effect": "poisoned", "rounds": 1}` on a hit (null if none).
  Save attacks: no damage on a success. Durations in rounds (1 round = 6 s = 120 ticks, rounded up).
- Creatures with no attack (villager, wandering trader): `attacks: []`, trait `flee` (Dash is their action).
- Weapons: `pickaxe` items → `war_pick.json`. Durability: not lost per hit in combat; counted and applied at the
  end of the encounter. Everyone counts as trained in armor and shields (no classes yet).
- `speed_by_held` (optional, else null): speed depending on the held item, e.g. skeleton family
  `{"ranged": 20, "melee": 25}`; `speed_ft` = the default (spawn equipment). User decision 2026-12-16.

**Loader notes (2026-12-16, lead decisions on worker questions):**
- `range_ft.long` may be null: no long range (ghast, witch).
- `attacks_per_action: 0` is allowed only with `attacks: []`; the built StatBlock uses 1 (it has nothing to attack with).
- Override = same file path in a higher datapack. Two different files for the same (entity, variant) or the same item
  in two weapon/armor files = error, the first in sorted resource-location order wins.
- `speed_by_held` "ranged" = a bow in the main hand, else the off hand (vanilla skeleton rule, AbstractSkeleton L156-171);
  a crossbow does not count. Any other held item = "melee".
- Armor: heavy armor (`dex_cap: 0`) adds no DEX at all, negative included (SRD L20963-20965); medium applies negative DEX.
  STR requirement and stealth disadvantage come from the armor actually used (lowest rank). Unlisted items in armor
  slots count as empty. Shield in either hand; +2 lost only while actively drawing a bow / loading a crossbow.
- A bad file is logged with its resource location and skipped; the reload continues.
