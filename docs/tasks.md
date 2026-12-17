# Task board

Status: todo / doing (agent) / review / done

## M0 — Project skeleton
- [x] MDK 1.21.1 ModDevGradle template, modid `ewbattlemap`, package `io.github.ew2266.battlemap`
- [x] `./gradlew build` passes on the empty mod (first build 15 min, then ~1 min)
- [x] JUnit wired for `rules/` + one GameTest so `runGameTestServer` is a usable machine check
- [x] `docs/dev-notes.md`: where the decompiled MC/NeoForge sources are, how to run checks

## M1 — Spikes (read-only research, one worker each, output `docs/spikes/Sx-*.md`)
- [x] S1 per-encounter freeze
- [x] S2 movement budget enforcement
- [x] S3 top-down camera approach (v1: events only; mixin into vanilla Camera only if playtest needs it)
- [x] S4 SRD licence + rules subset (base on SRD 5.2.1, CC-BY-4.0)

## M2 — Rules core (pure Java, parallel workers by package)
- [x] dice: expressions, crits, d20 tests, attack vs AC / check vs DC (65 tests)
- [x] sheet: abilities, proficiency, skills, HP/temp/resist, death saves, mob/boss stat blocks (88 tests)
- [x] SRD 5.2.1 surprise as default + initiative advantage when hidden/Invisible (209 tests)
- [x] turn: initiative + tie-breaks, surprise rules, turn budget, movement ledger, encounter state machine (51 tests)

## M2b — Rules follow-ups (from M2 worker questions, lead decisions)
- [x] Snapshot/restore for sheets & stat blocks (current/temp HP, death saves, legendary counters) — needed for saving
- [x] StatBlock gets a level (default 1, configurable later); level 1 max HP = vanilla max_health of the entity
- [x] Mob passive Perception = 10 + WIS mod by default, data override; mob skills from data
- [x] StatBlock setters for AC / speed / max HP (buffs, boss phases)
- [ ] Conditions layer (incapacitated blocks legendary actions & reactions, paralyzed/unconscious auto-crit within 1 block,
      exhaustion, knock-out at 1 HP)
- [ ] Legendary actions vs pending resolutions: allow a boss's legendary-action projectile to hold the next turn
- [ ] Group initiative: identical creatures share one roll (InitiativeOrder.addWithTotal already supports it; server groups by entity type)
- [ ] Encounter RNG: fresh secure seed per encounter, logged; optional deterministic mode (world seed + counter)
- [ ] Jump cost value (placeholder 1.0 block) — decide in playtest

## M2c — Standard data (needs user decisions on HP scale + mob mapping)
- [x] SRD 5.2.1 weapon + armor tables (drafts, awaiting user approval: docs/proposals/M2c-equipment.md) → data JSON (damage, properties, mastery, AC/Str/Stealth), cited to PDF lines
- [x] Vanilla mob → stat block mapping, 50 files (drafts, awaiting user approval: docs/proposals/M2c-mobs.md) (SRD creatures where they exist, own blocks otherwise), user approves the list
- [ ] Vanilla item → SRD weapon/armor mapping (swords, axes, bow, crossbow, trident, mace; leather…netherite armor, shield)

## M4 prep (when camera/UI work starts)
- [x] Hot-reload dev loop, done differently: the game runs on Windows (Prism) on JBR 21 with `-XX:+AllowEnhancedClassRedefinition` + JDWP; `tools/hotswap.sh` swaps changed classes, `tools/deploy-prism.sh --launch` restarts into the world (WSLg runClient too slow to play)

## M3 — Server encounters (doing, parallel with M2c)
- [x] freeze service (server + client sync) — 8 GameTests; client visuals need playtest
- [x] encounter manager (start trigger, range, group initiative, turns, mob turns, end) — 6 GameTests; config values are constants until lead adds ModConfigSpec
- [x] movement gate (ledger enforcement, off-turn lock, client input gating) — 10 GameTests

## M4 — client camera/UI, M5 — KubeJS integration
- [x] Tactical camera (Tier 1, events only): V toggle, auto in combat, zoom/rotate, free mouse, camera-relative WASD (`client/camera`)
- [x] Hover highlight (floor / mob / usable block), dashed path preview with movement budget colours, click to walk/attack/use (`client/tactical`, `tactical/LevelGridWorld`)
- [x] Grid path finder matching the movement ledger (`rules/path`, 23 JUnit)
- [x] Playtest 2 fixes: path-line freeze, line of sight for click attack/use, combat ends when no mob has aggro
- [ ] Playtest 2 rest of the checklist (docs/playtest-2.md); camera pulled in under roofs (roof hiding later)
- [ ] Character sheet screen

