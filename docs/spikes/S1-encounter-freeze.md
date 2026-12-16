# Spike S1 — Per-encounter freeze

Status: research done 2026-12-15 (source reading only, nothing run). All paths are relative to
`build/mcsrc/` (extracted MC + NeoForge 1.21.1 sources). Anything not checked in source says **UNVERIFIED**.

Goal: entities inside an encounter's range are frozen between their turns. Everything else
(other players, far mobs, redstone, block/fluid ticks) keeps running in real time.

## 1. Vanilla `/tick freeze` (TickRateManager)

- `net/minecraft/world/TickRateManager.java`
  - `tick()` L56-61: `runGameElements = !isFrozen || frozenTicksToRun > 0`.
  - `isEntityFrozen(Entity)` L63-65: `!runsNormally() && !(entity instanceof Player) && entity.countPlayerPassengers() <= 0`.
    In other words, everything freezes except players and entities that carry a player.
- **The state is global for the whole server.** `ServerLevel.tickRateManager()` returns
  `this.server.tickRateManager()` (`server/level/ServerLevel.java` L1361-1363). When the server
  is frozen, `ServerLevel.tick` also skips the world border, weather, time, block/fluid ticks and
  raids (L340-380, gated on `flag = runsNormally()`), and `ServerChunkCache` skips natural spawning
  (L351). Freezing a subset this way is impossible, and freezing the server would also freeze redstone.
- Per-entity decision in the server loop (`ServerLevel.java` L402-427): when
  `isEntityFrozen(e)` is true, the whole body is skipped. That means no `checkDespawn`, no
  `tickNonPassenger`, no `tickCount++` and no `setOldPosAndRot`.
- Client side: `ClientLevel.tickEntities` L283 has the same check. The sync is a single flag per
  client: `ClientPacketListener.handleTickingState` L588-594 sets `tickRate` and `frozen` on the
  client level's manager (sent by `server/ServerTickRateManager.java` L32-37, L113-118). Rendering
  uses it at `LevelRenderer` L1040 (`getGameTimeDeltaPartialTick(!isEntityFrozen(entity))`) and
  `GameRenderer` L1244. `DeltaTracker.Timer.getGameTimeDeltaPartialTick` (`client/DeltaTracker.java`
  L114-120) returns partialTick 1.0 for frozen entities. That is how vanilla avoids render jitter.
- **Reuse:** the method is not an extension point. The instance is created by the server and is not
  per-level or per-entity, so swapping it would need a mixin. We can still *mirror* its rule
  (exempt `Player` and player-carrying vehicles) in our own predicate.

## 2. NeoForge: cancelling an entity's tick

- `net/neoforged/neoforge/event/tick/EntityTickEvent.java` L28-42: **`EntityTickEvent.Pre` implements
  `ICancellableEvent` in 21.1.** Cancelling it skips `Entity#tick()`, and `Post` is not fired.
  It fires on **both logical sides** for **all entity types**, not only living ones. The javadoc in
  `EventHooks.java` L960 ("head of LivingEntity#tick") is misleading. The real call sites are:
  - `server/level/ServerLevel.java` L776 (`tickNonPassenger`)
  - `client/multiplayer/ClientLevel.java` L301 (`tickNonPassenger`)
  - `world/entity/Entity.java` L2050 (`rideTick`, for passengers)
- **These still run when Pre is cancelled** (server, `ServerLevel` L402-427 and L769-785):
  - `checkDespawn()` L409. `Mob.checkDespawn` (`Mob.java` L745-770) can still discard a
    non-persistent mob more than 128 blocks from the nearest player. The random despawn needs
    `noActionTime > 600`, which stops growing while frozen (it is incremented at L774, inside
    `serverAiStep`). We can block it with `MobDespawnEvent` (hook at L746).
  - `setOldPosAndRot()` L770 and `tickCount++` L772. These run *before* the event.
  - Passengers are still ticked (L781-783). Each one fires its own Pre via `rideTick`, but
    `rideTick` first does `setDeltaMovement(Vec3.ZERO)` (`Entity.java` L2048) and, after the event,
    `positionRider` (L2054-2056).
  - Entity tracking: `ChunkMap` L1173-1174 still calls `ServerEntity.sendChanges()`. With an unchanged
    position it only sends periodic keep-alive moves (every 60 ticks, teleport after 400;
    `ServerEntity.java` L121-153). It sends velocity only when it changes, and `hurtMarked` (L223-225)
    still sends a velocity packet after knockback.
