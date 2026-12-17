# Proposal: split into engine + rules mod (+ optional NeoOrigins support)

Status: **accepted** (2026-12-16). All open points decided; see the struck-through questions at the end.

## The three pieces
1. **EW's Battle Map** (this repo, `~/ew-mods/ewbattlemap`, modid `ewbattlemap`; was "Turnbase Engine"): real-time exploration → turn-based encounters, freeze,
   initiative, action economy, movement limits, tactical camera, click actions. Combat damage is **vanilla**.
   Complete on its own. Exposes a public API (NeoForge events + provider interfaces) and, later, KubeJS bindings.
2. **EW's D20** (new repo `~/ew-mods/ewd20`, modid `ewd20`): fifth-edition-compatible rules — ability scores, character sheet screen, Armor
   Class, proficiency, mob stat blocks, weapon/armor data, **dice attack rolls in real time**. Complete on its own.
   - With the engine installed, it plugs into the engine API: supplies initiative bonus and speed, and resolves
     attacks during turns → turn-based dice combat.
   - With **NeoOrigins** installed (optional), it adds power types through NeoOrigins' public API/datapacks, e.g.
     "ability score bonus", "Armor Class formula", "weapon proficiency", "damage resistance" — so origins and classes
     change the sheet. An add-on, not a fork: no Origins code is copied.
3. **A modpack** combines them (+ NeoOrigins + KubeJS scripts for pack-specific glue).

Dependency direction: neither mod requires the other. The rules mod compiles against the engine's API and loads its
engine integration class only when the engine is present (soft dependency); likewise for NeoOrigins.

## What stays, what moves
| Stays in the engine | Moves to the rules mod |
|---|---|
| `rules/turn` (initiative, budgets, movement ledger), `rules/path` | `rules/sheet` (abilities, sheet, HP, damage modifiers, stat block) |
| `rules/dice` (small: `Rng`, `SeededRng`, d20 for initiative) — the rules mod keeps its own copy | `rules/data/equipment`, `rules/combat` (contracts from the paused work) |
| `server/encounter`, `freeze`, `movement`, `sync`, `config`, `service` | `server/data/creature`, `server/data/equipment` (loaders) |
| `client/*`, `tactical/` (camera, HUD, hover, path preview, clicks) | `server/sheet` (sheet payloads, contracts from the paused work) |
| GameTests for encounters, freeze, movement, sync, tactical | data JSON: 97 stat blocks, 11 weapons, 9 armors; their GameTests and JUnit tests |
| | SRD attribution/NOTICE (the engine no longer ships SRD content) |

The rules mod's code is ours (written in this repo), so moving it is a copy + delete, not a port.

## Engine API (new `api/` package) — the seams
- **Combatant stats provider** (replaces the engine's direct use of stat blocks in `CombatEncounter.participantOf`):
  `initiativeBonus(entity)`, `speedFeet(entity)`, tie-break value. Default without the rules mod (decided): players 30 ft,
  mobs derived from their vanilla movement speed attribute, initiative bonus 0.
- **Attack event** fired when an attack happens inside an encounter (melee hit, projectile hit): attacker, target,
  damage source, amount; listeners may turn it into a miss or set the damage. Fired after the engine's own turn and
  action checks. The rules mod listens to it; without listeners, vanilla damage applies.
- **Lifecycle events**: encounter start/end, round start, turn start/end, participant joined/left, action spent,
  movement spent. For other mods and KubeJS.
- **Action API** (design.md feature 3): register actions with costs — later, after the seams above.
- KubeJS: its native event listening can already subscribe to NeoForge events; a dedicated KubeJS plugin (nicer names,
  `ewbattlemap.*` events) comes after the API is stable.

## Order of work
1. ✅ (2026-12-16) Engine: add `api/` with the provider + attack event + lifecycle events, vanilla defaults, GameTests; switch
   `CombatEncounter` to the provider. Engine still builds and passes everything with the D&D code still inside.
   The provider became a NeoForge event (`CombatantStatsEvent`) so KubeJS can listen natively; see design.md `api/`.
2. ✅ (2026-12-16) Create the rules mod repo (ModDevGradle, NeoForge 1.21.1), copy the D&D code + data + tests there, make it build.
   Engine-API pieces (`StatBlockCombatantStats`, `StatBlockWiringGameTests`) were left out: they need the engine on
   the classpath and belong to step 4.
3. ✅ (2026-12-16) Delete the D&D code from the engine; engine builds and passes alone (83 JUnit, 56/56 GameTests).
4. ✅ (2026-12-16, local in ewd20) Rules mod: real-time dice attacks + character sheet, then the engine integration
   (CombatantStatsEvent listener, encounter lock for the sheet). D20 resolves hits on `LivingIncomingDamageEvent`, not
   `EncounterAttackEvent`, so it works without the engine. Results: `ewd20/docs/step4-plan.md`.
5. Rules mod: NeoOrigins integration — research NeoOrigins' **public** API/docs first (not its code), then power types.

## Rule changes (decided 2026-12-16)
- CLAUDE.md rule 0: **EW's Battle Map keeps** "vanilla Minecraft only". **EW's D20 uses** "Built-in content is vanilla
  only. Other mods are supported only through their public APIs, datapacks or KubeJS, as optional integrations."
- Rule 1 (from scratch, no other mods' code) stays.
- The engine is no longer the place for SRD content; SRD rules and attribution live in the rules mod.

## Open questions (all decided)
1. ~~Rules mod name~~ — decided 2026-12-16: **EW's D20** (`ewd20`); engine renamed **EW's Battle Map** (`ewbattlemap`);
   two separate repos under `~/ew-mods/`, folder = modid. Never use the phrase "d20 System" (design.md "Rules content").
2. ~~Engine defaults without the rules mod~~ — decided 2026-12-16: players 30 ft, mob speed from the vanilla movement
   speed attribute, initiative bonus 0.
3. ~~Orchestration log~~ — decided 2026-12-16: one shared log at `~/ew-mods/orchestration-log.md`, outside both repos.
