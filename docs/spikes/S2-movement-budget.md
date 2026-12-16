# Spike S2 — Movement budget for client-authoritative players

Status: research only, nothing was run (no Gradle, no game). Sources: extracted MC 1.21.1 + NeoForge
sources in `build/mcsrc/`. All paths below are relative to `build/mcsrc/net/`. "UNVERIFIED" = read
from source but not tested in game, or not readable from source alone.

## 1. How player movement reaches the server

**Client side.** `minecraft/client/player/LocalPlayer.java`
- `tick()` (235-253): when riding, sends only `ServerboundMovePlayerPacket.Rot` + `ServerboundPlayerInputPacket`
  (+ `ServerboundMoveVehiclePacket` if it controls the vehicle). Otherwise it calls `sendPosition()`.
- `sendPosition()` (266-310): sends `Pos`/`PosRot`/`Rot`/`StatusOnly` when moved > 2e-4 or every 20 ticks
  (`positionReminder`). The client sends absolute coordinates, so the client is authoritative for position.

**Server side.** `minecraft/server/network/ServerGamePacketListenerImpl.java`
- `handleMovePlayer` (872-1001):
  - invalid values → disconnect (874-875)
  - `updateAwaitingTeleport()` (885, body 1003-1020): while a server teleport has not been acked, **every move
    packet is ignored** (rotation too), and the teleport is re-sent every 20 ticks.
  - When the player is a passenger, only the rotation is applied (893-895).
  - **"moved too quickly"** (913-923): `d10 - d9 > 100 * packetsThisTick` (300 with elytra). `d10` is the squared
    distance from `firstGood*`, the position at tick start. Skipped for the singleplayer owner, while
    changing dimension, and for elytra when the gamerule `RULE_DISABLE_ELYTRA_MOVEMENT_CHECK` is on.
    Action: `teleport(current pos)` and return.
  - Jump detection (930-933): on ground → `!packet.onGround` with dy > 0 calls `player.jumpFromGround()` on the
    server. That fires NeoForge `LivingEvent.LivingJumpEvent` (`minecraft/world/entity/LivingEntity.java`
    2181-2193, `neoforged/neoforge/common/CommonHooks.java` 408), but only if jump power > 1e-5.
  - Replays the move with `player.move(MoverType.PLAYER, delta)` (936). **"moved wrongly"** (946-953): residual
    error > 0.0625 (sqrt 0.25 block). Not checked in creative or spectator. Vertical error is always zeroed
    (`if (d7 > -0.5 || d7 < 0.5) d7 = 0`, 939-941, which is always true).
  - Accept (955-994) → `absMoveTo`, fall damage, `checkMovementStatistics`, `lastGood* = pos`.
    Reject (995-998) → `teleport(d3,d4,d5)`, i.e. back to the pre-packet position.
    "Moved wrongly" is rejected unless the old box was already inside a collision (956-958); a move into a
    new collision is always rejected (`isPlayerCollidingWithAnythingNew`, 1023-1035).
- `teleport(x,y,z,yaw,pitch[,relative])` (1037-1060) is vanilla's correction mechanism:
  - sets `awaitingPositionFromClient` and increments the teleport id
  - does `player.absMoveTo`
  - sends `ClientboundPlayerPositionPacket`.
- `ServerPlayer.teleportTo(x,y,z)` (`minecraft/server/level/ServerPlayer.java` 1524-1526) is the public wrapper.
  It uses `RelativeMovement.ROTATION`, so the camera/look direction is kept (important for the top-down camera).
- Ack: `handleAcceptTeleportPacket` (501-526). It only clears the awaiting state when `id == awaitingTeleport`
  (the latest one). The client acks and then sends a `PosRot` (`minecraft/client/multiplayer/ClientPacketListener.java`
  664-734). Absolute (non-relative) X/Y/Z **zeroes the client's velocity** (712-713).
