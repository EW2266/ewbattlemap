# M2c proposal: vanilla weapons and armor mapped to SRD 5.2.1 equipment

Status: **draft, needs user decisions** (questions a–f below). The JSON in
`src/main/resources/data/ewturnbase/ewturnbase/{weapon,armor}/` follows the options marked **(recommended)**.
If the user picks another option, the "Data change" line under each question says what to edit.

Sources: SRD numbers from `docs/reference/srd-5.2.1.txt` only (line numbers cited); vanilla ids from
`build/mcsrc/net/minecraft/world/item/Items.java`; vanilla tags from the 1.21.1 resources jar
(`data/minecraft/tags/item/{swords,axes,pickaxes,shovels,hoes}.json`). Vanilla armor points from
`build/mcsrc/net/minecraft/world/item/ArmorMaterials.java` L16–76 (used only as rationale for ordering).

## SRD rows used (as read from the PDF text)

| SRD entry | Category | Damage / AC | Properties | Mastery | Lines |
|---|---|---|---|---|---|
| Longsword | martial melee | 1d8 slashing | Versatile (1d10) | Sap | L20739–20745 |
| Battleaxe | martial melee | 1d8 slashing | Versatile (1d10) | Topple | L20655–20661 |
| Trident | martial melee | 1d8 piercing | Thrown (20/60), Versatile (1d10) | Topple | L20823–20829 |
| Warhammer | martial melee | 1d8 bludgeoning | Versatile (1d10) | Push | L20835–20841 |
| Shortbow | simple ranged | 1d6 piercing | Ammunition (80/320; Arrow), Two-Handed | Vex | L20630–20636 |
| Light Crossbow | simple ranged | 1d8 piercing | Ammunition (80/320; Bolt), Loading, Two-Handed | Slow | L20617–20624 |
| Improvised weapon | — | 1d4, GM-chosen type, no proficiency, thrown 20/60 | — | — | L33632–33650 |
| Unarmed Strike | — | 1 + Str mod bludgeoning; attack = Str + PB | — | — | L34496–34510 |
| Leather Armor | light | 11 + Dex | — | — | L21025–21031 |
| Hide Armor | medium | 12 + Dex (max 2) | — | — | L21050–21056 |
| Chain Shirt | medium | 13 + Dex (max 2) | — | — | L21062–21068 |
| Chain Mail | heavy | 16, Str 13 | Stealth disadvantage | — | L21123–21129 |
| Splint Armor | heavy | 17, Str 15 | Stealth disadvantage | — | L21135–21141 |
| Plate Armor | heavy | 18, Str 15 | Stealth disadvantage | — | L21147–21153 |
| Shield | shield | +2 AC | — | — | L21167–21168, L21172 (+2), L21159–21161 (dashes; two-column split) |

Alternatives referenced below: Shortsword L20811–20817, Scimitar L20799–20805, Greatsword L20703–20709,
Handaxe L20520–20526, Greataxe L20691–20697, Mace L20556–20562, Maul L20751–20757, Morningstar L20763–20769,
Longbow L20910–20916, Heavy Crossbow L20899–20904, War Pick L20847–20853, Sickle L20580–20586, Club L20484–20490,
Scale Mail L21074–21080, Breastplate L21086–21092, Half Plate L21098–21104, Ring Mail L21111–21117.
Magic "+N" items: Weapon +1/+2/+3 L43331, L43335–43336, L43344–43345 (interleaved with Wind Fan);
Armor +1/+2/+3 L37069–37074; Shield +1/+2/+3 L41980–41984.

## Item table (recommended mapping)

