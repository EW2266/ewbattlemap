> **Superseded 2026-12-16** by docs/design-input/mob-tables-2026-12-16.md and the v1 proposal docs (M2c-mobs-hostile-v1.md, M2c-mobs-other-v1.md). Kept for history.

# M2c proposal: vanilla mob stat blocks

Status: **draft for user approval.** Files: `src/main/resources/data/ewbattlemap/ewbattlemap/stat_block/*.json`
(50 files, one per entity id). Every file follows the `stat_block` contract in `docs/data-format.md`, with
`"level": 1` and `"max_hp_level1": "vanilla"`. The vanilla max health, speed and attack damage are recorded in each
file's `notes`, with a source citation.

Sources:
- Entity ids come from `build/mcsrc/net/minecraft/world/entity/EntityType.java`.
- Vanilla attributes come from each class's `createAttributes()`, and the default `MAX_HEALTH` of 20 from
  `ai/attributes/Attributes.java:102-103`. Paths below are relative to `build/mcsrc/net/minecraft/world/entity/`.
- SRD numbers come only from `docs/reference/srd-5.2.1.txt`. Line numbers are true file lines from `grep -n`/`awk NR`.

Each interleaved SRD block was confirmed by arithmetic:
- HP bonus = Con mod × hit dice.
- To-hit = ability mod + PB.
- Initiative = Dex mod, except where the SRD prints otherwise.

Legend:
- **SRD** means a clear match.
- **SRD?** means the SRD creature is the nearest comparator, and the mapping is uncertain.
- **orig** means an ewbattlemap original (`"srd_creature": null`, `"source": "ewbattlemap original"`).
- **orig?** means an original whose numbers are especially speculative.

## Mapping table (mobs that fight players)

