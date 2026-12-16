# M2c proposal: v1 stat blocks for the remaining mobs (Table 4 and the decision-line mobs)

Status: **draft for user review.**

Files: 48 `src/main/resources/data/ewturnbase/ewturnbase/stat_block/<id>.json`. Of these, 16 overwrite old SRD-shaped
drafts and 32 are new. Every value comes from `docs/design-input/mob-tables-2026-12-16.md`: Table 4, plus the
Decisions lines for villager, wandering_trader, skeleton_horse and zombie_horse.

The files follow the "v1 stat block rules" in `docs/data-format.md`:
- `srd_creature` is null.
- `max_hp_level1` is `"vanilla"`, and `notes` gives the vanilla value with a `build/mcsrc` file:line.
- `ability_mods` holds STR/DEX/CON, with null INT/WIS/CHA.
- Each attack has an `ability`, `to_hit` is null, and `damage` is written without the modifier.
- These fields are null because the tables don't give them: `speed_ft`, `initiative_bonus`,
  `saving_throw_proficiencies`, `skills` and `passive_perception`.
- `reach_ft` is 5 for every melee attack, except the Giant's 15 and the Frog's 10 (see questions).
- A row that names a dual damage type ("Cold/Bludgeoning") sets `damage_type` to null and keeps the text in the
  attack's `extra` as `damage type as written '…'`. This matches the hostile-mob worker's encoding (e.g. creeper).

The generator script is not shipped. All ids were checked against `build/mcsrc/.../EntityType.java`.

## What was written

The vanilla HP paths are relative to `build/mcsrc/net/minecraft/world/entity/`.

