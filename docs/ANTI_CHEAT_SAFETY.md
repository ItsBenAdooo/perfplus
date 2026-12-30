# Anti-Cheat & Multiplayer Server Safety

PerfPlus is engineered as a **client-only** (`"environment": "client"` in [`fabric.mod.json`](../src/main/resources/fabric.mod.json)), **vanilla-parity** mod. None of its features modify network packets, player movement, combat, reach, block/entity visibility, or server-authoritative game state.

---

## Design Principles

1. **Zero network or protocol changes**: PerfPlus sends no custom packets, hooks no packet handlers, and never alters client-to-server movement, interaction, or timing payloads.
2. **Never increases capabilities beyond vanilla**: Frame rate limiting only lowers (`Math.min`) vanilla's cap; audio scaling only attenuates (`<= 1.0`) playback volume; particle and shadow budgets only skip purely decorative client visuals.
3. **No gameplay visibility advantages**: Entities, hitboxes, blocks, nameplates, and world geometry are never hidden, highlighted, or made transparent.

---

## Per-Feature Safety Breakdown

| Feature / Mixin | Scope & Implementation | Why It Is Vanilla-Parity & Non-Bannable |
| --- | --- | --- |
| **Dynamic FPS Throttling** ([`InactivityFpsLimiterMixin`](../src/main/java/com/itsbenadooo/perfplus/mixin/InactivityFpsLimiterMixin.java)) | Hooks `InactivityFpsLimiter#update` and returns `min(vanillaLimit, target)` when unfocused, minimized, or on `TitleScreen`/`GameMenuScreen`. | Only caps client rendering frame rate when idle/backgrounded; never raises FPS above vanilla's setting and does not alter tick timing or packet rate. |
| **Transient Volume Attenuation** ([`SoundSystemMixin`](../src/main/java/com/itsbenadooo/perfplus/mixin/SoundSystemMixin.java)) | Hooks `SoundSystem#getAdjustedVolume` and `#tick(boolean)` to multiply volume by `0.0` (minimized mute) or `unfocusedVolumeMultiplier` (`0.0..1.0`) and refresh active sources on state changes. | Purely local audio output attenuation. Does not boost quiet sounds (`mult <= 1.0`), does not stop active streams when muting, does not write to `GameOptions`, and does not inspect hidden sound sources. |
| **Cosmetic Particle Budgeting** ([`ParticleManagerMixin`](../src/main/java/com/itsbenadooo/perfplus/mixin/ParticleManagerMixin.java)) | Hooks `ParticleManager#addParticle` and filters only vanilla ambient decorative particles (`PerfPlusRuntime.isAmbientParticle`) when unfocused, beyond `maxParticleDistance` (`8..128` blocks from the camera), or filtered by `ambientParticleRate`. | Equivalent to turning down Minecraft's built-in *Particles* video setting. Leaves explosions, combat crits, fishing, redstone, and non-ambient/modded particles untouched; never alters blocks, entities, projectiles, or server ticks. |
| **Distant Ground Shadow Culling** ([`EntityRendererMixin`](../src/main/java/com/itsbenadooo/perfplus/mixin/EntityRendererMixin.java)) | Hooks `EntityRenderer#getShadowRadius(EntityRenderState)` and returns `0.0f` when `state.squaredDistanceToCamera` exceeds `maxEntityShadowDistance` (`4..128` blocks). | Removes only the circular ground shadow blob under distant entities (comparable to vanilla's *Entity Shadows: OFF* option). The entities themselves remain 100% visible. |
| **Spectator Break FX Fix (MC-46766)** ([`ParticleManagerMixin`](../src/main/java/com/itsbenadooo/perfplus/mixin/ParticleManagerMixin.java)) | Cancels local `addBlockBreakingParticles` only when `client.player.isSpectator()` is `true` (leaving world event `2001` / `addBlockBreakParticles` intact). | Eliminates stray local breaking particles in Spectator mode (`MC-46766`) without hiding other players' world break debris. Does not grant block breaking or affect Survival/Adventure/Creative gameplay. |
| **Linux Chat Key Leak Fix (MC-122477)** ([`TextFieldWidgetMixin`](../src/main/java/com/itsbenadooo/perfplus/mixin/TextFieldWidgetMixin.java)) | Within an 80 ms window after a new `ChatScreen` instance opens (`PerfPlusClient`, resize-safe), suppresses at most one initial `'t'`/`'T'` (chat mode) or `'/'` (command mode) char event on Linux/Unix. | Prevents GLFW from typing the chat-open key into the input box (`MC-122477`) without swallowing `/tp` or re-arming on window resize. Does not automate chat, send messages, or modify keybinds. |
| **Companion Auto-Yielding** ([`FoStackDetector`](../src/main/java/com/itsbenadooo/perfplus/compat/FoStackDetector.java)) | Reads loaded mod IDs via `FabricLoader` and yields overlapping PerfPlus features when `dynamic_fps` or `debugify` is present. | Prevents stacked Mixins from double-throttling FPS/audio or double-canceling chat input. |

---

## Verification Notes

- Pure-Java bounds clamping, FPS cap monotonicity (`effective <= vanillaLimit`), volume bounds (`<= 1.0`), distance/rate math, companion yielding, and the 80 ms Linux chat guard are covered by JUnit 5 unit tests in [`PerfPlusConfigTest.java`](../src/test/java/com/itsbenadooo/perfplus/config/PerfPlusConfigTest.java) and [`PerfPlusRuntimeTest.java`](../src/test/java/com/itsbenadooo/perfplus/util/PerfPlusRuntimeTest.java).
- Note on `TextFieldWidgetMixin`: uses `require = 0` on `charTyped(Lnet/minecraft/client/input/CharInput;)Z` and should be verified on the first real Fabric Loom `1.21.11` compile (see [README.md](../README.md#12111-loom-compile-verification-checkpoint)).