- While a teleport is pending, block use is refused (`awaitingPositionFromClient == null` check, 1141).
- Per-connection `tick()` (256-316) does, in order:
  1. `resetPosition()`: `firstGood = lastGood = current pos` (262, 331-338)
  2. `player.doTick()` (266). This is where `Player.tick` runs and fires `PlayerTickEvent.Pre/Post`
     (`minecraft/world/entity/player/Player.java` 257, 335; `ServerPlayer.doTick` 568).
  3. `absMoveTo(firstGood*)` (267). **Any reposition you make inside `PlayerTickEvent` is reverted here on the
     server** until the client acks. Don't enforce from `PlayerTickEvent`.
- Tick order (`minecraft/server/MinecraftServer.java`): `ServerTickEvent.Pre` (930) → levels tick (1052) →
  `getConnection().tick()` (1066, player connection ticks) → `ServerTickEvent.Post` (958).
  **`ServerTickEvent.Post` runs after the connection ticks**, so it is the clean hook for checks and corrections.
- **There is no NeoForge event in `handleMovePlayer`.** The only `*Move*Event` in NeoForge is the client-side
  `MovementInputUpdateEvent` (grep of `neoforged/`). Intercepting packets would need a mixin.

**Enforcing "≤ N blocks from turn start" without fighting anti-cheat.** The strategy is a post-hoc check plus
the same `connection.teleport` vanilla uses (920, 996):
- On turn start, record the start position and reset `spent = 0`.
- In `ServerTickEvent.Post`, for each acting player, measure the delta since the last accepted sample (section 3).
  - If `spent + delta ≤ budget + tolerance`, accept and remember it as the "last valid" position.
  - Otherwise call `player.teleportTo(lastValid)` (keeps rotation). Use the last valid sample rather than a
    computed clamp point: that position was already accepted by vanilla collision checks, so it is safe.
- **Teleport only on violation, never every tick, and not while your own correction is still pending.**
  - Every new teleport bumps the id. A stale ack is ignored (503), so at ping > 50 ms a per-tick teleport is never
    acked, and all movement and block use is dropped for as long as you keep sending.
  - `awaitingPositionFromClient` is private, so keep your own "correction pending" flag. Clear it when the server
    position equals the target again, or after a timeout. UNVERIFIED: the exact clear condition, test in game.
- Tolerance: add about 0.3–0.5 block over budget before rubber-banding. With client input gating (section 2), an
  honest client stops a little after the limit (latency + momentum), so a zero tolerance would rubber-band honest
  players. The server then clamps accounting to the budget.
- This does not trip vanilla's checks: a server teleport is a legitimate position set, and later move packets
  are measured from the new `lastGood` after the ack (517-519).

## 2. Client side: input gating and HUD

Events present in 21.1 (class files checked):
- `neoforged/neoforge/client/event/MovementInputUpdateEvent.java`: fired on the game bus, client only,
  not cancellable, exposes `getInput()`.
  - It fires from `LocalPlayer.aiStep()` right after `input.tick(...)` (`LocalPlayer.java` 743-744, via
    `ClientHooks.onMovementInputUpdate` at `neoforged/neoforge/client/ClientHooks.java` 580).
  - `Input` fields are public and mutable (`minecraft/client/player/Input.java`): `leftImpulse`, `forwardImpulse`,
    `up/down/left/right`, `jumping`, `shiftKeyDown`.
  - To gate movement: zero both impulses, set `jumping = false` and clear `up/down/left/right`. Boats read the
    **booleans**, not the impulses (`LocalPlayer.rideTick` 937-944, `boat.setInput(left,right,up,down)`).
  - Caveat: auto-jump sets `input.jumping = true` **after** the event (753-756). Also stop jumping via
    `JUMP_STRENGTH` or the server check.
  - Impulses map to `xxa/zza` in `LocalPlayer.serverAiStep` (687-692). `moveRelative` applies them relative to
    `getYRot()` (`minecraft/world/entity/Entity.java` 1397-1402).
- `ClientTickEvent.Pre/Post` (`neoforged/neoforge/client/event/ClientTickEvent.java` 24, 33): use them to
  update the predicted remaining budget.
- HUD: `RegisterGuiLayersEvent` (mod bus) / `RenderGuiLayerEvent.Pre/Post` (`client/event/RenderGuiLayerEvent.java`
  70, 85). A ground ring or path preview can use `RenderLevelStageEvent`.
