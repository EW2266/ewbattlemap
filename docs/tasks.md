# Task board

Status: todo / doing (agent) / review / done

## M0 — Project skeleton
- [x] MDK 1.21.1 ModDevGradle template, modid `ewturnbase`, package `io.github.ew2266.turnbase`
- [x] `./gradlew build` passes on the empty mod (first build 15 min, then ~1 min)
- [x] JUnit wired for `rules/` + one GameTest so `runGameTestServer` is a usable machine check
- [x] `docs/dev-notes.md`: where the decompiled MC/NeoForge sources are, how to run checks

## M1 — Spikes (read-only research, one worker each, output `docs/spikes/Sx-*.md`)
- [x] S1 per-encounter freeze
- [x] S2 movement budget enforcement
- [x] S3 top-down camera approach (v1: events only; mixin into vanilla Camera only if playtest needs it)
- [x] S4 SRD licence + rules subset (base on SRD 5.2.1, CC-BY-4.0)

## M2 — Rules core (pure Java, parallel workers by package)
- [ ] dice + d20 checks
- [ ] ability scores / character sheet model
- [ ] action budget + turn state machine + initiative order

## M4 prep (when camera/UI work starts)
- [ ] Hot-reload dev loop: `.vscode/settings.json` (autobuild + hotCodeReplace auto), JBR 21 debug launch with `-XX:+AllowEnhancedClassRedefinition` (launch only, not jdt.ls), user test of `runClient` under WSLg (d3d12 present)

## M3 — Server encounters, M4 — client camera/UI, M5 — KubeJS integration
(planned after spikes)
