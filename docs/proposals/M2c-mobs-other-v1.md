# M2c proposal: v1.1 stat blocks for the remaining mobs (Table 4, decision-line mobs, variants)

Status: **round-3 answers applied (2026-12-16); remaining questions below.**

Files: `src/main/resources/data/ewbattlemap/ewbattlemap/stat_block/`, 57 files: the 48 base files (everything except the
Table 1 hostiles, zombie_villager and slime/magma variants) and 9 variants: `rabbit__killer`, `goat__screaming`,
`panda__normal`, `panda__lazy`, `panda__worried`, `panda__playful`, `panda__brown`, `panda__weak`, `panda__aggressive`.

Sources: `docs/design-input/mob-tables-2026-12-16.md` (Table 4, Decisions, round 2 and round 3 answers, both lead rule
sections) and `docs/data-format.md`. Vanilla citations are under `build/mcsrc/net/minecraft/world/entity/` unless the
path says otherwise. Every file's `notes` repeats its own citations.

## Decided (applied to the files)

**Shape.** The key order is the contract's, with `"speed_by_held": null` right after `speed_ft` in every file (lead
update, 2026-12-16). `rider_save` is the last key of each attack. Checked by a throwaway validator (scratchpad, not
shipped): same top-level and attack keys as the contract, `entity` registered in `EntityType.java`, file name =
`<entity>__<variant>`, `speed_ft` ≥ 5 and a multiple of 5, PB not null, initiative = DEX, passive Perception = 10 + WIS,
INT per the revised lead rule, no `damage_type` null, no "speed open" traits, `json.dumps(indent=2)` formatting.

**All mobs.** `initiative_bonus` = DEX mod; no save/skill proficiencies; passive Perception = 10 + WIS; INT/WIS/CHA by
the revised lead rule (stale "INT null (question)" note text replaced).

**Land speed (round-3 answer 1): chase/attack goal for every mob with a vanilla attack goal.** Formula unchanged:
`300 × (attr × modifier × control)²`, nearest 5, min 5.

| mob | attr (line) | attack goal modifier (line) | raw | speed_ft | was |
|---|---|---|---|---|---|
| iron_golem | 0.25 (IronGolem:92) | MeleeAttackGoal 1.0 (IronGolem:66) | 18.75 | **20** | 5 |
| snow_golem | 0.2 (SnowGolem:59) | RangedAttackGoal 1.25 (SnowGolem:51) | 18.75 | **20** | 10 |
| polar_bear | 0.25 (PolarBear:104) | 1.25 (PolarBear:306) | 29.30 | **30** | 20 |
| wolf | 0.3 (Wolf:161) | 1.0 (Wolf:126) | 27.0 | 25 | 25 |
| fox | 0.3 (Fox:293) | FoxMeleeAttackGoal 1.2 (Fox:168) | 38.88 | **40** | 25 |
| llama, trader_llama | 0.175 (AbstractChestedHorse:50) | RangedAttackGoal 1.25 (Llama:122) | 14.36 | **15** | 5 |
| panda + 6 gene variants | 0.15 (Panda:292) | PandaAttackGoal 1.2 (Panda:275) | 9.72 | **10** | 5 |
| panda__lazy | 0.07 (Panda:628-629) | 1.2 (Panda:275) | 2.12 | 5 | — |
| hoglin, zoglin | 0.3 | chase 1.0 (HoglinAi:96, Zoglin:124) | 27.0 | 25 | 25 |
| rabbit__killer | 0.3 (Rabbit:269) | 1.4 (Rabbit:357) | 52.92 | 55 | 55 |
| frog | 1.0 (Frog:289) | ShootTongue walk 2.0 (ShootTongue:76) × land control 0.1 (Frog:112) | 12.0 | **10** | 5 |
| axolotl | 1.0 (Axolotl:303) | chase on land 0.15 (AxolotlAi:157-158) × control 0.5 (Axolotl:542) | 1.69 | 5 | 5 |
| dolphin | 1.2 (Dolphin:164) | MeleeAttackGoal 1.2 (Dolphin:156) × control 0.1 (Dolphin:73) | 6.22 | 5 | 5 |
| guardian | — | round-3 answer 4 | — | **5** | 10 |

