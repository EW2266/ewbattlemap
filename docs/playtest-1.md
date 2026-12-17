# Playtest 1 — first time in the client

Goal: see the turn-based encounter loop in a real client for the first time and find what feels wrong.
Nothing here is final; rough edges are expected. Write findings at the bottom (or just tell the lead).

## Start the game
From WSL, in the repo folder (close any other Gradle/Minecraft first; it needs ~3 GB RAM):

```bash
cd ~/ew-mods/ewbattlemap && tools/gradle.sh runClient
```

The title screen appears after ~30 s. You play as an offline dev player.

**Performance:** under WSLg the game renders in software (llvmpipe, CPU only; the d3d12 GPU driver failed to create
a GL context on 2026-12-16). Expect low FPS; set Render Distance 4–6 and Graphics: Fast. If it is unplayable, use
option B.

**Option B — Windows instance (real GPU):** in your Windows launcher make a NeoForge **21.1.268** (or any 21.1.x)
instance for Minecraft 1.21.1 and copy the jar into its `mods` folder:
`\\wsl.localhost\Ubuntu\home\ew2266\ew-mods\ewbattlemap\build\libs\ewbattlemap-0.1.0.jar` (rebuilt by `tools/gradle.sh build`).
The config file is then in that instance's `config/` folder.

**Either way**, create a new world:
**Survival** (mobs ignore creative players), **cheats ON** (for the commands below), any world type
(Superflat is easiest to see in).

Optional: switch to Peaceful → Easy at night or use `/summon minecraft:zombie ~5 ~ ~` to get a fight.

## What should happen
- A hostile mob that notices you (or a hostile mob you hit) starts **combat**: everything within 16 blocks freezes and
  initiative is rolled (chat shows the order). The first hit you swing at a mob outside combat does not land; it
  starts the fight.
- **HUD**: top-left the initiative list (round, each participant's initiative, name and HP; the one acting is
  highlighted). Bottom centre: on your turn "Your turn" with movement left, action / bonus action dots and key
  hints; otherwise "Waiting: X's turn".
- **Your turn**: you can walk up to 6 blocks (30 ft). When it runs out you stop. One melee attack uses your action.
  **R** = End turn, **G** = Dash (spends your action, doubles your movement). Keys can be rebound under
  Options → Controls → Key Binds → "EW's Battle Map". Turns time out after 60 s.
- **Mob turns**: the mob unfreezes, walks at most its Speed (zombie 15 ft = 3 blocks, skeleton 20/25 ft, spider
  more), may attack, then freezes again. Flying and swimming mobs are not limited yet.
- **Off your turn** you cannot move (camera still turns).
- Combat ends when no enemy is left: killed, or farther than 24 blocks (radius 16 + margin 8) from every
  player — you can walk away on your own turns. `/ewbattlemap encounter end` stops it at once.

## Commands (cheats on)
- `/ewbattlemap endturn`, `/ewbattlemap dash` — same as the keys.
- `/ewbattlemap encounter status` — list running encounters. `/ewbattlemap encounter end` — stop yours.
- `/ewbattlemap move status` — your movement state.

## Settings
`run/config/ewbattlemap-server.toml` (created on first world load): encounter radius, turn timeout, mob turn
length, surprise rule… Edit while the game is closed (FML also watches the file and reloads it when saved, untested here). Delete the file before
running GameTests again (the tests read it too).

## Please check
1. Does combat start when you expect (mob notices you / you hit a mob)? Anything that should have started it but didn't?
2. Frozen mobs: do they look frozen (no twitching, sliding, animation glitches, arrows hanging in the air)?
3. Your movement: stopping at the end of your budget — smooth, or rubber-banding/teleporting back?
   Jumping (costs 1 block for now)? Off-turn lock: any way to move anyway?
4. HUD: readable? Too big/small? In the way of anything? Missing information?
5. Keys R / G: do they work? Do they clash with anything you use?
6. Mob turns: too slow / fast (3 s each)? Do mobs stop at their Speed, and does it look OK when they do?
7. Damage is still vanilla (no dice or armor class yet) — just note if anything is very off.
8. Anything confusing in chat messages.

## Known limits (not bugs for this playtest)
- No attack rolls, AC or damage dice yet (data is loaded, combat doesn't use it).
- No top-down camera yet, no character sheet, players all use 30 ft speed.
- Flying/swimming mobs move freely on their turn. Mobs never Dash, so a slow mob (zombie 3 blocks) can't catch a
  player who walks 6 blocks a turn — kiting is easy for now.
- Group initiative: one roll per mob type.

## Findings
- 2026-12-16: freeze and End turn work. Combat started / stayed on with only neutral or friendly mobs around →
  fixed: only mobs hostile right now (monsters, or anything targeting a player) start or keep combat; hitting a
  cow is a normal hit. (design.md "Who counts as an enemy")
