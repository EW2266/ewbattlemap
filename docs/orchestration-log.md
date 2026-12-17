# Orchestration log

One entry per run: date, goal, pattern (subagents / workflow / team), agent count,
what worked, what broke, rough usage, lesson. (Earlier runs: `~/modpack/docs/orchestration-log.md`.)


> Note 2026-12-16: the mod was renamed "EW's Battle Map" (`ewbattlemap`, package `io.github.ew2266.battlemap`) and moved
> to `~/ew-mods/ewbattlemap`. Entries below keep the old names (`ewturnbase`, `TurnbaseEngine`, `~/turnbase-engine`).

## 2026-12-15 — Run 1: M0 skeleton + M1 spikes
- **Pattern:** lead did the serial setup (template, Gradle, GameTest harness); 4 parallel read-only research
  workers (Agent, general-purpose), one doc each in `docs/spikes/`, while the lead ran Gradle.
- **Agents:** 1 lead + 4 workers. Worker tokens ≈ 105k (S1) + 95k (S2) + 111k (S3) + 146k (S4) ≈ 457k total;
  each 5–10 min wall time.
- **Worked:**
  - Extracting MC/NeoForge sources to `build/mcsrc/` once let every worker cite file:line without running Gradle.
  - Strict "write only your one file" → zero conflicts. "Mark UNVERIFIED" kept claims honest.
  - Workers surfaced real design traps (teleport lockout at >50 ms ping, frozen mobs' i-frames never expiring,
    camera collision under roofs, lair actions removed in SRD 5.2.1) the lead hadn't asked about directly.
- **Broke / friction:**
  - S3 worker left a `find /` running in the background (scans Windows mounts); lead had to kill it.
    Lesson: worker prompts must forbid filesystem-wide searches and background commands.
  - First GameTest run timed out at the lead's own 15-min limit while downloading ~3,900 assets (one-time).
  - Harness moves long foreground waits to background; waiting via a poll loop on an output file worked best.
- Also: workers should be told "no background commands"; S4 used 55 tool calls on web PDFs (most expensive).
- **Lesson:** research fan-out with disjoint output files is the most reliable pattern so far. Next: code
  workers on disjoint `rules/` packages, lead runs the single Gradle build as the gate.

## 2026-12-15 — Run 2: M2 rules core (3 parallel code workers)
- **Pattern:** lead wrote shared contracts first (`Rng`, `RollMode`, purity test, Gradle-free `tools/rules-test.sh`),
  then 3 Agent workers, one package each (`rules/dice`, `rules/sheet`, `rules/turn`), told not to depend on each
  other's classes. Lead review + single Gradle gate + commit afterwards.
- **Agents:** 1 lead + 3 workers. Tokens ≈ 69k (dice, 3 min) + 94k (sheet, 7 min) + 104k (turn, 10 min) ≈ 267k.
- **Result:** 2,481 lines of main code + 1,708 lines of tests; 205/205 tests green in both the javac runner and Gradle.
  Zero merge conflicts; the only lead fix was a rename (`D20Test` → `D20Roller`).
- **Worked:**
  - Contracts-first + "don't depend on the other packages yet" made the workers fully independent.
  - The Gradle-free test script let 3 workers test concurrently without RAM blowups.
  - Workers reported the choices they made and the open questions; these became the M2b task list.
- **Watch:** workers widen scope a little (extra hooks, `Slot` payments) — fine here, but review must check API size.
  Code is cheaper than research: ~90k tokens per worker vs ~115k for spikes.

## 2026-12-16 — Run 3: M2c data + M2b follow-ups + M3 in-game core (6 parallel workers)
- **Pattern:** user asked to run M2c and M3 in parallel. Lead first added contracts (`FreezeService`, `MovementGate`,
  `TurnbaseServices` with NO_OP defaults), `tools/gradle.sh` (flock: one Gradle at a time), arena GameTest templates,
  and the data-format contract. Then 6 Agent workers with strict package/folder ownership: equipment data, mob stat
  blocks, rules follow-ups, freeze service, encounter manager, movement gate. One mid-run lead message (SendMessage)
  to the freeze worker about projectile ownership.
- **Agents:** 1 lead + 6 workers. Tokens ≈ 97k (equipment) + 206k (mobs) + 86k (rules) + 124k (freeze) + 160k
  (encounter) + 125k (movement) ≈ 798k. Wall time ≈ 25 min (longest: freeze, encounter, mobs ~18–23 min).
- **Result:** 17 equipment + 50 stat block JSON files with SRD line citations, 2 proposal docs for the user;
  ~2,700 lines of server/client/GameTest code. Gate: build + 230/230 JUnit + 25/25 GameTests. No file conflicts;
  no lead code fixes needed.
