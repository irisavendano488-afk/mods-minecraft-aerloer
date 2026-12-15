# Voice Survival — Functional Specification

## 1. Target and scope

- Minecraft Java Edition 1.21.1, Fabric Loader/Fabric API, Java 21.
- Single-player and Fabric multiplayer. Server-authoritative timers, settings, Hell phases, world changes, and mob behavior; local microphone capture and rendering on clients.
- Microphone audio is processed locally and is never recorded, transcribed, persisted, or sent over the network.

## 2. Voice-controlled visibility and timer

- A client detects speech locally. Speech reveals the world; silence fades the world to black over 300 ms. Speaking fades it back over 300 ms.
- The fade is rendered before vanilla HUD elements, so health, hunger, armor, XP, hotbar, and crosshair stay visible. Menus and inventory are not covered by the voice fade.
- Speech budget defaults to 30 seconds; silence freezes it. Five consecutive seconds of silence restore the full budget. The red speech countdown is visible while speaking.
- On budget expiry, the player receives exactly one ordinary timer death. Timer deaths are counted separately from other deaths.

## 3. Settings

World/server settings are persisted with the world and synchronized to clients. Single-player owners can change them; multiplayer settings require server permission. The local microphone selection is stored in the client's config.

| Setting | Default | Range |
|---|---:|---:|
| Speech limit | 30 seconds | 5–60 seconds |
| Silence recovery | 5 seconds | 1–15 seconds |
| Timer deaths before Hell | 3 | 1–10 |
| Hell duration | 5 minutes | 1–30 minutes |
| Hostile mob speed multiplier | ×2.0 | ×1.0–×5.0 |

A separate single-player option enables deletion of the current world after a Hell-phase loss. It is off by default and cannot be enabled without an explicit warning and confirmation for the current world.

## 4. Hell Phase

- The configured number of timer deaths sets the player's persistent Hardcore escalation flag. Hell starts on that player's following respawn.
- Hell lasts the configured duration (default five minutes) in server ticks. The speech countdown and voice-controlled black overlay are disabled; speech is unlimited. Vanilla Blindness is applied and a red `HELL PHASE — MM:SS` timer is displayed.
- During Hell, difficulty is Hard and time is fixed at night. The player's game mode is Survival; the mod does not enable vanilla Hardcore, which would turn a later death into spectating. Existing difficulty, difficulty lock, Hardcore flag, daylight-cycle rules, and world time are preserved. If the player survives, the world settings are restored and they remain in Survival.
- Multiplayer Hell timers and challenge losses remain per player. World difficulty and time are shared; overlapping Hell phases keep Hard difficulty and night until the last active phase ends. The world's original Hardcore flag is preserved and is not changed by this challenge.
- Blindness remains active during Hell, but it no longer blocks the normal sprint input. All other vanilla sprint checks remain in effect.
- If a player dies for any reason during Hell, that player loses the challenge and returns in Survival. In multiplayer the server world is retained. In single-player, the world is deleted and Minecraft closes only if the user previously enabled the option through the confirmation screen. Without that consent, the player loses the challenge but the save is kept.
- On successful completion, remove the mod's blindness, restore world settings and Survival mode, remove Hell-created walls, stop special mob behavior, restore the voice timer to full, and reset that player's timer-death count so Hell can be triggered again.

## 5. Hell-only hostile behavior

- Loaded hostile mobs in the Hell player's dimension acquire the nearest active Hell player without line of sight. Vanilla pathfinding remains responsible for movement; no chunks are force-loaded.
- Extra zombies, skeletons, spiders, and creepers are attempted around the player in random directions within 32 blocks. Spawn attempts require loaded chunks, a solid floor, and collision-free space, and are capped at 16 hostiles in the local 32-block region.
- Hostile movement speed uses the configured multiplier. A unique attribute modifier is applied at most once and removed when Hell ends.
- During Hell only, hostiles may break a nearby block hit by a ray from the mob to its Hell target. Mob griefing must be enabled. Air, block entities, and blocks with negative hardness are protected; blocks outside the obstructed route are not selected.
- Every 30 seconds while the player is moving, attempt to create a stone wall ahead: 5 wide, 5 high, 1 thick. Existing blocks and the player's space are never replaced. Each placed block is tracked by owner and dimension and removed at the end of that player's phase.

## 6. Persistence and multiplayer

Timer deaths, settings, Hardcore escalation, Hell remaining time, consent, and generated-wall positions persist in world data. Hell time advances in server ticks even while its player is offline. Client-server messages contain gameplay state only, never audio. Timer, target selection, walls, and mob spawns are player-specific; night and difficulty are shared world state.

## 7. Acceptance checks

1. Timer expiry uses the normal player kill path, counts once, and the threshold starts Hell on respawn without a crash.
2. The world fade reaches black and returns over 300 ms while HUD elements remain visible and menus/inventory are unaffected.
3. All five settings clamp to their stated ranges and persist after restart; microphone selection persists locally.
4. Hell disables the speech timer/voice veil, applies Blindness, displays its timer, and restores settings and the full timer after success.
5. Hell-only mobs acquire and pursue the player, have one speed modifier, spawn within the cap/range, and stop their special behavior after phase end.
6. Walls are exactly 5×5×1, only replace air, are tracked per player, and are removed after the phase.
7. Single-player world deletion requires the explicit confirmation; multiplayer losses do not delete the server world.
8. The project builds with Java 21. In-game behavior is separately reported as manually tested or untested.

## 8. Dragon victory scene

- On the first Ender Dragon victory, the server waits until the dragon fight reports a prior kill and the dragon egg is present on the central exit portal. A 200-server-tick countdown starts when the egg is observed; no client starts its own countdown.
- After the ten-second delay, the server spawns one persistent, passive NPC in the End. The player model uses `assets/voice_survival/textures/entity/npctrid.png`, including the normal outer skin layers. The original source PNG is left unchanged.
- The NPC descends smoothly from above the central island to a safe surface position about 2.5 blocks in front of a participating player's facing direction. It is invulnerable, does not wander, and smoothly faces the nearest player.
- After landing, the NPC extends its right arm while visibly holding a red poppy for 80 server ticks (four seconds). It then creates one real poppy item with a small forward toss. A camera-facing white rounded speech bubble with a pointer displays exactly `i love you baby` in black; it is not sent to chat. The NPC remains in place afterward.
- The entity, its tracked animation phase, position, item drop, and bubble are server-owned and synchronized through normal entity tracking. Joining players do not create duplicate actors or replay the scene.
- During the scene, participating players' voice countdown and voice veil are disabled. They retain normal movement, world interaction, the exit portal, and vanilla credits.
- Players present in the End when the actor appears are recorded as participants. The scene and NPC remain active until every recorded participant has changed out of the End through normal dimension travel. One player's exit does not remove the actor for another. Scene progress and completion are stored in world persistent data; the NPC itself is persistent.
- The scene runs once per world. Completion is retained across server restarts.

### Scene checks

9. Egg detection starts a server-side ten-second delay; the server creates exactly one NPC, visible with the supplied skin to all tracking clients.
10. Descent, four-second raised-arm poppy pose, single item drop, rounded camera-facing bubble, and idle look behavior are synchronized for LAN and dedicated-server clients.
11. Voice timer and world veil stay off for participants during the scene. The first participant's exit leaves the NPC active for remaining participants; the scene completes after all recorded participants leave the End.
12. Restarting during or after the scene does not create a duplicate or replay a completed scene. Vanilla portal credits remain available.
