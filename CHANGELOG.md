# Changelog

All notable changes to EW's Battle Map are listed here.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the project uses
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.1.0] - Unreleased

First alpha release, for Minecraft 1.21.1 with NeoForge 21.1.268 or later. Vanilla content only.

### Added
- **Languages.** English, Simplified Chinese, Traditional Chinese (Taiwan) and Japanese
  (our own translations).
- **Turn-based encounters.** Exploration stays real time. A fight starts the moment a hostile mob targets a player
  or a player attacks a hostile mob (that first hit is not landed for free; it can be made on the player's turn).
  Players and mobs within range (16 blocks by default) join the encounter. Mobs that wander into range later join it
  too. Passive and calm neutral mobs join as bystanders: they take turns but never keep the fight going.
- **Who counts as an enemy.** Monsters are hostile. Neutral mobs (wolves, iron golems, bees, endermen, piglins,
  spiders in daylight and others) and passive mobs count as enemies only while they target a player. Hitting a
  passive or calm neutral mob is not a fight: the hit lands in real time. The fight ends when no mob targets a player
  any more, when the players are gone, or when the enemies are dead.
- **Freeze.** Everything in the encounter except the acting creature is frozen between turns: AI, movement and
  projectiles. Entities outside the encounter keep running in real time.
- **Initiative and turns.** Turn order is decided by initiative rolls. Identical creatures (same mob type) share one
  roll. Each encounter gets a fresh random seed, written to the log. A projectile lands
  in its shooter's turn: the turn waits for it.
- **Action economy.** Each turn a player has a movement budget (6 blocks = 30 ft by default), one action and a bonus
  action slot. A melee attack spends the action (configurable). A player turn ends with the End turn key or after
  60 seconds. A mob's AI runs only on its own turn, for up to 3 seconds (1 second for passive mobs), and the turn
  ends soon after the mob attacks.
- **Actions you can see.** Every action from the bar plays out for at least 2 seconds: the bow is drawn, the mace swung
  in a leap, the fishing rod cast and the creature hauled in, the food eaten (vanilla's time if that is longer). It takes
  effect at the right moment of the animation. A dodging player stays behind the raised shield until
  their next turn, with a shield mark in the turn list. A mob loading or aiming a crossbow gets up to 3 more seconds to shoot.
- **Movement limits.** Players cannot move more than their budget per turn and cannot move outside their turn.
  Flying and swimming mobs are limited too (default fly speed 60 ft, swim speed 30 ft; the Ender Dragon is not
  limited); switching between walking, flying and swimming shares one budget.
  Walking mobs stop when their speed runs out (taken from their vanilla movement speed, e.g. zombie 25 ft,
  spider 45 ft) and can still attack.
- **Surprise.** A creature that hasn't noticed the other side when a fight starts is surprised: Disadvantage on its
  initiative roll (SRD 5.2.1; the classic "lose the first turn" rule is a config option). Attack a mob from behind
  to surprise it; a mob that ambushes you while you look away surprises you. Invisible creatures roll with Advantage.
- **Dash.** Spends the action and adds your speed to this turn's movement again.
- **Tactical camera.** A top-down camera that turns on when combat starts (configurable) and can be toggled any
  time. Scroll to zoom, right-drag to turn and tilt, middle-drag to move the view (middle-click: back to you), free mouse cursor and camera-relative WASD movement. Hover highlights the
  floor, mobs and usable blocks; a dotted path preview shows where you can walk with the budget left. Click to walk,
  attack or use a block (with a line-of-sight check).
- **Turn HUD.** On the left a turn list with each creature's head, health and effects, whoever acts now on top (hover a card for
  details); on the right the fight's messages, which fade (open chat to see older ones); and a your-turn panel with time
  left, movement left, action and bonus action.
- **Keys** (rebindable): `V` tactical camera, `R` end turn, `G` Dash. In the tactical view, on your turn or outside fights: `Q W E R A S D F` for
  the action buttons and `Space` to end the turn; hold Shift for what those keys normally do.
- **Commands.** `/ewbattlemap endturn`, `/ewbattlemap dash`; for operators `/ewbattlemap encounter status`,
  `/ewbattlemap encounter end [id]` and `/ewbattlemap move ...` (debug).
- **Server config** (`ewbattlemap-server.toml`, per world in `serverconfig/`): encounter radius, leave margin, turn
  time limits, late-join scan interval, projectile flight limit, player speed, base mob speed, fly and swim speed,
  surprise detection and rule, whether
  a melee attack spends the action. **Client config**: auto camera in combat, camera pitch and distances, path
  preview.
- **Public API for other mods** (NeoForge events in `io.github.ew2266.battlemap.api.event`): `CombatantStatsEvent`
  (initiative bonus, tie-breaker, walk/fly/swim speed, surprised, initiative advantage), `EncounterAttackEvent` (turn a hit into a miss or change the damage), and
  encounter lifecycle events (started, ended, round and turn start/end, participant joined/left, action spent).
  `BattleMapApi` looks up the encounter of an entity as a read-only view.
- **Optional EW's D20 support.** Install the separate EW's D20 mod for ability scores, character sheets, Armor Class,
  stat blocks and dice attacks. Battle Map works without it; combat damage is then vanilla.
- SRD 5.2.1 attribution (CC-BY-4.0) for the adapted turn rules.
- **Action bar.** On your turn the turn panel shows the actions your two hands allow: Attack, Shoot (bow, crossbow),
  Throw (trident, snowball, egg, wind charge, splash potion), Use (eat, drink), Dodge (shield), Off-hand attack
  (Bonus Action after Attack), Mace smash (leap down from a ledge), Jump, Dash and End turn. Click a button or press its key in
  the tactical view, then click a target; shots and throws are aimed for you. Click a hotbar slot to swap items.
  API: `EncounterView#isDodging`, `#isOffHandAttack`, `OffHandAttackEvent`.
- Shooting and throwing now use your action (first-person shots too); a Multishot crossbow uses it once.
- Firework rockets with stars can be aimed at a block as well as a creature. The tactical view shows the 5-block blast and
  marks everyone in it, you and your allies included. Damage is vanilla's.
- Ender pearls (Throw) and chorus fruit (Use) work on your turn: they cost the action, teleport you, and use no movement.
- Effects count per round in a fight. Potion effects, burning and hunger healing stand still while others take their turns;
  6 seconds of them pass at once when your turn starts, for mobs as well.
  Levitation lifts you by 6 seconds' worth then, and you hover in between.
- Lava, fire, campfires, magma, cactus, the void and drowning count per round too. Touching one deals one normal hit; if you
  are still in it when your turn ends, you take the rest of 6 seconds at once.
- Water, lava and fire near a fight stand still and spread 6 seconds' worth when a new round starts.
- Placing blocks, buckets, flint and steel, TNT and end crystals cost your action in a fight (new bar button: Place).
- Fishing rods: Pull moves a creature 2 blocks towards you for your action.
  API: `ItemCostEvent`, `RodPullEvent`.
- Fixed: a trident, arrow or dropped item could disappear while a turn went on. Nothing near a fight expires now.
  API: `RangedActionEvent`, so a rules mod can refuse a shot or throw out of range before anything is spent.
- **Actions outside fights.** The tactical view shows the bar there too: Attack, Shoot, Throw, Use, Place, Pull and Jump, free,
  with a short wait in between.
- **Shots over blocks.** If a block is in the way, Shoot and Throw arc over it (same damage). Rockets and wind charges fly straight.
- **Turn panel on the right.** The actions are listed from top to bottom at the right edge, out of the way of the hotbar.
- API: `RangedActionEvent`, `JumpDistanceEvent` and `RodPullEvent` are no longer `EncounterEvent`s (they are asked outside fights too).
- Click-to-walk goes through water: you wade, or swim at the surface, and climb out at a bank 1 block high. In the tactical view you
  stay afloat by yourself, also between turns. API: `CombatantStatsEvent.setSwimCost` makes swimming cost more movement.
- **Jump.** A new button on the bar: click it, then a landing spot, and you leap there, over holes, water, lava and blocks 1 high,
  up 1 block or down 3. It costs your Bonus Action and 2 blocks of movement however far you go (4 blocks at most; EW's D20
  uses your Strength). API: `JumpDistanceEvent`.
- Click-to-walk hops over 1-block holes, also outside fights (in a fight: the distance plus 1 block of movement, like any jump).
- The tactical camera passes through roofs, cave ceilings and treetops and hides them while they cover you (client config
  `cutaway`). You can click the floor below.
- Speed and Slowness change the movement you and mobs get per turn (+20% / -15% per level).

### Known limitations
- Hiding roofs in the tactical view works with the vanilla renderer only (with Sodium or similar the roof stays).
- No action API yet: other mods cannot add new actions (such as spells), and there is no KubeJS support yet.
- Reactions, opportunity attacks and Disengage are not implemented.
- Players in a fight cannot mount anything or glide with an elytra; wind charges only work from the action bar.
