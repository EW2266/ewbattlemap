# M2c equipment: vanilla weapons and armor mapped to SRD 5.2.1 — v1, decided

Status: **v1.1 — decided** by the user's tables of 2026-12-16 (`docs/design-input/mob-tables-2026-12-16.md`,
Tables 2–3, "Decisions" and "Round 2 answers" 32–37), encoded per `docs/data-format.md` v1 + v1.1. Only the open questions at the end still need
the user. The earlier draft (questions a–f: Shortbow / Light Crossbow, chest-only armor, no tiers) is superseded.

Data: `src/main/resources/data/ewbattlemap/ewbattlemap/weapon/` and `.../armor/`. SRD numbers checked in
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
| `war_pick.json` | War Pick L20847–20853 (Martial Melee) | all six pickaxes 0 (**placeholder**, see open question 1) | 1d8 piercing | Versatile (1d10) | Sap |
| `unarmed_strike.json` | Unarmed Strike L34496–34510 | empty hand, no tiers | 1 + STR bludgeoning | — | — |
| `improvised_shovel.json`, `improvised_hoe.json` | Improvised Weapons L33632–33646 | six shovels / six hoes, all 0 (placeholder) | 1d4 bludgeoning / slashing, no PB | — | — |

- Versatile 1d10 is never used while a shield is held (SRD versatile rule, user decision).
- Piglins treat golden weapons as +1 (Gilded Affinity): a piglin stat-block trait, not weapon data.
- Removed: `shortbow.json`, `light_crossbow.json`.
- Removed: `improvised_pickaxe.json` (pickaxes = War Pick, round 2 answer 33).
- Pickaxes = War Pick; shovels and hoes stay improvised (answer 33). Empty hand = Unarmed Strike 1 + STR, no tier
  (answer 32). Other held items (stick, bone, fishing rod, …) are improvised (answer 34; no data file yet).
- Durability is not lost per hit in combat; uses are counted and applied at the end of the encounter (answer 37).

## Armor (decided)

Rule (data-format.md v1): only worn slots count; the **lowest rank** among worn pieces decides; all slots empty =
unarmored; turtle shell ranks like an iron helmet (no extra AC); elytra in the chest slot = lowest other rank − 1
(minimum unarmored).

| Rank | File | SRD armor (lines) | Category | AC | Str | Stealth | Items |
|---|---|---|---|---|---|---|---|
| 0 | `unarmored.json` | — (base AC rule L32689–32694) | none | 10 + Dex | — | — | none |
| 1 | `leather.json` | Leather Armor L21025–21031 | light | 11 + Dex | — | — | 4 leather pieces |
| 2 | `hide.json` | Hide Armor L21050–21056 | medium | 12 + Dex (max 2) | — | — | carved pumpkin; skeleton / wither skeleton skull; zombie / creeper / dragon / piglin / player head |
| 3 | `gold.json` | Ring Mail L21111–21117 (**lead proposal**) | heavy | 14 | — | disadvantage | 4 golden pieces |
| 4 | `chainmail.json` | Scale Mail L21074–21080 | medium | 14 + Dex (max 2) | — | disadvantage | 4 chainmail pieces |
| 5 | `iron.json` | Chain Mail L21123–21129 | heavy | 16 | 13 | disadvantage | 4 iron pieces + turtle_helmet |
| 6 | `diamond.json` | Splint Armor L21135–21141 | heavy | 17 | 15 | disadvantage | 4 diamond pieces |
| 7 | `netherite.json` | Plate Armor L21147–21153 | heavy | 18 | 15 | disadvantage | 4 netherite pieces |
| — | `shield.json` | Shield L21167–21172 | shield | +2 | — | — | shield; `notes`: lost while a bow/crossbow is drawn/loaded; needs a free hand; everyone trained |

Removed (renamed by material): `chain_shirt.json`, `chain_mail.json`, `hide_armor.json`, `leather_armor.json`,
`plate_armor.json`, `splint_armor.json`.

- `minecraft:player_head` counts as Hide (answer 35; id checked in Items.java L1573 / Blocks.java L3011-3012).
- Everyone counts as trained in armor and shields (answer 36; SRD L20982–20992 untrained penalties never apply yet).
- Strength requirements and the Heavy weapon property use score = 10 + 2 × modifier and apply to mobs too (answer 5).
- No copper armor (not in 1.21.1; user: ignore copper).

## Open questions (user)

1. **War Pick tiers**: all six pickaxes are tier 0 for now. Use the sword/axe tiers (wooden 0, golden 0, stone 1,
   iron 2, diamond 3, netherite 4)?
2. **Improvised tools (shovels, hoes)**: tiers are all 0 as a placeholder, and the damage types (shovel bludgeoning,
   hoe slashing) were chosen by ewbattlemap (SRD L33632–33646 leaves the type to the GM). Confirm or change?
3. **Other held items** (answer 34: improvised): which damage type, and does a generic improvised fallback need its
   own data file (none exists yet)?
4. **Gold armor stats**: Ring Mail (AC 14, no Str requirement, Stealth disadvantage) is still a lead proposal.
5. **Unarmored `srd_name`** is `null` (no SRD armor entry). OK?
