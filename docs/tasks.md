# Task board

Status: todo / doing (agent) / review / done. Tidied 2026-12-16 after the split: rules items moved to EW's D20
(`~/ew-mods/ewd20/docs/tasks.md`) are struck through here; the engine's open work is in "Open (engine)" at the end.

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
- [x] ~~Conditions layer (incapacitated blocks legendary actions & reactions, paralyzed/unconscious auto-crit within 1 block,
      exhaustion, knock-out at 1 HP)~~ → moved to EW's D20 (2026-12-16, `~/ew-mods/ewd20/docs/tasks.md`)
- [ ] Legendary actions vs pending resolutions: allow a boss's legendary-action projectile to hold the next turn (engine side)
- [x] Group initiative: identical creatures share one roll (CombatEncounter groups by entity type; checked 2026-12-16)
- [x] Encounter RNG: fresh secure seed per encounter, logged (EncounterManager SEEDS; checked 2026-12-16)
- [ ] Optional deterministic roll mode (world seed + encounter counter) for testing/tournaments
- [x] Jump action (2026-12-19, design.md "Jump action"). Arc, camera and preview need a playtest
- [ ] Cost of an ordinary hop while walking (placeholder 1.0 block) — decide in playtest

## M2c — Standard data (needs user decisions on HP scale + mob mapping)
- [x] SRD 5.2.1 weapon + armor tables (drafts, awaiting user approval: docs/proposals/M2c-equipment.md) → data JSON (damage, properties, mastery, AC/Str/Stealth), cited to PDF lines
- [x] Vanilla mob → stat block mapping, 50 files (drafts, awaiting user approval: docs/proposals/M2c-mobs.md) (SRD creatures where they exist, own blocks otherwise), user approves the list
- [x] ~~Vanilla item → SRD weapon/armor mapping~~ done in the weapon/armor data (tiers) → moved to EW's D20 (2026-12-16, `~/ew-mods/ewd20/docs/tasks.md`)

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
- [ ] Playtest 2 rest of the checklist (docs/playtest-2.md); cutaway and panning (2026-12-19)
- [x] ~~Character sheet screen~~ → moved to EW's D20 (2026-12-16, `~/ew-mods/ewd20/docs/tasks.md`)

## M3 integration (lead)
- [x] End-to-end GameTest: survival player + zombie, real freeze + movement services, turn hand-off (gametest/integration)
- [x] ModConfigSpec for encounter settings: `server/config/BattleMapServerConfig` (`config/ewbattlemap-server.toml`, per-world override in `<world>/serverconfig/`), copied into EncounterSettings on load/reload
- [x] Mob movement limited to its stat block speed on its turn (walking mobs; held at the stop point, can still attack)
- [x] Fly/swim speeds in the public API (CombatantStatsEvent) and limits for flying/swimming mobs (2026-12-16; vex GameTest)
- [x] Surprise detection at encounter start (2026-12-16; 4 GameTests; design.md "Surprise detection")
- [x] Zombie not attacking on its second turn (2026-12-17): test bug, entities spawned inside the floor (y=1) lost line
      of sight; regression test MobRepeatAttackGameTests (3 turns in a row). GameTest positions: floor y=1, stand at y=2
- [x] Stat block / weapon / armor JSON loaders (reload listeners, 97 + 11 + 9 files, 0 errors): `server/data/creature`
      (CreatureData service, variants, held-item speed), `server/data/equipment` (EquipmentRegistry, item → weapon/armor),
      `rules/data/equipment` (ArmorClassRule). Mob initiative bonus, DEX tie-break and speed now come from stat blocks.
- [x] ~~Per-entity StatBlock storage for encounter participants (HP, legendary counters)~~ → moved to EW's D20 (2026-12-16, `~/ew-mods/ewd20/docs/tasks.md`)
- [x] ~~Use attacks/weapons/AC in combat (attack rolls vs AC, damage dice)~~ → moved to EW's D20 (2026-12-16, `~/ew-mods/ewd20/docs/tasks.md`): step 4, real-time dice resolver
- [x] ~~Player AC from worn armor~~ → moved to EW's D20 (2026-12-16, `~/ew-mods/ewd20/docs/tasks.md`): step 4, player sheets
- [ ] Group initiative uses the first member's bonus: slime/magma sizes share one entity type but get different
      initiative bonuses from CombatantStatsEvent listeners (group by type + bonus?)
