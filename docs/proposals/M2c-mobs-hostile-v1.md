# M2c proposal v1: hostile and boss mob stat blocks (Table 1)

Status: **draft for user approval.** Source of truth: `docs/design-input/mob-tables-2026-12-16.md`, Table 1 and Decisions.
Files: `src/main/resources/data/ewturnbase/ewturnbase/stat_block/<entity>.json` (34 files: the 33 Table 1 entities, with
Silverfish and Endermite split from their shared row, plus `zombie_villager` = Zombie per the user decision). They replace the old
drafts. All follow the v1 stat block rules in `docs/data-format.md`:
- `srd_creature` null, `level` 1, `max_hp_level1` "vanilla". `notes` gives the vanilla max_health and the `build/mcsrc` line that sets it.
- `ability_mods` STR/DEX/CON from the table. INT/WIS/CHA, `speed_ft`, `initiative_bonus`, saves, skills and passive perception are
  null because the table doesn't give them.
- Attacks: `to_hit` null, `ability` + die without the modifier. Save effects are `kind: "save"` with the DC and area written in `extra`.
  Riders and dual damage types are kept **as written** in `extra` or the trait summary.
- `attacks_per_action`: 2 for the Enderman (the only Multiattack in Table 1), 1 for the rest.
- Legendary per the decisions: dragon 3/3, wither 3/3, warden 2/2.
- Entity ids checked against `build/mcsrc/net/minecraft/world/entity/EntityType.java`.

