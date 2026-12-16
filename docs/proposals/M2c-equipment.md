# M2c equipment: vanilla weapons and armor mapped to SRD 5.2.1 — v1, decided

Status: **v1 — decided** by the user's tables of 2026-12-16 (`docs/design-input/mob-tables-2026-12-16.md`,
Tables 2–3 and "Decisions"), encoded per `docs/data-format.md` v1. Only the open questions at the end still need
the user. The earlier draft (questions a–f: Shortbow / Light Crossbow, chest-only armor, no tiers) is superseded.

Data: `src/main/resources/data/ewturnbase/ewturnbase/weapon/` and `.../armor/`. SRD numbers checked in
`docs/reference/srd-5.2.1.txt` (lines cited in each file's `source`); every vanilla id checked against
`build/mcsrc/net/minecraft/world/item/Items.java` (block items such as heads via `Blocks.java` ids).

## Weapons (decided)

Attack = `d20 + ability mod + PB + tier`; damage = `die + ability mod + tier` (tier from the `tiers` map).

| File | SRD weapon (lines) | Vanilla items → tier | Damage | Properties | Mastery |
|---|---|---|---|---|---|
| `longsword.json` | Longsword L20739–20745 | wooden 0, golden 0, stone 1, iron 2, diamond 3, netherite sword 4 | 1d8 slashing | Versatile (1d10) | Sap |
| `battleaxe.json` | Battleaxe L20655–20661 | same tiers for the six axes | 1d8 slashing | Versatile (1d10) | Topple |
| `warhammer.json` | Warhammer L20835–20841 | mace 2 | 1d8 bludgeoning; rider "+1d6 bludgeoning per 5 ft fallen" | Versatile (1d10) | **Push** (user decision) |
| `trident.json` | Trident L20823–20829 | trident 2 | 1d8 piercing | Thrown (20/60), Versatile (1d10) | Topple |
| `longbow.json` | Longbow L20910–20917 (Martial Ranged, L20871) | bow 0 | 1d8 piercing | Ammunition (150/600), Heavy, Two-Handed | Slow |
| `heavy_crossbow.json` | Heavy Crossbow L20899–20904 (Martial Ranged) | crossbow 0 | 1d10 piercing | Ammunition (100/400), Heavy, Loading, Two-Handed | Push |

- Versatile 1d10 is never used while a shield is held (SRD versatile rule, user decision).
- Piglins treat golden weapons as +1 (Gilded Affinity): a piglin stat-block trait, not weapon data.
- Removed: `shortbow.json`, `light_crossbow.json`.
- Kept, converted to v1 fields, **not decided**: `unarmed_strike.json` (tiers `{}`, SRD L34496–34510) and
  `improvised_pickaxe/shovel/hoe.json` (1d4, no PB, SRD L33632–33646; tiers all 0 as a placeholder).

## Armor (decided)

Rule (data-format.md v1): only worn slots count; the **lowest rank** among worn pieces decides; all slots empty =
unarmored; turtle shell ranks like an iron helmet (no extra AC); elytra in the chest slot = lowest other rank − 1
(minimum unarmored).

| Rank | File | SRD armor (lines) | Category | AC | Str | Stealth | Items |
|---|---|---|---|---|---|---|---|
| 0 | `unarmored.json` | — (base AC rule L32689–32694) | none | 10 + Dex | — | — | none |
| 1 | `leather.json` | Leather Armor L21025–21031 | light | 11 + Dex | — | — | 4 leather pieces |
| 2 | `hide.json` | Hide Armor L21050–21056 | medium | 12 + Dex (max 2) | — | — | carved pumpkin; skeleton / wither skeleton skull; zombie / creeper / dragon / piglin head |
| 3 | `gold.json` | Ring Mail L21111–21117 (**lead proposal**) | heavy | 14 | — | disadvantage | 4 golden pieces |
| 4 | `chainmail.json` | Scale Mail L21074–21080 | medium | 14 + Dex (max 2) | — | disadvantage | 4 chainmail pieces |
| 5 | `iron.json` | Chain Mail L21123–21129 | heavy | 16 | 13 | disadvantage | 4 iron pieces + turtle_helmet |
| 6 | `diamond.json` | Splint Armor L21135–21141 | heavy | 17 | 15 | disadvantage | 4 diamond pieces |
| 7 | `netherite.json` | Plate Armor L21147–21153 | heavy | 18 | 15 | disadvantage | 4 netherite pieces |
| — | `shield.json` | Shield L21167–21172 | shield | +2 | — | — | shield; `notes`: lost while a bow/crossbow is drawn/loaded; needs a free hand |

Removed (renamed by material): `chain_shirt.json`, `chain_mail.json`, `hide_armor.json`, `leather_armor.json`,
`plate_armor.json`, `splint_armor.json`.

## Open questions (user)

1. **Gold armor stats**: Ring Mail (AC 14, no Str requirement, Stealth disadvantage) is a lead proposal.
2. **Unarmed strike** for empty hands: keep SRD 1 + STR bludgeoning with no tiers?
3. **Tools** (pickaxes, shovels, hoes) are not in the tables. Keep improvised 1d4 without PB, damage types
   piercing / bludgeoning / slashing, tier 0 for every material? Or material tiers, or a Weapon Equivalent
   (SRD L33647–33650: e.g. pickaxe = War Pick)?
4. **Player head** (`minecraft:player_head`) is a head but not a mob head; it is in no armor file. Hide too?
5. **Unarmored `srd_name`** is `null` (no SRD armor entry). OK?
6. **Scores vs modifiers**: the SRD Heavy weapon property (L20335–20338: Disadvantage unless Str/Dex *score* ≥ 13)
   and armor Strength requirements (Str 13 / 15) use scores, but v1 stat blocks give only modifiers. How should
   the engine compare (e.g. mod +1 = score 12 or 13)? And should Heavy apply to mobs at all?
7. **Copper armor**: pending per the Armor rule (none in 1.21.1); no file.
8. **Other held items** (stick, bone, fishing rod, …) in melee: improvised fallback or unarmed strike?
9. **Durability** inside encounters: keep vanilla loss?
10. **Armor/shield training** (SRD L20982–20992: no shield AC and Str/Dex disadvantage without training): with no
    classes yet, is everyone trained?