| entity id | vanilla max HP (source) | proposal | AC | CR | key attacks | why |
|---|---|---|---|---|---|---|
| zombie | 20 (default; Zombie.java:120-126) | SRD Zombie | 8 | 1/4 | Slam +3 1d8+1 bludg. | direct match (L56540-56606) |
| husk | 20 (DefaultAttributes.java:123) | SRD? Zombie | 8 | 1/4 | Slam +3 1d8+1 | variant; vanilla Hunger rider not modelled |
| drowned | 20 (Drowned.java:70) | SRD? Zombie | 8 | 1/4 | Slam +3 1d8+1 | variant; added swim 30 ft; trident via weapon data later |
| zombie_villager | 20 (DefaultAttributes.java:172) | SRD Zombie | 8 | 1/4 | Slam +3 1d8+1 | variant |
| zombified_piglin | 20 (ZombifiedPiglin.java:79-83) | SRD? Zombie | 8 | 1/4 | Slam +3 1d8+1 | neutral undead; added fire immunity (EntityType.java:796) |
| giant | 100 (Giant.java:16) | orig? | 9 | 3 | Slam +7 3d8+5 reach 10 | huge zombie, never spawns naturally; SRD Ogre Zombie block unreadable (see below) |
| skeleton | 20 (AbstractSkeleton.java:83-84) | SRD Skeleton | 14 | 1/4 | Shortbow +5 1d6+3; Shortsword +5 1d6+3 | direct match (L53964-54039) |
| stray | 20 (DefaultAttributes.java:154) | SRD? Skeleton | 14 | 1/4 | same + proposed Slowness rider | variant |
| bogged | 16 (Bogged.java:41) | SRD? Skeleton | 14 | 1/4 | same + proposed Poison rider | variant |
| wither_skeleton | 20 (default; WitherSkeleton.java:82 sets attack 4) | orig | 14 | 1 | Stone Sword +5 1d8+3 + 1d4 necrotic | Skeleton chassis, Str brute; fire immune (EntityType.java:744) |
| spider | 16 (Spider.java:87) | SRD Giant Spider | 14 | 1 | Bite +5 1d8+3 | match; Web action and poison rider dropped (not vanilla) |
| cave_spider | 12 (CaveSpider.java:25) | SRD Giant Wolf Spider | 13 | 1/4 | Bite +5 1d4+3 + 2d4 poison | small poisonous spider (L58644-58712) |
| creeper | 20 (Creeper.java:73) | orig | 12 | 1/2 | Detonate: DEX DC 11, 15-ft emanation, 4d6 thunder | no SRD equivalent; vanilla radius 3 (Creeper.java:51) |
| enderman | 40 (EnderMan.java:112-116) | orig | 14 | 2 | Slam +5 2d6+3 | teleport, projectile evasion, water sensitivity |
| endermite | 8 (Endermite.java:50) | orig | 13 | 0 | Bite +5 1d4 | vermin |
| silverfish | 8 (Silverfish.java:54) | orig | 13 | 0 | Bite +5 1 | vermin; call kin |
| slime | size² = 1/4/16 (Slime.java:87-94) | orig? | 8 | 1/4 | Slam +3 1d6+1 | one block for all sizes; split (concept like SRD Ochre Jelly L52096) |
| magma_cube | size² (Slime.java:92), armor 3×size (MagmaCube.java:40) | orig? | 12 | 1/2 | Slam +4 1d6+2 | fire immune |
| phantom | 20 (DefaultAttributes.java:133) | orig | 13 | 1/2 | Bite +5 1d8+3 | flying undead, flyby, burns in sun |
| blaze | 20 (Blaze.java:53-54) | orig | 15 | 2 | ×3 Fire Bolt +4 1d6 fire; Burning Touch +4 | 3-fireball volley, fire immune, water sensitive |
| ghast | 10 (Ghast.java:102-103) | orig | 11 | 1 | Fireball +3 3d6 fire | **not** SRD "Ghast" (L48388, an unrelated undead) |
| breeze | 30 (Breeze.java:59-64) | orig | 14 | 1 | Wind Charge +5 1d4 + push 15 ft | deflects projectiles (Breeze.java:189-191) |
| guardian | 30 (Guardian.java:86-91) | orig | 14 | 2 | Laser: CON DC 12, 2d6 force | beam can't miss in vanilla, so it is a save; spikes |
| elder_guardian | 80 (ElderGuardian.java:35) | orig | 16 | 5 | Laser: CON DC 14, 3d8 force | mini-boss; legendary left null (question) |
| shulker | 30 (Shulker.java:142) | orig | 13 | 2 | Bullet +3 1d6+1 force + Levitation | shell = AC 20 closed (Shulker.java:58-60) |
| witch | 26 (Witch.java:108) | orig | 11 | 1 | Harming +3 2d6 necrotic; Poison/Slowness saves DC 11 | potions; 85% magic reduction (Witch.java:215-224) ≈ necrotic resistance |
| vex | 14 (Vex.java:99) | orig | 14 | 1/2 | Sword +5 1d6+3 | flying, passes through blocks, limited life |
| evoker | 24 (Evoker.java:70-71) | orig | 12 | 3 | Fangs: DEX DC 13, 3d6 piercing; Summon 3 Vexes (Recharge 6) | caster without SRD spells |
| illusioner | 32 (Illusioner.java:75-76) | orig? | 12 | 2 | Bow +5 1d6+3; Blindness WIS DC 12 | unused mob (never spawns naturally) |
| pillager | 24 (Pillager.java:78-80) | SRD? Bandit | 12 | 1/8 | Light Crossbow +3 1d8+1 | crossbow raider; scimitar dropped |
| vindicator | 24 (Vindicator.java:84-89) | SRD? Berserker | 13 | 2 | Greataxe +5 1d12+3 | axe raider (L44899-44934) |
| piglin | 16 (Piglin.java:193) | SRD? Bandit | 12 | 1/8 | Scimitar +3 1d6+1; Light Crossbow +3 1d8+1 | sword-or-crossbow gear; alt. Warrior Infantry (L55534) |
| piglin_brute | 50 (PiglinBrute.java:66) | SRD? Berserker | 13 | 2 | Greataxe +5 1d12+3 | golden axe; alt. Tough Boss (L54969, CR 4) |
| ravager | 100 (Ravager.java:90-96) | SRD? Rhinoceros | 13 | 2 | Gore +7 2d8+5 + charge | charging beast (L59573-59626); alt. Triceratops (CR 5) |
| hoglin | 40 (Hoglin.java:100-104) | SRD? Giant Boar | 13 | 2 | Gore +5 2d6+3 + charge | boar (L57602-57683) |
| zoglin | 40 (Zoglin.java:161-165) | SRD? Giant Boar + undead | 13 | 2 | Gore +5 2d6+3 | modified: poison/fire immunity added |
| warden | 500 (Warden.java:183-187) | orig? | 18 | 14 | ×2 Slam +13 3d10+8; Sonic Boom CON DC 20 4d10 thunder | blind, vibration sense, darkness aura; legendary null (question) |
| ender_dragon | 200 (EnderDragon.java:129) | orig, **legendary 3/3** | 19 | 20 | Bite +14 2d10+8; 2× Wing Strike +14; Breath CON DC 21 12d8 necrotic | boss (`c:bosses` tag); crystal healing; perched arrow immunity |
| wither | 300 (WitherBoss.java:536-540) | orig, **legendary 3/3** | 17 | 20 | ×3 Wither Skull +10 2d8+4 necrotic; Blue Skull DEX DC 21 6d6 force | boss (`c:bosses` tag); arrow immunity while Bloodied (WitherBoss.java:486-490) |
| iron_golem | 100 (IronGolem.java:91-95) | SRD Iron Golem (stripped) | 20 | 16 | ×2 Slam +12 3d8+7 reach 10 | Fiery Bolt, Poison Breath, fire rider and Fire Absorption/immunity dropped; Bladed Arm changed from slashing to bludgeoning |
| snow_golem | 4 (SnowGolem.java:59) | orig | 9 | 0 | Snowball +2 0 dmg, push 5 ft (1d4 cold vs blaze) | ally, melts |
| wolf | 8 wild / 40 tamed (Wolf.java:161, 418, 421) | SRD Wolf | 12 | 1/4 | Bite +4 1d6+2 + Prone | direct match; pack tactics |
| polar_bear | 30 (PolarBear.java:100-105) | SRD Polar Bear | 12 | 2 | ×2 Rend +7 1d8+5 | direct match (L59303-59340) |
| panda | 20 (Panda.java:291-292) | SRD? Brown Bear | 11 | 1 | Bite +5 1d8+3 + Claw +5 1d4+3 | bear-like; only aggressive pandas attack |
| goat | 10 (Goat.java:120) | SRD Goat | 10 | 0 | Ram +2 1 bludg. (1d4 after 20-ft charge) | direct match (L58586-58613, name L58716); alt. Giant Goat (CR 1/2) |
| bee | 10 (Bee.java:543-546) | orig | 12 | 1/8 | Sting +4 1d4 + CON DC 10 poisoned | one sting; SRD Giant Wasp (L58550) too big |
| dolphin | 10 (Dolphin.java:164) | orig | 12 | 1/8 | Ram +3 1d6+1 | retaliates; swim only |
| llama | 15-30 random (AbstractChestedHorse.java:39-40, AbstractHorse.java:1032-1033) | orig | 10 | 1/8 | Spit +2, 1 dmg | body loosely from SRD Camel (L56991-57016) |
| trader_llama | 15-30 random (same) | orig | 10 | 1/8 | Spit +2, 1 dmg | same as llama |
| pufferfish | 3 (AbstractFish.java:41) | orig | 11 | 0 | none; poison spines trait (Pufferfish.java:144-165) | defensive only |