| entity | type (tags) | CR / PB | STR/DEX/CON | AC | vanilla HP | attacks | traits |
|---|---|---|---|---|---|---|---|
| zombie | undead | 1/4 / +2 | +1/-2/+3 | 8 | 20 | Slam (melee) 1d4 + STR bludgeoning | sunlight_burn, undead_fortitude |
| zombie_villager | undead | 1/4 / +2 | +1/-2/+3 | 8 | 20 | Slam (melee) 1d4 + STR bludgeoning | sunlight_burn, undead_fortitude |
| husk | undead | 1/2 / +2 | +1/-2/+3 | 8 | 20 | Parched Slam (melee) 1d4 + STR bludgeoning | sunlight_immune, undead_fortitude, parched_touch |
| drowned | undead | 1/2 / +2 | +1/-2/+3 | 9 | 20 | Slam (melee) 1d4 + STR bludgeoning | sunlight_burn, amphibious, undead_fortitude |
| skeleton | undead | 1/4 / +2 | +0/+3/+2 | 14 | 20 | Unarmed Strike (melee) 1 + STR bludgeoning | sunlight_burn, sharpshooter_instinct |
| stray | undead | 1/2 / +2 | +0/+3/+2 | 14 | 20 | Unarmed Strike (melee) 1 + STR bludgeoning | sunlight_burn, frost_aura |
| bogged | undead | 1/2 / +2 | +0/+3/+2 | 13 | 16 | Unarmed Strike (melee) 1 + STR bludgeoning | sunlight_burn, venom_coating |
| phantom | undead | 1 / +2 | +0/+3/+1 | 13 | 20 | Bite (melee) 1d8 + DEX necrotic | sunlight_hypersensitivity, flyby |
| creeper | monstrosity (fungoid) | 1 / +2 | +0/+2/+2 | 12 | 20 | Headbutt (melee) 1 + STR bludgeoning; Detonate (save) 6d6 ? | camouflage |
| spider | beast | 1 / +2 | +2/+3/+1 | 14 | 16 | Bite (melee) 1d8 + DEX piercing; Web (ranged) 0 ? | spider_climb, web_walker |
| cave_spider | beast | 1/2 / +2 | +0/+3/+1 | 13 | 12 | Venomous Bite (melee) 1d4 + DEX piercing | spider_climb, small_size, venomous_bite |
| silverfish | monstrosity | 1/8 / +2 | -2/+2/+0 | 12 | 8 | Bite (melee) 1 + DEX piercing | swarm_call, small_size |
| endermite | aberration | 1/8 / +2 | -2/+2/+0 | 12 | 8 | Bite (melee) 1 + DEX piercing | small_size |
| slime | ooze | 1/2 / +2 | +1/-2/+2 | 8 | size² (1/4/16) | Pseudopod (melee) 1d6 + STR bludgeoning | amorphous, split |
| vex | fey (spirit) | 1/4 / +2 | -2/+3/+0 | 14 | 14 | Spirit Touch (melee) 1 + DEX necrotic | incorporeal_movement, fly |
| pillager | humanoid (illager) | 1/2 / +2 | +1/+2/+1 | 13 | 24 | Unarmed Strike (melee) 1 + STR bludgeoning | crossbow_expert |
| vindicator | humanoid (illager) | 2 / +2 | +3/+1/+2 | 13 | 24 | Unarmed Strike (melee) 1 + STR bludgeoning | reckless |
| evoker | humanoid (illager) | 4 / +2 | +0/+2/+1 | 12 | 24 | Unarmed Strike (melee) 1 + STR bludgeoning; Evocation Fangs (save) 3d8 ? | summon_vexes |
| illusioner | humanoid (illager) | 3 / +2 | +0/+2/+1 | 12 | 32 | Unarmed Strike (melee) 1 + STR bludgeoning | mirror_image, invisibility, blinding_shot |
| witch | humanoid (outcast) | 2 / +2 | +0/+2/+1 | 12 | 26 | Unarmed Strike (melee) 1 + STR bludgeoning; Harming (save) 2d8 necrotic; Poison (save) 1d4 poison; Slowness (save) 0 ?; Weakness (save) 0 ? | alchemical_arsenal, brewed_draughts |
| ravager | monstrosity | 4 / +2 | +4/+0/+3 | 16 | 100 | Gore (melee) 2d8 + STR bludgeoning | siege_monster, trampling_charge |
| breeze | elemental (air) | 2 / +2 | +0/+3/+2 | 15 | 30 | Gust Slam (melee) 1d6 + DEX bludgeoning; Wind Charge (ranged) 1d4 bludgeoning | deflect_projectiles |
| enderman | aberration (void) | 3 / +2 | +3/+3/+3 | 14 | 40 | x2: Void Slam (melee) 1d8 + STR bludgeoning | water_vulnerability, multiattack_rule, void_blink |
| blaze | elemental (fire) | 2 / +2 | +1/+2/+2 | 13 | 20 | Fiery Touch (melee) 1d6 + STR fire; Fire Volley (ranged) 1d6+2 fire | fire_volley |
| piglin | humanoid (piglin) | 1/2 / +2 | +2/+1/+1 | 13 | 16 | Unarmed Strike (melee) 1 + STR bludgeoning | pack_tactics, gold_distraction, gilded_affinity |
| piglin_brute | humanoid (piglin) | 3 / +2 | +4/+1/+3 | 14 | 50 | Heavy Punch (melee) 1d4 + STR bludgeoning | brutal |
| zombified_piglin | undead (piglin) | 1 / +2 | +2/+1/+2 | 12 | 20 | Unarmed Strike (melee) 1 + STR bludgeoning | sunlight_immune, hive_aggro |
| wither_skeleton | undead | 2 / +2 | +3/+1/+2 | 13 | 20 | Unarmed Strike (melee) 1 + STR bludgeoning | sunlight_immune, necrotic_touch |
| ghast | fiend (or aberration) | 3 / +2 | +2/+1/+2 | 11 | 10 | Tentacle Lash (melee) 1d6 + STR bludgeoning; Explosive Fireball (save) 4d6 fire | deflectable |
| magma_cube | elemental (ooze) | 1 / +2 | +2/+0/+2 | 11 | size² (1/4/16) | Fiery Leap (melee) 1d6 + STR bludgeoning | split |
| shulker | aberration (construct) | 2 / +2 | +0/+0/+2 | 12 | 30 | Shell Bash (melee) 1 + STR bludgeoning; Levitation Dart (ranged) 1d6+2 force | shell_defense |
| warden | aberration (sculk) | 12 / +4 | +6/+0/+5 | 18 | 500 | Slam (melee) 3d10 + STR bludgeoning; Sonic Boom (save) 6d8 thunder | blindsight, legendary_resistance legendary 2/2 |
| wither | undead (titan) | 15 / +5 | +5/+2/+5 | 17 | 300 | Body Slam (melee) 2d6 + STR necrotic; Wither Skull (ranged) 2d8+5 necrotic | sunlight_immune, legendary_resistance, wither_armor, three_wither_skulls, dash_and_shatter legendary 3/3 |
| ender_dragon | dragon (astral) | 20 / +6 | +6/+2/+6 | 19 | 200 | Bite / Claw (melee) 2d10 + STR ?; Breath Weapon (save) 10d6 ?; Wing Attack (save) 2d6 + STR bludgeoning | legendary_resistance, end_crystal_regeneration legendary 3/3 |

`?` in the attacks column means `damage_type` is null because the table gives two types or none (see the questions below).

## Questions for the user (nothing below was decided; each value is stored as written)

