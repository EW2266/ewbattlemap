# M2c proposal v1.2: hostile and boss mob stat blocks (Table 1), round 3 applied

Status: **round-3 answers applied (2026-12-16); remaining questions at the end need the user.**
Sources: `docs/design-input/mob-tables-2026-12-16.md` (Table 1, Decisions, Round 2 and Round 3 answers, Lead rules) and
`docs/data-format.md` (v1 + v1.1 + `speed_by_held`). Files: `src/main/resources/data/ewbattlemap/ewbattlemap/stat_block/`, 40 files:
the 34 Table 1 entities (silverfish and endermite split, `zombie_villager` = zombie) plus 6 size variants
(`slime__size_1/2/4`, `magma_cube__size_1/2/4`). Vanilla code is cited as `build/mcsrc/net/minecraft/world/entity/...`
with line numbers, in each file's `notes` and trait text. The round-2 section below is history; where it differs,
"Round 3 applied" wins.

## Round 3 applied (2026-12-16)

- **`speed_by_held`** (user decision) right after `speed_ft` in all 40 files: skeleton, stray, bogged and wither skeleton
  `{"ranged": 20, "melee": 25}` (RangedBowAttackGoal 1.0 / MeleeAttackGoal 1.2, `AbstractSkeleton.java` L49-50; goal picked
  by the held item, `reassessWeaponGoal` L156-171, bow check L208; the wither skeleton inherits it). `speed_ft` = spawn
  equipment: bow 20 (L131), wither skeleton stone sword 25 (`WitherSkeleton.java` L71). Everyone else `null`.
- **Chase speeds** (answer 1/3): already in the files (enderman 60, zombified piglin 25, ravager 35). Base slime /
  magma cube = size 4 (110 ft).
- **Wither** (answer 4): `speed_ft` 5, fly-only; the `fly` trait keeps 110 ft (see Q1).
- **Fly speeds** (answer 2, lead fly rule, ft = 30 × blocks/s ÷ 4.317; tick-simulated: control, move, drag):

  | mob | vanilla movement | blocks/s | ft | applied |
  |---|---|---|---|---|
  | ghast | +0.1 b/tick impulse every 2-6 ticks (`Ghast.java` L210-216), drag 0.91 (`FlyingMob.java` travel) | 5.6 | 38.6 | **fly 40** |
  | ender_dragon | +0.06 b/tick forward (`EnderDragon.java` L299), drag 0.8-0.95 (L307-308); `getFlySpeed` only clamps the climb (L274-277) | 24 | 166.8 | **fly 165** |
  | phantom | velocity lerps 0.2/tick to `speed` (`Phantom.java` L444), drag 0.91; `speed` 1.8 cap after ~9 s straight (L432), 0.2 while turning (L434) | 26.5 / 2.9 | 184 / 20 | OPEN (Q1) |
  | blaze | no fly control; rises only toward a higher target (`Blaze.java` L126-128), slow fall (L85-86), generic air accel 0.02 (`LivingEntity.java` L2429-2433) | ~1 horizontal, ~0.6 up | ~5-7 | no trait (Q1) |
  | wither | `aiStep` chase toward target (`WitherBoss.java` L159-178) | ~9.4-9.8 | 65-70 | keeps 110 (Q1) |

- **Dragon Bite / Claw** slashing (answer 5).
- **No damage on a successful save** (answer 6): Creeper Detonate, Witch Harming, Spider Bite +2d6 poison.
- **Ranges** (answer 7; all vanilla hard limits, so long = normal): Breeze Wind Charge 80/80 (`breeze/Shoot.java`
  L109-111, < 16 blocks), Blaze Fire Volley 240/240 (FOLLOW_RANGE 48, `Blaze.java` L54, L212), Shulker Dart 100/100
  (`Shulker.java` L624, < 20 blocks), Wither Skull 100/100 (RangedAttackGoal radius 20, `WitherBoss.java` L101).
- **DCs** (answer 8): Wither Skull drain DC 18 = 8 + PB 5 + STR 5 (save ability still open, Q3).
- **Blaze / Wither melee once per action** (answer 9): `multiattack_rule` traits updated; `attacks_per_action` stays 3
  (the volley / skulls).
- **Amounts** (answer 11): wither skeleton max HP −5 for 2 rounds (Wither I, 200 ticks, 1 HP / 40 ticks,
  `WitherSkeleton.java` L93, `effect/WitherMobEffect.java` L12, L18); Wither Skull drain 10 HP for 2 rounds (Wither II,
  200 ticks on Normal, 1 HP / 20 ticks, `projectile/WitherSkull.java` L82-90); dragon breath cloud 3 HP per hit every
  20 ticks = 18 per round, 25-ft radius, 2 rounds (`AreaEffectCloud.java` L45, L232-238, `HealOrHarmMobEffect.java` L32,
  `DragonSittingFlamingPhase.java` L82-83).
- **Durations, vanilla Normal** (answer 12): cave spider Poisoned 2 rounds (140 ticks, `CaveSpider.java` L33-40), stray
  −10 ft 5 rounds (600, `Stray.java` L62), illusioner Blinded 4 rounds (400, `Illusioner.java` L240), shulker Levitation
  2 rounds (200, `ShulkerBullet.java` L300); bogged stays 1 round (100 ticks, `Bogged.java` L117).