- [x] Turn HUD (initiative list, your-turn panel), End turn (R) / Dash (G) keys, `/ewbattlemap dash`; server/sync + client/hud
- [x] Client launch check: runClient under WSLg reaches the title screen, mod + HUD + keys register, no errors
      (software rendering only: llvmpipe; GALLIUM_DRIVER=d3d12 fails with GLXBadFBConfig — Windows instance is option B)
- [x] Playtest fix: live hostility — passive/neutral mobs never start or keep combat (design.md)
- [x] **First client playtest (user)** — guide: docs/playtest-1.md (fixes in commit "Run 8 + playtest 1 fixes")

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
- [x] Step 4 (ewd20, 2026-12-16): real-time dice attacks, character sheet, CombatantStatsEvent listener (soft dependency)
- [x] GameTest: a mob's missed attack still ends its turn — covered in ewd20 `JointEncounterGameTests` (D20 cancels the
      damage event; the engine notes the attack first, EncounterManager.java:315)
- [ ] Movement-spent API event (deferred from step 1; aggregate per turn, not per tick)
- [ ] Flaky GameTests: encounterEndsWhenOnlyThirdPartyRemains (golem joins in a later round — check later, user
      2026-12-16); playerAttackStartsEncounterWithoutHit lost 1 HP once (suspect: zombie burning in daylight, unverified)

## Late milestone (after basic view + attacks are done) — user decision 2026-12-16
- [x] ~~Legendary action OPTIONS for Ender Dragon, Wither, Warden, Elder Guardian~~ → moved to EW's D20 (2026-12-16, `~/ew-mods/ewd20/docs/tasks.md`); the engine needs
      turn hooks for them (legendary actions after other creatures' turns) when that work starts

## Open (engine) — summary, 2026-12-16
Release 0.1 (alpha):
- [x] Release metadata: mods.toml description (no character sheet), authors, homepage + issue tracker URLs, SRD
      credits; licence "MIT (code); CC-BY-4.0 (SRD 5.2.1 material)"
- [ ] Logo (`logoFile` in mods.toml) — optional, needs art
- [ ] Standalone playtest without EW's D20 (vanilla speeds: zombie 25 ft, spider 45 ft; initiative bonus 0) + rest of
      docs/playtest-2.md; camera pulled in under roofs
- [x] Fix the two flaky GameTests (2026-12-16; 6 runs in a row 56/56)
- [x] CHANGELOG.md (0.1.0, Unreleased)
- [ ] git tag v0.1.0 after the playtest
- [x] Action bar (2026-12-18, docs/proposals/action-bar.md + action-bar-plan.md): server, client, D20 rules;
      engine 69 GameTests, D20 51. Playtest pending (W2's checklist in the plan).
- [ ] Action bar follow-ups: mace leap charged as straight-line distance (MovementGate has no direct spend); ender
      pearl and totem not offered; first-person wind charges still blocked in combat; ranged shots don't unlock the
      off-hand attack (SRD: Attack action only, fine)
- [x] Vanilla item check, batch 1 (2026-12-19): pearls and chorus fruit teleport, effects per round, Speed / Slowness
- [x] Vanilla item check, batch 2 (2026-12-19): placing, buckets, fire and TNT, end crystals and pulling with a fishing rod
      cost the action (bar: Place, Pull); `ItemCostEvent` / `RodPullEvent` for rules mods. Needs a playtest
- [x] Levitation, hazards (lava, fire, void, drowning) and water / lava / fire spreading per round (2026-12-19).
      Levitation hover and air bubbles on the client need a playtest
- [x] Firework rockets: block targets + blast preview (2026-12-19, docs/proposals/action-bar.md). Preview needs a playtest
- [x] Flaky `vexFliesOnlyItsFlySpeed` (2026-12-19): the vex sometimes wandered past its 16-block follow range and forgot
      the player, so the fight rightly ended. Test only: the vex no longer wanders (93 stress runs, no failure)
Later:
- Jump cost; deterministic roll mode; group initiative by type + bonus
- Public API: movement-spent event, Action registry (design.md feature 3), KubeJS plugin; turn hooks for legendary
  actions; legendary-action projectiles holding the next turn