- `InputEvent.Key`, `InputEvent.MouseButton.Pre` (cancellable), and `InputEvent.InteractionKeyMappingTriggered`
  (cancellable) exist (`client/event/InputEvent.java` 99, 214, 296). Use them for click-to-move and for
  blocking interactions off-turn.
- Predicted remaining budget: the client runs the same accumulator locally for a smooth display and gating. The
  server sends authoritative `spent/budget` via a custom payload at turn start, on corrections, and maybe every
  N ticks. UNVERIFIED: payload API details are out of scope here (see NeoForge networking docs).
- Soft stop: as remaining budget approaches 0, scale the impulses down (e.g. remaining < 0.5) to reduce
  overshoot from momentum. Ground friction then stops the player within a few ticks. UNVERIFIED: exact
  overshoot, measure in game.

## 3. Measuring distance spent

Vanilla classifies each accepted move in `ServerPlayer.checkMovementStatistics`
(`minecraft/server/level/ServerPlayer.java` ~1280-1330). The branches are: swimming, under water, on water,
climbable (dy > 0 only), on ground (sprint/crouch/walk), fall flying, else "fly". Passengers are skipped (1281).
This is a citable basis for our categories.

- **Metric:** accumulate the **horizontal path length** per server tick (sum of `hypot(dx,dz)` between
  consecutive accepted positions). Straight-line-from-start is cheaper but lets a player walk in circles for free
  and lets someone walk out and back for 0. Path length is the tabletop-like model.
  - Optional cap: also require `straightLine ≤ budget`, which is implied by path length.
  - Ignore deltas < ~0.01 block to filter jitter (client re-sends every 20 ticks anyway).
- **Jumps:** detect them server-side with `LivingJumpEvent` (fires from `handleMovePlayer` 931-933) and charge a
  flat cost from the design. Horizontal distance during the jump arc is still path length. Note the sprint-jump
  impulse (+0.2 horizontal, `LivingEntity.java` 2186-2189).
- **Falling** (dy < 0, not on ground): count horizontal only, vertical free. This is a design choice; a
  tabletop-like default is to not charge for the fall.
- **Knockback / explosions:** the server sets velocity, `markHurt()` (`Entity.java` 1572-1574) → `ServerEntity`
  sends `ClientboundSetEntityMotionPacket` (`minecraft/server/level/ServerEntity.java` 223-225). The resulting
  displacement then comes back as **ordinary client move packets** and is indistinguishable from walking.
  - Option A: open an "exempt window" of N ticks after `LivingKnockBackEvent` / damage with knockback, and don't
    charge moves until the player is on ground again.
  - Option B: cancel knockback in encounters (`neoforged/neoforge/event/entity/living/LivingKnockBackEvent.java`
    38, cancellable).
  - UNVERIFIED: explosions use a different path (`Explosion`), which needs its own check.
- **Ladders/vines** (`onClimbable`, `LivingEntity.java` 1610): horizontal movement is near 0, so climbing is free
  under a horizontal-only metric. Charge `|dy|` while `onClimbable()` if climbing should cost.
- **Swimming:** swimming in water has base speed 0.02 independent of `MOVEMENT_SPEED` (2230-2241), so it is
  slower anyway. Count path length (optionally ×2 as "difficult terrain").
- **Riding** (boats, horses, minecarts): `handleMovePlayer` ignores position for passengers (893-895). Vehicle
  movement arrives via `handleMoveVehicle` (398-470, own "moved too quickly/wrongly" checks; corrections via
  `ClientboundMoveVehiclePacket`).
  - Simplest v1: block mounting during an encounter with `EntityMountEvent` (cancellable,
    `neoforged/neoforge/event/entity/EntityMountEvent.java` 27), and/or dismount on join.
  - Otherwise, measure the root vehicle's position instead. UNVERIFIED: correcting a vehicle needs
    `ClientboundMoveVehiclePacket` / a teleport of the vehicle, and is not explored.
- **Elytra:** starts via the `START_FALL_FLYING` player command (`ServerGamePacketListenerImpl.java` 1517-1520).
  It has a looser speed check (300). Recommend forbidding it in encounters: call `stopFallFlying()` on the
  server and charge the horizontal path length if it happens anyway.
