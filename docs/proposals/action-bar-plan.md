# Action bar: build plan and ownership (lead, 2026-12-18)

Design and user decisions: `action-bar.md`. Contracts (lead-owned, do not change without asking the lead):
`server/action/ActionKind`, `ActionBarPayload`, `UseActionPayload`, `SyncedActionBar`, the registration in
`server/sync/SyncSetup`, `api/EncounterView#isDodging/#isOffHandAttack`, `api/event/OffHandAttackEvent`.

## Lead decisions (cross-worker)
1. **One choke point per cost.**
   - ATTACK from the bar: the client walks into reach (existing `TacticalInteraction` path), then sends the
     **vanilla attack** (as clicking a mob does today). The action is spent where it is today
     (`EncounterManager.onPlayerAttack`). `ActionHandler` never spends for ATTACK; the bar only offers it.
   - SHOOT/THROW: the spend moves to the **projectile spawn hook** (`CombatEncounter.onProjectileSpawn`), so
     first-person shots also spend (bug: today shots are free). One spend per **use**: projectiles spawned by the same
     owner in the same tick (Multishot: 3 arrows) share one spend; a later projectile with no action left is cancelled
     with "no action left". Bar SHOOT/THROW run the vanilla item use server-side (auto-aim) and let the hook spend.
   - DASH and END_TURN delegate to `EncounterManager.requestDash` / `requestEndTurn` (reuse TurnActionHandler's
     messages).
   - USE spends the action when the use completes (`LivingEntityUseItemEvent.Finish` for eat/drink, or right after an
     instant use). Starting an item use with no action left on your turn is refused (`LivingEntityUseItemEvent.Start`
     cancel); off your turn it is refused.
   - DODGE spends the action and sets the Dodging flag until the start of that creature's next turn.
   - OFFHAND_ATTACK spends the Bonus Action, only after ATTACK this turn (track "attacked this turn" on the encounter),
     and only if `OffHandAttackEvent` allows it.
   - MACE_SMASH spends the action plus movement (below).
2. **Keys.** In the tactical view on your turn, keys 1-9 pick bar actions (the hotbar keys are consumed then). Items
   are swapped by **clicking a hotbar slot** with the free cursor (tactical view), the F key (swap hands) as vanilla,
   or in first person as vanilla. Outside the tactical view, 1-9 stay the hotbar and the bar is click-only.
3. **Off-hand attack mechanism.** Swap main and off hand for one hit, server-side; held-item attribute modifiers only
   refresh in `LivingEntity.detectEquipmentUpdates` (tick, LivingEntity.java ~L2581), so the worker must refresh
   ATTACK_DAMAGE/ATTACK_SPEED modifiers by hand around the hit and restore them, and make the hit at full strength
   (reset the attack-strength ticker). `isOffHandAttack(player)` is true during that hit. GameTest with two different
   weapons asserting the damage.
4. **Mace smash mechanism.** `MaceItem.canSmashAttack` = fallDistance > 1.5 and not fall-flying (MaceItem.java L203);
   the bonus comes from `fallDistance` (L119-130). Server-side: target 2+ blocks below the player and within a leap
   (horizontal distance ≤ remaining movement, drop ≤ 10 blocks): move the player next to the target (on its level),
   set `fallDistance` to the drop, run the attack, reset `fallDistance` (no fall damage). Movement spent = horizontal
   cells walked (diagonal 1, as the grid). Deterministic and testable with mock players.
5. **Hands are checked on the server** for every action at the moment it runs; the bar entries are built from the
   hands too. The bar is resent whenever the hands or the turn budget change (cheap check each tick on the acting
   player; send only on change).

## Workers and ownership
- **W1 engine server:** new files in `server/action/` (except the contracts) + `ActionHandler` body; changes in
  `server/encounter/CombatEncounter.java`, `EncounterManager.java`, `EncounterEvents.java` (spend hooks, Dodge,
  attacked-this-turn, off-hand flag), `server/sync/TurnActionHandler.java` (reuse), lang keys in
  `assets/ewbattlemap/lang/en_us.json` under `ewbattlemap.action.*`; GameTests in a new
  `gametest/integration/ActionBarGameTests.java`.
- **W2 engine client:** `client/hud/` (bar in the turn panel, keys), `client/tactical/` (target selection for the
  selected action, hotbar slot clicks), `client/camera/` only if needed for input; lang keys under
  `ewbattlemap.actionbar.*` (append to en_us.json at the end; W1 appends `ewbattlemap.action.*` — the lead merges).
  Compile only; the screen needs the user's playtest.
- **W3 EW's D20 (`~/ew-mods/ewd20`):** off-hand rule (SRD two-weapon fighting: Light weapons only; the extra attack
  adds no ability modifier to damage unless negative), Disadvantage on attacks against a Dodging creature. Seams:
  `D20Services.registerDodgeCheck(Predicate<Entity>)` and `registerOffHandAttackCheck(Predicate<Entity>)` (fakeable in
  D20 GameTests), registered from `compat/battlemap/BattleMapCompat` through `BattleMapApi.encounterOf(e)`;
  `OffHandAttackEvent` listener in compat. The lead writes the joint tests after W1 lands.

## Checks
`tools/gradle.sh build` in each repo (workers may run it; the lock serializes). GameTests are run by the lead only.

## Result (2026-12-18)
All three workers done; engine 69/69 GameTests (6 new in `ActionBarGameTests`), D20 51/51 (4 from W3, plus the lead's
joint `engineDodgeGivesDisadvantage`). Deviations: the mace leap is charged as straight-line horizontal distance
(the movement gate charges the teleport); ender pearl/totem not offered (pearls are cancelled while gated); keys 1-9
are not consumed when the bar is empty; Esc cancels a selection instead of pausing. User decision (2026-12-18): no
vanilla weapon is Light in EW's D20 for now, so off-hand attacks are refused with D20 installed (engine alone: allowed).
