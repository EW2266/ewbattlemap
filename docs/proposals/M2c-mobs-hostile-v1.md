# M2c proposal v1.1: hostile and boss mob stat blocks (Table 1), round 2 applied

Status: **round-2 answers applied (2026-12-16); remaining questions below need the user.**
Sources: `docs/design-input/mob-tables-2026-12-16.md` (Table 1, Decisions, Round 2 answers, Lead rules) and
`docs/data-format.md` (v1 + v1.1). Files: `src/main/resources/data/ewturnbase/ewturnbase/stat_block/`, 40 files:
the 34 Table 1 entities (silverfish and endermite split, `zombie_villager` = zombie) plus 6 size variants
(`slime__size_1/2/4`, `magma_cube__size_1/2/4`). Vanilla code is cited as `build/mcsrc/net/minecraft/world/entity/...`
with line numbers, in each file's `notes` and trait text.

## Decided (applied to the files)

- **Contract v1.1 keys:** every file has `variant` (null in base files, `size_N` in variants), and every attack has
  `rider_save` (`{"ability","dc","effect","rounds"}` or null). Key order matches the other 53 stat blocks.
- **Speed (answer 1 + lead speed rule):** `speed_ft = 30 × (attr × goal_modifier)² / 0.1`, rounded to the nearest 5,
  minimum 5. The attribute and goal line are cited in each file's notes; see the table below. Mobs that never walk
  (phantom, vex, ghast, shulker, ender dragon) get 5 ft. Fly/swim speeds are traits: the drowned swims 15 ft and the
  Wither flies 110 ft (FLYING_SPEED 0.6). The vex keeps the table's Fly 30 ft. Phantom, ghast and dragon fly speeds are OPEN (Q1).
- **Initiative = DEX mod** (answer 3). **INT/WIS/CHA by the lead CR rule** (answer 2): CR 0–1/8 INT −4, WIS 0, CHA −1
  (no beasts in that band here); CR 1/4–2 WIS +1, CHA −1; CR 3–9 WIS +2; CR 10+ WIS +3, CHA +2. Humanoids, fiends and fey
  get INT 0. Passive Perception = 10 + WIS. No save or skill proficiencies (`[]`, `{}`). Cells the rule doesn't state
  are null (Q2).
- **Single damage types (answer 7):** Creeper Detonate fire, Evoker Fangs piercing, Dragon breath force, Enderman water
  damage force, Sunlight Burn radiant. "A / B" = one attack (Dragon Bite / Claw).
- **Save attacks: no damage on a success** (answer 9) for Evoker Fangs, Ghast Fireball, Warden Sonic Boom, Dragon Breath
  and Wing Attack. Creeper and Witch Harming keep the table's explicit "half on success" (Q4).
