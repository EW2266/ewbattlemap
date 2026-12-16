# Spike S3: top-down tactical camera (research)

Status: research only. Nothing has been compiled or run yet. Sources are the NeoForge 1.21.1 and
Minecraft decompiled sources in `build/mcsrc/`. Paths below are relative to that folder and line
numbers are absolute. JOML 1.10.5 (the version in the Gradle cache) was checked with `javap`.
No other mod's code was read. Every statement about Sodium, Embeddium or Iris is **UNVERIFIED**:
it is inferred from what vanilla exposes, not from their code.

## 1. Camera placement

**Frame order** (`net/minecraft/client/renderer/GameRenderer.java`, `renderLevel` L1231-1290):

1. L1238 `pick(f)`: the vanilla crosshair target, computed from the **player's eyes**, not from the camera.
2. L1245-1247 `camera.setup(level, entity, detached = !cameraType.isFirstPerson(), mirrored, partial)`.
3. L1249 `getFov(camera, f, true)`. This fires `ViewportEvent.ComputeFov`, with the camera already set up.
4. L1250 `getProjectionMatrix(fov)`, then view bobbing and nausea are multiplied in (L1252-1269).
5. L1271 `resetProjectionMatrix`.
6. L1272-1276: the view matrix is the camera rotation only. `prepareCullFrustum(camera.getPosition(), …)` follows.
7. L1277 `levelRenderer.renderLevel(...)`.
8. L1279 `RenderLevelStageEvent` stage AFTER_LEVEL.

`mainCamera` is `private final` (L129) and exposed by `getMainCamera()` (L1387).

**`Camera.setup`** (`net/minecraft/client/Camera.java` L47-74):

- L53-56: posts `ViewportEvent.ComputeCameraAngles` and applies yaw, pitch and roll. This happens **before** the position is set.
- L57-61: the position is set to the entity's interpolated eye position.
- L62-69: if `detached`, it calls `move(-getMaxZoom(ClientHooks.getDetachedCameraDistance(..., 4.0F) * scale), 0, 0)`. This moves the camera backwards along its look vector.

`ComputeCameraAngles` (`net/neoforged/neoforge/client/event/ViewportEvent.java` L254) has only
`setYaw` (L279), `setPitch` (L295) and `setRoll` (L311). It **cannot change position**, and
because it fires before `setPosition` (L57), a position change made from it would be overwritten anyway.

**Distance:** `CalculateDetachedCameraDistanceEvent` (`.../client/event/CalculateDetachedCameraDistanceEvent.java`
L24, `setDistance` L73) is posted from `ClientHooks.getDetachedCameraDistance` (`.../client/ClientHooks.java` L374-378).
It sets the requested orbit distance, but that value is then clamped by collision:

- **`getMaxZoom`** (`Camera.java` L83-102) is `private`. It casts 8 rays (corners of a 0.1 cube) from the eye backwards with
  `ClipContext.Block.VISUAL` (L92) and shortens the distance to the closest hit.
- Effect: roofs, walls, cave ceilings and probably leaves pull the camera in towards the player.
  NeoForge has no event that disables this.

**Camera position API:** `move` (L104), `setRotation` (L117) and `setPosition` (L130/L134) are all
`protected`. The decompiled source already includes NeoForge's ATs, and NeoForge's own
`META-INF/accesstransformer.cfg` has no `Camera` entries.

**CameraType** (`net/minecraft/client/CameraType.java`) has three values: FIRST_PERSON, THIRD_PERSON_BACK and THIRD_PERSON_FRONT.
- It is set with `Options.setCameraType` (`net/minecraft/client/Options.java` L1578).
- F5 cycles it in `Minecraft.handleKeybinds` (`net/minecraft/client/Minecraft.java` L1939-1947). Tactical mode must re-assert the type every tick or consume the F5 key.
- In a detached camera type, the local player is rendered (`net/minecraft/client/renderer/LevelRenderer.java` L1013-1017: `camera.isDetached()`).
- The crosshair is drawn only in first person (`net/minecraft/client/gui/Gui.java` L436).
- The hand and held item are drawn only in first person (`GameRenderer.java` L951/L970).

**Options for free placement, from least to most invasive:**