| Vanilla item(s) | Proposed SRD entry → file | Why | Alternatives |
|---|---|---|---|
| wooden/stone/iron/golden/diamond/netherite_sword (`#minecraft:swords`) | Longsword → `weapon/longsword.json` | the "standard" one-handed sword; Versatile works with or without an offhand shield | Shortsword (finesse, light, Vex), Scimitar, Greatsword (heavy, 2H — clashes with shield) |
| all six axes (`#minecraft:axes`) | Battleaxe → `weapon/battleaxe.json` | one-handed (vanilla axe + shield is common), Topple fits the heavy hit | Handaxe (light, thrown, 1d6), Greataxe (1d12 heavy 2H, Cleave) |
| trident | Trident → `weapon/trident.json` | exact SRD weapon of the same name; thrown matches vanilla | — |
| mace | Warhammer → `weapon/warhammer.json` | vanilla mace is an epic item with base damage near a sword, and its smash knocks nearby mobs back → Push | SRD Mace (name match, but simple 1d6 Sap, weaker than a wooden sword), Maul (2d6 heavy 2H, Topple) |
| bow | Shortbow → `weapon/shortbow.json` | simple weapon, no Dex 13 requirement; SRD Skeleton carries a Shortbow (Gear line L54029, attack L54038) so player and skeleton bows match | Longbow (martial, Heavy, 150/600) |
| crossbow | Light Crossbow → `weapon/light_crossbow.json` | simple, 1d8 > bow 1d6 with Loading = vanilla trade-off (hits harder, slower) | Heavy Crossbow (martial, Heavy, 1d10, 100/400, Push) |
| shield | Shield → `armor/shield.json` | exact match | — |
| leather_chestplate | Leather Armor → `armor/leather_armor.json` | exact match | Padded Armor (stealth disadv.), Studded Leather (12) |
| chainmail_chestplate | Chain Shirt → `armor/chain_shirt.json` | vanilla chainmail set (12 pts) is weaker than iron (15), so the medium chain armor fits better than heavy Chain Mail | Chain Mail (literal name, heavy 16) |
| golden_chestplate | Hide Armor → `armor/hide_armor.json` | see (d): keeps vanilla order leather 7 < gold 11 < chain 12 | Chain Shirt stats, Scale Mail, Breastplate |
| iron_chestplate | Chain Mail → `armor/chain_mail.json` | first heavy armor, 16 AC, Str 13 | Half Plate (15 + Dex max 2), Ring Mail (14) |
| diamond_chestplate | Splint Armor → `armor/splint_armor.json` | 17, Str 15 | Plate |
| netherite_chestplate | Plate Armor → `armor/plate_armor.json` | best SRD armor for best vanilla armor | Plate + 1 (see a) |
| all helmets, leggings, boots (6 materials × 3 = 18 ids) | no AC effect under recommended (b) | see (b) | per-piece / full-set rules |
| turtle_helmet | no AC effect; vanilla water breathing untouched | see (d) | — |
| all pickaxes (`#minecraft:pickaxes`) | Improvised, 1d4 piercing → `weapon/improvised_pickaxe.json` | SRD improvised rule; vanilla tools hit weaker than weapons | War Pick (1d8 via "Weapon Equivalents" L33647–33650) |
| all shovels (`#minecraft:shovels`) | Improvised, 1d4 bludgeoning → `weapon/improvised_shovel.json` | same | Club (1d4, Light, Slow) |
| all hoes (`#minecraft:hoes`) | Improvised, 1d4 slashing → `weapon/improvised_hoe.json` | same | Sickle (1d4, Light, Nick) |
| empty hand | Unarmed Strike → `weapon/unarmed_strike.json` (`items: []`) | SRD glossary rule | — |
| elytra (chest slot) | unarmored (10 + Dex) | not armor (`ElytraItem`, not in `#minecraft:chest_armor`) | see (d) |

Out of scope / no file (not weapon-like or no SRD counterpart): `wolf_armor` (`AnimalArmorItem`, for wolves),
arrows/spectral/tipped arrows (ammunition, not weapons), snowball, egg, fishing_rod, flint_and_steel, shears, brush,
stick, bone, blaze_rod, breeze_rod, carrot/warped-fungus on a stick. Any of these held in melee → question (e).

## Open questions (user decisions)

### (a) Material tiers (wood/stone/gold/iron/diamond/netherite) and durability
1. **(recommended for v1)** One SRD weapon per item family, no tier bonus. Pure SRD, no contract change; material
   only affects vanilla durability. Downside: a wooden sword hits like a netherite one inside encounters.
2. Same SRD weapon + a tier bonus modelled on SRD "Weapon, +1, +2, or +3" (bonus to attack and damage,
   L43331/L43335–43336): e.g. wood/stone/gold/iron +0, diamond +1, netherite +2 (numbers are ewturnbase original).
   Needs a new contract field (e.g. `tier_bonus` per item) — lead decision. Strong candidate once levels exist.
3. Different SRD weapon per tier (wooden sword = Club, stone = Shortsword, iron+ = Longsword, …). More data,
   odd jumps (finesse/light appear and vanish by material).