No vanilla attack goal, stroll speed kept: giant (no goals at all), horse family incl. skeleton/zombie horse, camel,
armadillo, sniffer, chicken, cow/mooshroom/pig/sheep, rabbit, strider, allay, bat, parrot, fish, squids, turtle,
tadpole, villager, wandering trader. Kept and asked: goat, cat/ocelot, bee (questions 1-3).

**Fly/swim (lead rule for round 3: ft = 30 × blocks per second ÷ 4.317).** Blocks per second = steady state of the
mob's `travel()`: per-tick acceleration (`moveRelative` scale × input, input = zza × 0.98, LivingEntity:2806-2807,
clamped to length 1, Entity:1402-1407) ÷ (1 − drag 0.9) × 20. Printed values stay: bee 30, bat 20, allay 30, parrot 25,
dolphin 60, guardian 40.

| mob | move control / travel (lines) | b/s | trait | was |
|---|---|---|---|---|
| cod, salmon, tropical_fish, pufferfish | FishMoveControl speed 0.7 × 1.0 (AbstractFish:182-183, :207; default attr Attributes:116); travel 0.01 × 0.686, drag 0.9 (AbstractFish:104-108) | 1.37 | Swim 10 | open |
| squid, glow_squid | velocity set directly: horizontal 0.2 b/t × pulsed speed (Squid:303-306, :118-135), stroke-cycle average ≈ 0.38 | 1.5 (peak 4) | Swim 10 | open |
| turtle | speed 0.25 (Turtle:206, :586-587); travel 0.1 × 0.245, drag 0.9 (Turtle:317-321); near home | 4.9 | Swim 35 | open |
| tadpole | SmoothSwimming zza 0.5 (TadpoleAi:67; SmoothSwimmingMoveControl:43-55); AbstractFish travel 0.01 × 0.49 | 0.98 | Swim 5 | open |
| axolotl | chase in water 0.6 (AxolotlAi:157-158) → speed 0.06, zza 0.6 (Axolotl:542); travel getSpeed() × 0.588 (Axolotl:476-480) | 7.06 | Swim 50 | open |
| frog | ShootTongue 2.0 → speed 0.04, input clamped to 1 (Frog:112, :335-339) | 8.0 | Swim 55 | open |
| elder_guardian | GuardianMoveControl speed 0.3 (ElderGuardian:35, Guardian:476-478); travel 0.1 × 0.294 (Guardian:349-353) | 5.88 | Swim 40 | 25 |

Dry run (required before applying): cod 10, squid 10, turtle 35; none absurd (> 120 or 0), so the rule was applied.
Squid's flee goal (Squid:224-282) is not used: its vector is not normalized and grows with distance.

**Damage types (round-3 answer 5).** Llama/trader llama Spit bludgeoning; panda Bite / Slam bludgeoning (all 8 panda
files); cow/mooshroom/pig/sheep Hoof / Slam / Bite bludgeoning. `extra` cleared.

**Llama spit range (lead range rule).** Replaces the table's printed 30 ft (answer 5: "range from vanilla").
RangedAttackGoal attack radius 20 blocks (Llama:122) → 100 ft; the goal never
fires beyond it (RangedAttackGoal:80), treated as a hard limit → `{"normal": 100, "long": 100}` (question 6).