| Option | Needs | Gives | Limits |
|---|---|---|---|
| A. Events only | THIRD_PERSON_BACK + `ComputeCameraAngles` (yaw, pitch 45-70°) + `CalculateDetachedCameraDistanceEvent` (zoom) | Orbit camera centred on the player's eye, adjustable rotation and zoom | Collision pulls the camera in under roofs and trees, so it jumps. It cannot pan away from the player. |
| B. AT + reposition in `ComputeFov` | AT: `public net.minecraft.client.Camera setPosition(Lnet/minecraft/world/phys/Vec3;)V`, and a `ComputeFov` handler that moves the camera when `usedConfiguredFov()` is true | Any position (pan, no collision). It runs after setup (L1249) and before the cull frustum (L1276), so culling and terrain use the new position. | A hack: it relies on the event's ordering, not its purpose. `ComputeFov` also fires from `renderItemInHand` (L938, `usedConfiguredFov=false`), so gate on that flag. `getFov` reads `getFluidInCamera()` (L879) before the move, so the underwater FOV tweak uses the old position. **UNVERIFIED at runtime.** No mixin. |
| C. One mixin in vanilla `Camera` | e.g. `@Inject` at TAIL of `Camera.setup` calling `setPosition`/`setRotation`, or `@ModifyReturnValue` on `getMaxZoom` to skip collision | Clean, intended for this | It is a mixin, but it targets a vanilla class, not renderer internals. Whether Sodium or Embeddium mixin into `Camera` is **UNVERIFIED**. |

Rotation: set yaw and pitch in `ComputeCameraAngles` for all options. In B and C the move does not depend on the player's look.

## 2. FOV and an "orthographic-ish" look

- **`ViewportEvent.ComputeFov`** (L327; `setFOV` L350, `usedConfiguredFov` L357) is fired from
  `ClientHooks.getFieldOfView` (L362-366) at the end of `GameRenderer.getFov` (L864-886).
  It changes FOV only.
- `ComputeFovModifierEvent` changes the sprint/speed modifier on top of that.
- **Projection:** `GameRenderer.getProjectionMatrix(double fov)` (L980-993) is a hard-coded
  `perspective(fov, aspect, 0.05F, getDepthFar())`:
  - The near plane is fixed at 0.05.
  - The far plane is `renderDistance*4` (L995-996).
  - **No NeoForge event lets you swap the projection** (for example to orthographic) or change the near plane.
- `RenderLevelStageEvent.getProjectionMatrix()` (L92) returns the **same mutable `Matrix4f`** instance that terrain layers use
  (`renderSectionLayer(..., projectionMatrix)` `LevelRenderer.java` L1280, dispatched per layer at L1348).
  Mutating it at AFTER_SKY would change terrain and entity projection. That depends on aliasing, the frustum has already been built
  (L1276), and the effect under Sodium or Iris is **UNVERIFIED**. Not recommended.
- **Pseudo-ortho:** set a narrow FOV (about 20-35°) in `ComputeFov` and push the camera further out (25-50 blocks).
  This looks close to isometric.
  - The cull frustum uses `max(fov, options.fov)` (L1276), so it is wider than needed. Less culling, but no holes.
  - Option A cannot do this well: at long distances collision clamps the camera almost always. Option B or C is needed.
- **True ortho** needs a mixin on `GameRenderer.getProjectionMatrix` plus a matching frustum. With orthographic projection the
  "camera position" of the frustum, the fog and the translucency sort all change meaning. Out of scope for v1.

## 3. Mouse: free cursor, click to world ray, picking

**Release without a Screen (recommended):**
- `MouseHandler.releaseMouse()` (`net/minecraft/client/MouseHandler.java` L387-394) shows the OS cursor.
- With `screen == null`, `KeyMapping`s still update from the keyboard. `KeyboardHandler.keyPress` L429-441 sets keys only
  when `screen == null` (or the pause screen is hidden), so WASD keeps working.
- Mouse look stops by itself: `turnPlayer` runs only `if (isMouseGrabbed())` (L289-290).

**Things that re-grab the mouse:**
- Any click with no screen open (`onPress` L90-92). Cancel `InputEvent.MouseButton.Pre`, which is posted just before at L87
  (`ClientHooks.onMouseButtonPre` L667-669, `InputEvent.java` L99, cancellable).
- `Minecraft.setScreen(null)` (`Minecraft.java` L1066-1067), plus `PauseScreen` L79 and `AdvancementsScreen` L152.
- Fix: in `ClientTickEvent.Post` or `RenderFrameEvent.Pre`, if tactical, no screen and `isMouseGrabbed()`, call `releaseMouse()`.