Durability: the SRD has no weapon/armor wear rule (its "Breaking Objects", L32770ff, is about attacking objects).
Options: **(recommended)** keep vanilla durability loss (1 per attack/hit taken) unchanged in encounters;
or no durability loss inside encounters; or loss only on a miss/crit (ewturnbase original).
*Data change for 2:* add a bonus field; files stay shared. *For 3:* split `longsword.json` etc. per tier id.

### (b) How four armor pieces become one SRD armor
1. **(recommended)** Chestplate decides: the chest item gives the SRD armor (AC formula, Str req., Stealth).
   Matches SRD "one suit at a time" (L20994–20997), trivial to explain. Helmet/legs/boots have no combat
   effect (still vanilla protection outside encounters).
2. Full set required: all 4 pieces of one material = that armor; otherwise use the lowest-ranked piece's
   material (or unarmored if any slot is empty). Rewards full sets, punishes mixing.
3. Per-piece share (ewturnbase original): AC = 10 + Dex-part + round_down((SRD base − 10) × share), shares
   chest 40 %, legs 30 %, helmet 15 %, boots 15 %; category/Str/Stealth from the chestplate. Closest to vanilla
   feel, but no longer SRD-exact and fiddly with Dex caps.
*Data change for 2/3:* add the three other pieces of each material to the `items` list of that armor file.

### (c) Which SRD weapon per vanilla weapon
- Sword: **Longsword (recommended)** / Shortsword / Greatsword.
- Axe: **Battleaxe (recommended)** / Handaxe / Greataxe.
- Bow: **Shortbow (recommended)** / Longbow.
- Crossbow: **Light Crossbow (recommended)** / Heavy Crossbow.
- Mace: **Warhammer (recommended)** / SRD Mace / Maul. The vanilla falling "smash" bonus is not modelled;
  could become a later ewturnbase-original action.
- Tools: **Improvised 1d4, no proficiency (recommended)** / Weapon Equivalents (pickaxe = War Pick,
  hoe = Sickle, shovel = Club; proficiency applies).
- Ranged weapon used in melee (bow/crossbow bash): improvised per L33637–33640 — engine rule, no file.

### (d) Gold, turtle helmet, elytra
- Gold armor (vanilla 11 pts; chest 5 = chainmail chest 5): **Hide Armor 12 + Dex max 2 (recommended)** /
  same as Chain Shirt / Scale Mail (14 + Dex max 2, Stealth disadvantage — "shiny and noisy").
- Gold weapons: **same SRD weapon as other tiers (recommended)** / −1 to attack (ewturnbase original) /
  tie to (a) option 2 at +0.
- Turtle helmet: **no AC, keeps vanilla water breathing (recommended)** / counts as an iron-tier helmet under
  (b) option 2/3 (vanilla gives it iron-helmet points, ArmorMaterials L63–67).
- Elytra in chest slot: **unarmored 10 + Dex (recommended; flight is banned in encounters anyway)** /
  treat as Padded Armor / ignore the elytra and use nothing (same as recommended).

### (e) Other held items in melee
1. **(recommended)** Any held item with no weapon file = improvised 1d4 bludgeoning (engine fallback, no file).
2. Only items with a file can attack; anything else uses the Unarmed Strike.

### (f) Shield training / armor training
SRD: no AC from a Shield without training (L20989–20992); untrained armor gives Disadvantage on Str/Dex D20 tests
(L20982–20987). With no classes yet: **everyone trained in all armor and shields (recommended for v1)** / no
training checks at all / per-player config.

## Contract gaps (for the lead — `docs/data-format.md` not edited)
1. `category` enum has no value for unarmed/improvised: files use `"unarmed"` and `"improvised"`.
2. No field for "no proficiency bonus" (improvised, L33641–33642): implied by category `"improvised"`.
3. Unarmed damage is flat `"1"` (+ Str mod as usual); `DiceExpression.parse("1")` accepts a constant term
   (read `rules/dice/DiceExpression.java` L94–96, not executed).
4. `mastery` is `null` for unarmed/improvised (contract lists only the 8 masteries).
5. `items: []` for unarmed (no item = empty hand).
6. No field for tier bonuses (needed only if (a) option 2 is chosen).
7. Shield file: `base_ac` and `dex_cap` are `null`, `ac_bonus: 2`.