**Bee (answers 8, 10, 12, 17).** Sting: no extra poison damage (`extra` null); `rider_save` CON DC 12 (8 + PB 2 + DEX 2,
the Sting's ability), Poisoned 2 rounds (vanilla 10 s on Normal, Bee:229-236). `barbed_stinger`: after its first Sting
it never stings again and dies at a random time within 5 rounds (distribution left to the engine).

**Villager, wandering trader (answer 16).** PB +2. Trader `invisibility_potion`: Action, at most one use per turn,
30 rounds (vanilla 3600 ticks, Potions:23).

**Mount (answer 18).** Removed from zombie_horse; kept on skeleton_horse (and on horse/donkey/mule, their own row).

**Elder guardian (answer 20).** Mining Fatigue aura: players only. Swim 40 by the rule (was 25). The same method gives
the guardian ~70 ft, but its printed 40 stays, so both swim 40 though vanilla makes the elder slower (question 16).

**Dolphin Hold Breath (answer 12, "vanilla durations everywhere").** Table "1 hour" → 20 rounds (moistness 2400 ticks,
refilled in water or rain, Dolphin:68, :231-236), then dry-out damage (vanilla 1 per tick; per-turn amount question 17).

**Guardian (answer 4).** Land 5 ft; `water_independence` text now says 5 ft.

**Killer rabbit (answers 9, 19).** "+2" is an ability modifier: **STR +2** (was −4), Bite `"1d6"` + STR. STR because the
vanilla difference is a +5 ATTACK_DAMAGE modifier (Rabbit:78-79, :361-362), a strength change; DEX stays +3, so
initiative and AC are unchanged. AC kept at 12 (question 4). Other values = rabbit (lead rule 19).

**Panda genes (answer 19, from vanilla).** All genes retaliate when hurt (PandaHurtByTargetGoal Panda:288,
PandaAttackGoal :275).
- New trait `retaliates_once` on every non-aggressive file (base, normal, lazy, worried, playful, brown, weak): it stops
  after one hit until hurt again (didBite, Panda:330-333, :887-890).
- `panda__aggressive`: keeps attacking (no didBite) and joins when another panda nearby is hurt (alertOther, Panda:896-900).
  The table's "+1d4 damage" has no vanilla basis; kept as written (question 7).
- `panda__playful`: rolls often (1/60 vs 1/500, Panda:1041-1056) and can't act while rolling (Panda:721-722); the attack
  goal outranks rolling (Panda:275 vs :285). Encoded: when not retaliating it rolls instead of acting; attacks unchanged.
- `panda__lazy` (new): MOVEMENT_SPEED 0.07 (Panda:628-629) → 5 ft; sits/lies more, no other combat change.
- `panda__worried` (new): when not retaliating it keeps away from players within 40 ft and monsters within 20 ft
  (PandaAvoidGoal Panda:277-278, :823); in a thunderstorm it cowers and takes no actions (Panda:346-351, :399-400, :721-722).
- `panda__brown`, `panda__normal` (new): no vanilla difference, identical to the base panda.
- `panda__weak`: unchanged (10 HP), plus `retaliates_once`.

**Screaming goat (answer 19).** Vanilla difference: ram cooldown 100-300 ticks (1-3 rounds) instead of 600-6000
(5-50 rounds) (GoatAi:50-51, :146, :157). Same knockback (2.5, GoatAi:56) and damage; louder sounds only. The trait
says so; whether ram cooldowns apply in combat at all is question 5.

**No damage on a successful save (answer 6).** Guardian and elder guardian lasers already say so; no "half" text in
these files.

## Questions for the user / lead

**Deviations from the lead brief (kept as is, need a call).** Bee and goat were named for chase speed, and the killer
rabbit for "AC per vanilla difference", but vanilla gives no single value: bee chase 1.4 is in flight (land formula 55 ft,
above its Fly 30); goat prepare-to-ram 20 ft vs ram charge 110 ft; killer rabbit armor 8 with no armor→AC rule.
Round-3 answer 3 ("chasing state counts") supports chase values in general but does not pick among these.

1. **Goat speed.** Vanilla goats have no chase goal. Prepare-to-ram is 1.25 (20 ft), the ram charge itself 3.0 (110 ft)
   (GoatAi:45, :54). Kept at the 10 ft stroll speed. Which is its "attack speed"?
2. **Cat / ocelot speed.** OcelotAttackGoal changes speed with distance: 0.8 beyond 15 blocks (15 ft), 0.6 within 15
   (10 ft), 1.33 within 4 (50 ft) (OcelotAttackGoal:53-58). Kept at 15 ft.
3. **Bee land speed.** Its chase (1.4, Bee:162) is in flight and Fly 30 stays. The formula on MOVEMENT_SPEED gives 55 ft,
   more than its fly speed. Kept at 5 ft (fly-only floor).
4. **Killer rabbit AC.** Vanilla gives it armor 8 (Rabbit:80, :355); no rule converts armor points to AC. Kept at 12.
5. **Goat ram cooldown.** Should vanilla ram cooldowns (goat 5-50 rounds, screaming goat 1-3) apply in combat? Without
   them the two goats are identical in combat.
6. **Llama spit long range.** 100/100 ft treats the goal radius as a hard limit; the spit itself has no range limit
   (LlamaSpit:42-58). Or 100/200?
7. **Aggressive panda "+1d4".** Vanilla damage is the same for every gene (Panda:292). Keep the table's +1d4 (and which
   damage type), or drop it?
