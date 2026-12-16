# M2c proposal: v1.1 stat blocks for the remaining mobs (Table 4, decision-line mobs, variants)

Status: **round-2 answers applied (2026-12-16); remaining questions below.**

Files: `src/main/resources/data/ewturnbase/ewturnbase/stat_block/`: the 48 base files (everything except the
Table 1 hostiles, zombie_villager and slime/magma variants), plus 5 new variant files: `rabbit__killer`,
`goat__screaming`, `panda__playful`, `panda__aggressive`, `panda__weak`.

Sources: `docs/design-input/mob-tables-2026-12-16.md` (Table 4, Decisions, "Round 2 answers", "Lead rules for
delegated answers") and `docs/data-format.md` (v1 + v1.1). Vanilla citations are under
`build/mcsrc/net/minecraft/world/entity/` unless the path says otherwise. Every file's `notes` repeats its own citations.

## Decided (applied to the files)

**Shape.** The key set and order match the Table 1 files: `variant` comes after `entity` (null in base files), and
`rider_save` is the last key of each attack (null unless set). The validator checks all 53 files: same top-level keys,
same per-attack keys, `entity` exists in `EntityType.java`, and the file name matches `variant`.

**All mobs.**
- `speed_ft` follows the lead speed rule (table below). It is never null or 0 and is at least 5.
- `initiative_bonus` = DEX mod.
- `saving_throw_proficiencies` is `[]` and `skills` is `{}`: no proficiencies, since the table names none.
- `passive_perception` = 10 + WIS.

**Mental stats.** INT/WIS/CHA follow the lead CR rule:

| CR | INT | WIS | CHA |
|---|---|---|---|
| 0–1/8 | −4 | 0 | −3 (beast) / −1 (other) |
| 1/4–2 | 0 for humanoid/fiend/fey, else **null** | +1 | −1 |
| 3–9 | 0 for humanoid/fiend/fey, else **null** | +2 | **null** |
| 10+ | 0 for humanoid/fiend/fey, else **null** | +3 | +2 |

Humanoids get INT 0 at any CR (villager, wandering trader). The Table 1 worker uses the same encoding.

**CR by health.** Sheep is CR 1/8. Cow, mooshroom and pig are CR 1/4.

**Damage types (answers 7, 29).**
- Snow golem Snowball: Cold. The melt damage in its trait is Cold only.
- Guardian and elder guardian lasers: Force.
- Still open, so `damage_type` is null and the original text stays in `extra`: llama/trader llama Spit, panda Bite / Slam
  (base file and all 3 variants), and the cow-row Hoof / Slam / Bite.

**Attacks.**
- Attacks with no ability keep `"ability": null`, which means to-hit = PB only (answer 4).
- "A / B" names stay as one attack each (answer 8).

**Lasers (answer 9).** Both stay `kind: save` with "no damage on success" in `extra`.
- Guardian: DEX DC 15, charges over 1 round.
- Elder guardian: DEX DC 17. Its laser charges faster: vanilla 60 ticks (`monster/ElderGuardian.java:39-40`) against 80
  (`monster/Guardian.java:114-115`).

**Pufferfish Inflate & Sting (answer 10).** It is a melee attack roll (ability null, 1d4 poison), then a
`rider_save` of CON DC 11, Poisoned for 1 round. Vanilla poison lasts 60 × puff-state ticks, at most 120
(`animal/Pufferfish.java:147, 163`). To confirm: question 28.

**Villager and wandering trader (answer 17).** `attacks: []`, `attacks_per_action: 0`, and the trait `flee` ("its only
combat action is to flee (Dash)"); `attacks_per_action` 0 is to confirm (question 29). The wandering trader also has `invisibility_potion`: invisible for 30 rounds (vanilla
`Potions.INVISIBILITY` 3600 ticks, `build/mcsrc/net/minecraft/world/item/alchemy/Potions.java:23`). Its action cost is
left open.

**Elder guardian (lead rule 23).**
- `mining_fatigue_aura`: 250 ft (50 blocks); Disadvantage on attack rolls; no speed penalty. It is applied every
  10 rounds and lasts 50 rounds (`monster/ElderGuardian.java:66-68`).
- Swim 25 ft by the speed rule.
- Land speed 5 ft (swim-only minimum).
- Legendary 1/1, with no `legendary_action_` options (answer 22).

**Bee.**
- Tag `["insect"]` (answer 31).
- Barbed Stinger: "After stinging, loses its Sting attack until resting/pollinating (applies in combat)".

**Frog.** Tongue Lash is melee with 10 ft reach (answer 30).

**Undead immunities (answer 26).**
- Skeleton horse and zombie horse: immune to poison and to the Poisoned condition. No sunlight trait. The Horse-row
  traits are unchanged.
- Zoglin: immune to fire and poison, and to the Poisoned condition. Fire comes from vanilla `fireImmune()`
  (`EntityType.java:765`).

**Variants (answer 24).**
- `rabbit__killer`: the Bite is "1d6 + 2" piercing, encoded as written (`damage "1d6+2"`, `ability` null). Speed comes
  from the chase goal, since the killer rabbit is hostile. Its other values are copied from the rabbit.
- `goat__screaming`: copied from the goat, with the Screaming trait text.
- `panda__playful`, `panda__aggressive`, `panda__weak`: copied from the panda, with the temperament trait replaced by
  the gene's own. The weak panda's vanilla max_health is 10 (`animal/Panda.java:624-625`).

**Kept from the table.** Where the table prints a fly or swim speed, the trait keeps the printed value:
- bee Fly 30
- bat Fly 20
- allay Fly 30
- parrot Fly 25
- dolphin Swim 60
- guardian Swim 40

The guardian's land speed uses the printed 10 ft. The rule's own values are in the fly/swim table below.

## Speed table (lead rule: ft = 30 × (attr × goal_mod × control)² / 0.1, nearest 5, min 5)

"Stroll" means the random-stroll goal, used because the mob is not hostile. Hostile mobs use the chase goal.
"Control" is the move control's own factor on `setSpeed`, where there is one.

| mob | MOVEMENT_SPEED (line) | goal modifier (line) | raw ft | speed_ft | alternative |
|---|---|---|---|---|---|
| iron_golem | 0.25 (IronGolem:92) | stroll 0.6 (IronGolem:69) | 6.75 | 5 | chase 1.0 (IronGolem:66) → 20 |
| snow_golem | 0.2 (SnowGolem:59) | stroll 1.0 (SnowGolem:52) | 12.0 | 10 | RangedAttackGoal 1.25 (:51) → 20 |
| wolf | 0.3 (Wolf:161) | stroll 1.0 (Wolf:129) | 27.0 | 25 | chase 1.0 (:126) → 25 |
| polar_bear | 0.25 (PolarBear:104) | stroll 1.0 (PolarBear:90) | 18.75 | 20 | chase 1.25 (:306) → 30 |
| panda (+3 variants) | 0.15 (Panda:292) | stroll 1.0 (Panda:287) | 6.75 | 5 | PandaAttackGoal 1.2 (:275) → 10 |
| bee | 0.3 (Bee:545) | BeeWanderGoal 1.0 (Bee:1284) | 27.0 | 5 (fly-only floor) | formula 25; chase 1.4 (:162) → 55 |
| dolphin | 1.2 (Dolphin:164) | swim 1.0 (Dolphin:152) × control 0.1 out of water (Dolphin:73) | 4.32 | 5 | |
| guardian | 0.5 (Guardian:89) | — | — | 10 (table) | rule: cannot walk → 5 |
| elder_guardian | 0.3 (ElderGuardian:35) | — | — | 5 (swim-only) | |
| hoglin | 0.3 (Hoglin:101) | chase 1.0 (HoglinAi:96) | 27.0 | 25 | |
| zoglin | 0.3 (Zoglin:162) | chase 1.0 (Zoglin:124) | 27.0 | 25 | |
| giant | 0.5 (Giant:16) | no goals: never walks | — | 5 | chase 1.0 → 75 |
| llama, trader_llama | 0.175 (AbstractChestedHorse:50) | stroll 0.7 (Llama:127) | 4.59 | 5 | RangedAttackGoal 1.25 (:122) → 15 |
| goat (+screaming) | 0.2 (Goat:120) | stroll 1.0 (GoatAi:103) | 12.0 | 10 | |
| camel | 0.09 (Camel:109) | stroll 2.0 (CamelAi:117) | 9.72 | 10 | |
| armadillo | 0.14 (Armadillo:78) | stroll 1.0 (ArmadilloAi:146) | 5.88 | 5 | |
| sniffer | 0.1 (Sniffer:83) | stroll 1.0 (SnifferAi:155) | 3.0 | 5 | |
| frog | 1.0 (Frog:289) | stroll 1.0 (FrogAi:108) × control 0.1 (Frog:112) | 3.0 | 5 | without control → 300 |
| tadpole | 1.0 (Tadpole:106) | swim only | — | 5 | |
| axolotl | 1.0 (Axolotl:303) | land stroll 0.15 (AxolotlAi:124) × control 0.5 (Axolotl:542) | 1.69 | 5 | without control → 6.75 → 5 |
| bat | none (Bat:98) | moves by direct velocity | — | 5 | fly 20 printed |
| squid, glow_squid | default 0.7, unused (Squid:50 sets direction directly) | — | — | 5 | |
| cod, salmon, tropical_fish, pufferfish | default 0.7 | FishSwimGoal 1.0 (AbstractFish:207) | — | 5 (swim-only) | |
| turtle | 0.25 (Turtle:206) | stroll 1.0 (Turtle:202); TurtleMoveControl halves on land (:566-567, :586-587) | ~2.1 | 5 | without control → 20 |
| horse | 0.225 base (AbstractHorse:447; random 0.1125–0.3375, Horse:51) | stroll 0.7 (AbstractHorse:167) | 7.44 | 5 | per-horse 5–15 |
| donkey, mule | 0.175 (AbstractChestedHorse:50) | stroll 0.7 (AbstractHorse:167) | 4.59 | 5 | |
| skeleton_horse, zombie_horse | 0.2 (SkeletonHorse:43 / ZombieHorse:37) | stroll 0.7 (AbstractHorse:167) | 5.88 | 5 | |
| cow, mooshroom | 0.2 (Cow:62) | stroll 1.0 (Cow:48) | 12.0 | 10 | |
| pig | 0.25 (Pig:72) | stroll 1.0 (Pig:66) | 18.75 | 20 | |
| sheep | 0.23 (Sheep:152) | stroll 1.0 (Sheep:123) | 15.87 | 15 | |
| chicken | 0.25 (Chicken:72) | stroll 1.0 (Chicken:61) | 18.75 | 20 | |
| rabbit | 0.3 (Rabbit:269) | stroll 0.6 (Rabbit:106) | 9.72 | 10 | |
| rabbit__killer | 0.3 (Rabbit:269) | chase 1.4 (Rabbit:357), hostile | 52.92 | 55 | stroll → 10 |
| cat, ocelot | 0.3 (Cat:242 / Ocelot:136) | stroll 0.8 (Cat:119 / Ocelot:104) | 17.28 | 15 | |
| fox | 0.3 (Fox:293) | stroll 1.0 (Fox:174) | 27.0 | 25 | |
| allay | 0.1 (Allay:151) | RandomStroll.fly 1.0 (AllayAi:87) | 3.0 | 5 | |
| strider | 0.175 (Strider:357) | stroll 1.0 (Strider:167) | 9.19 | 10 | out of lava ×0.66 (Strider:76-77) → 5 |
| parrot | 0.2 (Parrot:166) | ParrotWanderGoal 1.0 (Parrot:157) | 12.0 | 5 (fly-only floor) | formula 10 |
| villager | 0.5 (Villager:270) | VillageBoundRandomStroll 0.5 (VillagerGoalPackages:168 via Villager:250) | 18.75 | 20 | |
| wandering_trader | 0.7 default (Attributes:116) | stroll 0.35 (WanderingTrader:94) | 18.0 | 20 | |

### Fly / swim speeds (traits): converted vs printed

The conversion is the same formula. Where the move control scales `setSpeed` in water, the product setSpeed × zza
replaces (attr × mod)². "attr only" means the medium's own `moveRelative` scale was not modelled.

| mob | attribute (line) | modifier (line) | converted ft | table prints | in the file |
|---|---|---|---|---|---|
| bee fly | FLYING_SPEED 0.6 (Bee:544) | 1.0 (Bee:1284) | 110 (attr only) | Fly 30 | Fly 30 |
| parrot fly | FLYING_SPEED 0.4 (Parrot:165) | 1.0 (Parrot:157) | 50 (attr only) | Fly 25 | Fly 25 |
| allay fly | FLYING_SPEED 0.1 (Allay:150) | 1.0 (AllayAi:87) | 5 (attr only) | Fly 30 | Fly 30 |
| bat fly | none (direct velocity) | — | — | Fly 20 | Fly 20 |
| dolphin swim | 1.2 (Dolphin:164) | 1.0 (Dolphin:152), control 0.02 in water (Dolphin:73) | 300 × 0.024 × 1.2 = 8.6 → 10 (attr only: 430) | Swim 60 | Swim 60 |
| guardian swim | 0.5 (Guardian:89) | 1.0 (Guardian:74) | 75 (attr only) | Swim 40 | Swim 40 |
| elder_guardian swim | 0.3 (ElderGuardian:35) | 1.0 (Guardian:74) | 25 (attr only) | — | Swim 25 (lead rule 23) |
| frog swim | 1.0 (Frog:289) | 0.75 (FrogAi:138), control 0.02 (Frog:112) | 300 × 0.015 × 0.75 = 3.4 → 5 | — | Swim (speed open) |
| tadpole swim | 1.0 (Tadpole:106) | 0.5 (TadpoleAi:67), control 0.02 (Tadpole:65) | 300 × 0.01 × 0.5 = 1.5 → 5 | — | Swim (speed open) |
| axolotl swim | 1.0 (Axolotl:303) | 0.5 (AxolotlAi:123), control 0.1 (Axolotl:542) | 300 × 0.05 × 0.5 = 7.5 → 10 | — | Swim (speed open) |
| cod/salmon/tropical/pufferfish swim | 0.7 default | 1.0 (AbstractFish:207) | 145 (attr only; travel uses moveRelative 0.01) | — | Swim (speed open) |
| turtle swim | 0.25 (Turtle:206) | 1.0 (Turtle:202) | 20 (attr only) | — | Swim (speed open) |
| squid, glow_squid swim | none (direct movement, Squid:50) | — | — | — | Swim (speed open) |

## Questions for the user / lead

**Speed rule**
1. **Neutral mobs.** The rule says "chase for hostiles, stroll otherwise", so iron golem, wolf, polar bear, panda, bee,
   llama, snow golem and dolphin use their stroll goal. The chase value is in the table's "alternative" column. The
   iron golem is the extreme case: 5 ft by stroll, 20 ft by chase. Should mobs that fight use their attack goal?
2. **Slow stroll speeds.** Horses, donkeys, mules, llamas and the undead horses all come out at 5 ft, because the
   AbstractHorse stroll modifier is 0.7. Is that intended?
3. **Move-control factors.** I applied the move control's factor where it scales `setSpeed`: frog (×0.1, else 300 ft),
   axolotl (×0.5), dolphin (×0.1) and turtle (halving on land). Is that right?
4. **Fly and swim conversion.**
   - The rule's numbers differ from the printed table values: bee fly 110 vs 30, parrot 50 vs 25, allay 5 vs 30,
     dolphin swim 430 vs 60, guardian swim 75 vs 40.
   - The fish would get 145 ft. Bat and squid have no attribute to convert.
   - Water and air use different physics constants (`moveRelative` scale, friction), so the land formula doesn't carry
     over.
   - For now the printed values are kept, and mobs with no printed value have a "Swim (speed open)" trait: fish,
     pufferfish, squid, glow squid, tadpole, axolotl, frog and turtle.
   - The only converted value written is the elder guardian's Swim 25 ft, as the lead rule asks. It is slower than the
     guardian's printed 40 ft.
   - Which numbers do you want?
5. **Guardian land speed.** Is it the table's 10 ft (kept) or the rule's 5 ft minimum (vanilla guardians cannot walk)?
6. **Giant.** It has no AI in vanilla, so it is at the 5 ft minimum. Or should it be 75 ft (attribute 0.5 × 1.0)?
7. **Strider.** Is its speed 10 ft (base) or 5 ft (the "suffocating" slowdown outside lava)?
8. **Bee and parrot land speed.** They are set to 5 ft, the fly-only floor from answer 1 and the lead brief. The
   formula on MOVEMENT_SPEED gives 25 ft (bee) and 10 ft (parrot). Which should it be?

**Mental stats (lead CR rule gaps; null in the files)**
9. **INT for non-humanoid/fiend/fey types.** "INT −2…0 by type" doesn't say which value goes with beast, construct,
   monstrosity, aberration, undead or giant. This affects every CR 1/4+ beast, plus iron golem, giant, guardians,
   hoglin, zoglin, strider and the undead horses.
10. **CHA at CR 3–9.** The rule gives none: giant, guardian, hoglin, zoglin.
11. **INT at CR 10+.** The rule gives none: iron golem, elder guardian.

**Still-open damage types**
12. **Llama/trader llama Spit** (Acid/Bludgeoning): which type? Also, does it have a long range?
13. **Panda Bite / Slam** (Bludgeoning/Piercing).
14. **Cow-row Hoof / Slam / Bite** (Bludgeoning/Piercing): one type for all four animals, or per animal (pig Bite
    piercing, cow Hoof bludgeoning)?
15. **Bee Sting "+1d4 poison" rider.** It is kept in `extra`.
    - Is it extra damage, or a CON save for Poisoned like the cave spider (answer 14)?
    - Vanilla gives Poison for 10 s on normal and 18 s on hard (`animal/Bee.java:229-236`).

**Mob-specific**
16. **Villager and wandering trader PB.** It is still null. Is it +2 like the other CR 0 rows?
17. **Wandering trader invisibility potion.**
    - Action cost: Action, Bonus Action or Reaction?
    - Uses per encounter?
    - Vanilla drinks it at night when not invisible, and milk by day (`npc/WanderingTrader.java:65-80`).
18. **Elder guardian laser.** "Charges faster" (60 vs 80 ticks) rounds to 1 round for both under the duration rule.
    Should the elder guardian's be instant, or also 1 round?
19. **Elder guardian aura targets.** Vanilla applies Mining Fatigue to players only. Should it affect all creatures in
    an encounter, or players only?
20. **Bee death timing.** Vanilla bees never sting again and die at a random time later (`animal/Bee.java:369-370`).
    - When does a bee die in combat?
    - Does "until resting/pollinating" still apply, given that vanilla never restores the sting?
21. **Skeleton and zombie horse.** The Horse-row traits are kept as they are for now (open follow-up).
22. **Killer rabbit.**
    - Is the "+2" in "1d6 + 2" an ability modifier (answer 11 style) or a constant? It is encoded as a constant with
      ability null, so to-hit is PB only.
    - AC: vanilla gives armor 8 (`animal/Rabbit.java:356`). It keeps the rabbit's 12.
    - CR 0 and its 3 HP are unchanged. OK?
23. **Panda genes.** Vanilla has 7 genes (`animal/Panda.java:730-737`): normal, lazy, worried, playful, brown, weak,
    aggressive.
    - The table names three, so three variant files exist.
    - Do lazy, worried and brown use the base panda file?
    - What do Playful "rolls" and Aggressive "+1d4 damage" do in combat? What is the +1d4's damage type?
    - Should the aggressive panda use its attack-goal speed (10 ft)?
24. **Screaming goat.** What changes from the goat? The table says "louder aggro/knockback force" with no numbers.
    Vanilla screaming goats ram much more often (100–300 vs 600–6000 ticks, `animal/goat/GoatAi.java:50-51`).
25. **Legendary action options for the elder guardian.** These are decided later (answer 22). Reminder for the lead.

**Carried over from v1 (not answered in round 2)**
26. Do these world-behaviour traits have a combat effect? They are text only for now:
    - Snow Trail
    - Herd Caravan
    - Hold Breath
    - Fungus Repulsion
    - Relentless Aggression
    - Ancient Scent
    - Biome Variants
    - Schooling
    - egg laying
    - Mount / Two-Rider Mount
    - Mooshroom/Sheep traits
    - Slow Fall
    - Leaper
    - Feline Repulsion
    - Item Carrier/Fetcher
    - Lava Walker
    - Mimicry
    - Bamboo Affinity
    - Hive Swarm
    - Dolphin's Grace
    - Siege Monster
    - Immutable Form / Magic Resistance
27. **Pufferfish Inflate Reaction.** "poison/knockback" has no numbers.

**Encoding choices to confirm (made while applying the answers)**
28. **Pufferfish sting `rider_save`.** Answer 10 is about "ranged effects" and the sting is melee, but v1 question 10
    named the pufferfish, so I applied it. OK?
29. **`attacks_per_action: 0`** for the villager and wandering trader (no attacks). OK, or should it stay 1?
30. **`rabbit__killer` has a new trait `hostile`**: "attacks players and wolves on sight" (vanilla targets,
    `animal/Rabbit.java:359-360`). The table only says "hostile variant". Keep it?
31. **Elder guardian aura wording.** It now says "Creatures within 250 ft"; the table said "Targets". See question 19.