Coverage: all 39 `MobCategory.MONSTER` ids in EntityType.java have a file (checked by script). The other 11 files
cover non-monster mobs:
- Mobs that damage players: wolf, polar bear, goat, bee, dolphin, llama, trader llama, panda and pufferfish.
- Golems: iron golem and snow golem. They do not attack players, but they are combatants that fight hostiles
  alongside players in any fight near a village or base, so they need blocks to take turns.

Snow golem is the borderline case: like axolotl and frog, it attacks only mobs. It got a file because players build
it as a defender.

## Not given files

**Mobs that only attack other mobs.** These are **uncertain**: they could join encounters as allies or bystanders.
- fox, cat, ocelot: hunt chickens, rabbits, baby turtles and fish.
- axolotl: attacks drowned, guardians and fish; it helps the player in vanilla.
- frog: eats small slimes and magma cubes.
- rabbit: the "killer bunny" variant only exists through commands or a name tag.

Proposal: no stat block for v1. If they need one later, use small originals at CR 0-1/8, or for cat/ocelot the SRD
Cat block (around L57084-57133, not yet verified).

**Passive mobs** (no attack):
- allay, armadillo, bat, camel, chicken, cod, cow, donkey, glow_squid, horse, mooshroom, mule
- parrot, pig, salmon, sheep, skeleton_horse, sniffer, squid, strider, tadpole, tropical_fish
- turtle, villager, wandering_trader, zombie_horse