| id | type (tags) | CR / PB | STR/DEX/CON | AC | vanilla HP (source) | attacks | apa | notable |
|---|---|---|---|---|---|---|---|---|
| iron_golem | construct | 16 / 5 | +7/-1/+5 | 20 | 100 (animal/IronGolem.java:91) | Slam 3d10+STR bludg. | 2 | Immutable Form, Magic Resistance, Siege Monster |
| snow_golem | construct | 1/8 / 2 | -3/+2/+0 | 11 | 4 (animal/SnowGolem.java:59) | Snowball ranged 1, 30/90, "Cold/Bludgeoning" | 1 | Water & Heat Vulnerability, Snow Trail |
| wolf | beast | 1/4 / 2 | +1/+2/+1 | 12 | 8 wild / 40 tamed (animal/Wolf.java:161, 418, 421) | Bite 2d4+STR pierc. | 1 | Pack Tactics, Keen Hearing & Smell |
| polar_bear | beast | 2 / 2 | +4/+0/+3 | 12 | 30 (animal/PolarBear.java:102) | Claws 2d6+STR slash. | 2 | two Claws every turn (user decision) |
| panda | beast | 1/4 / 2 | +2/-1/+2 | 11 | 20 default (Attributes.java:103, Panda.java:292); weak 10 (Panda.java:625) | Bite / Slam 1d6+STR "Bludgeoning/Piercing" | 1 | Temperament Variants, Bamboo Affinity |
| bee | beast (swarm/insect) | 1/8 / 2 | -4/+2/+0 | 12 | 10 (animal/Bee.java:543) | Sting 1+DEX pierc. +1d4 poison | 1 | Fly 30, Hive Swarm, Barbed Stinger |
| dolphin | beast (aquatic) | 1/2 / 2 | +2/+3/+1 | 12 | 10 (animal/Dolphin.java:164) | Bite 1d6+STR pierc. | 1 | Swim 60, Hold Breath, Dolphin's Grace |
| guardian | aberration (aquatic) | 4 / 2 | +3/+2/+3 | 17 | 30 (monster/Guardian.java:91) | Tail / Spine Lash 1d6+STR pierc.; Laser save DEX 15, 3d8 "Force/Radiant" | 1 | Swim 40, land 10 ft with Disadvantage, Thorns 1d4 |
| elder_guardian | aberration (aquatic) | 10 / 4 | +5/+2/+5 | 18 | 80 (monster/ElderGuardian.java:35) | Tail / Spine Lash 2d6+STR; Laser save DEX 17, 5d8 "Force/Radiant" | 1 | Mining Fatigue Aura, Thorns 1d6; legendary 1/1 |
| hoglin | beast (nether) | 3 / 2 | +4/+0/+3 | 13 | 40 (monster/hoglin/Hoglin.java:100) | Gore 2d8+STR pierc. | 1 | Charge, Fungus Repulsion |
| zoglin | undead (nether) | 4 / 2 | +4/+1/+4 | 12 | 40 (monster/Zoglin.java:161) | Gore 2d8+STR pierc. | 1 | Undead Fortitude, Relentless Aggression |
| giant | giant | 9 / 4 | +6/-2/+4 | 12 | 100 (monster/Giant.java:16) | Colossal Slam 3d12+STR reach 15; Rock Throw 4d8+STR 60/240 | 1 | |
| llama, trader_llama | beast | 1/4 / 2 | +1/+0/+1 | 10 | random 15–30 (AbstractHorse.java:1032-1033 via AbstractChestedHorse.java:40) | Spit ranged 1, 30 ft, "Acid/Bludgeoning" | 1 | Herd Caravan |
| goat | beast | 1/4 / 2 | +1/+2/+1 | 11 | 10 (animal/goat/Goat.java:120) | Ram 1d6+STR bludg. | 1 | Sure-Footed, Screaming Variant |
| camel | beast | 1/2 / 2 | +2/-1/+2 | 11 | 32 (animal/camel/Camel.java:108) | Bite / Kick 1d6+STR bludg. | 1 | Two-Rider Mount, Dash Leap |
| armadillo | beast | 1/8 / 2 | -1/+1/+2 | 12 (18 curled, in trait) | 12 (animal/armadillo/Armadillo.java:78) | Claw / Bite 1+STR pierc. | 1 | Curl Up (Reaction) |
| sniffer | beast (ancient) | 2 / 2 | +3/-2/+3 | 12 | 14 (animal/sniffer/Sniffer.java:83) | Snout Slam 1d8+STR bludg. | 1 | Ancient Scent |
| frog | beast (amphibious) | 1/8 / 2 | -2/+3/+0 | 12 | 10 (animal/frog/Frog.java:290) | Tongue Lash 1 bludg., reach 10 | 1 | High Leap, Biome Variants |
| tadpole | beast (aquatic) | 0 / 2 | -4/+1/-1 | 10 | 6 (animal/frog/Tadpole.java:106) | Nibble 1 pierc. | 1 | Aquatic Only |
| axolotl | beast (aquatic) | 1/4 / 2 | -1/+2/+1 | 12 | 14 (animal/axolotl/Axolotl.java:302) | Snap 1d4+DEX pierc. | 1 | Amphibious & Regeneration |
| bat | beast | 0 / 2 | -4/+3/-1 | 13 | 6 (ambient/Bat.java:98) | Bite 1 pierc. | 1 | Blindsight 30, Fly 20 |
| squid, glow_squid | beast (aquatic) | 1/4 / 2 | -1/+2/+1 | 11 | 10 (animal/Squid.java:55; GlowSquid extends Squid) | Tentacle 1d4+STR bludg. | 1 | Ink Cloud / Bioluminescent Flash (one each) |
| pufferfish | beast (aquatic) | 1/4 / 2 | -2/+0/+2 | 11 (16 inflated, in trait) | 3 (animal/AbstractFish.java:41) | Inflate & Sting 1d4 poison + Poisoned (CON DC 11) | 1 | Inflate Reaction |
| cod, salmon, tropical_fish | beast (aquatic) | 0 / 2 | -4/+2/-1 | 11 | 3 (animal/AbstractFish.java:41) | Nibble 1 pierc. | 1 | Aquatic Only, Schooling |
| turtle | beast (amphibious) | 1/4 / 2 | +0/+0/+2 | 15 | 30 (animal/Turtle.java:206) | Bite 1d4+STR pierc. | 1 | Amphibious & Heavy Shell |
| horse | beast | 1/2 / 2 | +2/+1/+1 | 11 | random 15–30 (AbstractHorse.java:1032-1033 via Horse.java:50) | Hooves 2d4+STR bludg. | 1 | Mount |
| donkey, mule | beast | 1/2 / 2 | +2/+1/+1 | 11 | random 15–30 (via AbstractChestedHorse.java:40) | Hooves 2d4+STR bludg. | 1 | Mount, Sure-Footed |
| cow, mooshroom, pig, sheep | beast | **null** (table: "1/8 to 1/4") / 2 | +1/-1/+1 | 10 | 10 / 10 / 10 / 8 (Cow.java:62, Pig.java:72, Sheep.java:152) | Hoof / Slam / Bite 1d4+STR "Bludgeoning/Piercing" | 1 | Fungal (mooshroom only), Wool (sheep only) |
| chicken | beast | 0 / 2 | -4/+1/-1 | 10 | 4 (animal/Chicken.java:72) | Peck 1 pierc. | 1 | Slow Fall |
| rabbit | beast | 0 / 2 | -4/+3/-1 | 12 | 3 (animal/Rabbit.java:269) | Hop / Bite 1 pierc. | 1 | Leaper, Killer Rabbit Variant |
| cat, ocelot | beast | 1/8 / 2 | -2/+3/+0 | 13 | 10 (animal/Cat.java:242, animal/Ocelot.java:136) | Claw 1d4+DEX slash. | 1 | Feline Stealth & Repulsion |
| fox | beast | 1/4 / 2 | -1/+3/+0 | 12 | 10 (animal/Fox.java:294) | Bite 1d4+DEX pierc. | 1 | Item Carrier |
| allay | fey | 1/4 / 2 | -3/+3/+0 | 13 | 20 (animal/allay/Allay.java:149) | Spark Touch 1 force | 1 | Fly 30 (Hover), Item Fetcher |
| strider | monstrosity (nether) | 1/2 / 2 | +1/+0/+2 | 11 | 20 default (Attributes.java:103, Strider.java:357) | Leg Kick 1d6+STR bludg. | 1 | Lava Walker, Cold Vulnerability |
| parrot | beast | 1/8 / 2 | -3/+3/+0 | 12 | 6 (animal/Parrot.java:164) | Beak 1 pierc. | 1 | Fly 25, Mimicry |
| villager | humanoid | 0 / **null** | +0/+0/+0 | 10 | 20 default (Attributes.java:103, Villager.java:270) | Unarmed Strike 1+STR, type **null** | 1 | |
| wandering_trader | humanoid | 0 / **null** | +0/+0/+0 | 10 | 20 default (Attributes.java:103, DefaultAttributes.java:164) | Unarmed Strike 1+STR, type **null** | 1 | Invisibility potion (cost unspecified) |
| skeleton_horse | undead | 1/2 / 2 | +2/+1/+1 | 11 | 15 (animal/horse/SkeletonHorse.java:43) | Hooves 2d4+STR bludg. | 1 | Mount |
| zombie_horse | undead | 1/2 / 2 | +2/+1/+1 | 11 | 15 (animal/horse/ZombieHorse.java:37) | Hooves 2d4+STR bludg. | 1 | Mount |

