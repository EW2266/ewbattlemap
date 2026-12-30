# Design — EW's Battle Map

## Goal
A reusable combat framework for NeoForge 1.21.1: exploration stays real-time; combat becomes a
turn-based encounter with an action economy, a tactical top-down camera and a character sheet.
Other mods/packs extend it (new actions such as spells) through an API and KubeJS.

## Decisions (2026-12-15)
- Loader: **NeoForge 1.21.1 only.** Keep `rules/` loader-agnostic so Fabric stays possible later.
- **From scratch**: no other mods' code, and no reading their source (user rule). Only MC/NeoForge sources + docs + SRD.
- Freeze is **per encounter with a range**: only entities within the encounter range are in combat
  and frozen between turns; everyone else continues in real time. Range is configurable.
- Name "EW's Battle Map", modid `ewbattlemap` (renamed 2026-12-16 from "EW's Turnbase Engine" / `ewturnbase`: the mod
  is turn-based combat **and** the top-down tactical view; changeable until first publish).
- Licence: **MIT** for our code (2026-12-15); SRD-derived text stays CC-BY-4.0 in separate files.

## Features (v1 scope)
1. **Encounters.** Hostile engagement (or attack on a neutral) starts an encounter. Entities in
   range join; initiative order; between turns, non-acting participants are frozen (AI, movement,
   projectiles). Leaving range / all enemies down / flee ends it. Late joiners enter the order.
2. **Top-down camera.** Toggleable tactical camera, auto-on when an encounter starts (configurable),
   click-to-move / click-to-target, roof/occluder fading. Must not depend on renderer-internal
   mixins (Embeddium/Sodium) — see spike S3.
3. **Action economy.** Per turn: movement budget (blocks), 1 action, 1 bonus action, 1 reaction per
   round. Mobs and bosses use the same budgets, set by data (per entity type / tag); bosses can get
   extra actions (e.g. multiple turns or out-of-turn actions). Built-in actions (vanilla only):
   - Action: melee attack, ranged attack (bow, crossbow, trident), dash (extra movement),
     use item (eat/drink/potion/throw), interact (door/lever/chest), disengage/dodge (TBD)
   - Movement: move (spends budget), jump (spends budget)
   - Free/bonus (TBD which): pick up item, swap held item
   - Reaction: opportunity attack (TBD in v1)
4. **Character sheet.** Six ability scores, derived modifiers, proficiency, armor class, HP,
   level; a sheet screen. Feeds attack rolls, damage, saves. Mobs get derived stats from attributes
   unless data overrides them.

## Architecture
- `rules/` — pure Java: dice, d20 checks/advantage, ability scores, action budget, initiative
  order, turn state machine. No Minecraft imports. JUnit-tested. Most parallelisable layer.
- `api/` — public: `Action` definitions + registry, encounter/turn events, cost model. Built-in
  actions register through the same API KubeJS/other mods use. **Done (split step 1, 2026-12-16):**
  `BattleMapApi` (encounter lookup), read-only `EncounterView`, and NeoForge events in `api.event`:
  `CombatantStatsEvent` (initiative bonus, tie-breaker, speed; vanilla defaults first, listeners overwrite),
  `EncounterAttackEvent` (cancel = miss, set damage; amount is before armor, the `DamageContainer` is exposed),
  `EncounterEvent.*` lifecycle (Started, Ended, RoundStarted, TurnStarted/Ended, ParticipantJoined/Left, ActionSpent).
  `api/` never imports `server/` or rules content. Not yet: movement-spent event, Action registry, KubeJS plugin.
  Vanilla speed default (user decision 2026-12-16, mapping lead-chosen, configurable `mobBaseSpeedFeet`): feet =
  30 × (base movement_speed / 0.25)², rounded to 5 ft, 5..60 ft (zombie 25, skeleton 30, spider 45).
- `server/` — encounter manager, participant tracking within range, freezing, server-side
  enforcement of budgets (movement, item use, attacks), mob turn driver (AI runs only on its turn),
  networking to clients. Data-driven configs (entity stat blocks, budgets) via datapacks.
- `client/` — camera, turn-order HUD, action bar, targeting, character sheet screen.
- `compat/kubejs/` — optional KubeJS plugin: register actions, listen to turn events.