- **These stop for the frozen entity**, because all of them live inside `tick()`:
  - `Entity.baseTick` (`Entity.java` L434-485): portal processing L448, fluid pushing L455, fire
    countdown and burn L462-471, lava damage L481, void check L485.
  - Movement, gravity and fall damage: `LivingEntity.aiStep` L2721+ → `travel` (L2821) → `move` →
    `checkFallDamage` (`Entity.java` L671).
  - `LivingEntity.baseTick` (L395-505): suffocation L414-415, air and drowning L436-456,
    `hurtTime--` L473, `invulnerableTime--` L476-478, `tickDeath` L480-481, `tickEffects` L502
    (potion durations and periodic effect damage), and the O-field copies L396 and L503-505.
  - All mob AI, in `Mob.serverAiStep` (`Mob.java` L773+): sensing L777, goal and target selectors
    L781-792, navigation L797, `customServerAiStep` L800 (brain-based mobs and boss logic), and the
    move/look/jump controls L804-808.
  - Item use countdown: `LivingEntity.tick` L2455 → `updatingUsingItem` → `useItemRemaining--` L3160.
  - Boss bars: Wither progress is updated in `customServerAiStep` (`WitherBoss.java` L264, L352), so
    the bar goes stale while frozen. The Ender Dragon bar is updated by `EndDragonFight`
    (L448, ticked from `ServerLevel` L396-398), which is not tied to the dragon's tick.
- **These still act on a frozen entity from outside:** `hurt()` (damage applies immediately),
  knockback and `push()` (`Entity.java` L1529, called from other entities' `pushEntities`,
  `LivingEntity.java` L2891). Both add to `deltaMovement`, which has no friction while frozen and is
  released all at once on unfreeze. Pistons and explosions also still affect it (UNVERIFIED in detail).
- **AI timers based on game time will jump** after a long freeze: `MeleeAttackGoal` L36,
  `PathNavigation` L92 and L327, `StopAttackingIfTargetInvalid` L54 (200-tick give-up),
  `Brain` L429-454 (memory expiry). These are probably harmless, but a mob may drop its target
  after a freeze longer than 10 seconds.

## 3. Projectiles and mobs mid-attack

- Projectile flight is entirely in `tick()`. Freezing with Pre-cancel stops them in mid-air with
  `deltaMovement` kept, and flight resumes exactly on unfreeze:
  - `AbstractArrow.tick` L168-300 (gravity, `setPos` L300, `tickDespawn`/`life++` L331-332)
  - `ThrowableProjectile.tick` L45-72 (snowball, egg, pearl, potion)
  - `AbstractHurtingProjectile.tick` L75-112 (fireballs, wither skulls, wind charges; acceleration L106)
  - `ThrownTrident.tick` L57 (loyalty return)
  - also `FireworkRocketEntity` L107, `PrimedTnt` L91 (fuse), `FallingBlockEntity` L129, `ItemEntity` L131
- **Hit detection is also in the projectile's own tick.** A frozen arrow does not hit an entity
  that walks into it. On unfreeze it ray-casts from where it is, so a target that moved away is missed.
- **Clients simulate projectile flight too.** None of those movement paths are gated on
  `isClientSide` (arrow `setPos` L300, throwable L72, hurting projectile L77 explicitly allows the
  client). The server only re-syncs arrows and tridents every 20 ticks and fireballs and snowballs every 10
  (`EntityType.java` L202, L461, L633, L691). So **if the client keeps ticking, a server-frozen
  arrow visibly flies on and then snaps back.** The client must freeze them too (section 4).
- Mobs mid-attack: everything below lives in `tick()`, so it pauses and resumes intact.
  - Melee cooldown: `MeleeAttackGoal` L145 (`ticksUntilNextAttack`)
  - Bow draw and fire: `RangedBowAttackGoal` L131-138 (`getTicksUsingItem`, `--attackTime`)
  - Creeper fuse: `Creeper.tick` L133-153 (`oldSwell` L135, `swell += i` L146, `explodeCreeper` L153)
  - Brain-based attacks (warden, piglin) are in `customServerAiStep`.
  - **Design question for lead:** during an acting entity's turn, do *its own* projectiles fly
    live? Arrows fired by the actor would otherwise freeze the instant they leave the bow.

## 4. Client appearance

- With Pre also cancelled on the client, position stays still, because `ClientLevel.tickNonPassenger`
  L297-298 runs `setOldPosAndRot()` (`Entity.java` L1472+) before the event. Then `xo == x` and
  render interpolation is a no-op.