**Proposed generic rule for passive mobs** (engine fallback when no stat block exists):
- HP = vanilla max_health. AC 10, Speed 30 ft (swim/fly where vanilla has it), all abilities 10, PB +2, CR 0.
- No attacks, so they never take attack actions.
- On their turn they Dash away from the nearest hostile.
- Better still, passive mobs are not encounter participants at all and only become targets.

Non-living entities (armor_stand, boats, minecarts, projectiles, end_crystal, displays) and the player are out of scope.

## Contract gaps (no new top-level keys were added; encodings chosen instead)

The M3 loader will need to handle:
- `"kind": "save"` with `to_hit: null`.
- `speed_ft: 0` for mobs that only fly or swim (ghast, vex, dolphin, pufferfish).
- `attacks_per_action` applied over a mixed attack list.
- `damage: "0"`.

1. **Save-based effects.** Examples: creeper blast, guardian beam, sonic boom, dragon breath, potions and fangs.
   - These are entries in `attacks` with `"kind": "save"` and `"to_hit": null`.
   - `extra` holds a semicolon string: `"SAVE <ABIL> DC <n>; <targets/area>; <on success>; [Recharge x-y]"`.
   - A structured `save` object would be better. Lead decision.
2. **Second damage type, riders, recharge.** These go into `extra` as text, e.g. `"plus 2d4 poison"`, a charge-Prone rule, or `"Recharge 5-6"`.
3. **Non-walking speeds.** Fly, swim and climb speeds are traits (`{"id": "fly", "summary": "Fly 60 ft."}`), because `speed_ft` is a single number.
4. **Mixed multiattack.** Cases like Bite + Claw, or 3 skulls but not Blue Skull, go in a `multiattack_rule` trait. `attacks_per_action` only gives the count.
5. **Senses.** Darkvision and blindsight have no field, so they are recorded in `notes`.
6. **Damage "0".** Used where vanilla deals no damage: snowball, and status-only potions and summons.
7. **Legendary actions.** The contract has only counts, so the options are traits with id prefix `legendary_action_`.
8. **Damage types.** Creeper/sonic explosions are `thunder`. Vanilla "magic" (harming, wither, dragon breath) is `necrotic`. Laser and bullet are `force`. These are proposals.

**Discrepancy for the lead.** In `docs/data-format.md`, the stat_block example gives Zombie Slam `1d6+1`. SRD 5.2.1
L56605 says **1d8+1** (`+3, 5 (1d8 + 1)`). The files use the SRD value; the contract doc was not edited.

## Open questions for the user

1. **Baby variants** (baby zombie, husk, drowned, zombie villager, zombified piglin, piglin, hoglin, zoglin, polar bear cub). Should they:
   - use the adult block (vanilla health is the same, 20), or
   - get a modifier such as +2 AC and +10 ft speed, matching vanilla's faster and smaller babies?
2. **Variants.** For husk, stray, drowned and bogged:
   - Keep them as reskins of Zombie/Skeleton with only a vanilla rider (Hunger, Slowness, Poison)?
   - Or make them separate originals?
   - Should the riders (status effects) be in v1 at all?
3. **Held weapons.** Drowned trident, zombified piglin and piglin gold sword, vindicator axe, and mobs that pick up gear:
   - Should a mob's attack come from the weapon it actually holds (weapon data)?
   - Or always from its stat block?
4. **Mob levels later.** All are level 1 for now. Should the future per-level HP growth scale from vanilla HP, and should CR/PB change with level?
5. **Bosses.**
   - Ender dragon and wither get Legendary Resistance and 3 legendary actions.
   - Should **warden** and **elder guardian** also get legendary values? Both are null for now.
   - Boss initiative uses Dex + PB (+8); OK?
6. **Iron Golem.** It is CR 16 as printed, but stripped of its fire and poison abilities. Should it keep CR 16, be re-rated, or become a weaker original? It is normally an ally.
7. **Originals: borrow from SRD or stay ours?** Options:
   - creeper from no SRD creature;
   - enderman ≈ Blink Dog teleport;
   - slime ≈ Ochre Jelly split;
   - blaze/ghast ≈ Fire Elemental / Magmin;
   - breeze ≈ Air Elemental;
   - guardian/elder ≈ Aboleth;
   - dragon ≈ Adult Dragon template.

   These numbers are our own and need balancing in playtests.