- **Worked:**
  - NO_OP service defaults let the encounter worker build and test before freeze/movement existed.
  - The Gradle lock: three workers ran compile + GameTests repeatedly without RAM trouble (they queued).
  - Workers verified APIs in source and caught real traps: channel-less mock players crash payload sends,
    GameTest floor offset, deprecated `makeMockServerPlayerInLevel`, `EventBusSubscriber.bus` deprecation.
  - The mob worker caught a wrong number in the LEAD's own contract (Zombie Slam 1d6+1 → SRD 5.2.1 says 1d8+1).
    Lesson: the lead's examples need the same source check as worker output.
- **Broke / friction:**
  - Shared GameTest server: one worker's tests could disturb others' (the encounter worker added a tag gate so
    only tagged entities join encounters on the GameTest server). Plan this isolation up front next time.
  - Transient freeze test failures seen by other workers while the freeze worker was still iterating — expected
    with a shared tree; the rule "report, don't fix other packages" held.
  - Mob worker was the most expensive (206k) — big data tasks should be split (e.g. hostile vs neutral/bosses).
- **Lesson:** contracts + NO_OP defaults + a Gradle lock make in-game code parallelizable. 6 workers was fine for
  RAM because only Gradle is heavy and it's serialized.

## 2026-12-16 — Run 4: v1 data from the user's tables (3 parallel workers + lead code)
- **Pattern:** user supplied full design tables. Lead saved them verbatim as `docs/design-input/` (later replaced the
  HP column with vanilla values on the user's request), wrote contract v1, then 3 data workers with disjoint files
  (equipment; hostile mobs; other mobs). New standing rule in every prompt: "don't decide — encode as written and ask".
  Two mid-run SendMessage updates (HP column changed). Lead meanwhile did code (wind charge block, passive mobs join).
- **Agents:** 3 workers, ≈ 83k + 98k + 114k ≈ 295k tokens; ~7 min wall time.
- **Result:** 19 equipment + 82 stat block files, one key set, all JSON valid, ids verified; 38 consolidated questions.
  Build OK, 27/27 GameTests.
- **Worked:** design input as a repo file is a much better worker brief than a summary; the "ask, don't decide" rule
  surfaced ~45 raw questions instead of silent guesses; workers matched each other's conventions by reading files.
- **Broke / friction:** the question volume is high — dedup/grouping by the lead is required before the user sees it.
  Mid-run brief changes (HP) worked via SendMessage but relied on workers reading messages before finishing.

## 2026-12-16 — Run 5: round-2 answers applied (3 workers + lead code)
- **Agents:** 3 workers ≈ 69k (equipment) + 195k (hostile) + 210k (other) ≈ 474k tokens; ~15 min. Lead: passive-mob
  turn limit + late joiners (+1 GameTest, 28/28), contract v1.1, mental-stat rule patch over 93 files.
- **Result:** 93 stat blocks (11 variants), 19 equipment files, one key order everywhere; 22 round-3 questions.
- **Worked:** workers refused to apply the lead's speed rule where it gave nonsense (fly/swim) and reported it
  instead — the "ask, don't decide" rule protected the data from a lead mistake.
- **Broke:** lead-written rules (speed, mental stats) were under-specified; both workers hit the same gaps and the
  mob workers were the most expensive runs so far (~200k each). Lesson: dry-run a lead rule on 3–4 mobs before
  sending it to workers; and big data runs need narrower scopes.

## 2026-12-16 — Run 6: round-3 answers (2 workers + lead)
- **Agents:** 2 workers ≈ 143k + 199k ≈ 342k tokens, ~15 min. Mid-run SendMessage for a new contract field
  (speed_by_held) reached both in time.
- **Worked:** the dry-run gate (compute 3 mobs first, stop if absurd) passed and was cheap; workers still flagged
  rule gaps instead of guessing. Lead resolved delegated leftovers itself (~20 small decisions, all recorded in
  design-input) instead of another user round — fewer round trips.
- **Broke:** each mob worker re-reads ~90 files and big source areas (~170k tokens average); for small follow-ups
  the lead patching with a script is far cheaper than a worker.
- **Result:** 97 stat blocks, 20 equipment files, single key order; build OK.

## 2026-12-16 — Run 7: datapack loaders + server config (2 workers + lead)
- **Pattern:** lead wrote one contract file first (`server/service/CreatureData` + service slot), then 2 parallel
  workers with disjoint packages (creature stat blocks; weapons/armor + armor-class rule). Lead meanwhile wrote the
  ModConfigSpec and wired stat blocks into `CombatEncounter.participantOf`. Workers ran Gradle through the lock.
- **Agents:** 2 workers ≈ 140k + 114k ≈ 254k tokens; ~10–12 min wall time.
- **Result:** 97 stat blocks, 11 weapons, 9 armors load with 0 errors; 262 JUnit, 42/42 GameTests (14 new). ~3,100 lines.
- **Worked:** one tiny lead-owned interface was enough of a contract; the two workers never collided. Workers found
  real issues (DefaultedRegistry returns pig/air for unknown ids; HashMap order made "first wins" random; vanilla
  skeletons only count bows) and asked instead of deciding.
- **Broke:** Gson was not on the Gradle test classpath — both workers' parser tests failed to compile until the lead
  added it to build.gradle (lead-owned). The lead's own held-weapon rule in the brief was wrong vs vanilla (crossbow);
  patched after the report. Lead patch with a Python splice dropped a closing brace — caught by the build.
- **Lesson:** check the test classpath for any library a worker brief tells them to use; derive rules in briefs from
  the same vanilla source the data came from.

## 2026-12-16 — Run 8: playtest readiness (1 worker + lead)
- **Pattern:** lead added the server entry point the worker needed first (Dash API + command), then 1 worker on a
  self-contained slice (server/sync payloads + client/hud HUD and keys + lang), while the lead did mob movement
  limits in CombatEncounter, a GameTest for them, the playtest guide and a client launch check.
- **Agents:** 1 worker ≈ 138k tokens, ~12 min. Lead: mob movement + test, removing the old HUD text, smoke launch.
- **Result:** 49/49 GameTests (5 new), build OK, client reaches the title screen under WSLg with no errors.
- **Worked:** polling sync (diff the payload each tick) needed no changes to the encounter package, so worker and
  lead never touched the same files. The worker reported a flaky lead test (zombie walked 0.999 < 1.0 lower bound)
  instead of editing it. A temporary log line proved the movement limit actually engaged (stopped at tick ~40 of 60).
- **Broke:** the smoke-launch cleanup `pkill -f` matched its own shell (exit 144) — match on the java main class only.
  A client launch can't verify HUD rendering or a world load; that is the user's playtest.
- **Review catch (advisor):** the first limiter pinned ghasts/phantoms/blazes/vexes/bats (ground navigation) at 5 ft,
  and teleport-back holding caused a flaky test; reworked to a transient speed modifier + type checks, and a per-turn
  debug log (`turn done after N ticks (reason), walked x/y`) now shows exactly 3.00/3.0 for the zombie.

## 2026-12-16 — Run 9: tactical camera (3 workers + lead) + playtest 2
- **Pattern:** lead wrote contracts first (`rules/path` records + stub, `client/tactical/TacticalState` with a click
  hand-off interface, client config), then 3 parallel workers with disjoint packages: path finder (pure Java), camera
  (`client/camera`), hover/preview/clicks (`client/tactical` + common `tactical/LevelGridWorld`). The camera owns the
  mouse, the interaction worker owns what a click does; they only meet through TacticalState.
- **Agents:** ≈ 67k + 114k + 161k ≈ 342k tokens; path worker ~5 min, the two client workers ~42 min each (shared
  Gradle lock). Lead: integration, a WASD-while-locked fix, flaky test bound, playtest guide.
- **Result:** 285 JUnit (23 new), 68/68 GameTests (17 new), deployed and playtested on Windows.
- **Broke (playtest):** the game froze at combat start: the worker's dashed-line loop advanced by a floating-point
  remainder that could round to ~1e-17 and never finish. No test covered rendering code; reproduced in a 30-line
  stand-in with the real constants, replaced with an integer period counter, stress-tested on 200k paths.
- **User decisions:** no attacking/using through walls (walk around if it fits this turn); combat ends when no mob has
  aggro on a player. The aggro rule broke 3 GameTests because vanilla's mock player always reports isCreative() and
  mobs drop creative targets — added a survival mock (`gametest/TestPlayers`).
- **Tooling:** game moved to JetBrains Runtime with enhanced class redefinition (new methods/fields hot-swap live,
  verified in the real game); `deploy-prism.sh --launch` restarts straight into the world. Found a CRLF bug in
  `hotswap.sh` (baseline never updated after swaps) while verifying a swap-back.
- **Lesson:** loops in per-frame client code need a termination argument in review (or an iteration cap), since
  GameTests never run the renderer; check the stuck process before killing it (the only `cmd.exe` running was the
  desktop app's, not the script's).