- **Ender pearl / chorus fruit / commands:** `EntityTeleportEvent.EnderPearl` (170), `.ChorusFruit` (221),
  `.TeleportCommand` (102), `.SpreadPlayersCommand` (123). All cancellable, in
  `neoforged/neoforge/event/entity/EntityTeleportEvent.java`.
  - Treat a pearl as an *action*, not movement: reset `lastValid` to the target and don't charge.
  - Command teleports (admin): reset the sample and don't charge.
  - Any server teleport not covered by an event (e.g. other mods calling `teleportTo`) shows up as a large
    one-tick jump. Heuristic: a delta > 5 blocks in one tick is probably a teleport, not walking, so log it and
    re-baseline. UNVERIFIED heuristic.

## 4. Freezing a player who is NOT on their turn

| Option | Effect | Leaks / side effects (source) |
|---|---|---|
| `MOVEMENT_SPEED` modifier `ADD_MULTIPLIED_TOTAL -1` (attribute: `minecraft/world/entity/ai/attributes/Attributes.java` 114-115, syncable) | Ground speed 0: `Player.getSpeed()` = attribute (`Player.java` 1614-1616); ground speed uses `getSpeed()` (`LivingEntity.java` 2428-2429) | **Air control is not affected**: air speed is 0.02/0.026 constant (`Player.java` 2277-2283). **Water base speed is 0.02** (`LivingEntity.java` 2231-2241). A sprint-jump still adds 0.2 horizontal (2186-2189). **FOV zooms in**: `(speed/walkingSpeed + 1)/2` = 0.5 (`minecraft/client/player/AbstractClientPlayer.java` 77). Fix on the client with `ComputeFovModifierEvent` (`neoforged/neoforge/client/event/ComputeFovModifierEvent.java` 26). |
| `JUMP_STRENGTH` → 0 (`Attributes.java` 80-81, range 0..32, syncable) | `getJumpPower()` = attribute × factor + jump boost (`LivingEntity.java` 2172-2174); `jumpFromGround` does nothing if ≤ 1e-5 (2183) | **Jump Boost effect still adds 0.1/level** (`getJumpBoostPower`, 2176-2178). Also stops swimming upward? UNVERIFIED (water "jump" uses a different path). |
| `GRAVITY` / `STEP_HEIGHT` (`Attributes.java` 74, 136) | Not needed for a freeze | — |
| Abilities flags (`minecraft/world/entity/player/Abilities.java`) | No "can't move" flag exists. `walkingSpeed` is only used for FOV and to set the base speed on NBT load (`Player.java` 838). Nothing else uses `getWalkingSpeed()` (grep) | Not useful as a freeze. |
| Client input gating (`MovementInputUpdateEvent`) | Clean, no FOV change, works for boats if the booleans are cleared | Client-only, so a modified client can ignore it. Auto-jump bypasses it (`LocalPlayer.java` 753-756). |
| Server teleport-back | Authoritative | **Don't do it every tick** (see section 1: ack id mismatch freezes all packets and block use). Velocity is zeroed on the client (`ClientPacketListener.java` 712-713). Use it only when drift > tolerance. |

**Recommended freeze** = client gating (primary, smooth) + `MOVEMENT_SPEED` -100% and `JUMP_STRENGTH` -100%
modifiers (with a FOV fix) + server drift check that teleports back only above about 0.5 block. Remove the
modifiers at turn start, and also on logout / encounter end. Modifiers persist in player NBT, so clear any
leftovers on login. UNVERIFIED: whether a transient modifier survives a relog; use `addTransientModifier`.

## 5. Click-to-move for the top-down camera

- Vanilla pathfinding is **`Mob`-typed end to end**:
  - `PathFinder.findPath(PathNavigationRegion, Mob, Set<BlockPos>, float, int, float)`
    (`minecraft/world/level/pathfinder/PathFinder.java` 37)
  - `NodeEvaluator.prepare(PathNavigationRegion, Mob)` (`NodeEvaluator.java` 26)
  - `PathfindingContext(CollisionGetter, Mob)` (`PathfindingContext.java` 17)
  - `WalkNodeEvaluator` reads `mob.getPathfindingMalus`, `maxUpStep`, `getBbWidth`, `onGround`, `isInWater`
    (`WalkNodeEvaluator.java` 55-127)
  - `PathNavigation(Mob, Level)` (`minecraft/world/entity/ai/navigation/PathNavigation.java` 62).
  - A `Player` cannot be passed.