**A cancelled mouse event also skips vanilla attack and use** (the `KeyMapping.set/click` at L119-135). That is what we want: tactical
clicks go to our own handler. Vanilla's held-attack `continueAttack` also requires a grabbed mouse (`Minecraft.java` L2047).

**Scroll wheel:** use `InputEvent.MouseScrollingEvent` (L136, cancellable) for zoom, so it does not change the hotbar slot.

**Middle-drag rotate:** read `mouseHandler.xpos()/ypos()` (L345-351) every frame. `onMove` still updates xpos/ypos when the mouse is not grabbed (L244-256).

**Transparent `Screen` (rejected):**
- `setScreen` calls `KeyMapping.releaseAll()` (L1062).
- `KeyboardHandler` stops movement keys (L429-441).
- `handleKeybinds` is skipped while a screen is open (L1847-1849).
- `Screen.renderBackground` blurs (L377-390) unless overridden.
- It is only good for a modal UI (character sheet), not for the tactical view.

**Click to ray:**
- Cache copies of `getModelViewMatrix()` (L85, which holds the **rotation only**: `GameRenderer` L1272-1273), `getProjectionMatrix()` and
  `getCamera().getPosition()` from `RenderLevelStageEvent` (AFTER_LEVEL, or AFTER_SKY so the HUD gets the same frame).
- Then compute:
  ```
  Matrix4f vp = new Matrix4f(proj).mul(view);
  vp.unprojectRay(mx, winH - my, new int[]{0,0,winW,winH}, origin, dir);   // JOML 1.10.5 Matrix4f.unprojectRay(float,float,int[],Vector3f,Vector3f)
  worldOrigin = cameraPos + origin; worldDir = dir.normalize()
  ```
- Use `mx = mouseHandler.xpos()`, `my = ypos()` and `winW/winH = window.getScreenWidth()/getScreenHeight()`.
  These are **screen coordinates, not framebuffer**, and **Y is flipped** because GL's origin is bottom-left.
- The projection includes bobbing and nausea (L1252-1269). Suggest forcing it off or ignoring it in tactical mode.
- A ray built this way is consistent with what is drawn. **UNVERIFIED** at runtime.

**Raycast:**
- Blocks: `level.clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player))`
  (`net/minecraft/world/level/ClipContext.java` L23).
- Entities: `ProjectileUtil.getEntityHitResult(level, player, from, to, aabb, filter, inflate)`
  (`net/minecraft/world/entity/projectile/ProjectileUtil.java` L116-). It does an AABB sweep and clips each bounding box.
- Take the nearer hit.
- The ray must skip whatever geometry we hide (section 5). With the ceiling clamp below, everything above the camera is behind
  the ray's origin, so this happens automatically.

**Vanilla hit target:**
- `minecraft.hitResult` (`Minecraft.java` L355) is recomputed from the **player's look**: `GameRenderer.pick`, called in `tick()`
  at L1813 *after* `ClientTickEvent.Pre` (L1799), and again every frame.
- Overwriting it does not stick. Instead:
  - Rotate the player to face the target, so vanilla pick and attack work in real-time mode.
  - Or send our own action packet. This is the turn-based path, and the server validates reach.
- Cancel `RenderHighlightEvent.Block` in tactical mode and draw our own hover box at a stage event.

## 4. Player facing and camera-relative movement

**Player facing:**
- With the mouse released, nothing turns the player (`turnPlayer` gating above).
- Camera yaw is our own state, applied in `ComputeCameraAngles`. It does not depend on the player's `yRot`.
- To face a target or move direction, set `player.setYRot(y)`, `setXRot(p)`, `yHeadRot`, `yBodyRot` on the client.
  LocalPlayer already sends its rotation to the server (vanilla movement packets).
- Interpolation: also set `yRotO`, or turn gradually over a few ticks.

**Movement relative to the camera:**
- `MovementInputUpdateEvent` is posted in `LocalPlayer.aiStep` right after `input.tick` (`net/minecraft/client/player/LocalPlayer.java` L743-744).
  Its `Input` has public `forwardImpulse`/`leftImpulse` (`Input.java` L9-10).
- Vanilla turns the impulse into world space with the **player's** yaw (`Entity.moveRelative` → `getInputVector(..., getYRot())`, `Entity.java` L1397-1398).
- Recommended:
  1. Compute the world direction from camera yaw and WASD.
  2. Set the player yaw to that direction.
  3. Set `forwardImpulse = |v|`, `leftImpulse = 0`.
