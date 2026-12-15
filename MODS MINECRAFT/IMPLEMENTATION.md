# Voice Survival — Implementation Plan and Architecture

## 1. Build

Use the existing pinned Fabric Loom project, Java 21, Minecraft 1.21.1, Yarn mappings, Fabric Loader/API, and Gradle Wrapper. Expand the project version into `fabric.mod.json` during resource processing. Keep client microphone/render code out of dedicated-server entrypoints.

## 2. Client audio and fade

Capture PCM from the selected Java Sound `TargetDataLine` on a daemon worker. The current detector uses 16 kHz mono frames, adaptive RMS noise tracking, a 0.004 minimum activation threshold, 3-frame start smoothing, and 5-frame stop smoothing. It publishes only a speaking boolean; heartbeats carry no samples. The selected mixer name is saved in the client config. Device failures fail closed as silent and show a small error.

Track fade opacity from a monotonic clock and approach the target over 300 ms. Render the black alpha layer at the head of vanilla HUD rendering only in gameplay and only when Hell is inactive. Vanilla HUD draws afterward. The Hell timer is a separate HUD line.

## 3. Server state and lifecycle

Keep per-player remaining speech ticks, silence ticks, timer-death count, Hardcore flag, Hell ticks, spawn/wall cooldowns, previous mode, and loss status in the existing overworld `PersistentState`. Keep world settings, permission, and tracked wall blocks in the same world data. Apply configuration range checks server-side.

Use `ServerPlayerEntity.kill()` for timer deaths, guarded by a one-shot flag. The current crash reports available in the workspace are unrelated Forge 1.20.1 reports, so the exact external crash stack was not available; the unsafe custom lethal call using generic damage and `Float.MAX_VALUE` has been replaced by Minecraft's standard kill path.

The configured death threshold sets a persistent per-player escalation flag. `AFTER_RESPAWN` starts Hell once, saving world difficulty, lock, Hardcore flag, daylight-cycle rules/time, and the player's prior game mode. Hell is measured in ticks. Reapply Hard difficulty and fixed night and Blindness while active; ignore voice timer processing. Keep the original vanilla Hardcore flag unchanged so the challenge does not force spectating on a later death. The player remains in Survival during the phase and after a loss. On survival, restore the saved world settings. Hell state and world snapshots survive restart. In multiplayer, timer and loss tracking remain per player, while difficulty/time are shared world settings until all overlapping Hell phases end.

At successful expiry, clean only that player's walls/targets, remove Hell effects and speed modifiers, restore saved world settings, return the player to Survival, refill the voice budget, and reset that player's timer-death count.

## 4. Hell mobs and obstacles

Every ten ticks, each online Hell player retargets loaded hostile entities in the same dimension; distance comparison selects the nearest active Hell player. No distant chunks are requested. Additional spawn attempts use random angles, 8–32 horizontal blocks and ±4 vertical blocks, every 40 ticks, require an already loaded chunk/solid floor/clear collision box, and stop at 16 nearby hostiles.

A unique `EntityAttributeModifier` raises target hostile movement speed by `multiplier - 1`. It is replaced if the configured multiplier changes and removed after Hell; it is never stacked.

The MobEntity tick hook delegates to a server-only pursuit handler. It raycasts from mob eye to Hell player's eye, requires an obstruction within 2.8 blocks of the mob, honors `mobGriefing`, ignores block entities and negative-hardness blocks, and tracks hardness-scaled break progress per mob and position. Only the ray obstruction may be broken. On the client, the sprint-start check ignores only the blindness effect while Hell is active; food, movement input, item use, vehicles, and all other vanilla sprint checks still apply.

Every 600 ticks while moving, build an air-only 5×5×1 stone wall seven blocks ahead, aligned to the dominant movement axis. Skip the entire wall if any target cell is occupied, unloaded, or too close to the player. Persist owner, dimension, and packed position for every placed block; remove only tracked stone cells belonging to the completing player.

## 5. Final loss and consent

The deletion option defaults off. A dedicated confirmation screen explicitly states that enabling it can delete the currently played single-player world. The server persists consent in that world and ignores this option on multiplayer servers. Hell death marks only the affected player lost and returns them in Survival. In multiplayer the map stays. In single-player with consent, queue a final-loss payload, stop the integrated server normally, and delete only `server.getSavePath(WorldSavePath.ROOT)` after `SERVER_STOPPED`, after validating `level.dat` and the `saves` parent. Without consent, keep the world and let the player continue in Survival. Never delete on timer death outside Hell.

## 6. Settings/network

Synchronize the authoritative state, Hell ticks, and world rules via versioned Fabric custom payloads. Validate all values at the server boundary. Persist speech limit (5–60), silence recovery (1–15), death threshold (1–10), Hell duration (1–30 minutes), mob speed (1–5), and per-world deletion consent. Keep microphone selection in a local config file. Reset defaults to 30 seconds, 5 seconds, 3 deaths, 5 minutes, ×2.0, and deletion disabled.

## 7. Verification

Build with `gradlew build` on Java 21. Confirm the remapped mod JAR includes the client/common mixins and resolved version metadata. In-game manual checks should cover third timer death/respawn, 300 ms fade, Hell activation/deactivation and restoration, multiplayer per-player loss, speed modifier stacking, wall placement/cleanup, mobGriefing and unbreakable blocks, settings persistence, and the explicit single-player deletion confirmation. Do not claim manual gameplay checks unless they were actually performed.

## 8. Dragon victory scene

`GameState` in the overworld `PersistentState` is the authoritative scene controller. It checks the End fight's persisted first-kill flag and the central portal area for `DRAGON_EGG`, then starts a 200-tick countdown. It records whether the scene has started/completed, the NPC UUID, the countdown, and participating/finished participant UUIDs. The regular server tick creates one NPC after the delay and retries if no End players are present yet. `ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD` records participants leaving the End; cleanup is delayed until all recorded participants have left.

`FinalNpcEntity` is a passive, invulnerable, persistent path-aware entity with no goals. The server places its landing target about 2.5 blocks ahead of the selected participant's facing direction, descends it toward the End island using gradual position updates, rotates it toward the nearest player, and creates the poppy `ItemEntity` once at the end of the 80-tick offer phase. Entity tracking synchronizes position and phase to all clients. The entity saves its phase, phase timer, and landing target to NBT so a server restart does not reset its animation or repeat the flower drop.

The client registers `FinalNpcRenderer`, which uses the standard player model layer and the bundled skin texture. The model animates the right arm during the offer. The renderer draws a rounded, camera-facing speech panel and uses the normal item renderer for the held flower. Voice blackout rendering and the speech budget are bypassed for the recorded participants until the shared scene ends. Audio capture remains local; it is not part of scene networking. The existing End exit portal and vanilla credits are not intercepted.

The source skin is copied byte-for-byte from `C:\Users\evsti\Downloads\friend girl.png` to `src/main/resources/assets/voice_survival/textures/entity/npctrid.png` and packaged as a regular mod resource.

### Scene verification

Build verification checks the Java 21 compile, remapped mod archive, and presence of the skin/resource metadata. Gameplay behavior, exact in-world pose timing, shared LAN/dedicated rendering, multi-participant portal exit, restart recovery during the scene, and vanilla credits still require manual Minecraft testing; a successful Gradle build alone does not establish those runtime results.