- **These would still flicker**, because their "old" copies are refreshed only inside `tick()`.
  If they differ at the moment of freeze, the renderer lerps between two fixed values with a varying
  partialTick every frame:
  - `yBodyRotO` / `yHeadRotO` (`LivingEntity` L504-505)
  - `oAttackAnim` (L396)
  - `walkAnimation` `speedOld` (`WalkAnimationState.java` L14-34; the field is `public final` at L200)
  - creeper `oldSwell`
  - Fix: snap them once at freeze, client-side: set `yBodyRotO = yBodyRot`, `yHeadRotO = yHeadRot`,
    `oAttackAnim = attackAnim` (check field access, may need an access transformer, UNVERIFIED), and
    call `walkAnimation.setSpeed(0)` then `update(0, 1)` (legs stop in place).
- `tickCount` keeps increasing (L298), and the renderer uses it for bob and ageInTicks
  (`LivingEntityRenderer` L200, L223-224). Idle animations keep playing (blaze rods, ghast tentacles).
  Optional fix: `tickCount--` inside our cancelled Pre handler on both sides, which gives vanilla
  freeze semantics.
- **Hurt tint and death:** `hurtTime--` and `tickDeath` are in `baseTick`. A frozen mob that gets hit
  stays red-tinted on the client, and a killed frozen mob never finishes dying or gets removed
  (the server removes it at `deathTime >= 20`, L565-570). → **Never freeze `isDeadOrDying()` entities.**
  Option: decrement `hurtTime` client-side ourselves.
- **Lerp queue:** `LivingEntity.lerpTo` (L2971+) only stores a target. It is consumed in `aiStep`
  L2731-2733, so server teleports of a frozen living entity don't show until unfreeze. `lerpSteps`
  is `protected` (L227). A workaround is to `setPos(lerpTargetX/Y/Z())` (public, L2981+) in our
  handler. Arrows (`AbstractArrow.lerpTo` L153) and plain `Entity.lerpTo` (L2202) set position immediately.
- **Sync:** we need our own S2C payload (NeoForge `RegisterPayloadHandlersEvent`) that sends each
  tracking client the set of frozen entity IDs, plus delta updates. On `EntityTickEvent.Pre`
  (client), if `level.isClientSide` and the ID is in the set, cancel. Snap the O-fields on the
  transition. The vanilla ticking-state packet cannot express a subset.

## 5. Holding players in place (facts only; S2 goes deeper)

- Cancelling Pre for a `ServerPlayer` is **wrong**. It only skips `ServerPlayer.tick()`
  (`ServerPlayer.java` L510-545: gameMode, container sync, advancements, attribute updates).
  The real player tick is `ServerGamePacketListenerImpl.tick` L266 → `ServerPlayer.doTick` L568-571 →
  `Player.tick`, which does not go through `EntityTickEvent`. `PlayerTickEvent.Pre`
  (`event/tick/PlayerTickEvent.java` L39) is **not** cancellable. Movement itself is client
  authoritative and arrives via `handleMovePlayer` (SGPLI L872-1000).
- Options visible in source:
  1. **Attribute modifiers.** `MOVEMENT_SPEED` (`Attributes.java` L114-116), `JUMP_STRENGTH` (L80-81)
     and `GRAVITY` (L74-75) are all `setSyncable(true)`. A transient modifier zeroes walking and
     jumping on the client. It does not stop knockback, falling, ender pearls, elytra or riptide.
  2. **Teleport-back.** `connection.teleport(...)` (SGPLI L1037-1060) sets `awaitingPositionFromClient`.
     `updateAwaitingTeleport` (L1003-1021) then **ignores all move packets until the client
     acknowledges** and resends every 20 ticks. This is authoritative, but you see rubber-banding.
  3. **Client input lock.** `MovementInputUpdateEvent` (`neoforge/client/event/MovementInputUpdateEvent.java`,
     fired at `LocalPlayer` L744) lets us zero `Input.forwardImpulse/leftImpulse/jumping/shiftKeyDown`
     (`client/player/Input.java` L9-16). It is smooth but client-trusted, so pair it with 1 or 2 on the server.
  - Watch out: airborne pinning (`GRAVITY` 0 or teleport into the air) can trigger the
    "floating too long" kick (SGPLI L270-275, `clientIsFloating`) unless the server allows flight
    or the player `mayFly()` (L961-969).
  - The move-packet "moved too quickly" check is skipped while the server is frozen (L907). That
    vanilla exception does not apply to us.

## 6. Damage, effects, hunger and environment