## M3 integration (lead)
- [x] End-to-end GameTest: survival player + zombie, real freeze + movement services, turn hand-off (gametest/integration)
- [x] ModConfigSpec for encounter settings: `server/config/BattleMapServerConfig` (`config/ewbattlemap-server.toml`, per-world override in `<world>/serverconfig/`), copied into EncounterSettings on load/reload
- [x] Mob movement limited to its stat block speed on its turn (walking mobs; held at the stop point, can still attack)
- [ ] Fly/swim speeds as structured stat block fields, then limit flying/swimming mobs too (now unlimited)
- [x] Stat block / weapon / armor JSON loaders (reload listeners, 97 + 11 + 9 files, 0 errors): `server/data/creature`
      (CreatureData service, variants, held-item speed), `server/data/equipment` (EquipmentRegistry, item → weapon/armor),
      `rules/data/equipment` (ArmorClassRule). Mob initiative bonus, DEX tie-break and speed now come from stat blocks.
- [ ] Per-entity StatBlock storage for encounter participants (HP, legendary counters) — needed by attack resolution
- [ ] Use attacks/weapons/AC in combat (attack rolls vs AC, damage dice) — data is loaded, nothing resolves it yet
- [ ] Player AC from worn armor (EquipmentRegistry.armorFor) once players get character sheets
- [ ] Group initiative uses the first member's bonus: slime/magma sizes share one entity type but have different stat blocks
- [x] Turn HUD (initiative list, your-turn panel), End turn (R) / Dash (G) keys, `/ewbattlemap dash`; server/sync + client/hud
- [x] Client launch check: runClient under WSLg reaches the title screen, mod + HUD + keys register, no errors
      (software rendering only: llvmpipe; GALLIUM_DRIVER=d3d12 fails with GLXBadFBConfig — Windows instance is option B)
- [x] Playtest fix: live hostility — passive/neutral mobs never start or keep combat (design.md)
- [ ] **First client playtest (user)** — guide: docs/playtest-1.md (freeze visuals, movement lock/rubber-banding, HUD, keys)

## Split (docs/proposals/three-piece-split.md)
- [x] Step 1: engine `api/` — CombatantStatsEvent (vanilla defaults: player 30 ft, mob speed from base movement_speed,
      initiative 0), EncounterAttackEvent, lifecycle events, BattleMapApi/EncounterView; stat blocks wired through the
      event (`StatBlockCombatantStats`); 4 GameTests (gametest/api). Config `mobSpeedBlocks` → `mobBaseSpeedFeet`.
- [x] Step 2: create ewd20 (ModDevGradle, NeoForge 1.21.1), copy rules code + data + tests, make it build
      (2026-12-16: package `io.github.ew2266.d20`, data `data/ewd20/ewd20/`, 207 JUnit + 14 GameTests pass, data
      byte-identical; `StatBlockCombatantStats` + `StatBlockWiringGameTests` stay here until the step 4 integration)
- [x] Step 3: delete the rules code from the engine (2026-12-16): rules/{sheet,combat,data}, dice except Rng/RollMode/
      SeededRng, server/{data,sheet}, CreatureData/PlayerSheets, StatBlockCombatantStats, data JSON and their tests.
      Engine: 83 JUnit, 56/56 GameTests; mobs now get vanilla speeds (zombie 25 ft), mob initiative bonus 0
- [ ] Step 4 (ewd20): stat blocks as a CombatantStatsEvent listener (was StatBlockCombatantStats here), soft dependency
- [ ] GameTest: a mob's attack cancelled through EncounterAttackEvent still ends its turn (untested)
- [ ] Movement-spent API event (deferred from step 1; aggregate per turn, not per tick)
- [ ] Flaky GameTests: encounterEndsWhenOnlyThirdPartyRemains (golem joins in a later round — check later, user
      2026-12-16); playerAttackStartsEncounterWithoutHit lost 1 HP once (suspect: zombie burning in daylight, unverified)

## Late milestone (after basic view + attacks are done) — user decision 2026-12-16
- [ ] Legendary action OPTIONS for Ender Dragon, Wither, Warden, Elder Guardian (counts already set: 3/3, 3/3,
      2/2, 1/1). Lead must bring a proposal to the user at that point.