- **Ranged effects = attack roll, then `rider_save`** (answer 10): Shulker Dart (levitation, CON 12). Riders without a
  DC in the table have `dc` null (Q10): Spider Web (restrained; the table's STR 12 is the escape DC), Breeze Wind Charge
  (knockback), Wither Skull (max-HP drain). Blaze Fire Volley has no rider. Attacks with no ability get to-hit = PB only (answer 4).
- **"+N" = ability modifier** (answer 11): Blaze Fire Volley `1d6` + DEX and Wither Skull `2d8` + STR, the only
  contract-legal abilities that match (CON matches too; confirm in Q6). The Shulker's +2 matches only CON, so it stays as written.
- **Melee riders with a save** use the same `rider_save` field: husk (CON 11 exhaustion), bogged (CON 11 poisoned,
  1 round), cave spider (CON 11 poisoned), wither skeleton (CON 12 max-HP reduction, 2 rounds).
- **Blaze and Wither: 3 attacks per action** (answer 12): `attacks_per_action: 3` plus a `multiattack_rule` trait
  that scopes it to the volley (Q5).
- **Cave spider** (answer 14): no extra poison damage; Bite has `rider_save` CON 11 poisoned.
- **"2x" = vulnerability** (answer 15): skeleton, stray, bogged bludgeoning (already encoded that way).
- **Types** (answer 18): ghast `fiend`, silverfish `monstrosity`, endermite `aberration`.
- **Vexes summoned by the Evoker join the encounter**, and the Illusioner's one bonus action does both Mirror Image and
  Invisibility (answer 20, one trait `mirror_image_invisibility`). The Witch throws one potion per turn, picked freely (answer 21).
- **Undead immunities** (answer 26): poison immunity and the poisoned condition for all 11 undead. Fire immunity for the
  wither skeleton (already in the table), zombified piglin and wither (vanilla `fireImmune`, `EntityType.java` L744, L796, L739).
- **Durations** (answer 13, rounds = ceil(ticks / 120)), only where the table gives none: Witch Poison 8 rounds (900 ticks),
  Slowness and Weakness 15 (1800), drunk potions 30 (3600) (`item/alchemy/Potions.java` L68, L41, L83, L30/L60/L34). Wither
  skeleton max-HP reduction 2 rounds (Wither effect 200 ticks, `monster/WitherSkeleton.java` L93). Illusioner invisibility
  10 rounds (1200 ticks, `monster/Illusioner.java` L272). Dragon breath cloud 2 rounds (200 ticks,
  `boss/enderdragon/phases/DragonSittingFlamingPhase.java` L83). Durations the table states are kept as written (Q3).
- **Legendary:** counts unchanged (dragon 3/3, wither 3/3, warden 2/2); the action options stay empty (decided later, Q15).
- **Slime / magma cube sizes** (answer 19): variant files for vanilla sizes 1, 2 and 4. HP = size² (1/4/16, `Slime.java` L92).
  Speed attr = 0.2 + 0.1 × size (L93). Split text per size (size 1 doesn't split, L204). Tiny slimes deal no damage
  (`Slime.java` L279-281, `isTiny` L123-124), so `slime__size_1` Pseudopod has damage "0" and ability null. Tiny magma cubes
  do deal damage (`MagmaCube.java` L99-101, damage size + 2, L104-105). **CR per size is a worker proposal (from HP):**

  | variant | HP | proposed CR | variant | HP | proposed CR |
  |---|---|---|---|---|---|
  | slime__size_1 | 1 | 0 | magma_cube__size_1 | 1 | 1/8 |
  | slime__size_2 | 4 | 1/8 | magma_cube__size_2 | 4 | 1/4 |
  | slime__size_4 | 16 | 1/2 (table) | magma_cube__size_4 | 16 | 1 (table) |

## Speed table (lead rule; cited in each file's notes)

| mob | attr | goal modifier (source) | raw ft | speed_ft |
|---|---|---|---|---|
| zombie, zombie_villager, husk | 0.23 (Zombie.java L123) | ZombieAttackGoal 1.0 (Zombie.java L110) | 15.9 | 15 |
| drowned | 0.23 (Drowned.java L70) | DrownedAttackGoal 1.0 (L77); swim same (L426) | 15.9 | 15, swim 15 |
| skeleton, stray, bogged | 0.25 (AbstractSkeleton.java L84) | RangedBowAttackGoal 1.0 (L49) | 18.75 | 20 (melee goal 1.2: 25) |
| wither_skeleton | 0.25 | MeleeAttackGoal 1.2 (L50; stone sword, WitherSkeleton.java L71) | 27.0 | 25 (bow: 20) |
| phantom | n/a (PhantomMoveControl, Phantom.java L401-447) | — | — | 5, fly OPEN |
| creeper | 0.25 (Creeper.java L73) | MeleeAttackGoal 1.0 (L64) | 18.75 | 20 |
| spider, cave_spider | 0.3 (Spider.java L87; CaveSpider L25) | SpiderAttackGoal 1.0 (L58, L183) | 27.0 | 25 |
| silverfish | 0.25 (Silverfish.java L54) | MeleeAttackGoal 1.0 (L47) | 18.75 | 20 |
| endermite | 0.25 (Endermite.java L50) | MeleeAttackGoal 1.0 (L41) | 18.75 | 20 |
| slime / magma_cube size 1 / 2 / 4 | 0.3 / 0.4 / 0.6 (Slime.java L93) | SlimeKeepOnJumpingGoal 1.0 (L492) | 27 / 48 / 108 | 25 / 50 / 110 |
| slime, magma_cube (base) | as size 4 | 1.0 | 108 | 110 |
| vex | n/a (VexMoveControl, Vex.java L310-330) | — | — | 5, fly 30 (table) |
| pillager | 0.35 (Pillager.java L78) | RangedCrossbowAttackGoal 1.0 (L66) | 36.75 | 35 |
| vindicator | 0.35 (Vindicator.java L86) | MeleeAttackGoal 1.0 (L63) | 36.75 | 35 |
| evoker | 0.5 (Evoker.java L71) | no chase goal: AvoidEntityGoal walk 0.6 (L57) = RandomStroll 0.6 (L61) | 27.0 | 25 (sprint 1.0: 75) |
| illusioner | 0.5 (Illusioner.java L76) | RangedBowAttackGoal 0.5 (L65) | 18.75 | 20 |
| witch | 0.25 (Witch.java L108) | RangedAttackGoal 1.0 (L66) | 18.75 | 20 |
| ravager | 0.35 with a target (Ravager.java L136-137; 0.3 base L91) | MeleeAttackGoal 1.0 (L68) | 36.75 | 35 (no target: 25) |
| breeze | 0.63 (Breeze.java L61) | Slide WalkTarget 0.6 (Slide.java L56, BreezeAi L31) | 42.9 | 45 |
| enderman | 0.3 + 0.15 with a target (EnderMan.java L113, L72-73, L134) | MeleeAttackGoal 1.0 (L98) | 60.75 | 60 (no target: 25) |
| blaze | 0.23 (Blaze.java L54) | BlazeAttackGoal 1.0 (L211, L246) | 15.9 | 15 |
| piglin | 0.35 (Piglin.java L193) | SetWalkTargetFromAttackTarget 1.0 (PiglinAi L175) | 36.75 | 35 |
| piglin_brute | 0.35 (PiglinBrute.java L66) | same 1.0 (PiglinBruteAi L87) | 36.75 | 35 |
| zombified_piglin | 0.23 + 0.05 angry (ZombifiedPiglin.java L82, L47-48, L101) | ZombieAttackGoal 1.0 (L72) | 23.5 | 25 (calm: 15) |
| ghast | n/a (GhastMoveControl, Ghast.java L198-233) | — | — | 5, fly OPEN |
| shulker | n/a (never walks; Shulker.java L141-142) | — | — | 5 |
| warden | 0.3 (Warden.java L184) | SetWalkTargetFromAttackTarget 1.2 (WardenAi L185) | 38.9 | 40 |
| wither | 0.6 / FLYING 0.6 (WitherBoss.java L537-538) | RangedAttackGoal 1.0 (L101) | 108 | 110, fly 110 |
| ender_dragon | n/a (no speed attribute, EnderDragon.java L128-129) | — | — | 5, fly OPEN |

## Summary of the files

| file | type | CR | speed | INT/WIS/CHA | PP | init | att/action | immunities (+conditions) |
|---|---|---|---|---|---|---|---|---|
| zombie, zombie_villager | undead | 1/4 | 15 | —/+1/−1 | 11 | −2 | 1 | poison, poisoned |
| husk | undead | 1/2 | 15 | —/+1/−1 | 11 | −2 | 1 | poison, poisoned |
| drowned | undead | 1/2 | 15, swim 15 | —/+1/−1 | 11 | −2 | 1 | poison, poisoned |
| skeleton | undead | 1/4 | 20 | —/+1/−1 | 11 | +3 | 1 | poison, exhaustion, poisoned |
| stray | undead | 1/2 | 20 | —/+1/−1 | 11 | +3 | 1 | cold, poison, poisoned |
| bogged | undead | 1/2 | 20 | —/+1/−1 | 11 | +3 | 1 | poison, poisoned |
| phantom | undead | 1 | 5, fly OPEN | —/+1/−1 | 11 | +3 | 1 | poison, poisoned |
| creeper | monstrosity | 1 | 20 | —/+1/−1 | 11 | +2 | 1 | — |
| spider | beast | 1 | 25 | —/+1/−1 | 11 | +3 | 1 | — |
| cave_spider | beast | 1/2 | 25 | —/+1/−1 | 11 | +3 | 1 | — |
| silverfish | monstrosity | 1/8 | 20 | −4/+0/−1 | 10 | +2 | 1 | — |
| endermite | aberration | 1/8 | 20 | −4/+0/−1 | 10 | +2 | 1 | — |
| slime (base) | ooze | 1/2 | 110 | —/+1/−1 | 11 | −2 | 1 | — |
| slime__size_1 / _2 / _4 | ooze | 0 / 1/8 / 1/2 | 25 / 50 / 110 | −4/+0/−1, −4/+0/−1, —/+1/−1 | 10/10/11 | −2 | 1 | — |
| vex | fey | 1/4 | 5, fly 30 | +0/+1/−1 | 11 | +3 | 1 | — |
| pillager | humanoid | 1/2 | 35 | +0/+1/−1 | 11 | +2 | 1 | — |
| vindicator | humanoid | 2 | 35 | +0/+1/−1 | 11 | +1 | 1 | — |
| evoker | humanoid | 4 | 25 | +0/+2/— | 12 | +2 | 1 | — |
| illusioner | humanoid | 3 | 20 | +0/+2/— | 12 | +2 | 1 | — |
| witch | humanoid | 2 | 20 | +0/+1/−1 | 11 | +2 | 1 | — |
| ravager | monstrosity | 4 | 35 | —/+2/— | 12 | +0 | 1 | — |
| breeze | elemental | 2 | 45 | —/+1/−1 | 11 | +3 | 1 | — |
| enderman | aberration | 3 | 60 | —/+2/— | 12 | +3 | 2 | — |
| blaze | elemental | 2 | 15 | —/+1/−1 | 11 | +2 | 3 | fire |
| piglin | humanoid | 1/2 | 35 | +0/+1/−1 | 11 | +1 | 1 | — |
| piglin_brute | humanoid | 3 | 35 | +0/+2/— | 12 | +1 | 1 | — |
| zombified_piglin | undead | 1 | 25 | —/+1/−1 | 11 | +1 | 1 | fire, poison, poisoned |
| wither_skeleton | undead | 2 | 25 | —/+1/−1 | 11 | +1 | 1 | fire, necrotic, poison, poisoned |
| ghast | fiend | 3 | 5, fly OPEN | +0/+2/— | 12 | +1 | 1 | — |
| magma_cube (base) | elemental | 1 | 110 | —/+1/−1 | 11 | +0 | 1 | fire |
| magma_cube__size_1 / _2 / _4 | elemental | 1/8 / 1/4 / 1 | 25 / 50 / 110 | −4/+0/−1, —/+1/−1, —/+1/−1 | 10/11/11 | +0 | 1 | fire |
| shulker | aberration | 2 | 5 | —/+1/−1 | 11 | +0 | 1 | — |
| warden | aberration | 12 | 40 | —/+3/+2 | 13 | +0 | 1 | — |
| wither | undead | 15 | 110, fly 110 | —/+3/+2 | 13 | +2 | 3 | fire, poison, poisoned |
| ender_dragon | dragon | 20 | 5, fly OPEN | —/+3/+2 | 13 | +2 | 1 | — |

## Remaining questions for the user (each is stored as written or null until answered)

**Speed**
1. **Fly speeds the rule can't compute.** Phantom, ghast and ender dragon set their velocity directly and have no
   FLYING_SPEED, and the table gives no fly speed. Their `fly` traits say "OPEN". Pick a speed for each (for scale:
   a phantom's dive approaches 1.8 blocks/tick, `Phantom.java` L432). These mobs, plus the vex and shulker, only have the
   default MOVEMENT_SPEED 0.7 (`Attributes.java` L116), and their move controls never read it, so their land speed is 5.
   The Blaze rises toward targets above it (`Blaze.java` L128) but has no `fly` trait (the table gives none). Should it get one?
1a. **Wither land speed:** the literal rule gives 110 ft (MOVEMENT_SPEED 0.6, used when it touches the ground,
   `FlyingMoveControl.java` L35-36), not the 5 ft "slow land speed" for fly-only mobs (answer 1). Which one?
1b. **Which vanilla state counts for speed?** The files use the chasing state: enderman 60 (25 calm), zombified piglin 25
   (15 calm), ravager 35 (25 calm). Skeletons use the bow goal (20; melee 25), the evoker its walk-away speed (25; sprint 75),
   and the breeze its slide (45; it also long-jumps). Slimes and magma cubes hop with a delay, magma cubes 4× slower
   (`MagmaCube.java` L59-60), but the rule gives 25/50/110. The shulker (never walks) gets the 5 ft minimum. Do you want
   any of these changed?
1c. **Base `slime.json` / `magma_cube.json`:** which size does the base file stand for, e.g. a summoned size-3 or size-8
   slime? For now it holds the table row with the size-4 speed (110 ft).

**Mental stats (lead CR rule)**
2. The rule doesn't state INT for types other than humanoid/fiend/fey, CHA for CR 3–9, or INT for CR 10+. These are null:
   - INT for every undead, beast, monstrosity, ooze, elemental, aberration and dragon from CR 1/4 up.
   - CHA for the evoker, illusioner, ravager, enderman, piglin brute and ghast.

   Proposal: INT −2 for beast, ooze, undead and monstrosity, INT 0 for the rest; CHA −1 for CR 3–9 (carried over from the band below).

**Durations: the table says one thing, vanilla another** (kept as the table says)
3. - Cave spider: poisoned for 1 minute = 10 rounds. Vanilla: 2 rounds on Normal, 3 on Hard, none on Easy (`CaveSpider.java` L33-40).
   - Stray: −10 ft for 1 turn. Vanilla Slowness: 5 rounds (`Stray.java` L62).
   - Illusioner: Blinded 1 turn. Vanilla blindness spell: 4 rounds (`Illusioner.java` L240).
   - Shulker: Levitate 1 turn. Vanilla: 2 rounds (`ShulkerBullet.java` L300).

   Which wins? Also open: the husk's Exhaustion has no duration or removal rule, and vanilla Hunger depends on difficulty
   (`Husk.java` L58-60). The Wither skull drain depends on difficulty too: 2 rounds on Normal, 7 on Hard (`WitherSkull.java` L80-90).

**Saves and attacks**
4. **"Half on success" written in the table** vs answer 9 (no damage on success). Creeper Detonate, Witch Harming and the
   Spider Bite's +2d6 poison (CON 11 half) are kept as "half". Should they stay that way?
5. **Blaze / Wither with 3 attacks per action:** does that apply to the melee (Fiery Touch, Body Slam) as well, or is it
   one melee attack per action? This is a `multiattack_rule` trait for now.
6. **"+N" = ability modifier, but which one?** Blaze +2 is encoded as DEX and Wither +5 as STR (CON matches both too).
   Confirm. The Shulker's 1d6+**2** matches only CON, which is not an attack ability in the contract, so it stays `"1d6+2"`
   with ability null (to-hit = PB only). Which ability should the Shulker use?
7. **Ranges missing:** Spider Web, Breeze Wind Charge, Blaze Fire Volley, Shulker Dart, Wither Skull (`range_ft` null).
8. **Dragon Bite / Claw damage type:** piercing or slashing (`damage_type` null)?
9. **Amounts missing:** wither skeleton max-HP reduction, Wither skull max-HP drain, and the dragon's lingering cloud
   damage. Duration of the cloud: the file uses the perched breath cloud, 200 ticks = 2 rounds
   (`DragonSittingFlamingPhase.java` L83). The dragon fireball's cloud lasts 600 ticks = 5 rounds (`DragonFireball.java` L46).
10. **Rider DCs not given** (`rider_save.dc` null): Spider Web (on a hit the target is Restrained; is the escape DC 12 STR
    also an on-hit save?), Breeze Wind Charge knockback, Wither Skull max-HP drain (save ability null too). Do these get a
    save, and at what DC? The Stray Frost Aura (+1d4 cold, −10 ft) has no save in the table and stays text.
11. **Save-attack effects** (Witch Poison/Slowness/Weakness, Dragon Wing Attack prone, breath cloud) are text in `extra`,
    not `rider_save`, because the contract defines `rider_save` for hits only. Should save attacks get a structured effect field too?

**Slime / magma cube**
12. Confirm the CR per size (worker proposal above). Should the table attack scale with size? The table attack is used
    as written for every size (vanilla damage = size for slimes, size + 2 for magma cubes). The tiny slime is "0" damage
    with ability null. INT/WIS/CHA and passive Perception follow the proposed CR. For example, `slime__size_2` (CR 1/8)
    gets INT −4 / WIS 0, while size 4 (CR 1/2) gets INT null / WIS +1.

**Witch**
16. "One potion per turn" (answer 21) is applied to the thrown potions only. Does it mean one throw OR one drink per turn,
    or one throw (Action) plus one Brewed Draught (Bonus Action)?
13. Split count: the table says two, vanilla spawns 2–4 (`Slime.java` L210).

**Immunities**
14. Vanilla also makes the ghast, vex, shulker, warden and ender dragon fire-immune (`EntityType.java` L384, L703, L591,
    L727, L321). Answer 26 only covered undead, so these were not added. Should they be?

**Reminder**
15. Legendary action options for the Warden, Wither and Ender Dragon are still empty (answer 22: decided later).