| Thing | Frozen mob/projectile (Pre cancelled) | Player in encounter (not tick-frozen) |
|---|---|---|
| Incoming damage (`hurt`) | applies immediately | applies |
| Post-hit i-frames (`invulnerableTime`) | **never decays** (L476-478), so later hits with amount ≤ lastHurt are rejected (L1190-1193) | decays (`ServerPlayer.tick` L513-514) |
| Potion durations and poison/wither/regen | paused (`tickEffects` L502) | keep ticking |
| Fire burn and countdown | paused (`Entity` L462-471) | keeps burning |
| Lava, suffocation, drowning | paused (L481; LivingEntity L414, L436) | keep hurting |
| Fall damage, gravity | paused (in `move`) | normal |
| Hunger, regen | n/a | keeps ticking (`Player.tick` L292) |
| Knockback, pushes | accumulate in `deltaMovement`, burst on unfreeze | normal |
| Death animation and removal | **stalls** | normal |

- I-frames fix: `LivingIncomingDamageEvent.setPostAttackInvulnerabilityTicks(0)`
  (`neoforge/event/entity/living/LivingIncomingDamageEvent.java` L85 → `DamageContainer` L130;
  applied at `LivingEntity` L1202) for encounter participants. Turn-based combat doesn't want i-frames anyway.
- Turn-based durations (effects "per round") are a design choice. For players there is no hook to
  pause effect durations short of re-applying them each tick (UNVERIFIED that no such event exists;
  `MobEffectEvent` was not inspected in depth).

## Options compared

| Option | Subset? | Client still? | Cost / risk |
|---|---|---|---|
| A. Global `/tick freeze` (`ServerTickRateManager.setFrozen`) | no, whole server incl. redstone | yes, built in | Rejected: violates the per-encounter decision. |
| B. **Cancel `EntityTickEvent.Pre`** on server + client, synced ID set | yes | yes, with O-field snap | No mixins. Needs our payload plus fix-ups (death, i-frames, velocity, despawn). |
| C. `Mob.setNoAi(true)` (`Mob.isEffectiveAi` L1421-1422) | yes | no: gravity, physics, effects, projectiles still run | Only stops AI. Too weak on its own. |
| D. Mixin on `TickRateManager.isEntityFrozen` / level loops | yes | yes (could reuse the partialTick=1 path) | Fragile and needs mixins. The vanilla render path would still need a client flag per entity. |

## Recommendation

**Option B**: an `EncounterFreeze` service in `server/` that holds the frozen-ID set per encounter.

1. **Server `EntityTickEvent.Pre` handler.** Cancel when the entity is a participant, frozen
   (not the actor), `!(e instanceof Player)`, `e.countPlayerPassengers() == 0` (mirrors vanilla
   L64) and `!(e instanceof LivingEntity l && l.isDeadOrDying())`. Optionally `tickCount--`.
2. **Projectiles** spawned by or inside the encounter join the frozen set, except (lead decision)
   while their owner is acting.
3. **On freeze:**
   - store `deltaMovement`;
   - on living entities, zero it each tick while frozen, so knockback and pushes don't accumulate;
   - restore or keep it on unfreeze (projectiles keep their stored velocity; for mobs, knockback is
     a design choice).
4. **Participants take no i-frames:** `LivingIncomingDamageEvent` → `setPostAttackInvulnerabilityTicks(0)`.
5. **Despawn:** cancel via `MobDespawnEvent` for participants.
6. **Client sync:** S2C payload with the frozen ID set. The client Pre handler cancels the same IDs
   and snaps the O-fields and walk animation on transition. Handle the hurt tint (`hurtTime--`) and
   lerp targets.
7. **Players:** never tick-frozen. Combine a client input lock and transient speed/jump modifiers
   with server-side enforcement (teleport-back as the hard stop). Details in S2.
8. **Machine check (GameTest):**
   - a frozen zombie's position and `swell`/`attackTime` are unchanged after N ticks;
   - a frozen arrow keeps its position and velocity;
   - an unfrozen mob 40 blocks away keeps moving;
   - a redstone clock keeps toggling.

**Risks**
- Other mods' entities that do work outside `tick()`, or that tick via their own scheduler
  (UNVERIFIED, cannot inspect).
- Multipart entities: `PartEntity` is skipped in the loop (L421). Whether the Ender Dragon or modded
  bosses freeze cleanly is UNVERIFIED.
- Client visuals depend on field access for the O-fields (possible AT).
- Velocity accumulation and game-time AI timers cause small post-freeze glitches.
- Players need a separate, client-trusted plus server-enforced mechanism.
- Effects, fire and lava still hurt players between their turns, while frozen mobs are immune.
  Turn fairness has to be designed.
- Entities leaving the entity-ticking range already aren't ticked (L410), which is harmless.