## Questions for the user

**Values the table leaves open**
1. **Cow / mooshroom / pig / sheep CR.** The table gives "1/8 to 1/4". Which CR does each animal get? It is null in all four files for now.
2. **Villager and wandering trader.**
   - The decision line gives no PB. Is it +2, like the other CR 0 rows? It is null for now.
   - The Unarmed Strike has no damage type. Is it Bludgeoning, like Table 1? It is null for now.
3. **Wandering trader's invisibility potion.** What does drinking it cost: Action, Bonus Action or Reaction? How long does it last, and how often can it be used?
4. **Fields the tables never give.** These are null in every file: speed (land), INT/WIS/CHA, saves, skills, passive Perception and `initiative_bonus`. Should initiative simply be the DEX modifier?
5. **Attacks with no ability modifier.** Snowball, Spit, Nibble, Peck, Beak, Bite (bat), Hop / Bite (rabbit), Tongue Lash, Spark Touch and Inflate & Sting have no ability. Is their to-hit PB only? Or do they use DEX (STR for melee)?

**Dual damage types: one type, the other, or both?**
6. These are all encoded as written in `extra`, with `damage_type` null:
   - Snow golem Snowball: Cold/Bludgeoning.
   - Llama Spit: Acid/Bludgeoning.
   - Guardian and Elder Guardian Laser: Force/Radiant.
   - Panda Bite / Slam: Bludgeoning/Piercing.
   - Cow-row Hoof / Slam / Bite: Bludgeoning/Piercing. Should each animal get its own attack, e.g. pig Bite piercing and cow Hoof bludgeoning?