8. **Bee save DC.** 12 uses the Sting's ability (DEX). With CON it would be 10. Which ability?
9. **Bee Poisoned duration by difficulty.** 2 rounds = Normal (10 s). Hard is 18 s (3 rounds), Easy none. Use the world
   difficulty, or always Normal?
10. **Squid swim.** 10 ft is the stroke-cycle average; the peak is 30 ft. OK?
11. **Turtle swim.** 35 ft near its home; more than 16 blocks from home vanilla slows it to ~15 ft (Turtle:559-560). OK?
12. **Frog and axolotl swim use the chase speed** (55 and 50 ft; cruising 15 and 35), per answers 1 and 3. Frogs only
    ever attack slimes and magma cubes (Frog.canEat). OK, or cruising?
13. **`retaliates_once`** is a new trait on non-aggressive pandas, needed so the aggressive gene differs. OK?
14. **Panda variant picking.** `panda__normal` duplicates the base file. Which does the engine pick for a normal panda?
15. Elder guardian legendary action options: decided later (late milestone). Reminder for the lead.
16. **Elder guardian vs guardian swim.** Both 40 ft (guardian printed, elder by rule). Raise the guardian to its rule
    value (~70 ft) or keep?
17. **Dolphin dry-out damage per turn.** Vanilla deals 1 per tick after 2400 dry ticks (Dolphin:236). Per-turn amount?

**Still open from earlier rounds (not answered in round 3)**
18. Strider speed: 10 ft (base) or 5 ft (suffocating outside lava, Strider:76-77)?
19. Land move-control factors (frog ×0.1, axolotl ×0.5, dolphin ×0.1, turtle halving on land): applied, not confirmed.
20. Text-only world-behaviour traits (Snow Trail, Herd Caravan, Hold Breath, Fungus Repulsion, Relentless Aggression,
    Ancient Scent, Biome Variants, Schooling, egg laying, Two-Rider Mount, Mooshroom/Sheep traits, Slow Fall, Leaper,
    Feline Repulsion, Item Carrier/Fetcher, Lava Walker, Mimicry, Bamboo Affinity, Hive Swarm, Dolphin's Grace, Siege
    Monster, Immutable Form / Magic Resistance): any combat effect?
21. Pufferfish Inflate Reaction: "poison/knockback" has no numbers. Vanilla touch: damage 1 + puff state (max 3), Poison
    60 × puff state ticks (max 120 = 1 round) (Pufferfish:144-147, :158-163). Apply under answer 11 (missing amounts)? Pufferfish sting `rider_save` on a melee attack: OK?
22. `attacks_per_action: 0` for villager and wandering trader: OK?
23. `rabbit__killer` trait `hostile` ("attacks players and wolves on sight", Rabbit:359-360): keep?