- Result: the character faces where it walks (tactical-RPG feel), and **sprint keeps working**. Sprint needs forward impulse:
  `hasEnoughImpulseToStartSprinting` L735/L781, and stops without `hasForwardImpulse()` around L786.
- Rotating the impulse vector instead (keeping the player's yaw) breaks sprinting in sideways or backwards directions.
- **Click-to-move:** drive the same impulses towards waypoints each tick. Pathing and turn budget belong to spike S2.
  Server enforcement is not part of this spike.

## 5. Occlusion (roofs, trees, walls)

**Achievable with events only (works with any renderer that respects vanilla Camera and matrices; Sodium behaviour UNVERIFIED):**

1. **Ceiling clamp (recommended v1):**
   - Each tick, raycast straight up from the player's head (`level.clip`, COLLIDER) to find the first ceiling within N blocks.
   - Limit the camera height to just below it, and increase pitch towards 90° when the ceiling is low.
   - The roof is then behind the camera and is not drawn. Picking ignores it too.
   - Outdoors with no ceiling: full zoom.
   - Option A gives a crude version of this for free, because vanilla collision already stops at the roof, but jumpy and only along the view ray.
     With B or C we control it and smooth it (lerp the height).
   - Cost: less view indoors. Trees count as a ceiling if leaves are included; the user can choose whether leaves count.
2. **Silhouette through walls:**
   - At `RenderLevelStageEvent` AFTER_LEVEL (or AFTER_ENTITIES, `LevelRenderer.java` L1052), re-render the player and encounter participants
     with a custom `RenderType` that has no depth test (or a flat tint).
     Use `EntityRenderDispatcher` with the stage's PoseStack, camera-relative.
   - Stage list: `RenderLevelStageEvent.java` L158-207.
   - Server-side alternative: the glowing outline (`Minecraft.shouldEntityAppearGlowing` L2624, `Entity.isCurrentlyGlowing` L2407).
     The flag is synced to everyone, so it would be visible to all players. Not good for v1.
3. **Hover and target markers:** draw at stage events without depth test, so they are always visible.

**Not possible with events only:**

- **Hiding specific blocks (fading the roof)** needs those blocks taken out of the chunk mesh:
  - Section meshes are built off-thread by vanilla's section compiler (`SectionRenderDispatcher`). NeoForge only lets you
    *add* geometry (`AddSectionGeometryEvent`, L57), not remove it.
  - Removing it needs mixins into the compiler, a rebuild of every affected section each time the cut height changes, and
    `LevelRenderer` section dirtying.
  - Sodium and Embeddium are believed to replace this whole pipeline (meshing, upload, occlusion), so such mixins would not
    apply there or would conflict. **UNVERIFIED**, but it is the main reason the design forbids it.
- **Shader cut-away** (discard fragments above y): needs overriding vanilla core chunk shaders (resource pack) or a custom uniform.
  Sodium and Iris are believed to use their own chunk shaders, so it is not portable (**UNVERIFIED**).
- **Near-plane clip:** the 0.05 near plane is hard-coded (`GameRenderer.java` L980-993). Changing it needs a mixin.
  The near plane is also perpendicular to the view, so at a slant it cuts diagonally, not horizontally. Inferior to the ceiling clamp.
- **Client-side fake air** (set roof blocks to air in `ClientLevel` only): renderer-agnostic, because every renderer rebuilds from
  level data. But client collision, lighting and prediction desync: rubber-banding if the player jumps into the "air".
  A possible v2 experiment, not v1.

## 6. Chunk culling and frustum with a high or detached camera

**Frustum:**
- Built from the camera's final position and rotation (`GameRenderer.java` L1273-1276 → `LevelRenderer.prepareCullFrustum` L916-918).
- If we move the camera before L1276 (options B and C, or vanilla third person), the frustum matches what is drawn. No problem.

**Chunk loading/visibility area:**
- `viewArea.repositionCamera` follows the **player**, not the camera (`LevelRenderer.setupRender` L822-833).
- Good: a camera 20-40 blocks away does not move the loaded render area.

**Occlusion graph (the risk):**
- `SectionOcclusionGraph` does a BFS starting from the **camera's** section (`initializeQueueForFullUpdate` L189-234; the start
  node at L233 has no source direction, so it expands to all 6 neighbours).
