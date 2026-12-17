# EW's Battle Map (modid `ewbattlemap`)

**Repo layout (user decision 2026-12-16):** two separate repos under `~/ew-mods/`, folder = modid:
`~/ew-mods/ewbattlemap` (this mod, formerly "EW's Turnbase Engine" / `ewturnbase` in `~/turnbase-engine`) and
`~/ew-mods/ewd20` ("EW's D20", the fifth-edition rules mod, being split out — see `docs/proposals/three-piece-split.md`).
The orchestration log and spike reports keep the old name as history.

A NeoForge 1.21.1 mod: real-time exploration, and fights that become turn-based encounters
(entities in range freeze between turns), a tabletop-style action economy for players, mobs and
bosses, and a top-down tactical camera. Combat damage is vanilla; sheets, stat blocks and dice attacks are in EW's D20
(split step 3 done 2026-12-16). Built-in actions are vanilla only
(melee, bow/crossbow, move, dash, jump, use item, pick up, interact). Other mods and KubeJS add
actions (magic etc.) through a public action API. Intended for public release.

## This repo is also an experiment

Continues the AI orchestration experiment from `~/modpack` (lead agent + parallel subagents).
- The main session is **lead**: owns `docs/design.md` and `docs/tasks.md`, splits work, reviews.
- Workers get narrow tasks with **explicit file ownership** (one package / one doc each).
- Every task needs a **machine check** before review: `./gradlew build` (compiles + JUnit) and,
  for game behaviour, `./gradlew runGameTestServer`. UI/camera work needs a user playtest.
- Default 3–5 parallel workers. **Only one Gradle process at a time** (RAM): workers write code and
  run plain-Java unit tests only if told; the lead runs Gradle builds/GameTests.
- After each orchestration run, add an entry to `~/ew-mods/orchestration-log.md` (shared by both repos, outside git;
  pattern, agent count, what worked/broke, rough usage). The log is a deliverable.
- The Workflow tool needs explicit user opt-in; default to Agent subagents.

## Ground rules

0. **Vanilla Minecraft only (user rule, 2026-12-15).** This is a standalone mod, not tied to any modpack or
   setting. Only vanilla mobs, items, blocks and mechanics are supported for now. SRD content with no vanilla
   equivalent (e.g. pistols, muskets, spells, species) is parked in design.md "Later", not designed or built.
   Support for other mods comes later.

1. **From scratch (user rule, 2026-12-15).** No code from other mods, even open-source ones
   (Critfall, Initiative, Top Down View, …). Workers do **not** read other mods' source code or
   decompile their jars. Allowed sources: Minecraft/NeoForge sources and docs, Java/library docs,
   the SRD. Optional compat with other mods only through their public APIs, later.
2. **No D&D / Baldur's Gate branding, names, UI or art.** Rules content only from the SRD under its
   licence, with the required attribution (see design.md "Rules content").
3. **Verify APIs against source**, never from memory: NeoForge 1.21.1 / Minecraft sources come from
   the Gradle cache after `./gradlew build` (see `docs/dev-notes.md`). Cite file paths in findings.
4. Architecture layers (keep them separate, see design.md):
   `rules/` (plain Java, no Minecraft imports, JUnit-tested) → `api/` (public action API) →
   `server/` (encounters, freeze, enforcement) → `client/` (camera, UI). KubeJS is optional, compile-only.
5. **Rules questions are answered from `docs/reference/srd-5.2.1.txt`** (SRD 5.2.1, the rules base), citing the
   section and line. If the user states a rule that differs from SRD 5.2.1 (e.g. an older-edition rule), point it
   out with the quote and ask before implementing it. Ambiguous "GM decides" points go to the user as decisions.
6. Commits are authored as EW2266 only; no Claude co-author/attribution lines. Don't push or
   publish anywhere without asking.

## Machine constraints

WSL: ~11 GB RAM, 4 cores, user works on this PC by day. Gradle heap capped at 2 GB, no daemon,
no parallel. Run game tests only as check steps; never leave a game/server running.

## Layout

- `src/main/java/io/github/ew2266/battlemap/` — mod code (`rules/`, `api/`, `server/`, `client/`).
- `src/test/java/` — JUnit tests for `rules/`.
- `docs/design.md` (source of truth), `docs/tasks.md` (board), `~/ew-mods/orchestration-log.md` (outside this repo),
  `docs/spikes/` (research findings, one file per spike).
