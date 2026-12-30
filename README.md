# PerfPlus

**PerfPlus** (`perfplus` `1.0.0`) is a client-only, server-safe Minecraft **1.21.11** Fabric performance and quality-of-life mod designed to run cleanly standalone or alongside the **Fabulously Optimized 12.x** stack.

- **Minecraft / Loader**: `1.21.11` (`~1.21.11`), Fabric Loader `>=0.18.1` (`0.18.1` in `gradle.properties`), Fabric API (`0.141.3+1.21.11`), Java `>=21`
- **Environment**: `client` only ([`fabric.mod.json`](src/main/resources/fabric.mod.json))
- **Optional UI**: Mod Menu `>=17.0.0` ([`ModMenuIntegration.java`](src/main/java/com/itsbenadooo/perfplus/gui/ModMenuIntegration.java), [`PerfPlusConfigScreen.java`](src/main/java/com/itsbenadooo/perfplus/gui/PerfPlusConfigScreen.java))
- **License**: [MIT](LICENSE)

---

## Features & Mixin Overview

All Mixins are registered in [`perfplus.mixins.json`](src/main/resources/perfplus.mixins.json) (`compatibilityLevel: JAVA_21`, `defaultRequire: 1`):

| Mixin | Target | What It Does |
| --- | --- | --- |
| [`InactivityFpsLimiterMixin`](src/main/java/com/itsbenadooo/perfplus/mixin/InactivityFpsLimiterMixin.java) | `InactivityFpsLimiter#update` | Lowers (never raises) FPS cap when unfocused, minimized, or idle on `TitleScreen`/`GameMenuScreen`. Auto-yields to `dynamic_fps`. |
| [`SoundSystemMixin`](src/main/java/com/itsbenadooo/perfplus/mixin/SoundSystemMixin.java) | `SoundSystem#getAdjustedVolume(float, SoundCategory)`, `#tick(boolean)` | Scales/mutes audio transiently when unfocused or minimized and refreshes already-playing sources on transitions without stopping streams or modifying saved `GameOptions`. Auto-yields to `dynamic_fps`. |
| [`ParticleManagerMixin`](src/main/java/com/itsbenadooo/perfplus/mixin/ParticleManagerMixin.java) | `ParticleManager#addParticle`, `#addBlockBreakingParticles` | Budgets ambient decorative vanilla particles (unfocused skip, camera-distance cap, spawn rate, per-second burst cap) without dropping gameplay-critical particles, and suppresses local Spectator block-breaking particles (MC-46766) while keeping other players' world break debris visible. Auto-yields the spectator fix to `debugify`. |
| [`EntityRendererMixin`](src/main/java/com/itsbenadooo/perfplus/mixin/EntityRendererMixin.java) | `EntityRenderer#getShadowRadius(EntityRenderState)`, `#hasLabel` | Sets ground shadow radius to `0.0f` beyond `maxEntityShadowDistance` and skips distant entity nameplate labels beyond `maxEntityLabelDistance`. Entities themselves remain 100% visible. |
| [`BlockEntityRenderDispatcherMixin`](src/main/java/com/itsbenadooo/perfplus/mixin/BlockEntityRenderDispatcherMixin.java) | `BlockEntityRenderDispatcher#get(BlockEntity)` (`require = 0`) | Skips rendering distant block entities (chests, signs, banners, skulls, beds) beyond `maxBlockEntityDistance`. Beacons always stay visible. |
| [`TextFieldWidgetMixin`](src/main/java/com/itsbenadooo/perfplus/mixin/TextFieldWidgetMixin.java) | `TextFieldWidget#charTyped(CharInput)` (`require = 0`) | Blocks the spurious initial chat (`'t'`/`'T'`) or command (`'/'`) key leaked on Linux GLFW within 80 ms of opening a new `ChatScreen` (MC-122477; auto-yields to `debugify`). |

---

## Configuration (`config/perfplus.json`)

Settings are stored at `config/perfplus.json`, sanitized/clamped on load and save in [`PerfPlusConfig.java`](src/main/java/com/itsbenadooo/perfplus/config/PerfPlusConfig.java), and editable via Mod Menu (`Performance`, `Bug Fixes`, and `FO Stack` tabs):