## Combat start, surprise, projectiles (user decisions 2026-12-15)
- **Combat starts before the first attack.** The moment a hostile *decides* to attack (acquires a target and
  begins an attack: raises a bow, starts a melee approach within range, creeper starts its fuse), the encounter
  starts: everything in range freezes and rolls initiative. No free attack before initiative.
  Same when a player attacks a mob outside combat.
- **Surprise = SRD 5.2.1 (user decision, revised 2026-12-15):** a combatant caught unawares by the start of combat
  rolls Initiative with Disadvantage; turns are otherwise normal. Typical case: an ambusher who took the Hide action
  (DC 15 Stealth while out of sight) is Invisible, so it rolls Initiative with Advantage, and an unaware target is
  surprised. Incapacitated at the roll → Disadvantage. Advantage and disadvantage cancel.
  The older SRD 5.1 rule (surprised creature loses its first turn) remains an opt-in config variant only.
  In v1, vanilla mobs never hide unless data marks them stealthy; players can ambush via Hide.
- **Surprise detection (lead choice 2026-12-16, config `detectSurprise`; SRD 5.2.1 leaves "who is surprised" to the
  GM):** at encounter start, the creature that started the fight is never surprised. A mob already targeting someone,
  or hurt in the last 5 s, is aware. Anyone else is surprised unless they notice an opponent: not Invisible, in line of
  sight and inside a 120° field of view (a sneaking player only within 2 blocks). Opponents: for a player the hostile
  mobs, for a mob the players. Invisible at the start → Advantage on initiative. Creatures that join later are never
  surprised. Group initiative uses the first creature of the type. `CombatantStatsEvent` carries both flags, so other
  mods (e.g. Stealth checks) can override them. CLASSIC rule: a surprised mob stays frozen on its first turn; a
  surprised player gets no movement.
- **Fly / swim speeds (lead choice 2026-12-16, config `mobFlySpeedFeet` 60, `mobSwimSpeedFeet` 30, overridable via
  `CombatantStatsEvent`):** one spent counter per turn; the limit is the speed for how the mob moves that tick (SRD 5.2.1
  "Using different speeds"). Flying/swimming distance is 3D; when it runs out the mob is held in place (also in the
  air). The Ender Dragon is not limited (its phase AI flies across the arena).
- **Group initiative (SRD 5.2.1):** a group of identical creatures (same entity type) shares one Initiative roll.
- **Projectiles land in their shooter's turn:** the turn waits until the projectile hits or stops; then the next
  turn starts. (Frozen state only applies between turns.)
- **Effects count per round (user decision 2026-12-19, `server/effect/RoundClock`):** inside an encounter, potion effects,
  burning and hunger healing are paused for everyone; 120 ticks (6 s) of them are played at the start of each own turn.
  Levitation lifts by one round's height then (about 5.4 blocks per level) and hovers in between. Speed / Slowness scale the movement per turn (+20% / -15% per level, on top of
  `CombatantStatsEvent`), at once when gained on your own turn.
- **Hazards count per round (user decision 2026-12-19, details lead choice):** lava, fire blocks, campfires, magma,
  cactus, being stuck in a wall and the void deal one normal hit on contact, at most one per kind and round. Who still
  stands in one at the **end of their own turn** takes the rest of 6 seconds (12 hits in all: lava and void 48, fire 12,
  before armor), so someone pushed in gets a turn to climb out. One round of breathing also passes at the end of the
  turn. A player falling into the void stays in the fight and sinks slowly. Still real time: powder snow, world border.
- **Water, lava and fire spreading (user decision 2026-12-19, `server/effect/SpreadClock`):** within radius + leave
  margin (24 blocks) of a fighter they stand still; 6 seconds of spreading run at once when a new round starts. Held
  ticks stay in the level's own schedule, so they go on after the fight. Lava doesn't ignite things nearby in a fight.
- **Cutaway (user decision 2026-12-19, `client/camera/Cutaway`):** the tactical camera has no collision. When something covers
  the player, blocks from 4 above their floor (or the ceiling) up are left out of the chunk meshes within 32 blocks, so cut
  walls get a top. Client mixins: `Camera`, `RenderChunkRegion` (vanilla renderer only). Middle drag pans up to 32 blocks.