- Possible: create an **unspawned dummy Mob** (any `PathfinderMob` type, never added to the level) and position
  it at the player. Then call `new PathFinder(new WalkNodeEvaluator(), maxNodes).findPath(new
  PathNavigationRegion(level, min, max), dummy, targets, ...)`.
  - The `PathfindingContext` uses the server path-type cache only on `ServerLevel`, else `null`
    (`PathfindingContext.java` 18-22). So it *looks* usable on the client. UNVERIFIED in game.
  - Size mismatch: the player is 0.6×1.8. Pick a dummy with a matching bounding box, or accept small errors.
  - UNVERIFIED: `onPathfindingStart/Done` hooks (`WalkNodeEvaluator.java` 41, 46) on an unspawned mob.
- Alternative: our own A* on a block grid in `rules/` (pure Java, tested), with a thin `server/`/`client/`
  adapter for "is this cell walkable". This gives full control (budget-aware cost, diagonal rules, a tabletop
  grid) and no dummy entity. That fits the from-scratch + `rules/` architecture.
- **Executing the path:** the player cannot be driven by `PathNavigation`. The client must steer: in
  `MovementInputUpdateEvent`, set `forwardImpulse`/`leftImpulse` toward the next waypoint relative to `getYRot()`.
  Either rotate the player yaw toward the waypoint, or decompose the direction into forward/left components so
  the camera yaw is unaffected. Set `jumping` for step-ups > step height.
  - The server still validates with the normal budget check, so a path never needs server trust.
  - The server can pre-validate the planned path length (send the path, server recomputes or bounds it).

## Recommendation

1. **Server-authoritative accounting** in `server/`, from `ServerTickEvent.Post` (after connection ticks, so
   corrections are not reverted, `MinecraftServer.java` 958 vs 1066):
   - horizontal path length per tick plus a flat jump cost via `LivingJumpEvent`
   - exempt windows for knockback, pearls and commands
   - on overrun > budget + 0.5, `teleportTo(lastValid)` once, with our own pending flag.
2. **Client input gating** in `client/` via `MovementInputUpdateEvent`. It mirrors the accounting for a smooth
   stop and the HUD, zeroes impulses + booleans + jumping, and disables auto-jump during turns (or sets
   `JUMP_STRENGTH` to 0).
3. **Off-turn freeze** = gating + `MOVEMENT_SPEED`/`JUMP_STRENGTH` −100% transient modifiers + a FOV fix +
   server drift teleport above 0.5 block.
4. **v1 bans** in encounters: mounting (`EntityMountEvent`), elytra start, pearls as free movement.
5. **Click-to-move:** own A* in `rules/` + client steering of the input impulses. The vanilla pathfinder via a
   dummy mob is a fallback.
6. Pure accounting logic (`MovementLedger`: add delta, classify, budget, dash ×2) belongs in `rules/` with JUnit.

### Risks
- Momentum/latency overshoot causes visible rubber-banding near the limit. Mitigate with soft-stop + tolerance;
  tune in game.
- A teleport storm at high ping if corrections are re-issued before the ack (section 1, line 503). This must be
  guarded.
- Knockback is indistinguishable from walking server-side without an exemption window. Explosions are UNVERIFIED.
- Unknown teleports from other mods. Covered by a big-delta heuristic (UNVERIFIED).
- In singleplayer the owner skips "moved too quickly" (918). Our own check doesn't depend on it.
- Off-turn freeze leaks in air/water via constant base speeds, so client gating + a drift check are still needed.
- Top-down camera: `teleportTo(x,y,z)` keeps rotation (`RelativeMovement.ROTATION`). Avoid the
  `connection.teleport(x,y,z,yaw,pitch)` overload with absolute rotation.
