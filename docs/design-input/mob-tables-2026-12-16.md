# User design input, 2026-12-16 (source of truth for v1 equipment + mob data)

Written by the user (EW2266). Workers: implement these exactly; anything unclear, wrong or missing is a QUESTION
for the user, never a silent choice. Rule corrections the user already accepted are listed under "Decisions".

## Decisions (user answers, 2026-12-16)
- Mob HP at level 1 = vanilla max_health. The HP column below already holds the vanilla values (lead replaced the
  user's original numbers from build/mcsrc attribute setups, 2026-12-16); villager / wandering trader = 20.
- Use these tables for every mob, not SRD creature blocks. Only SRD rule kept: Polar Bear makes two Rend/Claw
  attacks every turn (not only near cubs).
- A mob holding a weapon uses the weapon attack (weapon die + ability mod + tier) plus chassis riders.
- Undead Fortitude: as written in the table (non-radiant lethal hit, CON DC 5 + damage).
- Mace = Warhammer, mastery **Push** (not Topple). Tiers as in table 2 (netherite +4 intended; gold +0 intended).
- Shield: loses its AC while a bow/crossbow is drawn; versatile weapons follow SRD (no 1d10 with a shield).
- Armor: see docs/data-format.md "Armor rule". Gold armor is Heavy. Pumpkins/mob heads = Hide. Turtle shell ranks
  like an iron helmet, no extra AC. Elytra in chest slot = lowest other rank − 1.
- Ender Dragon CR 20. Legendary: dragon 3 actions/3 resistances, wither 3/3, warden 2/2, elder guardian 1/1.
- Zombie villager = zombie. Villager and wandering trader: Humanoid, CR 0, +0/+0/+0, AC 10, Unarmed Strike 1 + STR;
  the wandering trader also drinks an invisibility potion when threatened. Skeleton horse / zombie horse = Horse row
  but Undead, Hooves 2d4 + STR, no sunlight burn.
- Parrot = the "Fel / Ender / Nether … (Parrot)" row, parrot only.
- Passive mobs join encounters, take turns, wander. Combat ends when no hostiles remain or none are in range.
- Elytra, ender pearl, wind charge are blocked in combat until the actions system exists.

## Table 1 — hostile and boss mobs

| Vanilla Mob | Creature Type & Tag | CR / PB | Ability Modifiers (`STR / DEX / CON`) | Base AC / HP (vanilla) | Unarmed / Natural Attack | Innate Chassis Traits & Non-Weapon Actions |
| --- | --- | --- | --- | --- | --- | --- |
| **Zombie** | Undead | 1/4 (`+2`) | `+1 / -2 / +3` | **AC:** 8 | **HP:** 20 | **Slam:** `1d4 + STR` Bludgeoning | **Sunlight Burn** (`1d4` Radiant/Fire in direct sun unless shaded/helmeted). **Undead Fortitude:** CON save (`DC 5 + damage`) on non-radiant lethal hit to drop to `1` HP. |
| **Husk** | Undead | 1/2 (`+2`) | `+1 / -2 / +3` | **AC:** 8 | **HP:** 20 | **Parched Slam:** `1d4 + STR` Bludgeoning | **Sunlight Immune & Undead Fortitude.** **Parched Touch:** Melee hits force a CON save DC 11 or inflict 1 level of *Exhaustion* (Hunger). |
| **Drowned** | Undead | 1/2 (`+2`) | `+1 / -2 / +3` | **AC:** 9 | **HP:** 20 | **Slam:** `1d4 + STR` Bludgeoning | **Sunlight Burn**, **Amphibious** (Swim speed matches movement), & **Undead Fortitude.** |
| **Skeleton** | Undead | 1/4 (`+2`) | `+0 / +3 / +2` | **AC:** 14 | **HP:** 20 | **Unarmed Strike:** `1 + STR` Bludgeoning | **Sunlight Burn**. **Vulnerable:** Bludgeoning (`2x`). **Immune:** Poison, Exhaustion. **Sharpshooter Instinct:** No long-range disadvantage on ranged attacks. |
| **Stray** | Undead | 1/2 (`+2`) | `+0 / +3 / +2` | **AC:** 14 | **HP:** 20 | **Unarmed Strike:** `1 + STR` Bludgeoning | **Sunlight Burn**. **Immune:** Cold, Poison. **Vulnerable:** Bludgeoning (`2x`). **Frost Aura:** Weapon/unarmed attacks add `+1d4` Cold damage and reduce speed by `10 ft.` for 1 turn. |
| **Bogged** | Undead | 1/2 (`+2`) | `+0 / +3 / +2` | **AC:** 13 | **HP:** 16 | **Unarmed Strike:** `1 + STR` Bludgeoning | **Sunlight Burn**. **Immune:** Poison. **Vulnerable:** Bludgeoning (`2x`). **Venom Coating:** Attacks force a CON save DC 11 or apply *Poisoned* for 1 turn. |
| **Phantom** | Undead | 1 (`+2`) | `+0 / +3 / +1` | **AC:** 13 | **HP:** 20 | **Bite:** `1d8 + DEX` Necrotic | **Sunlight Hypersensitivity:** Takes `2d4` (`5`) Radiant damage at start of turn in direct sun and has Disadvantage on attacks in daylight. **Flyby.** |
| **Creeper** | Monstrosity *(Fungoid)* | 1 (`+2`) | `+0 / +2 / +2` | **AC:** 12 | **HP:** 20 | **Headbutt:** `1 + STR` Bludgeoning | **Camouflage:** Advantage on Stealth in foliage. **Detonate:** `15 ft.` radius, DEX save DC 13; `6d6` Thunder/Fire damage (half on save), self-destructs. |
| **Spider** | Beast | 1 (`+2`) | `+2 / +3 / +1` | **AC:** 14 | **HP:** 16 | **Bite:** `1d8 + DEX` Piercing + `2d6` Poison (CON DC 11 half) | **Spider Climb & Web Walker.** **Web (Recharge 5–6):** Ranged attack restrains target (`DC 12` STR to escape). |
| **Cave Spider** | Beast | 1/2 (`+2`) | `+0 / +3 / +1` | **AC:** 13 | **HP:** 12 | **Venomous Bite:** `1d4 + DEX` Piercing + `2d4` Poison | **Spider Climb & Small Size.** Bite forces CON save DC 11 or target is *Poisoned* for 1 minute. |
| **Silverfish / Endermite** | Monstrosity / Aberration | 1/8 (`+2`) | `-2 / +2 / +0` | **AC:** 12 | **HP:** 8 | **Bite:** `1 + DEX` Piercing | **Swarm Call (Silverfish):** Taking non-lethal damage alerts buried Silverfish within `20 ft.` **Small Size.** |
| **Slime** | Ooze | 1/2 (`+2`) | `+1 / -2 / +2` | **AC:** 8 | **HP:** size² (1 / 4 / 16) | **Pseudopod:** `1d6 + STR` Bludgeoning + `1d4` Acid | **Amorphous & Split:** Splits into two smaller Slimes at `0` HP (if Medium or larger). |
| **Vex** | Fey *(Spirit)* | 1/4 (`+2`) | `-2 / +3 / +0` | **AC:** 14 | **HP:** 14 | **Spirit Touch:** `1 + DEX` Necrotic | **Incorporeal Movement:** Moves through solid blocks/creatures (takes `1d10` Force damage if ending turn inside a block). **Fly 30 ft. (Hover).** |
| **Pillager** | Humanoid *(Illager)* | 1/2 (`+2`) | `+1 / +2 / +1` | **AC:** 13 | **HP:** 24 | **Unarmed Strike:** `1 + STR` Bludgeoning | **Crossbow Expert:** Ignores the *Loading* property on **Heavy Crossbows**. |
| **Vindicator** | Humanoid *(Illager)* | 2 (`+2`) | `+3 / +1 / +2` | **AC:** 13 | **HP:** 24 | **Unarmed Strike:** `1 + STR` Bludgeoning | **Reckless:** Advantage on melee attacks; attacks against it also have Advantage. |
| **Evoker** | Humanoid *(Illager)* | 4 (`+2`) | `+0 / +2 / +1` | **AC:** 12 | **HP:** 24 | **Unarmed Strike:** `1 + STR` Bludgeoning | **Evocation Fangs:** `20 ft.` line, DEX save DC 14, `3d8` Piercing/Force. **Summon Vexes (Recharge 6):** Summons 2 **Vexes**. |
| **Illusioner** | Humanoid *(Illager)* | 3 (`+2`) | `+0 / +2 / +1` | **AC:** 12 | **HP:** 32 | **Unarmed Strike:** `1 + STR` Bludgeoning | **Mirror Image & Invisibility:** Creates 3 illusory duplicates and turns invisible as a Bonus Action. **Blinding Shot:** Ranged attacks force CON save DC 13 or *Blinded* for 1 turn. |
| **Witch** | Humanoid *(Outcast)* | 2 (`+2`) | `+0 / +2 / +1` | **AC:** 12 | **HP:** 26 | **Unarmed Strike:** `1 + STR` Bludgeoning | **Alchemical Arsenal (Action — `20 ft.` range, `10 ft.` radius, DC 13):** *Harming* (`2d8` Necrotic, CON half), *Poison* (*Poisoned* + `1d4` Poison/turn, CON negates), *Slowness* (speed halved, DEX negates), *Weakness* (`-1d4` melee damage, CON negates). **Brewed Draughts (Bonus Action):** *Instant Health* (`2d4 + 2` HP), *Fire Resistance*, *Water Breathing*, or *Swiftness* (`+10 ft.` speed). |
| **Ravager** | Monstrosity | 4 (`+2`) | `+4 / +0 / +3` | **AC:** 16 | **HP:** 100 | **Gore:** `2d8 + STR` Bludgeoning | **Siege Monster:** Double damage to structures/objects. **Trampling Charge:** Moving `20 ft.` straight before a Gore forces STR save DC 15 or knocks target *Prone*. |
| **Breeze** | Elemental *(Air)* | 2 (`+2`) | `+0 / +3 / +2` | **AC:** 15 | **HP:** 30 | **Gust Slam:** `1d6 + DEX` Bludgeoning | **Deflect Projectiles:** Immune to non-magical arrows/bolts (reflects them back at attacker). **Wind Charge (Action):** Ranged `1d4` Bludgeoning + `15 ft.` knockback (`10 ft.` AoE). |
| **Enderman** | Aberration *(Void)* | 3 (`+2`) | `+3 / +3 / +3` | **AC:** 14 | **HP:** 40 | **Void Slam:** `1d8 + STR` Bludgeoning + `1d6` Necrotic | **Water Vulnerability:** `5` Acid/Force damage per turn in water/rain. **Multiattack:** Makes **two** attacks per turn (unarmed or equipped weapon). **Void Blink (Reaction):** Teleports `30 ft.` when targeted by a projectile. |
| **Blaze** | Elemental *(Fire)* | 2 (`+2`) | `+1 / +2 / +2` | **AC:** 13 | **HP:** 20 | **Fiery Touch:** `1d6 + STR` Fire | **Immunities:** Fire | **Vulnerabilities:** Cold. **Fire Volley:** Fires 3 flame bolts (`1d6 + 2` Fire each). |
| **Piglin** | Humanoid *(Piglin)* | 1/2 (`+2`) | `+2 / +1 / +1` | **AC:** 13 | **HP:** 16 | **Unarmed Strike:** `1 + STR` Bludgeoning | **Pack Tactics & Gold Distraction:** Advantage when an ally is adjacent; distracted for 1 turn by dropped gold. **Gilded Affinity:** Treats `+0` Gold weapons as `+1`. |
| **Piglin Brute** | Humanoid *(Piglin)* | 3 (`+2`) | `+4 / +1 / +3` | **AC:** 14 | **HP:** 50 | **Heavy Punch:** `1d4 + STR` Bludgeoning | **Brutal:** Adds one extra weapon damage die to equipped melee weapons. |
| **Zombified Piglin** | Undead *(Piglin)* | 1 (`+2`) | `+2 / +1 / +2` | **AC:** 12 | **HP:** 20 | **Unarmed Strike:** `1 + STR` Bludgeoning | **Sunlight Immune.** **Hive Aggro:** Alerts nearby Zombified Piglins within `60 ft.` when attacked. |
| **Wither Skeleton** | Undead | 2 (`+2`) | `+3 / +1 / +2` | **AC:** 13 | **HP:** 20 | **Unarmed Strike:** `1 + STR` Bludgeoning | **Sunlight Immune.** **Immunities:** Fire, Necrotic, Poison. **Necrotic Touch:** Unarmed/melee attacks add `+1d6` Necrotic damage and reduce target Max HP on a failed DC 12 CON save. |
| **Ghast** | Fiend *(or Aberration)* | 3 (`+2`) | `+2 / +1 / +2` | **AC:** 11 | **HP:** 10 | **Tentacle Lash:** `1d6 + STR` Bludgeoning | **Explosive Fireball:** `120 ft.` range, `15 ft.` radius, DEX save DC 13, `4d6` Fire. **Deflectable:** Melee hit reflects the fireball back. |
| **Magma Cube** | Elemental *(Ooze)* | 1 (`+2`) | `+2 / +0 / +2` | **AC:** 11 | **HP:** size² (1 / 4 / 16) | **Fiery Leap:** `1d6 + STR` Bludgeoning + `1d6` Fire | **Immunities:** Fire | **Split:** Splits into two smaller Magma Cubes at `0` HP. |
| **Shulker** | Aberration *(Construct)* | 2 (`+2`) | `+0 / +0 / +2` | **AC:** 12 (20 closed) | **HP:** 30 | **Shell Bash:** `1 + STR` Bludgeoning | **Shell Defense:** AC `20` and resistance to all damage while closed. **Levitation Dart:** `1d6 + 2` Force + CON save DC 12 or *Levitate* `20 ft.` up for 1 turn. |
| **Warden** | Aberration *(Sculk)* | 12 (`+4`) | `+6 / +0 / +5` | **AC:** 18 | **HP:** 500 | **Slam:** `3d10 + STR` Bludgeoning | **Blindsight 60 ft.** (blind beyond), **Legendary Resistance (2/Day)**. **Sonic Boom (Recharge 5–6):** `60 ft.` line, CON save DC 17, `6d8` Thunder (ignores cover/shields). |
| **Wither** | Undead *(Titan)* | 15 (`+5`) | `+5 / +2 / +5` | **AC:** 17 | **HP:** 300 | **Body Slam:** `2d6 + STR` Necrotic | **Sunlight Immune**, **Legendary Resistance (3/Day)**, **Wither Armor** (immune to projectiles below `50%` HP). **Three Wither Skulls:** `2d8 + 5` Necrotic each + max HP drain. **Dash & Shatter:** Moves `30 ft.` and breaks non-obsidian blocks. |
| **Ender Dragon** | Dragon *(Astral)* | 18 (`+6`) → **user: CR 20** | `+6 / +2 / +6` | **AC:** 19 | **HP:** 200 | **Bite / Claw:** `2d10 + STR` Piercing/Slashing | **Legendary Resistance (3/Day)**, **End Crystal Regeneration** (`15` HP/turn). **Breath Weapon (Recharge 5–6):** `60 ft.` cone, DEX save DC 19, `10d6` Acid/Force + lingering cloud. **Wing Attack:** `15 ft.` radius, DEX save DC 19, `2d6 + STR` Bludgeoning + knocks *Prone*. |

## Table 2 — weapons

Attack rolls use `1d20 + Ability Mod + PB + Tier`. Damage rolls use `Base Die + Ability Mod + Tier`.

| Vanilla Item | SRD 5.2.1 Weapon | Tier | Damage & Type | Properties | Mastery |
| --- | --- | --- | --- | --- | --- |
| Wooden / Golden / Stone / Iron / Diamond / Netherite Sword | Longsword | +0 / +0 / +1 / +2 / +3 / +4 | `1d8 + STR + tier` (`1d10` 2H) Slashing | Versatile *(Piglins treat golden as +1)* | Sap |
| Wooden / Golden / Stone / Iron / Diamond / Netherite Axe | Battleaxe | +0 / +0 / +1 / +2 / +3 / +4 | `1d8 + STR + tier` (`1d10` 2H) Slashing | Versatile *(Piglins treat golden as +1)* | Topple |
| Mace | Warhammer | +2 | `1d8 + STR + 2` (`1d10` 2H) Bludgeoning | Versatile *(Bonus `1d6` per 5 ft. fallen)* | **Push** (user decision) |
| Trident | Trident | +2 | `1d8 + STR + 2` (`1d10` 2H) Piercing | Thrown (`20/60 ft.`), Versatile | Topple |
| Bow | Longbow | +0 | `1d8 + DEX` Piercing | Ammunition (`150/600 ft.`), Heavy, Two-Handed | Slow |
| Crossbow | Heavy Crossbow | +0 | `1d10 + DEX` Piercing | Ammunition (`100/400 ft.`), Heavy, Loading, Two-Handed | Push |

## Table 3 — armor and equipment (as given; armor types per data-format.md v1)

| Vanilla Equipment | Slot & Category | AC / Effect | Requirements & Penalties |
| --- | --- | --- | --- |
| Leather Armor | Light | `11 + DEX` | none / Stealth normal |
| Golden Armor | **Heavy** (user decision) | lead proposal: Ring Mail 14 | none / Stealth disadvantage (*pacifies piglins*) |
| Chainmail Armor | Medium (Scale Mail) | `14 + DEX (max 2)` | none / Stealth disadvantage |
| Iron Armor | Heavy (Chain Mail) | `16` | STR 13 / Stealth disadvantage |
| Diamond Armor | Heavy (Splint) | `17` | STR 15 / Stealth disadvantage |
| Netherite Armor | Heavy (Plate) | `18` | STR 15 / Stealth disadvantage |
| Turtle Shell | Head | ranks like an iron helmet; Water Breathing (10 s) | — |
| Shield | Off-hand | `+2 AC`; lost while a bow/crossbow is drawn | needs a free hand |
| Elytra | Chest | lowest other rank − 1; Fly/Glide blocked in combat for now | — |
| Totem of Undying | hand | Reaction at 0 HP: 1 HP instead, `2d8` temp HP, fire resistance, regeneration 1 turn | consumed |
| Wind Charge | consumable | Action/Bonus: `30 ft.`, `1d4` bludgeoning + `15 ft.` knockback, or self-launch 15 ft — blocked in combat for now | consumed |
| Ender Pearl | consumable | Bonus Action: teleport ≤ `60 ft.`, `1d4` force — blocked in combat for now | consumed |

## Table 4 — remaining mobs

| Vanilla Mob | Creature Type & Tag | CR / PB | Ability Modifiers (`STR / DEX / CON`) | Base AC / HP (vanilla) | Unarmed / Natural Attack | Innate Chassis Traits & Non-Weapon Actions |
| --- | --- | --- | --- | --- | --- | --- |
| **Iron Golem** | Construct | 16 (`+5`) | `+7 / -1 / +5` | **AC:** 20 | **HP:** 100 | **Slam:** `3d10 + STR` Bludgeoning | **Immutable Form:** Immune to spells/effects that alter its form. **Magic Resistance:** Advantage on saves vs. spells. **Siege Monster:** Double damage to structures/objects. **Multiattack:** Makes two Slam attacks. |
| **Snow Golem** | Construct | 1/8 (`+2`) | `-3 / +2 / +0` | **AC:** 11 | **HP:** 4 | **Snowball:** `1` Cold/Bludgeoning (`30/90 ft.`) | **Water & Heat Vulnerability:** Takes `5` Cold/Water damage per turn in rain, water, or warm biomes (`+1` temperature). **Snow Trail:** Leaves snow layers on solid blocks walked over. |
| **Wolf** | Beast | 1/4 (`+2`) | `+1 / +2 / +1` | **AC:** 12 | **HP:** 8 (40 when tamed) | **Bite:** `2d4 + STR` Piercing | **Pack Tactics:** Advantage on attacks when an ally is adjacent. **Keen Hearing & Smell:** Advantage on Perception checks relying on hearing or smell. |
| **Polar Bear** | Beast | 2 (`+2`) | `+4 / +0 / +3` | **AC:** 12 | **HP:** 30 | **Claws:** `2d6 + STR` Slashing | **Keen Smell:** Advantage on Perception checks relying on smell. **Multiattack** → **user: SRD rule, two attacks every turn**. |
| **Panda** | Beast | 1/4 (`+2`) | `+2 / -1 / +2` | **AC:** 11 | **HP:** 20 (weak panda 10) | **Bite / Slam:** `1d6 + STR` Bludgeoning/Piercing | **Temperament Variants:** Playful (rolls), Aggressive (retaliates with `+1d4` damage), or Weak (`10` HP). **Bamboo Affinity:** Consumes bamboo to recover `1d6` HP. |
| **Bee** | Beast *(Swarm/Insect)* | 1/8 (`+2`) | `-4 / +2 / +0` | **AC:** 12 | **HP:** 10 | **Sting:** `1 + DEX` Piercing + `1d4` Poison | **Fly 30 ft.** **Hive Swarm:** Provoking one alerts all Bees within `30 ft.` **Barbed Stinger:** After stinging, loses Sting attack until resting/pollinating. |
| **Dolphin** | Beast *(Aquatic)* | 1/2 (`+2`) | `+2 / +3 / +1` | **AC:** 12 | **HP:** 10 | **Bite:** `1d6 + STR` Piercing | **Amphibious / Swim 60 ft.** **Hold Breath:** Can stay out of water for `1` hour. **Dolphin's Grace:** Grants `+15 ft.` swim speed to nearby allies in water. |
| **Guardian** | Aberration *(Aquatic)* | 4 (`+2`) | `+3 / +2 / +3` | **AC:** 17 | **HP:** 30 | **Tail / Spine Lash:** `1d6 + STR` Piercing | **Aquatic:** Swim speed `40 ft.`; **Water Independence:** Can move on land (`10 ft.`) with Disadvantage. **Thorns Aura:** Melee attackers take `1d4` Piercing damage. **Laser Beam (Action):** `60 ft.` line, DEX save DC 15, `3d8` Force/Radiant (charges over 1 round). |
| **Elder Guardian** | Aberration *(Aquatic)* | 10 (`+4`) | `+5 / +2 / +5` | **AC:** 18 | **HP:** 80 | **Tail / Spine Lash:** `2d6 + STR` Piercing | **Mining Fatigue Aura:** Targets within `150 ft.` suffer *Mining Fatigue* (Disadvantage on tool/attack rolls; halved speed). **Thorns Aura:** Melee attackers take `1d6` Piercing. **Laser Beam:** `60 ft.` line, DEX save DC 17, `5d8` Force/Radiant. |
| **Hoglin** | Beast *(Nether)* | 3 (`+2`) | `+4 / +0 / +3` | **AC:** 13 | **HP:** 40 | **Gore:** `2d8 + STR` Piercing | **Charge:** Moving `20 ft.` straight before a Gore forces STR save DC 15 or knocks target *Prone* and `10 ft.` back. **Fungus Repulsion:** Avoids Warped Fungus within `15 ft.` |
| **Zoglin** | Undead *(Nether)* | 4 (`+2`) | `+4 / +1 / +4` | **AC:** 12 | **HP:** 40 | **Gore:** `2d8 + STR` Piercing | **Undead Fortitude:** CON save (`DC 5 + damage`) on non-radiant lethal hit to drop to `1` HP. **Relentless Aggression:** Attacks any non-Zoglin creature in sight, including other mobs. |
| **Giant** | Giant | 9 (`+4`) | `+6 / -2 / +4` | **AC:** 12 | **HP:** 100 | **Colossal Slam:** `3d12 + STR` Bludgeoning | **Large/Huge Reach:** Melee reach `15 ft.` **Rock Throw:** Ranged `60/240 ft.`, `4d8 + STR` Bludgeoning. |
| **Llama / Trader Llama** | Beast | 1/4 (`+2`) | `+1 / +0 / +1` | **AC:** 10 | **HP:** 15–30 (random per mob) | **Spit:** `1` Acid/Bludgeoning (`30 ft.`) | **Herd Caravan:** Follows lead Llama; spits at hostile wolves or attackers when provoked. |
| **Goat** | Beast | 1/4 (`+2`) | `+1 / +2 / +1` | **AC:** 11 | **HP:** 10 | **Ram:** `1d6 + STR` Bludgeoning | **Sure-Footed:** Advantage on saves/checks against being knocked *Prone* or pushed off ledges. **Screaming Variant:** Rare variant with louder aggro/knockback force. |
| **Camel** | Beast | 1/2 (`+2`) | `+2 / -1 / +2` | **AC:** 11 | **HP:** 32 | **Bite / Kick:** `1d6 + STR` Bludgeoning | **Two-Rider Mount:** Carries up to two creatures; **Dash Leap:** Long jump/dash across wide gaps (`15 ft.`). |
| **Armadillo** | Beast | 1/8 (`+2`) | `-1 / +1 / +2` | **AC:** 12 (18 curled) | **HP:** 12 | **Claw / Bite:** `1 + STR` Piercing | **Curl Up:** As a Reaction when threatened, curls into a ball (`AC 18`, Resistance to non-magical bludgeoning/piercing/slashing; cannot move or attack). |
| **Sniffer** | Beast *(Ancient)* | 2 (`+2`) | `+3 / -2 / +3` | **AC:** 12 | **HP:** 14 | **Snout Slam:** `1d8 + STR` Bludgeoning | **Ancient Scent:** Detects buried ancient seeds/relics within `60 ft.` and digs them up. |
| **Frog** | Beast *(Amphibious)* | 1/8 (`+2`) | `-2 / +3 / +0` | **AC:** 12 | **HP:** 10 | **Tongue Lash:** `1` Bludgeoning (`10 ft.`) | **Amphibious & High Leap:** Jump distance doubled (`20 ft.` vertical/horizontal). **Biome Variants:** Temperate (orange), Warm (white), Cold (green). |
| **Tadpole** | Beast *(Aquatic)* | 0 (`+2`) | `-4 / +1 / -1` | **AC:** 10 | **HP:** 6 | **Nibble:** `1` Piercing | **Aquatic Only:** Suffocates out of water; matures into a Frog based on biome. |
| **Axolotl** | Beast *(Aquatic)* | 1/4 (`+2`) | `-1 / +2 / +1` | **AC:** 12 | **HP:** 14 | **Snap:** `1d4 + DEX` Piercing | **Amphibious & Regeneration:** Regains `2` HP at the start of its turn in water; grants *Regeneration* when helping defeat aquatic foes. |
| **Bat** | Beast | 0 (`+2`) | `-4 / +3 / -1` | **AC:** 13 | **HP:** 6 | **Bite:** `1` Piercing | **Echolocation / Blindsight `30 ft.`:** Blind beyond `30 ft.` **Fly 20 ft.** |
| **Squid / Glow Squid** | Beast *(Aquatic)* | 1/4 (`+2`) | `-1 / +2 / +1` | **AC:** 11 | **HP:** 10 | **Tentacle:** `1d4 + STR` Bludgeoning | **Aquatic Only:** Ink Cloud (Squid) or Bioluminescent Flash (Glow Squid) imposes Disadvantage on attacks against it when fleeing. |
| **Pufferfish** | Beast *(Aquatic)* | 1/4 (`+2`) | `-2 / +0 / +2` | **AC:** 11 (16 inflated) | **HP:** 3 | **Inflate & Sting:** `1d4` Poison + *Poisoned* (CON DC 11) | **Inflate Reaction:** Swells when a creature approaches within `5 ft.`, dealing poison/knockback. |
| **Cod / Salmon / Tropical Fish** | Beast *(Aquatic)* | 0 (`+2`) | `-4 / +2 / -1` | **AC:** 11 | **HP:** 3 | **Nibble:** `1` Piercing | **Aquatic Only:** Suffocates out of water; Schooling trait grants group cohesion. |
| **Turtle** | Beast *(Amphibious)* | 1/4 (`+2`) | `+0 / +0 / +2` | **AC:** 15 *(Shell)* | **HP:** 30 | **Bite:** `1d4 + STR` Piercing | **Amphibious & Heavy Shell:** High natural AC from shell; lays eggs on home beach sand. |
| **Horse / Donkey / Mule** | Beast | 1/2 (`+2`) | `+2 / +1 / +1` | **AC:** 11 | **HP:** 15–30 (random per mob) | **Hooves:** `2d4 + STR` Bludgeoning | **Mount:** Supports rider and gear; **Sure-Footed** (Mule/Donkey have Advantage vs. being knocked *Prone*). |
| **Cow / Mooshroom / Pig / Sheep** | Beast | 1/8 to 1/4 (`+2`) | `+1 / -1 / +1` | **AC:** 10 | **HP:** 10 / 10 / 10 / 8 | **Hoof / Slam / Bite:** `1d4 + STR` Bludgeoning/Piercing | **Mooshroom Fungal Trait:** Shearable for mushrooms; **Sheep Wool Trait:** Regrows fleece when grazing grass. |
| **Chicken** | Beast | 0 (`+2`) | `-4 / +1 / -1` | **AC:** 10 | **HP:** 4 | **Peck:** `1` Piercing | **Slow Fall:** Glides gently downward without taking fall damage. |
| **Rabbit** | Beast | 0 (`+2`) | `-4 / +3 / -1` | **AC:** 12 | **HP:** 3 | **Hop / Bite:** `1` Piercing | **Leaper:** High jump mobility; **Killer Rabbit Variant:** Rare hostile variant with `1d6 + 2` Piercing bite. |
| **Cat / Ocelot** | Beast | 1/8 (`+2`) | `-2 / +3 / +0` | **AC:** 13 | **HP:** 10 | **Claw:** `1d4 + DEX` Slashing | **Feline Stealth & Repulsion:** Creepers and Phantoms avoid nearby Cats/Ocelots. |
| **Fox** | Beast | 1/4 (`+2`) | `-1 / +3 / +0` | **AC:** 12 | **HP:** 10 | **Bite:** `1d4 + DEX` Piercing | **Item Carrier:** Picks up and holds dropped items/weapons in its mouth. |
| **Allay** | Fey | 1/4 (`+2`) | `-3 / +3 / +0` | **AC:** 13 | **HP:** 20 | **Spark Touch:** `1` Force | **Fly 30 ft. (Hover).** **Item Fetcher:** Collects matching dropped items within `30 ft.` and delivers them to its bonded creature or note block. |
| **Strider** | Monstrosity *(Nether)* | 1/2 (`+2`) | `+1 / +0 / +2` | **AC:** 11 | **HP:** 20 | **Leg Kick:** `1d6 + STR` Bludgeoning | **Lava Walker:** Walks across lava as solid ground; **Cold Vulnerability:** Takes `5` Cold damage per turn outside lava/warmth unless ridden with Warped Fungus on a Stick. |
| **Parrot** (user: parrot only) | Beast | 1/8 (`+2`) | `-3 / +3 / +0` | **AC:** 12 | **HP:** 6 | **Beak:** `1` Piercing | **Fly 25 ft.** **Mimicry:** Imitates nearby mob sounds and dances near jukeboxes. |

## Round 2 answers (user, 2026-12-16) — numbers refer to docs/proposals/v1-open-questions.md
1. Add a `speed_ft` value per mob = converted vanilla movement speed (rule below). Fly/swim-only mobs: slow land
   speed, never 0 (minimum 5 ft).
2. INT/WIS/CHA, saves, skills, passive Perception: lead decides from CR (rule below).
3. Initiative = DEX modifier.
4. Attacks with no ability: to-hit = PB only.
5. Score from modifier = 10 + 2 × mod. Heavy property and STR requirements apply to mobs too.
6. HP = base max health (zombie leaders' bonus ignored).
7/8. One damage type each: Creeper Fire; Evoker fangs Piercing; Dragon breath Force; Enderman water Force;
   Sunlight Radiant; Snowball Cold; lasers Force. "A / B" attacks are ONE attack. (Other dual types: still open.)
9. Save attacks: no damage on a successful save.
10. Ranged effects use an attack roll (to-hit); if it hits, the target then makes the save for the rider effect.
11. "+N" (Blaze, Shulker, Wither) is the ability modifier.
12. Blaze volley / Wither skulls: one action = 3 attacks.
13. Durations: vanilla time converted to rounds (lead rule below).
14. Cave Spider: no extra poison damage; a CON save (DC 11) or Poisoned.
15. "2x" = SRD Vulnerability.
16. Cow/mooshroom/pig/sheep CR: lead decides by health.
17. Villager and wandering trader: NO attack. Their only combat action is to flee (= Dash). The wandering trader can
    also drink an invisibility potion.
18. Ghast Fiend; Silverfish Monstrosity; Endermite Aberration.
19. Slime / magma cube: follow Minecraft size rules, a different CR per size.
20. Summoned Vexes join the encounter. Illusioner: one bonus action does both.
21. Witch: one potion per turn, picked freely.
22. Legendary action options: decided later (lead must remind the user).
23. Elder Guardian: follow vanilla, lead decides (below).
24. Variants (killer rabbit, panda temperaments, screaming goat): own stat blocks.
25. Horses: see open follow-up.
26. Add vanilla undead immunities (poison immunity + Poisoned condition for all undead; fire immunity where vanilla
    makes the entity fire-immune: wither skeleton, zombified piglin, zoglin, wither).
27. Mobs only enter an encounter when a player is involved (already true). Bees lose the sting (follow-up on death timing).
28. Alternate ACs as traits: OK.  29. Snow golem: Cold only.  30. Frog: melee, 10 ft reach.  31. Bee tag: insect.
32. Empty hand: Unarmed Strike 1 + STR, no tier.
33. Tools improvised, EXCEPT pickaxes = War Pick (SRD 1d8 piercing, Versatile 1d10, Sap; L20847).
34. Other held items: improvised.  35. Player head = Hide.  36. Everyone counts as trained (armor, shields).
37. Durability is NOT lost per hit during combat; it is applied at the end of combat from counted uses.
38. Passive mobs: shorter turn limit (1 s); passive mobs that wander into range mid-combat join.

## Lead rules for delegated answers (2026-12-16; user may override)
- **Speed (1):** vanilla ground speed relative to a walking player: ratio = (attr × goal_modifier)² / 0.1
  (Mob.setSpeed also sets zza = speed, Mob.java L557-560; player walks with speed 0.1 and input 1.0).
  speed_ft = 30 × ratio, rounded to the nearest 5, minimum 5. goal_modifier = the speed modifier of the mob's main
  chase/attack goal for hostiles, of its random-stroll goal otherwise (cite the goal line). Fly/swim speeds: same
  conversion from FLYING_SPEED or the swim control, stored as traits.
- **Mental stats (2), complete rule (revised 2026-12-16):** INT: humanoid/fiend/fey/dragon/aberration 0 (+1 at
  CR 3+), monstrosity/elemental/giant −2, beast/undead/construct/ooze −4. WIS: CR < 1/4 → 0, 1/4–2 → +1, 3–9 → +2,
  10+ → +3. CHA: beasts −3; others CR ≤ 2 → −1, 3–9 → 0, 10+ → +2. No save/skill proficiencies unless the table
  names one; passive Perception = 10 + WIS.
- **Durations (13):** 1 round = 6 s (SRD). rounds = ceil(vanilla ticks / 120), minimum 1.
- **CR by health (16):** sheep (8 HP) CR 1/8; cow, mooshroom, pig (10 HP) CR 1/4.
- **Elder Guardian (23):** laser like the guardian's but charges faster (vanilla 60 vs 80 ticks); swim speed by the
  speed rule; Mining Fatigue aura as in vanilla: range 50 blocks (250 ft), applied every 1200 ticks, lasts 6000 ticks
  (ElderGuardian.java L66-68) → Disadvantage on attack rolls (vanilla mining fatigue also slows attacks); no
  movement penalty (vanilla has none).

## Round 3 answers (user, 2026-12-16) — numbers refer to docs/proposals/v1.1-open-questions.md
1. Every mob that can attack uses its chase/attack speed. 2. Fly/swim: lead decides from vanilla (rule below).
3. Chasing state counts; base slime/magma files = size 4. Skeleton family: speed depends on the held item
   (bow 20 ft, melee 25 ft) → `speed_by_held`.
4. Wither is fly-only (land 5 ft); guardian land 5 ft.
5. Dragon Bite/Claw slashing; Llama Spit bludgeoning, range from vanilla; Panda bludgeoning; cow row bludgeoning.
6. No damage on a successful save — overrides "half on success" in the tables (creeper, witch Harming, spider poison).
7. Missing ranges: lead decides from vanilla.  8. Missing DCs: 8 + PB + ability mod.
9. Shulker "+2" = CON; killer rabbit "+2" is an ability modifier; Blaze/Wither melee hit once.
10. Bee poison: CON save (no extra damage), like the cave spider.  11. Missing amounts: lead decides from vanilla.
12. Durations: vanilla.  13. Witch: one potion per turn, thrown OR drunk.
14. Slime/magma CR per size as proposed (slime 0 / 1/8 / 1/2, magma 1/8 / 1/4 / 1); damage scales with size as in
    vanilla; split count as in vanilla (2–4).
15. Add fire immunity for ghast, vex, shulker, warden, ender dragon.
16. Villager/trader PB +2; trader's invisibility potion costs an Action (one use per turn).
17. Bee dies at a random time within 5 rounds after stinging; never regains the sting.
18. Mount trait only on skeleton horse.  19. Variants (other panda genes, playful/aggressive, screaming goat, killer
    rabbit AC): lead decides from vanilla.  20. Elder Guardian aura: players only; swim speed as in vanilla.
21. War Pick tiers like swords; gold = Ring Mail 14 confirmed.  22. Improvised types: lead decides.
- Legendary action options: a LATE milestone task, after the basic view and attacks are done.

## Lead rules for round 3 delegated answers
- **Fly/swim speed (2, 20):** ft = 30 × (vanilla blocks per second ÷ 4.317), nearest 5, min 5, where blocks per second
  is the mob's real cruising/chase speed from its move control (FlyingMoveControl, swim controls, custom phantom/ghast/
  dragon movement) — cite the lines. The user's printed values (bee 30, bat 20, allay 30, parrot 25, dolphin 60,
  guardian 40) stay.