| Option | Default | Clamp Range | Description |
| --- | --- | --- | --- |
| `dynamicFpsEnabled` | `true` | `boolean` | Enables unfocused, minimized, and idle menu FPS throttling. |
| `unfocusedFpsLimit` | `15` | `1..120` | Max FPS while the window is unfocused. |
| `minimizedFpsLimit` | `1` | `1..60` | Max FPS while the window is minimized. |
| `idleMenuFpsLimit` | `60` | `10..260` | Max FPS on `TitleScreen` or `GameMenuScreen` (never exceeds vanilla cap). |
| `unfocusedVolumeMultiplier` | `0.25` | `0.0..1.0` | Transient volume multiplier when unfocused. |
| `minimizedMute` | `true` | `boolean` | Transiently mutes audio while minimized. |
| `particleOptimizationEnabled` | `true` | `boolean` | Enables ambient decorative particle budgeting. |
| `maxParticleDistance` | `48.0` | `8.0..128.0` | Max distance (blocks) from camera to spawn ambient decorative particles. |
| `reduceParticlesWhenUnfocused` | `true` | `boolean` | Skips ambient decorative particle spawns while window is unfocused. |
| `ambientParticleRate` | `0.75` | `0.0..1.0` | Fraction of ambient decorative particles allowed to spawn (`1.0` keeps all). |
| `maxAmbientParticlesPerSecond` | `160` | `20..1000` | Per-second cap on cosmetic ambient particles to prevent FPS spikes in dense particle scenes. |
| `shadowCullingEnabled` | `true` | `boolean` | Enables distant entity ground shadow removal. |
| `maxEntityShadowDistance` | `32.0` | `4.0..128.0` | Max distance (blocks) from camera to draw entity ground shadows. |
| `entityLabelCullingEnabled` | `true` | `boolean` | Enables distant entity nameplate/label culling. |
| `maxEntityLabelDistance` | `40.0` | `8.0..128.0` | Max distance (blocks) from camera to render entity nameplates. |
| `blockEntityCullingEnabled` | `true` | `boolean` | Enables distant block entity culling (chests, signs, banners; beacons excluded). |
| `maxBlockEntityDistance` | `48.0` | `16.0..128.0` | Max distance (blocks) from camera to render non-beacon block entities. |
| `adaptiveFrameSmoothing` | `true` | `boolean` | Temporarily tightens cosmetic culling during frame spikes (`>25 ms`) to smooth frame drops. |
| `fixSpectatorBlockBreakEffects` | `true` | `boolean` | Suppresses local Spectator block-breaking particles (MC-46766). |
| `fixLinuxChatKeyLeak` | `true` | `boolean` | Suppresses initial Linux GLFW chat/command trigger key leak (MC-122477). |
| `fixUnfocusedVolumeLeak` | `true` | `boolean` | Enables unfocused/minimized transient volume scaling in `SoundSystem` (active sounds included). |
| `respectCompanionMods` | `true` | `boolean` | Auto-yields overlapping PerfPlus modules when `dynamic_fps` or `debugify` is loaded. |

---

## Fabulously Optimized Companion Stack

PerfPlus **does not bundle third-party mod JARs or source code** (to respect upstream licenses and avoid duplicate Mixin conflicts). Instead, it ships a companion manifest ([`fo-stack.json`](src/main/resources/assets/perfplus/fo-stack.json)), detects loaded FO mods at startup ([`FoStackDetector.java`](src/main/java/com/itsbenadooo/perfplus/compat/FoStackDetector.java)), auto-yields overlapping modules (`dynamic_fps` and `debugify`), and provides [`scripts/generate-mrpack.py`](scripts/generate-mrpack.py) to generate a Modrinth companion index.

See [docs/FABULOUSLY_OPTIMIZED.md](docs/FABULOUSLY_OPTIMIZED.md) for the full mod list, slugs, and manifest generator usage.

---

## Anti-Cheat & Server Safety

Every optimization and bugfix in PerfPlus is strictly client-side, cosmetic/resource-focused, and vanilla-parity—never altering movement, packets, hitboxes, block/entity visibility, or server-authoritative state.

See [docs/ANTI_CHEAT_SAFETY.md](docs/ANTI_CHEAT_SAFETY.md) for the per-feature safety breakdown.

---

## Building & Verification

### Local Build Environment Note

In the current local environment, only the **Java 25 JRE** (`openjdk version "25.0.5.1"`, `/usr/bin/java`) is installed—there is no `javac` compiler and no `gradle` binary on `PATH`. Additionally, `gradle/wrapper/gradle-wrapper.jar` is intentionally omitted from version control (see [`.gitignore`](.gitignore) and [`gradle-wrapper.properties`](gradle/wrapper/gradle-wrapper.properties)) until `gradle wrapper` is run locally.

### Building with JDK 21 & Gradle 9.2.0

From a machine with **JDK 21** (`options.release = 21` in [`build.gradle`](build.gradle)) and **Gradle 9.2.0**:

```bash
# Optional: generate gradle/wrapper/gradle-wrapper.jar and gradlew locally
gradle wrapper --gradle-version 9.2.0

# Compile, run Fabric Loom remapping, and run JUnit 5 unit tests (PerfPlusConfigTest, PerfPlusRuntimeTest)
gradle build
```

Built artifacts are written to `build/libs/` (ignored by git).

### GitHub Actions CI

[`.github/workflows/build.yml`](.github/workflows/build.yml) runs on `push` and `pull_request` for `main` and `main1`:
1. Sets up **Temurin JDK 21** (`actions/setup-java@v4`).
2. Sets up **Gradle 9.2.0** (`gradle/actions/setup-gradle@v4`).
3. Runs `python3 tests/validate_project.py` ([`tests/validate_project.py`](tests/validate_project.py)).
4. Runs `gradle build` and uploads `build/libs/*.jar` as the `perfplus-1.21.11-jars` artifact.

### 1.21.11 Loom Compile Verification Checkpoint

- **`TextFieldWidgetMixin` (`CharInput`, `require = 0`)**: [`TextFieldWidgetMixin.java`](src/main/java/com/itsbenadooo/perfplus/mixin/TextFieldWidgetMixin.java) injects into `charTyped(Lnet/minecraft/client/input/CharInput;)Z` with `require = 0` as a defensive guard because `net.minecraft.client.input.CharInput` was introduced in Minecraft 1.21.9+. On the first real Fabric Loom compile against `minecraft_version=1.21.11` and `yarn_mappings=1.21.11+build.6`, verify that `TextFieldWidgetMixin` compiles cleanly and that the Mixin applies without warnings in the client log (and test chat opening on Linux if targeting MC-122477).