- **Witch** (answer 13): one potion per turn in total, thrown (Action) or drunk (Bonus Action, only if it threw none).
- **Slime / magma cube** (answer 14): CR per size confirmed; split into 2-4 (`Slime.java` L209-210). Damage scaling: Q5.
- **Fire immunity** (answer 15): ghast, vex, shulker, warden, ender dragon (`EntityType.java` L384, L703, L591, L727, L321).
- Stale "INT ... (null, open)" clauses removed from notes (INT/WIS/CHA are filled by the revised lead rule).

## Round 2 decisions (history; applied to the files)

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
| skeleton, stray, bogged | 0.25 (AbstractSkeleton.java L84) | RangedBowAttackGoal 1.0 (L49) | 18.75 | 20; speed_by_held ranged 20 / melee 25 |
| wither_skeleton | 0.25 | MeleeAttackGoal 1.2 (L50; stone sword, WitherSkeleton.java L71) | 27.0 | 25; speed_by_held ranged 20 / melee 25 |
| phantom | n/a (PhantomMoveControl, Phantom.java L401-447) | — | — | 5, fly OPEN (Q1) |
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
| ghast | n/a (GhastMoveControl, Ghast.java L198-233) | — | — | 5, fly 40 (round 3) |
| shulker | n/a (never walks; Shulker.java L141-142) | — | — | 5 |
| warden | 0.3 (Warden.java L184) | SetWalkTargetFromAttackTarget 1.2 (WardenAi L185) | 38.9 | 40 |
| wither | 0.6 / FLYING 0.6 (WitherBoss.java L537-538) | RangedAttackGoal 1.0 (L101) | 108 | 5 (fly-only, round 3), fly 110 (Q1) |
| ender_dragon | n/a (no speed attribute, EnderDragon.java L128-129) | — | — | 5, fly 165 (round 3) |

## Summary of the files (generated from the files)

| file | type | CR | speed | INT/WIS/CHA | PP | init | att/action | immunities (+conditions) |
|---|---|---|---|---|---|---|---|---|
| zombie | undead | 1/4 | 15 | −4/+1/−1 | 11 | −2 | 1 | poison, poisoned |
| zombie_villager | undead | 1/4 | 15 | −4/+1/−1 | 11 | −2 | 1 | poison, poisoned |
| husk | undead | 1/2 | 15 | −4/+1/−1 | 11 | −2 | 1 | poison, poisoned |
| drowned | undead | 1/2 | 15, swim 15 | −4/+1/−1 | 11 | −2 | 1 | poison, poisoned |
| skeleton | undead | 1/4 | 20 (bow 20 / melee 25) | −4/+1/−1 | 11 | +3 | 1 | poison, exhaustion, poisoned |
| stray | undead | 1/2 | 20 (bow 20 / melee 25) | −4/+1/−1 | 11 | +3 | 1 | cold, poison, poisoned |
| bogged | undead | 1/2 | 20 (bow 20 / melee 25) | −4/+1/−1 | 11 | +3 | 1 | poison, poisoned |
| phantom | undead | 1 | 5, fly OPEN | −4/+1/−1 | 11 | +3 | 1 | poison, poisoned |
| creeper | monstrosity | 1 | 20 | −2/+1/−1 | 11 | +2 | 1 | — |
| spider | beast | 1 | 25 | −4/+1/−3 | 11 | +3 | 1 | — |
| cave_spider | beast | 1/2 | 25 | −4/+1/−3 | 11 | +3 | 1 | — |
| silverfish | monstrosity | 1/8 | 20 | −2/+0/−1 | 10 | +2 | 1 | — |
| endermite | aberration | 1/8 | 20 | +0/+0/−1 | 10 | +2 | 1 | — |
| slime | ooze | 1/2 | 110 | −4/+1/−1 | 11 | −2 | 1 | — |
| slime__size_1 | ooze | 0 | 25 | −4/+0/−1 | 10 | −2 | 1 | — |
| slime__size_2 | ooze | 1/8 | 50 | −4/+0/−1 | 10 | −2 | 1 | — |
| slime__size_4 | ooze | 1/2 | 110 | −4/+1/−1 | 11 | −2 | 1 | — |
| vex | fey | 1/4 | 5, fly 30 | +0/+1/−1 | 11 | +3 | 1 | fire |
| pillager | humanoid | 1/2 | 35 | +0/+1/−1 | 11 | +2 | 1 | — |
| vindicator | humanoid | 2 | 35 | +0/+1/−1 | 11 | +1 | 1 | — |
| evoker | humanoid | 4 | 25 | +1/+2/+0 | 12 | +2 | 1 | — |
| illusioner | humanoid | 3 | 20 | +1/+2/+0 | 12 | +2 | 1 | — |
| witch | humanoid | 2 | 20 | +0/+1/−1 | 11 | +2 | 1 | — |
| ravager | monstrosity | 4 | 35 | −2/+2/+0 | 12 | +0 | 1 | — |
| breeze | elemental | 2 | 45 | −2/+1/−1 | 11 | +3 | 1 | — |
| enderman | aberration | 3 | 60 | +1/+2/+0 | 12 | +3 | 2 | — |
| blaze | elemental | 2 | 15 | −2/+1/−1 | 11 | +2 | 3 | fire |
| piglin | humanoid | 1/2 | 35 | +0/+1/−1 | 11 | +1 | 1 | — |
| piglin_brute | humanoid | 3 | 35 | +1/+2/+0 | 12 | +1 | 1 | — |
| zombified_piglin | undead | 1 | 25 | −4/+1/−1 | 11 | +1 | 1 | fire, poison, poisoned |
| wither_skeleton | undead | 2 | 25 (bow 20 / melee 25) | −4/+1/−1 | 11 | +1 | 1 | fire, necrotic, poison, poisoned |
| ghast | fiend | 3 | 5, fly 40 | +1/+2/+0 | 12 | +1 | 1 | fire |
| magma_cube | elemental | 1 | 110 | −2/+1/−1 | 11 | +0 | 1 | fire |
| magma_cube__size_1 | elemental | 1/8 | 25 | −2/+0/−1 | 10 | +0 | 1 | fire |
| magma_cube__size_2 | elemental | 1/4 | 50 | −2/+1/−1 | 11 | +0 | 1 | fire |
| magma_cube__size_4 | elemental | 1 | 110 | −2/+1/−1 | 11 | +0 | 1 | fire |
| shulker | aberration | 2 | 5 | +0/+1/−1 | 11 | +0 | 1 | fire |
| warden | aberration | 12 | 40 | +1/+3/+2 | 13 | +0 | 1 | fire |
| wither | undead | 15 | 5, fly 110 | −4/+3/+2 | 13 | +2 | 3 | fire, poison, poisoned |
| ender_dragon | dragon | 20 | 5, fly 165 | +1/+3/+2 | 13 | +2 | 1 | fire |