- **Fight HUD and keys (user request 2026-12-19):** action keys Q W E R A S D F and Space (End turn) in the tactical view on your
  turn (`client/hud/ActionKeys`), taking those keys from vanilla then; Shift gives them back. 1-9 are the hotbar again. Turn list
  with model heads, health and effects (`TurnListHud`), acting creature on top. Fight messages go to a feed on the right
  (`FightFeedPayload`), not chat; "X's turn" and the opening order are only in the turn list.
- **Water in click-to-walk (user request 2026-12-20):** the top water block of a column is a walkable cell (`LevelGridWorld`); the
  tactical view holds the player at the surface (`client/movement/Floating`), because the jump key is taken. Swimming costs
  movement like walking; in D20 double for everyone without a swim speed (SRD "Swimming", user decision 2026-12-20,
  `CombatantStatsEvent.setSwimCost`). Only deep water counts: wading 1 block deep is walking.
- **Arced shots (user decision 2026-12-19, `server/action/Trajectory`, `LobbedShot`):** straight at the target if free, else the lowest
  free arc, launched slower so it stays low and accurate; arrows get their speed back on impact, so damage is unchanged. Battle Map
  alone can hit hidden targets that way. D20 refuses a fully hidden target (SRD Total Cover, "can't be targeted directly"; user
  decision 2026-12-20) through `RangedActionEvent.isTargetHidden`.
- **Turn panel on the right (user decision 2026-12-20, replaces the bottom panel and hidden hotbar):** time, budget and one button
  per action from top to bottom, in the bottom right corner; vanilla's hotbar and status rows are untouched. A targeting hint is
  added on top so that the buttons don't move; the fight feed moves left when the panel reaches it.
- **Actions outside encounters (user decision 2026-12-19, `server/action/FreeActions`):** the tactical view shows the bar and takes
  the action keys (so no WASD) without a fight too. No costs; the 2-second animation is the wait between them. Dash, Dodge, off-hand and Smash need a fight. A leap there always counts as running.
  `RangedActionEvent`, `JumpDistanceEvent` and `RodPullEvent` are asked there too, with a null encounter.
- **Jump action (user decision 2026-12-19, `server/action/LeapAction`, geometry in `rules/path/Leap`):** a leap to a chosen cell
  for a Bonus Action + 2 blocks of movement, however far. This departs from SRD 5.2.1 Long Jump (L33777-33795: no action,
  1 ft of movement per foot jumped) on purpose. Distance: 4 blocks; EW's D20 answers `JumpDistanceEvent` with the SRD's (STR
  score in feet, half without a 10 ft run-up). Lead choices: the run-up is any 2 blocks walked this turn since the last leap
  ("immediately before" is a GM call); 1 block up, 3 down; not over fences; distance is cell centre to cell centre. The server
  puts the player on the landing cell when the leap lands; clients draw the arc (`LeapAnimation`).
- **Actions take time to be seen (user decision 2026-12-29, `server/action/ActionWindup`, times in `ActionTiming`):** every bar action
  plays for at least 2 seconds, eating and drinking for vanilla's time if longer. The click is checked at once; the action happens
  and is paid at its impact tick, after being checked again, so breaking it off before that costs nothing. One at a time; End turn is queued.
  Clients draw it (`ActionAnimation`). A mob that is loading or aiming gets up to 3 more seconds in its turn.
  A dodging player keeps the shield raised until their next turn (user decision 2026-12-29); `TurnHudPayload.Entry.dodging` tells the clients.
  Separate from this, click-to-walk hops straight over 1-wide holes with a vanilla jump (`PathFinder.isHop`, lead choice).
- **Item costs (user decision 2026-12-19, `server/action/ItemCosts`):** placing a block, emptying or filling a bucket, flint
  and steel, fire charge, TNT and end crystals take the action, on your own turn only, paid only if it worked. Pulling a
  creature with a fishing rod takes the action and moves it up to 2 blocks towards you (vanilla's push does nothing to a
  frozen creature); casting is free. `ItemCostEvent` lets a rules mod change what eating, armor and shields cost, `RodPullEvent`
  lets the creature resist. D20: potion = Bonus Action, off-hand shield = action, armor = not in a fight, STR save vs the rod.