- From there it passes through a section only if `facesCanSeeEachother(entry, exit)` (L262-277).
- A fully solid section has `VisGraph.resolve` → `setAll(false)` (`chunk/VisGraph.java` L59-64), so the BFS stops there.
- **Above a cave**, the camera ends up inside rock (options B and C ignore collision). If at least one fully solid section lies
  between the camera's section and the cave, the cave sections are not reached and are **culled (missing terrain)**.
  Vanilla avoids this only for spectators: if the camera block is solid it disables smart culling (`LevelRenderer.java` L851-854).

**Fixes:**
- (a) **Ceiling clamp (section 5.1)** keeps the camera in the same air space as the player, so the BFS starts in a connected region.
  This avoids the problem in most cases.
- (b) Fallback: `Minecraft.smartCull` is a **public field** (`Minecraft.java` L381; the F3 debug toggle, `KeyboardHandler.java` L71).
  Set it to false while the camera's block `isSolidRender` (same test as L852) and restore it afterwards. That copies the vanilla spectator behaviour, no mixin.
  - Cost: more sections drawn.
  - Whether Sodium or Embeddium honour this field is **UNVERIFIED**. They are believed to have their own occlusion culler.
- Backface culling has a side effect: a camera inside solid rock sees "through" it, because interior faces are not meshed and the cave ceiling
  faces point away. That can be a nice x-ray effect but is not controllable. **UNVERIFIED** visually.

**Other camera-relative effects:**
- Entity render distance and culling use the camera position (`EntityRenderDispatcher.shouldRender`, `LevelRenderer.java` L1009). Fine at 20-40 blocks.
- Fog: `FogRenderer` uses the camera.
- **Sound:** the listener is the camera (`Minecraft.java` L1175 `soundManager.updateSource(mainCamera)`). Sounds get quieter with zoom.
  It cannot be fixed with events (**UNVERIFIED** whether any sound event helps). Accept it, or keep zoom moderate.

## Recommendation (v1)

Two tiers, gated by a user playtest.

**Tier 1: events only (build first, about 1 class plus a state holder)**
- Camera: when tactical mode is on, set THIRD_PERSON_BACK and remember the old type.
  - Re-assert the type every tick (F5).
  - `ComputeCameraAngles`: yaw = camera yaw (Q/E or middle-drag, snaps of 45°); pitch 50-65°.
  - `CalculateDetachedCameraDistanceEvent`: zoom 6-20 from the scroll wheel (cancel the hotbar scroll).
- Mouse: `releaseMouse()` and enforce it each frame; cancel `InputEvent.MouseButton.Pre`. Left click = select/target, right click = move.
- Input: `MovementInputUpdateEvent` with the face-the-move-direction scheme.
- Picking: cache the matrices at a stage event, then JOML `unprojectRay`, `level.clip` and `ProjectileUtil`. Draw our own highlight;
  cancel `RenderHighlightEvent.Block`.
- Occlusion: vanilla collision already keeps the camera under roofs (crude ceiling clamp), plus a silhouette pass at AFTER_LEVEL.
- Auto-on: client receives an "encounter started" payload, enables tactical mode (configurable), restores the camera on end.

**Tier 2: if the playtest shows the camera snaps or jumps under trees and roofs**
Choose one:
- (B) one AT on `Camera.setPosition` and repositioning in `ComputeFov`: no mixin, but unusual.
- (C) **one** mixin into vanilla `Camera.setup` (TAIL) or `getMaxZoom`.
  Prefer (C) for robustness. It targets vanilla `Camera`, not renderer internals.
Both come with a smoothed ceiling clamp, panning, the narrow-FOV pseudo-ortho, and the `smartCull` fallback for caves.

**Do not:** use a transparent Screen, touch chunk meshing or shaders, or change the projection matrix.

**Risks to test early (user playtest)**

1. Camera snap under trees/roofs in Tier 1.
2. Cave rendering holes when the camera is inside rock (Tier 2).
3. Something re-grabbing the mouse: pause/unpause, advancements, death screen, alt-tab (focus regain is not a grab path in 1.21.1, but check).
4. Sound attenuation at high zoom.
5. Compatibility with Sodium/Embeddium/Iris (all **UNVERIFIED**; test with a jar, without reading its code).
6. Option B's dependence on event order, if chosen.
7. Riding (horses, boats, ships): vehicle steering and `onPassengerTurned` may fight our forced player yaw (UNVERIFIED).