8. **Creeper fuse.** The proposal: the creeper starts its fuse on its turn and explodes at the start of its next turn if anyone is still within 15 ft. Alternatively, it explodes on its own turn immediately (more vanilla-lethal).
9. **Size-based mobs.** Slime and magma cube use one file for all sizes. Alternatives: separate per-size data, or a `size_scaling` rule in the engine.
10. **Weak mappings to approve or replace:**
    - goat → Goat (CR 0), or Giant Goat if goats should hit harder;
    - pillager and piglin → Bandit;
    - vindicator and piglin brute → Berserker;
    - ravager → Rhinoceros;
    - panda → Brown Bear;
    - hoglin/zoglin → Giant Boar.
11. **Passive/ally mobs.** Should passive and mob-only attackers (fox, cat, axolotl, frog) take part in encounters?
12. **Ranges.** Ranges in feet for originals are rough conversions from vanilla follow/attack distances (1 block = 5 ft). The encounter range may cap them anyway.

## Unverifiable / caveats

- **Ogre Zombie** (name L56608, abilities/traits to L56642) is the natural match for `minecraft:giant`, but its own
  AC/HP lines were not located.
  - L56610-56612 (`AC 15 Initiative +0 (10)`, `HP 68 (8d12 + 16)`) belong to a neighbour block: Initiative +0
    conflicts with Dex 6, and +16 conflicts with Con 18.
  - So giant is an original. Vanilla giant is not in the zombies/undead tag (EntityTypeTagsProvider.java:28-37); its
    poison immunity is a thematic deviation.
- **Goat.** Its stats (L58586-58613) sit under the "Giant Weasel" heading. The Goat name is printed at L58716 because of the
  page layout. It was identified by the Ram text ("goat moved 20+ feet") and by arithmetic. The real Giant Weasel stats
  follow at L58615-58642.
- **Giant Boar.** Its Bloodied Fury trait (L57643) sits under a "Bonus Actions" header that belongs to Giant Ape. It is
  used here as a trait.
- **Undead.** Status comes from `build/mcsrc/net/minecraft/data/tags/EntityTypeTagsProvider.java`:
  - skeletons tag at L27, zombies tag at L28-37, undead = skeletons + zombies + wither + phantom at L40;
  - `ignores_poison_and_regen` = undead at L138, used by LivingEntity.java:1008-1010.
  - This supports poison immunity on all undead files, including zoglin and zombified piglin.
- **Variant riders** are cited in notes:
  - husk Hunger (Husk.java:60), stray Slowness (Stray.java:62), bogged Poison (Bogged.java:117);
  - wither powered at ≤ half HP (WitherBoss.java:576-578);
  - sonic boom range 15 blocks (SonicBoom.java:44); warden darkness radius 20 blocks (Warden.java:89);
  - snowball deals 3 to blazes (Snowball.java:63).
- **Unverified from source:** enderman projectile evasion details, shulker teleport threshold, vex and bee
  behaviours. These are paraphrased from vanilla behaviour, not traced to a line.
- **Iron Golem** Initiative +9 is printed (L50539) even though its Dex is 9. Kept as printed.
- **Difficulty.** Vanilla damage varies with difficulty, so the attack damages in notes are base attribute values.
- **SRD stat line text.** No SRD prose was copied; trait summaries are paraphrased one-liners.

## Machine check

- `python3 -I -c 'import json,sys;[json.load(open(f)) for f in sys.argv[1:]]' stat_block/*.json` passes for all 50 files.
- A scratch checker (not shipped) confirmed:
  - the key order matches the contract exactly, and so do the attack keys;
  - each filename equals the entity path, and each id exists in EntityType.java;
  - PB matches the printed PB for the CR;
  - every dice string fits the `DiceExpression` grammar (ASCII `-`, no Unicode minus);
  - damage types are SRD names;
  - passive perception = 10 + Perception (or the Wis mod);
  - every MONSTER id has a file.
- To-hit equals Str/Dex mod + PB everywhere, except the wither's Cha-based skulls (documented).
- Initiative equals the Dex mod, except the Iron Golem (SRD-printed) and the two bosses (Dex + PB).
