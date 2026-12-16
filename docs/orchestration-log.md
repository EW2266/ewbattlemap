# Orchestration log

One entry per run: date, goal, pattern (subagents / workflow / team), agent count,
what worked, what broke, rough usage, lesson. (Earlier runs: `~/modpack/docs/orchestration-log.md`.)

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
