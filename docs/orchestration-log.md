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
