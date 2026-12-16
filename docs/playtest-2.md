# Playtest 2 — tactical camera, hover highlight, path preview, click-to-move

Windows Prism instance "1.21.1 NeoForge" (with the debug JVM argument, so fixes can be hot-swapped while you play).
Survival world, cheats on. Nothing here has run in a real game yet.

## Controls
- **V** — tactical camera on/off (it also turns on by itself when combat starts, and off when it ends).
- **Scroll** — zoom. **Right- or middle-drag** — rotate the camera.
- **WASD** — walk relative to the camera; you face where you walk.
- **Left click**:
  - on a floor block → walk there along the dotted path;
  - on a mob → attack it (walks next to it first if it is out of reach);
  - on a chest / door / lever / button… → use it (walks there first if needed).
- **Right click** (no drag) or **WASD** — stop walking a clicked path.
- In combat the usual keys still work: **R** end turn, **G** Dash.

## What you should see
- The mouse cursor is free while the camera is on; clicks never break blocks or attack by themselves.
- Hover: white square on a floor you can reach (orange if it costs more than the movement you have left), red box
  around hostile mobs, orange around other mobs, yellow box on usable blocks. It disappears when the mouse leaves.
- A dashed line from you to the hovered spot: green within your movement, orange beyond it, grey when it isn't
  your turn. Steps up cost 1 extra block (a jump), diagonals cost 1.4.

## Please check
1. Does the camera feel right: angle (60° down), zoom range, rotation direction and speed?
2. Under trees and roofs the camera gets pulled in (known, Tier 1) — how bad is it?
3. Are highlights and the dashed line drawn in the right place? Any flicker?
4. Click-to-move: does it walk the shown path, climb steps, drop off ledges, stop where it should?
   In combat: does it stop when movement runs out?
5. Attack and use by clicking, near and far. Behind a wall: it should walk around if it can get there this turn,
   otherwise say "Can't reach this turn".
6. Does the mouse stay free after Esc, inventory, alt-tab? Does V turn everything back to normal?
7. Anything that gets stuck (character keeps walking, camera won't turn off…).

## Known limits
- Camera collides with roofs/leaves (pulls in). No roof hiding yet.
- Riding uses vanilla controls.
- Hostile colour is a guess on the client (monsters or mobs that look aggressive).
- After dying mid-combat the camera doesn't come back on automatically (press V).

## Findings
- **Game froze as soon as combat started** (first try). Cause: the dashed path line was drawn by a loop that moved
  forward by a remainder that rounding could shrink to ~1e-17, so it never ended (render thread stuck, no crash
  report). Fixed with a loop that counts whole dash periods; stress-tested on 200k random paths.
- **Line of sight (user decision 2026-12-16):** no attacking or using through walls. If the target can be reached
  around the wall, the click walks there first — in combat only if that walk fits this turn's remaining movement,
  else "Can't reach this turn".