## Remaining questions for the user (stored as written or null until answered)

1. **Fly speeds the rule can't settle.**
   - Phantom: about 185 ft at full cruise (needs ~9 s of straight flight) vs about 20 ft while turning. Which, or a
     value in between? (`fly` trait still says OPEN.)
   - Blaze: it has no flight control, it only drifts up toward a higher target and falls slowly. Rule result about 5 ft.
     Give it `fly 5 ft (hover)`, or no fly trait?
   - Wither: the `fly` trait is 110 ft (round-2 attribute rule). The round-3 rule on its real chase movement gives about
     65 ft (70 when out of range). Switch to 65?
2. **Skeleton family melee vs bow** was answered with `speed_by_held`. No further question.
3. **Rider saves still incomplete:**
   - Wither Skull drain: save ability? (DC 18 is set.) Proposal: CON, like the wither skeleton.
   - Breeze Wind Charge knockback: save ability, and DC "8 + PB + ability mod" when the attack has no ability
     (DC 10 with mod 0, or 13 with DEX +3?).
   - Spider Web: no vanilla web attack exists, so there is no vanilla range. Range? Is the restraint an on-hit STR save,
     and at DC 12 (the table's escape DC, which also equals 8 + PB 2 + STR 2)?
4. **Shulker "+2" = CON** (answer 9), but the contract's attack `ability` allows only `str` / `dex` / null. Should the
   contract allow `con` for attacks? Until then the dart stays `1d6+2` with ability null.
5. **Slime / magma cube damage scaling:** vanilla is flat (slime damage = size: 0 / 2 / 4; magma = size + 2: 3 / 4 / 6,
   `Slime.java` L94, `MagmaCube.java` L104-105). How do the table dice (size 4: `1d6 + STR` + `1d4` acid / `1d6` fire)
   scale? Proposal: size 2 slime `1d3 + STR` + `1d2` acid (half); magma size 2 `1d4 + STR` + `1d4` fire and size 1
   `1d3 + STR` + `1d3` fire (2/3 and 1/2). Currently every size uses the table dice (tiny slime 0).
6. **Husk Hunger duration:** vanilla is 140 ticks × regional ("effective") difficulty, which varies by place and time
   even on Normal (`Husk.java` L58-60), so there is no single Normal value. Pick one (e.g. ×2 = 280 ticks = 3 rounds),
   and how is the Exhaustion level removed?
7. **Dragon breath cloud:** 18 force per round in the cloud. Applied at the start of a creature's turn, or when it
   enters / ends its turn there?
8. **Wither Skull range:** 100 ft (main goal radius); the side heads fire at other targets up to 30 blocks (150 ft,
   `WitherBoss.java` L301). Keep 100/100?
9. **Save-attack effects as structured fields** (old Q11): Witch Poison/Slowness/Weakness, Dragon Wing prone, breath
   cloud are still text in `extra`.
10. **Blaze +2 = DEX, Wither +5 = STR** (old Q6, CON also matches): confirm.

**Reminder:** Legendary action options for the Warden, Wither and Ender Dragon: late milestone task (round 3).