- **Ranges (7, 5):** range_ft = 5 × the vanilla attack/goal range in blocks (normal); long = 2× normal unless vanilla
  has a hard limit (then long = normal). Cite the goal line.
- **Amounts (11):** convert vanilla numbers: half-hearts → HP 1:1; effect levels per vanilla; cite lines.
- **Variants (19):** stats from vanilla differences only (e.g. panda gene behaviour, killer rabbit armor/attack);
  anything with no vanilla difference = same as the parent.
- **Improvised (22):** shovel bludgeoning, hoe slashing, any other held item bludgeoning (`improvised_other.json`).
- **Lead decisions after round 3 (delegated items, 2026-12-16):** Shulker dart uses CON (contract now allows any
  ability). Fly: phantom 90 ft (can't reach its 185-ft top speed within one round), blaze 5 ft hover, wither 65 ft,
  ghast 40, ender dragon 165. Saves: wither skull drain CON DC 18; breeze knockback STR DC 13; spider web 60 ft,
  STR DC 12 (no vanilla web attack — SRD Giant Spider range). Slime/magma damage scaled from vanilla damage per size
  (slime 2: 1d4; magma 2: 1d6 + 1d4 fire; magma 1: 1d4 + 1 fire). Husk Exhaustion lasts 3 rounds. Dragon cloud hits at
  the start of a turn inside it or on first entering it. Wither skull range 100 ft.
- **Lead decisions, other mobs (delegated, 2026-12-16):** goat 20 ft (ram approach), normal goat ram recharge
  1d8+1 rounds; cat/ocelot 15 ft; bee land 5 ft; killer rabbit AC stays 12 (no armor-point → AC conversion in our
  design); llama spit 100/100 ft; aggressive panda keeps the table's +1d4 (bludgeoning); bee save DC 12 (DEX);
  durations use Normal difficulty; squid 10 ft; turtle swim 15 ft; frog/axolotl chase swim 55/50 ft; guardian swim 40
  (printed); dolphin dry-out 12 damage per turn after 20 rounds; pufferfish keeps table dice, Poisoned 1 round.
