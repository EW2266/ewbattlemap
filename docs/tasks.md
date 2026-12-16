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
- [x] dice: expressions, crits, d20 tests, attack vs AC / check vs DC (65 tests)
- [x] sheet: abilities, proficiency, skills, HP/temp/resist, death saves, mob/boss stat blocks (88 tests)
- [x] SRD 5.2.1 surprise as default + initiative advantage when hidden/Invisible (209 tests)
- [x] turn: initiative + tie-breaks, surprise rules, turn budget, movement ledger, encounter state machine (51 tests)

## M2b — Rules follow-ups (from M2 worker questions, lead decisions)
- [ ] Snapshot/restore for sheets & stat blocks (current/temp HP, death saves, legendary counters) — needed for saving
- [ ] StatBlock gets a level (default 1, configurable later); level 1 max HP = vanilla max_health of the entity
- [ ] Mob passive Perception = 10 + WIS mod by default, data override; mob skills from data
- [ ] StatBlock setters for AC / speed / max HP (buffs, boss phases)
- [ ] Conditions layer (incapacitated blocks legendary actions & reactions, paralyzed/unconscious auto-crit within 1 block,
      exhaustion, knock-out at 1 HP)
- [ ] Legendary actions vs pending resolutions: allow a boss's legendary-action projectile to hold the next turn
- [ ] Group initiative: identical creatures share one roll (InitiativeOrder.addWithTotal already supports it; server groups by entity type)
- [ ] Encounter RNG: fresh secure seed per encounter, logged; optional deterministic mode (world seed + counter)
- [ ] Jump cost value (placeholder 1.0 block) — decide in playtest

## M2c — Standard data (needs user decisions on HP scale + mob mapping)
- [ ] doing (W1 weapons, W2 armor): SRD 5.2.1 weapon + armor tables → data JSON (damage, properties, mastery, AC/Str/Stealth), cited to PDF lines
- [ ] doing (W3): Vanilla mob → stat block mapping (SRD creatures where they exist, own blocks otherwise), user approves the list
- [ ] Vanilla item → SRD weapon/armor mapping (swords, axes, bow, crossbow, trident, mace; leather…netherite armor, shield)

## M4 prep (when camera/UI work starts)
- [ ] Hot-reload dev loop: `.vscode/settings.json` (autobuild + hotCodeReplace auto), JBR 21 debug launch with `-XX:+AllowEnhancedClassRedefinition` (launch only, not jdt.ls), user test of `runClient` under WSLg (d3d12 present)

## M3 — Server encounters (doing, parallel with M2c)
- [ ] doing (W5): freeze service (server + client sync)
- [ ] doing (W6): encounter manager (start trigger, range, initiative, turns, mob turns, end)
- [ ] doing (W7): movement gate (ledger enforcement, off-turn lock, client input gating)

## M4 — client camera/UI, M5 — KubeJS integration
(planned after spikes)