- Mixins (no events exist for these): `ServerPlayerGameMode`, `AbstractContainerMenu.clicked`, `FishingHook.pullEntity`; `LivingEntity.tickEffects` / `travel` (levitation), `Player.tick` (food),
  `ServerLevel.tickFluid` / `tickBlock` / `tickChunk`, `LevelTicks.schedule`.
- Initiative ties (engine acts as GM, which SRD 5.2.1 allows): higher DEX modifier, then players before
  non-players, then random. (5.2.1 lets tied players choose their own order — possible later as a UI option.) Cover: none in v1.
  Ready action: v2.

## Three-piece structure (user decision 2026-12-16)
- **This mod is the engine**: turn-based encounters, freeze, action economy, movement, tactical camera, with
  **vanilla** combat damage. Complete on its own; other mods plug in through its public API (and KubeJS later).
- The fifth-edition rules (ability scores, sheet, AC, stat blocks, dice attacks — also usable in **real time**) move
  to a **separate rules mod, "EW's D20"** (modid `ewd20`, repo `~/ew-mods/ewd20`), which optionally integrates with the engine and with **NeoOrigins** (origins/classes
  change the sheet via power types; an add-on, not a fork). Plan and open points: `docs/proposals/three-piece-split.md`.
  Until the split, the D&D code stays here; the paused "real attacks + character sheet" run will be done in
  the rules mod. Step 1 done: stat blocks now reach encounters only through the public `CombatantStatsEvent`
  (`server/data/creature/StatBlockCombatantStats`, moves to EW's D20 as is).

## Who counts as an enemy (user decision 2026-12-16, playtest 1)
- Combat starts and lasts only while some mob is **hostile right now**: it targets a player, or it is a monster
  that is not a calm-unless-provoked kind. Neutral mobs (wolf, iron golem, bee, polar bear, enderman, zombified
  piglin, piglins, spiders in light) and passive mobs count only while they target a player.
- Hitting a passive or calm neutral mob outside combat is **not** a fight: the hit lands in real time. If the mob
  fights back, its new target starts combat. The same goes for a creative player hitting a mob that targets nobody: mobs
  never target creative players, so there is no fight to have (bug fix 2026-12-27). When no member is hostile any more (killed, calmed down), combat ends.
- Passive/neutral mobs in range still join as third parties (they take turns) but never keep combat going.
- **Combat lasts only while some mob has aggro (user decision 2026-12-16, playtest 2):** once combat is running, it
  ends when no mob targets a player, even if monsters are still near (e.g. they lost you behind walls or beyond their
  follow range). The rule above still decides who *starts* a fight. Frozen mobs keep their target between turns; they
  lose it only through their own AI on their turn. Attacking a monster outside combat cancels the hit (it is made on
  your turn), so the attacked mob is set to target you. The ender dragon (no target) always counts.

## Randomness (decision 2026-12-15)
- Not the world seed: world seeds are often public or crackable, which would make every roll predictable,
  and a single seed would replay the same rolls. Each encounter gets a fresh seed from a secure random source
  (`SeededRng`), stored with the encounter and written to the debug log so a fight can be replayed.
- Optional config "deterministic rolls" (testing/tournaments): seed = hash(world seed, encounter counter).
- Tests always use fixed seeds or scripted Rngs.

## Rules reference
- `docs/reference/srd-5.2.1.txt` — the official SRD 5.2.1 PDF as text; rules questions are answered from it,
  citing section + line. Dev reference only, not shipped. See docs/reference/README.md.

## Standardized stats for mobs and equipment (reviewed 2026-12-15)
- The engine's own sheets/stat blocks are authoritative. Inside encounters, dice + AC replace vanilla armor
  points, attack damage and crits, so there is **no AC → armor-point conversion**; vanilla armor items map to SRD
  armor (AC formula, Str requirement → −10 ft speed, Stealth disadvantage).
- Data-driven: `data/<ns>/ewbattlemap/stat_block/*.json` per entity type, `.../weapon/*.json` and `.../armor/*.json`
  per item/tag (damage dice, properties, mastery). Values come from the SRD 5.2.1 PDF, never from secondary sites.
- Vanilla mobs map to the closest **real** SRD 5.2.1 creature (e.g. Zombie, Skeleton, Giant Spider, Iron Golem exist);
  mobs with no SRD match (Creeper, Enderman, …) get our own stat blocks built with SRD-style numbers, labelled as ours.
- Weapon masteries exist in SRD 5.2.1 and fit the action system; only weapons with a vanilla item get mapped.
- **HP and levels (user decision 2026-12-15):** one HP number — the engine's HP is the entity's vanilla
  `max_health` (1:1). **Level 1 HP = the vanilla health** of that player/mob (player 20, zombie 20, iron golem 100…),
  not the SRD stat block's HP. SRD stat blocks still supply AC, ability scores, attacks, traits.
  Players **and mobs** have levels; mob levels are configurable (per entity type / data, later rules TBD).
  **For now everything and everyone is level 1.** HP growth per level: designed later.

## Scope: vanilla only (user rule 2026-12-15)
Only vanilla Minecraft mobs, items, blocks and mechanics. Standalone mod, no modpack setting or theme.

## Later (parked, not designed yet)
- SRD content without a vanilla equivalent: firearms (pistol, musket), spells/spellcasting, species, backgrounds/feats.
- Integrations with other mods (magic mods, Origins-style mods, camera/renderer mods), modpack themes.

## Rules content (spike S4)
> Since split step 3 (2026-12-16) the engine keeps only the turn rules (initiative, surprise, action economy,
> movement). Sheets, AC, stat blocks, dice attacks and their data live in EW's D20; the points below now apply there,
> except the 5 ft = 1 block scale and the turn rules.
- Base on **SRD 5.2.1** (CC-BY-4.0). Ship the exact attribution from `docs/spikes/S4-srd-rules.md` in a
  NOTICE file (in the jar), README, mod page and mods.toml description; state that material was adapted.
  No endorsement claims; only "compatible with fifth edition" wording; never "d20 System" or brand names.
- Paraphrase, don't copy, SRD text. SRD-derived text (e.g. condition tooltips) lives in separate files marked CC-BY.
- 1 block = one 5 ft square: Speed 30 ft = 6 blocks, Dash doubles; diagonals count as 1.
- Inside encounters, vanilla armor reduction / vanilla crits / Resistance effect are replaced by AC, nat-20 crits, halving.
- Reaction resets at the start of your own turn. Dodge/Disengage are actions. Pick up / swap item = the one free
  object interaction per turn. Bonus actions only when something grants one.
- Bosses: Legendary Actions + Legendary Resistance (5.2.1). Lair turns would be our own optional feature.

## Technical approach (spikes S1–S3)
- **Freeze (S1):** cancel `EntityTickEvent.Pre` for frozen entity IDs on server AND client (own sync packet);
  never freeze players, entities carrying players, or dying entities; projectiles from the encounter join the set;
  store/zero velocity while frozen; zero post-hit invulnerability; cancel despawn; client fixes prev-rotation/anim fields.
- **Movement (S2):** shared path-length accounting in `rules/`; server check in `ServerTickEvent.Post`, one
  teleport-back with our own pending flag (repeated teleports lock high-ping players); client gates
  `MovementInputUpdateEvent`. Off-turn players: input lock + -100% speed/jump modifiers + FOV fix + teleport-back on drift.
  v1 bans mounting, elytra, pearls in encounters. Click-to-move: own A* in `rules/`, client steers input.
- **Camera (S3):** v1 events only (forced third person, yaw snaps, pitch 50–65°, scroll zoom, released cursor,
  own click ray via JOML unproject, face-movement-direction). Tier 2 (one mixin into vanilla `Camera`) only if playtests need it.

## Open questions
- What happens to players outside the range but in the same world during a long fight (nothing — confirmed by "per-encounter")? What if an outsider walks into range: auto-join?
- Turn timer for multiplayer (AFK protection)?
- Leveling: XP source (vanilla XP? kills? advancements?) and class system in v1 or later?


## Spikes (research before building — findings in `docs/spikes/`)
- S1 Per-encounter freeze: how to stop ticks/AI/movement/projectiles for selected entities only.
- S2 Movement budget: enforcing per-turn distance for client-authoritative player movement.
- S3 Top-down camera without renderer-internal mixins; click targeting; roof culling.
- S4 SRD licence/attribution + which rules (action economy, conditions) we can use verbatim.