7. **Snow golem's "5 Cold/Water damage".** "Water" is not an SRD damage type. What should it be?

**Ranges, speeds and alternate ACs**
8. **Llama Spit "(30 ft.)".** Is there a long range, or only 30 ft?
9. **Frog Tongue Lash "(10 ft.)".** It is encoded as melee with 10 ft reach. Was a ranged attack meant instead?
10. **Swim and fly speeds.** These are kept only as traits: Dolphin swim 60, Guardian swim 40, Bee fly 30, Bat fly 20, Allay fly 30, Parrot fly 25.
    - Should the land `speed_ft` be 0 for water-only mobs, as data-format.md suggests? This covers squid, fish, pufferfish, tadpole and dolphin.
    - Should the Guardian's land speed be 10 ft?
    - The Elder Guardian has no swim speed listed. Should it use the Guardian's 40 ft?
11. **Alternate ACs.** The pufferfish has "11 (16 inflated)" and the armadillo "12 (18 curled)". `ac` holds the base value and the other is in the trait. Is that OK until a state mechanic exists?

**Elder Guardian**
12. **Legendary.** It is 1 action and 1 resistance per your decision. Which legendary action options does it have? The table names none.
13. **Laser.** The table has no "(Action)" and no "charges over 1 round" text, unlike the Guardian's. Does it work like the Guardian's?
14. **Half damage on a save.** Neither laser says the target takes half damage on a successful save. Should it?
15. **Mining Fatigue Aura.** Mining Fatigue is a vanilla status effect, not an SRD condition. The table's text is "Disadvantage on tool/attack rolls; halved speed". Confirm that this is the combat meaning, and say what "tool rolls" means. Is 150 ft (30 blocks) intended?

**Other mob-specific questions**
16. **Pufferfish "Inflate & Sting".** It is encoded as a melee attack: 1d4 poison, no ability, Poisoned on a CON DC 11 save. Is it a save effect with no attack roll? The Inflate Reaction's "poison/knockback" has no numbers.
17. **Rabbit.** The Killer Rabbit is a variant of `minecraft:rabbit`, not its own id. Does it need its own stat block or a variant mechanism?
    - Variants inside one id are likewise trait text only: panda temperaments, screaming goat, frog biome variants.
18. **Bee tag.** "(Swarm/Insect)" is stored as one tag, `swarm/insect`. Should it be two tags?
19. **Skeleton and zombie horse.**
    - "No sunlight burn" is encoded by giving them no sunlight trait. Do you want an explicit `sunlight_immune` trait, as husk-style rows have?
    - They keep the Horse row's Mount trait. OK?
    - They get no Undead Fortitude and no poison immunity. OK?
20. **Slash-named attacks with one damage type.** "Tail / Spine Lash", "Bite / Kick", "Claw / Bite" and "Hop / Bite" are each encoded as a single attack. Is each one attack, or two attacks with the same numbers?

**Pure world behaviour**
21. These traits describe world behaviour and are recorded as trait text only. Should any of them have a combat effect?
    - Snow Trail
    - Herd Caravan
    - Hold Breath (1 hour)
    - Fungus Repulsion
    - Relentless Aggression (does it make zoglins attack other mobs in an encounter?)
    - Ancient Scent
    - Biome Variants
    - Aquatic Only / suffocation
    - Schooling
    - egg laying (turtle)
    - Mount and Two-Rider Mount
    - Mooshroom and Sheep traits
    - Slow Fall
    - Leaper
    - Feline Repulsion
    - Item Carrier and Item Fetcher
    - Lava Walker
    - Mimicry
    - Bamboo Affinity
    - Hive Swarm
    - Barbed Stinger: does the bee lose its only attack after one sting?
    - Dolphin's Grace
    - Siege Monster
    - Immutable Form and Magic Resistance (no spells in vanilla)
