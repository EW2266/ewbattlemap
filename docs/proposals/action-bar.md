# Proposal: action bar (user request 2026-12-18) — built 2026-12-18, playtest pending

"Make a UI to select actions. The user can only use actions that come from their main hand or off hand."

## User decisions (2026-12-18)
- **Layout:** a bar of action buttons in the your-turn panel (item icon, name, cost). Click a button or press its key (QWER ASDF and
  Space since 2026-12-19; was 1-9),
  then click a target in the top-down view. Shown only on your turn.
- **Ranged:** auto-aim. With a ranged action selected, clicking a target makes the player face it and fire a
  full-strength shot (ammo and durability used as in vanilla). Hit or miss: vanilla flight, or EW's D20's dice.
- **Actions in v1:** Attack / Shoot / Throw, Use item, Shield: Dodge, Off-hand attack. Always there: Dash, End turn.
- **Swapping items** (hotbar, swap hands): always free. The bar updates to whatever is in your hands.
- Open: mace fall attack (below).

## Actions (built from the two hands, both checked by the server)
| Action | Shown when | Cost | Target |
|---|---|---|---|
| Attack | main hand is anything (empty = unarmed) | Action | creature within reach (walks there first, as now) |
| Shoot | main or off hand bow/crossbow, with ammo (crossbow: loaded or ammo to load) | Action | creature in line of sight |
| Throw | trident, snowball, egg, wind charge, splash/lingering potion in a hand | Action | creature or block |
| Use | food, drinkable potion, totem, ender pearl... in a hand (vanilla use) | Action | self (pearl: a block) |
| Dodge | shield in either hand | Action | self, until your next turn |
| Off-hand attack | a melee weapon in the off hand, after Attack this turn | Bonus Action | creature within reach |
| Mace smash (proposal) | mace in the main hand and a target 2+ blocks below you, within a jump | Action + the leap's movement | creature below |
| Dash | always | Action | — |
| End turn | always | — | — |

- The server checks every action against the hands at the moment it runs (no client trust). Using an item outside
  the bar in combat (right-click in first person) is refused on your turn unless it matches a bar action, and
  always off your turn (as shots already are).
- **Shooting now spends the action** (today only melee does: bug found 2026-12-18).
- **Rules hooks for EW's D20** (public API, so the engine stays vanilla): an event asking whether an off-hand
  attack is allowed (vanilla default: any weapon; D20: only Light weapons, SRD two-weapon fighting) and whether a
  creature is Dodging (D20: attacks against it have Disadvantage; vanilla default: no effect on damage).
- Later, other mods and KubeJS add actions to the same bar (design.md feature 3, Action registry).

## Firework rockets (user decision 2026-12-19)
A crossbow that fires a rocket with stars next (loaded, or held in the other hand) can target a block too
(`server/action/RocketBlast`). The client draws the 5-block circle and boxes everyone the blast would hurt (players red,
others orange). Vanilla damage; one action; the turn waits for the explosion; refused beyond the rocket's flight range.
Creatures outside the fight are hurt as well and join if they turn on a player. EW's D20 turns the blast into a DEX save.

## Mace fall attack (proposal, needs the user's OK)
Vanilla's smash needs a fall. In a turn: **Mace smash** appears when you hold a mace and a creature is 2+ blocks
below you within jump distance (e.g. you stand on a ledge). Selecting it and clicking the creature makes you leap
down onto it: the leap uses movement like walking (diagonal distance), the attack uses your action, and the fall
height gives vanilla's smash bonus (and Density). The vanilla wind-charge launch doesn't fit turns (throwing it uses
your action and you land before your next turn), so the ledge leap is the way to smash in a fight.

## Work split (workers by package, engine + D20)
1. Engine server: action registry + the built-in actions, checks against hands, costs, auto-aim shots/throws,
   Dodge state, mace leap; API events (off-hand allowed, dodging). GameTests.
2. Engine client: the bar in the turn panel, keys 1-9, target selection in the tactical view, cost greying.
3. EW's D20: Light-weapon rule for off-hand attacks, Disadvantage against Dodging creatures, off-hand attack damage
   without the ability modifier (SRD two-weapon fighting).
