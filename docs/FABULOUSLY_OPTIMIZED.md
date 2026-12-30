# Fabulously Optimized Companion Stack

PerfPlus is built to complement **Fabulously Optimized 12.x (Minecraft 1.21.11)** without replacing or colliding with its core mods.

---

## Why PerfPlus Does Not Bundle Third-Party Mods

PerfPlus intentionally **never redistributes third-party JARs or copied mod source code**:

1. **Licensing compliance**: Upstream performance mods in the Fabulously Optimized ecosystem carry distinct open-source and source-available licenses (MIT, LGPL, ARR/custom terms for some ecosystem mods, etc.). Distributing Modrinth references keeps attribution, downloads, and updates on official upstream project pages.
2. **Avoiding Mixin & classloader conflicts**: Bundling or shading another mod inside `perfplus` risks duplicate class definitions, Mixin target collisions, and version skew whenever Fabric Loader loads user-installed mods.

Instead, PerfPlus uses a **companion manifest + runtime auto-yielding** model.

---

## How Companion Detection & Auto-Yielding Work

1. **Manifest ([`fo-stack.json`](../src/main/resources/assets/perfplus/fo-stack.json))**: Lists 14 Fabulously Optimized 12.x (`1.21.11`, `fabric`) mods with their Fabric mod IDs, aliases, Modrinth slugs, categories, roles, `perfplusOverlap` flags, and `recommended` flags.
2. **Startup Detection ([`FoStackDetector.java`](../src/main/java/com/itsbenadooo/perfplus/compat/FoStackDetector.java))**: During [`PerfPlusClient.onInitializeClient`](../src/main/java/com/itsbenadooo/perfplus/PerfPlusClient.java), PerfPlus checks `FabricLoader.getInstance().isModLoaded(...)` against each mod ID and any aliases (e.g., `modernfix` / `modernfix-mvus`).
3. **Automatic Yielding ([`PerfPlusRuntime.java`](../src/main/java/com/itsbenadooo/perfplus/util/PerfPlusRuntime.java))**: When `respectCompanionMods` is `true` (default):
   - If **`dynamic_fps`** is loaded, PerfPlus yields both `InactivityFpsLimiterMixin` (FPS throttling) and `SoundSystemMixin` (unfocused/minimized volume scaling).
   - If **`debugify`** is loaded, PerfPlus yields both `ParticleManagerMixin` Spectator break-particle suppression (MC-46766) and `TextFieldWidgetMixin` Linux chat key-leak protection (MC-122477).
4. **Mod Menu Status Tab ([`PerfPlusConfigScreen.java`](../src/main/java/com/itsbenadooo/perfplus/gui/PerfPlusConfigScreen.java))**: The **FO Stack** tab displays each companion mod as `LOADED`, `LOADED (YIELD)`, `BUILTIN EQ.` (PerfPlus built-in equivalent active when the overlapping FO mod is absent), or `MISSING`.

---

## Companion Mod Catalog (`fo-stack.json`)

All entries below come directly from [`src/main/resources/assets/perfplus/fo-stack.json`](../src/main/resources/assets/perfplus/fo-stack.json) (`minecraft: "1.21.11"`, `loader: "fabric"`):

| Mod | Fabric ID (Aliases) | Modrinth Slug | Category | PerfPlus Overlap | Recommended | Role |
| --- | --- | --- | --- | --- | --- | --- |
| Sodium | `sodium` | `sodium` | `rendering` | No | Yes | Modern rendering engine replacement for major FPS gains |
| Lithium | `lithium` | `lithium` | `engine` | No | Yes | Game physics, mob AI, and chunk logic optimizations |
| FerriteCore | `ferritecore` | `ferrite-core` | `memory` | No | Yes | Reduces Minecraft RAM consumption and object allocations |
| ModernFix-mVUS | `modernfix` (`modernfix-mvus`) | `modernfix-mvus` | `engine` | No | Yes | Startup time, memory, and engine bottleneck improvements |
| ImmediatelyFast | `immediatelyfast` | `immediatelyfast` | `rendering` | No | Yes | Immediate-mode GUI, text, and HUD rendering optimization |
| Entity Culling | `entityculling` | `entityculling` | `culling` | No | Yes | Async path-traced culling for hidden entities and block entities |
| More Culling | `moreculling` | `moreculling` | `culling` | No | Yes | Additional blockstate and model face culling |
| Dynamic FPS | `dynamic_fps` | `dynamic-fps` | `throttling` | **Yes** | Yes | Background, minimized, and idle FPS/audio throttling |
| Debugify | `debugify` | `debugify` | `bugfixes` | **Yes** | Yes | Curated Mojang bug tracker fixes for Minecraft |
| FastQuit | `fastquit` | `fastquit` | `engine` | No | Yes | Saves singleplayer worlds asynchronously in the background |
| Ixeris | `ixeris` | `ixeris` | `engine` | No | Yes | Offloads GLFW event polling off the render thread |
| Mod Menu | `modmenu` | `modmenu` | `config` | No | Yes | In-game mod list and config screen launcher |
| Language Reload | `language-reload` | `language-reload` | `qol` | No | No | Faster language switching without full resource reloads |
| Iris Shaders | `iris` | `iris` | `rendering` | No | No | Sodium-compatible shader pipeline |

All 14 IDs are also listed under `"suggests"` in [`fabric.mod.json`](../src/main/resources/fabric.mod.json).

---

## Generating a Companion Manifest (`scripts/generate-mrpack.py`)

[`scripts/generate-mrpack.py`](../scripts/generate-mrpack.py) builds a Modrinth-format index (`formatVersion: 1`, `dependencies.minecraft: "1.21.11"`, `dependencies.fabric-loader: "0.18.1"`) pointing at official Modrinth slugs without redistributing JARs:

```bash
# Validate the stack manifest without writing output (12 recommended entries)
python3 scripts/generate-mrpack.py --dry-run

# Write an unresolved Modrinth checklist to dist/perfplus-fo-companion.index.json
python3 scripts/generate-mrpack.py

# Include optional mods (language-reload, iris — 14 entries total)
python3 scripts/generate-mrpack.py --include-optional

# Resolve exact 1.21.11 Fabric download URLs + SHA-1/SHA-512 hashes from api.modrinth.com
python3 scripts/generate-mrpack.py --include-optional --resolve
```
