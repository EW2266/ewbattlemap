# v1 open questions (consolidated by lead, 2026-12-16)

Collected from the equipment worker, both mob workers and the lead. The data files encode each case "as written"
(null or text) until the user answers. Answer by number. Details: M2c-equipment.md, M2c-mobs-hostile-v1.md,
M2c-mobs-other-v1.md.

## A. Stats the tables don't give (all mobs)
1. Speed: vanilla movement speed converted to feet, a fixed 30 ft, or a per-mob column? Fly/swim-only mobs: land speed 0?
2. INT/WIS/CHA, saves, skills, passive Perception: modifier 0 by default?
3. Initiative = DEX modifier?
4. Attacks with no ability ("1 Piercing", Snowball, Spit, Peck, …): to-hit = PB only, or + STR/DEX?
5. Score checks (Heavy weapons need STR/DEX 13; armor STR 13/15) with modifiers only: e.g. score = 10 + 2×mod? Does Heavy apply to mobs (skeleton longbow, pillager heavy crossbow)?
6. Zombie "leader" bonus health (+100–400% in vanilla): HP = base 20 or the entity's actual max health?

## B. Attack wording
7. Dual damage types — one, the other, or both? Creeper Thunder/Fire, Evoker fangs Piercing/Force, Dragon Bite/Claw Piercing/Slashing, Dragon breath Acid/Force, Sunlight Burn Radiant/Fire, Enderman water Acid/Force, Snowball Cold/Bludgeoning, Llama spit Acid/Bludgeoning, lasers Force/Radiant, Panda Bludgeoning/Piercing, Cow row Bludgeoning/Piercing.
8. Slash-named attacks — one attack or a choice of two? Dragon Bite/Claw, Tail/Spine Lash, Bite/Kick, Claw/Bite, Hop/Bite, Bite/Slam.
9. Save attacks without a "success" rule (fangs, ghast fireball, sonic boom, dragon breath, wing attack, lasers): half damage on success?
10. Missing range / DC / to-hit: Spider Web, Breeze Wind Charge, Blaze Fire Volley, Shulker Dart, Wither Skulls, Llama Spit long range, Pufferfish sting (attack or save?).
11. "+N" in Blaze 1d6+2, Shulker 1d6+2, Wither skulls 2d8+5: flat constant or ability modifier?
12. Blaze volley (3 bolts) and Wither (3 skulls): one action = 3 attacks?
13. Missing durations/amounts: Witch potion effects, dragon lingering cloud, Wither max-HP drain, Wither Skeleton max-HP reduction, Husk exhaustion removal.
14. Cave Spider +2d4 poison: always, or only on a failed save?
15. Skeleton-family "Bludgeoning (2x)": same as SRD Vulnerability (which already doubles damage)?

## C. Specific mobs
16. Cow / mooshroom / pig / sheep: which CR each ("1/8 to 1/4")?
17. Villager / wandering trader: PB +2, Unarmed Strike bludgeoning? Trader's invisibility potion: Action/Bonus/Reaction, duration, uses?
18. Ghast: Fiend or Aberration? Silverfish = Monstrosity, Endermite = Aberration (from the shared row)?
19. Slime / magma cube: which sizes split, and does damage scale with size?
20. Evoker: do summoned Vexes join the encounter? Illusioner: one bonus action does both Mirror Image and Invisibility?
21. Witch: picks any potion freely each turn?
22. Legendary action options (the moves) for Dragon, Wither, Warden, Elder Guardian.
23. Elder Guardian: laser charges like the guardian's? swim 40 ft? Mining Fatigue aura meaning ("tool rolls"?) and 150 ft range intended?
24. Variants on one entity id: Killer Rabbit, panda temperaments, screaming goat — own stat blocks?
25. Skeleton / zombie horse: explicit sunlight-immune trait? keep Mount? no Undead Fortitude / poison immunity OK?
26. Undead immunities not in the table (poison, zombified piglin fire): add back or leave out?
27. Should world-behaviour traits affect combat? Zoglin attacks other mobs, Bee loses its sting, Hive Swarm, Siege Monster, Magic Resistance/Immutable Form (no spells yet).
28. Alternate ACs (pufferfish inflated 16, armadillo curled 18) as traits only for now — OK?
29. Snow golem "5 Cold/Water damage": "Water" isn't a damage type — Cold only?
30. Frog Tongue Lash: melee with 10 ft reach (as encoded)?
31. Bee tag "Swarm/Insect": one tag or two?

## D. Equipment
32. Empty hand: SRD Unarmed Strike 1 + STR, no tier?
33. Pickaxe / shovel / hoe: improvised 1d4 no proficiency, material tiers, or SRD weapons (pickaxe = War Pick…)?
34. Other held items in melee (stick, bone, fishing rod…): improvised 1d4 or Unarmed Strike?
35. Player head: Hide like mob heads?
36. Armor/shield training: everyone counts as trained (no classes yet)?
37. Durability: keep vanilla durability loss in combat?

## E. Encounters
38. Passive mobs' turns last until the 3 s mob limit (they never attack): shorter limit (e.g. 1 s)? Should passive mobs that wander into range mid-combat also join?
