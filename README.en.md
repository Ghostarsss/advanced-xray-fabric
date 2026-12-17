# Advanced XRay (Fabric) 26.4.0.8 — Minecraft 26.4 Port

[中文版](README.md)

A modified build of [AdvancedXRay/xray-fabric](https://github.com/AdvancedXRay/xray-fabric) by ErrorMikey, for Minecraft 26.4 / Java 25 / Fabric. Client-side block wireframe ESP (no-depth-test outlines, not a texture XRay).

> License note: the upstream repository's `LICENSE` is GNU GPL v3.0, and this repository is released under GPL-3.0 with the full `LICENSE` included. The original jar's `fabric.mod.json` said `MIT`, which does not match the upstream repository; this repo's `fabric.mod.json` has been corrected to `GPL-3.0`. Original copyright belongs to ErrorMikey / the AdvancedXRay team; Ghostar is co-author of this repository (26.3.0.5 HUD counts, 26.3.0.6 fixes, 26.3.0.7 current-Y line), changes listed under "Changes" below.

## Changes

### 26.4.0.8 (Minecraft 26.4 port)

- Updated to Minecraft 26.4, Fabric Loader 0.20.1, Fabric API 0.169.4+26.4 and Java 25.
- Migrated to Fabric Loom 1.19.7 / Gradle 9.8.0 and updated GUI extraction, HUD registration, RenderPipeline, fluid and math APIs.
- Restored GUI backgrounds and icon resources while preserving HUD counts, current-Y display, chunk scanning and no-depth-test wireframe rendering.
- Added GitHub Actions builds with downloadable JAR artifacts. Releases remain manual.

### 26.3.0.7 (vs 26.3.0.6)

- **Current Y level** (`HudOverlay`): a new line above the count list shows "Current Y: N", the Y coordinate of the block at the player's feet (refreshes with the counts every 500ms), so you can see at a glance which height you are mining at.
- Version → `26.3.0.7`.

### 26.3.0.6 (vs 26.3.0.5)

- **Fixed default keybinds** (`XRay`): the hardcoded key codes `92`/`103` were legacy GLFW numbers that map to numpad keys under 26.3's SDL input, so `\`/`G` did nothing. Now uses the official constants `InputConstants.KEY_BACKSLASH` (49) / `KEY_G` (10). Existing custom bindings are unaffected.
- **Scan performance** (`ChunkScanTask`): toggles and the target list are read once per chunk (snapshot copy, which also avoids concurrent-modification risk while the main thread edits the list), and a single mutable position object is reused for the whole chunk instead of allocating one per block.
- **No stale outlines on live updates** (`ScanController.onBlockChange`): when a block changes from one target to another, the old color outline is removed instead of stacking both colors; each change refreshes rendering once.
- **Safer saving** (`ScanStore.save`): the config directory is created before writing.
- **Menu fixes** (`ScanManageScreen`): "block you are looking at" now raycasts from the exact eye position; editing a tag entry (`xray:block_tag`, not yet supported in the UI) shows a chat message instead of crashing; closing the menu now uses the official `KeyMapping.matches`.
- `fabric.mod.json` icon points back to `logo-small.jpg`, which actually exists in the jar (the old `icon.png` was missing); version → `26.3.0.6`.
- Verified: byte-level diff of the 0.6 jar against 0.5 shows only the 5 classes above (11 class files) + version/icon + 3 lang files changed; everything else is identical. **Not yet tested in a real game** (check keys and counts against `docs/验证清单-26.3.0.5.md`; the 0.6 default keys should work out of the box).

### 26.3.0.5 (vs 26.3.0.4)

- **Top-left scan counts** (`HudOverlay`): while XRay is active, below the "XRay Active" label each enabled entry gets a row with a color swatch + name + number of scanned blocks found (`0`, greyed out, when none); lava gets its own row (when lava display is on), followed by a total. Counts refresh every 500ms and long lists fold automatically. Counting re-tests each scanned block per entry, so same-color entries (e.g. diamond ore vs deepslate diamond ore) are counted separately.
- **Fixed live lava color** (`ScanController.onBlockChange`): the constant `16711680` (`0x00FF0000`, alpha 0) is now `-65536` (`0xFFFF0000`), matching full scans.
- New lang keys `xray.hud.total`, `xray.hud.more` (en/zh/fr); version `26.3.0.4` → `26.3.0.5`.
- Nothing else changed. Verified: byte-level diff of the 26.3.0.5 jar against 26.3.0.4 shows only those two classes + version + lang files changed; all other entries are identical. **Not yet tested in a real game**; see the checklist in `docs/验证清单-26.3.0.5.md`.

## Source provenance (read first)

The Java sources in this repository were obtained by decompiling `advanced-xray-fabric-26.3.0.4.jar` with Vineflower, then applying the changes above. This is not a snapshot of the upstream project's original source tree. The decompiled code is readable but may differ from upstream in naming/formatting; for the original project, refer to the upstream repository.

## Building

The repository now uses a standard Fabric Loom build: JDK 25, Gradle 9.8.0, Loom 1.19.7, Loader 0.20.1 and Fabric API 0.169.4+26.4. GUI assets are restored under `src/client/resources/assets/xray/`.

Local build (Gradle 9.8.0 must be installed):

```bash
gradle --no-daemon clean build
```

JARs are written to `build/libs/`. GitHub Actions also builds the mod and uploads JAR artifacts; this repository does not create Releases automatically.

## Usage

Put `advanced-xray-fabric-26.4.0.8.jar` in your mods folder (remove older versions; don't keep two copies). Your `config/xray/` settings carry over. Default keys: `\` toggles XRay, `G` opens the menu (fixed for 26.3 SDL key codes in 0.6; if they still don't respond, rebind them in the key settings).

## Layout

- `src/client/java/pro/mikey/xray/` — Java sources (26 files)
- `src/client/resources/` — `fabric.mod.json`, mixin configs, access widener, lang files
- `docs/` — code walkthrough notes and the in-game verification checklist (Chinese)