**Damage types and riders**
1. **Dual damage types.** Which type applies, or both (split or the target's choice)? Stored as `damage_type` null + text,
   or as text in the trait:
   - Creeper Detonate "Thunder/Fire"
   - Evoker Fangs "Piercing/Force"
   - Ender Dragon Bite / Claw "Piercing/Slashing" and Breath "Acid/Force"
   - Sunlight Burn "Radiant/Fire" (zombie, drowned, skeletons)
   - Enderman water damage "Acid/Force"
2. **Ender Dragon "Bite / Claw".** Is it one attack with two names, or two attacks (a multiattack)? `attacks_per_action` is 1 for now.
3. **Cave Spider.** Does the Bite's `+2d4` poison always apply, or only on a failed CON DC 11 save (save on half, like the Spider)?
   The table gives the damage and, separately, the "Poisoned for 1 minute" save.
4. **Skeleton family "Bludgeoning (2x)".** Stored as a normal vulnerability (SRD vulnerability is already ×2). Is that right?

**Ranged and save effects (missing numbers)**
5. **Ranges, attack ability and to-hit are missing for:**
   - Spider Web (Recharge 5-6)
   - Breeze Wind Charge (attack roll or save? its 10-ft AoE suggests a save, but no DC is given)
   - Blaze Fire Volley
   - Shulker Levitation Dart
   - Wither Skulls
6. **Flat "+N" damage.** Blaze `1d6 + 2`, Shulker `1d6 + 2` and Wither `2d8 + 5` are stored as flat dice expressions with
   `ability` null. Is the +N a constant, or an ability modifier? (+5 matches the Wither's STR.)
7. **Volleys.** Is Blaze Fire Volley (3 bolts) and Wither "Three Wither Skulls" one action of 3 attacks? If so, should
   `attacks_per_action` be 3, and does the volley replace the melee attack? Both stay at 1 for now.
8. **Save results.** "Effect on a successful save" isn't given for Evoker Fangs, Ghast Fireball, Warden Sonic Boom, Dragon Breath
   and Wing Attack (half? none?). Creeper and Witch Harming say "half".
9. **Durations not given:**
   - Witch Poison / Slowness / Weakness
   - Dragon lingering cloud (and its damage)
   - Wither max HP drain (amount)
   - Wither Skeleton max HP reduction (amount, how long)
   - Husk Exhaustion (how it is removed)

**Recharge and action economy**
10. **Recharge notation.** "Recharge 5–6" is stored as "Recharge 5-6". Evoker Summon Vexes "Recharge 6" is a trait. Is Summon
    Vexes its action, and do the summoned Vexes join the encounter?
11. **Illusioner "Mirror Image & Invisibility … as a Bonus Action".** Is that one bonus action doing both, or two options?
    Stored as two traits that share the note.
12. **Witch Alchemical Arsenal** is stored as 4 save "attacks" (one per potion) with a 20-ft range. There's no long range
    (`long` null). Does the witch pick the potion freely?

**Types, tags and sizes**
13. **Ghast type "Fiend (or Aberration)".** Stored as the literal string `fiend (or aberration)`, with no tag. Which one?
14. **Silverfish / Endermite "Monstrosity / Aberration".** Read in order: silverfish = monstrosity, endermite = aberration. Is that right?
15. **Slime / Magma Cube** use one block for all sizes (vanilla HP size² = 1/4/16).
    - "Splits if Medium or larger": which vanilla sizes map to Small/Medium/Large?
    - Should the damage scale with size?
16. **Flying and swimming mobs** (Phantom "Flyby" with no fly speed; Vex Fly 30; Blaze, Ghast, Wither and Dragon fly in vanilla
    but the table gives no fly speed; Drowned swim = walk speed) and **all walking speeds**: `speed_ft` is null everywhere. The
    contract says `speed_ft: 0` for fly-only mobs; the v1 rules say null when not given.

**Other**
17. **Legendary action options** for Warden, Wither and Dragon are not given (only the counts).
18. **Missing values everywhere:** speed, initiative bonus (DEX mod?), INT/WIS/CHA, saves, skills, passive perception.
    Old drafts had some vanilla-based immunities: zombie poison immunity, undead poison immunity in general, and fire immunity for
    the zombified piglin, blaze and wither skeleton per `EntityType.java` fireImmune. Only immunities written in the table are kept.
    Should the undead without a listed poison immunity (zombie, husk, drowned, phantom, zombified piglin, wither) and the vanilla
    fire-immune zombified piglin get them?
19. **Zombie leader bonus.** Vanilla can give "leader" zombies a +100-400% max_health modifier (`Zombie.java:538-546`). Does
    "vanilla max_health" mean the base 20, or the actual entity value?
