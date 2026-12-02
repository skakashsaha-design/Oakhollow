```text
  ___   _   _  ___  _  _  ___  _    _    ___  __      __   ___  ___   ___
 / _ \ /_\ | |/ / || |/ _ \| |  | |  / _ \ \ \    / /  | _ \| _ \ / __|
| (_) / _ \| ' <| __ | (_) | |__| |_| (_) | \ \/\/ /   |   /|  _/| (_ |
 \___/_/ \_\_|\_\_||_|\___/|____|____\___/   \_/\_/    |_|_\|_|   \___|
  >> NATIVE ANDROID OPEN-WORLD 2D RPG // API 27+ // ZERO-BLOAT ENGINE <<
```

# OAKHOLLOW RPG — NATIVE ANDROID APK EDITION

> **Pure Kotlin · Zero WebViews · Zero Third-Party Libraries · Engineered for 1 GB RAM & Android 8.1 Oreo (API 27+)**

`Oakhollow RPG` is a standalone, strictly offline native Android action-RPG built directly on `android.app.Activity`, `SurfaceView`, and hardware-friendly `Canvas` rendering. Every subsystem—graphics, AI, 8-bit DSP audio, key mapping, and atomic JSON saves—is tuned for ultra-low memory pressure, zero garbage-collection stutters, and tiny APK size.

---

## :: SYSTEM TELEMETRY & TARGET SPEC

| MODULE | SPECIFICATION | RUNTIME FOOTPRINT |
| :--- | :--- | :--- |
| **Platform** | Native Android Kotlin (`minSdk = 27`, `targetSdk = 34`) | **0 KB** third-party bloat |
| **Orientation** | Locked `sensorLandscape` (aspect-guarded touch input) | `480×270` virtual `RGB_565` buffer |
| **Memory Budget** | Fixed `RGB_565` framebuffer + `256×256` single atlas + pools | **~259 KB** FB + **~262 KB** Atlas |
| **Audio Engine** | Procedural 8-bit PCM `AudioTrack` (`MODE_STREAM`, `8 kHz` mono) | **< 9 KB** SFX + 1 KB music stream |
| **Network** | Strictly offline (`INTERNET` permission omitted) | **0 bytes** network traffic |
| **Persistence** | Atomic `.tmp` -> rename JSON offline save & settings | Internal `filesDir` |

---

## :: CORE ARCHITECTURE

### 1. Landscape-Locked Non-Overlapping Engine
- **`MainActivity.kt` & `AndroidManifest.xml`**: Enforces `SCREEN_ORIENTATION_SENSOR_LANDSCAPE`, fullscreen sticky immersive mode, and clean lifecycle auto-save/music pause hooks.
- **`GameView.kt`**: Renders onto a `480×270` `RGB_565` bitmap scaled to device aspect ratio with selectable **30 / 45 / 60 FPS** frame pacing and **Crisp Nearest / Soft** pixel filtering.
- **`GameManager.kt` & `UIManager.kt`**: Enforces strictly **one active `ScreenState` at a time** (`TITLE`, `PLAYING`, `INVENTORY`, `QUESTS`, `MAP`, `PAUSE`, `SETTINGS`, `GAME_OVER`)—eliminating overlapping menus and HUD collisions.

### 2. World, AI, Combat & Temporal Cycle
- **`WorldManager.kt`**: `48×36` flat `ByteArray` map (`~3.5 KB`) connecting **Oakhollow Village** (houses, well, lanterns, crossroads sign) to **Whispering Woods** (stream, wooden bridge, healing shrine, supply chest) with O(1) collision and viewport culling.
- **`Enemy.kt` & `CombatSystem.kt`**: Pre-allocated `EnemyPool(10)`, `LootPool(12)`, and `FloatingText(16)` pools driving **Forest Slimes** and **Timber Wolves** via a finite-state machine (`IDLE → PATROL → CHASE → WINDUP → ATTACK → RETURN → DEAD`) with orthogonal obstacle steering and pairwise separation.
- **`TimeManager.kt`**: Shader-free Dawn / Day / Dusk / Night progression computing scalar `globalBrightness` (`0.36f..1.0f`) and nocturnal enemy aggression scaling with zero GPU shader passes.
- **`NPC.kt` & `QuestManager.kt`**: **Guard Alden** patrols Oakhollow Gate by day, holds lantern watch at night, and tracks *"Trouble in the Forest"* (`5 Forest Slimes → 100 XP + 50 Gold + Leather Armor`).

### 3. Controls, Key Mapper, Graphics & 8-Bit Sound/Music
- **`TouchControls.kt`**: Mathematically spaced thumb buttons (`ATK`, `ACT`, `RUN`, `POT`) + floating left/right-hand swappable virtual joystick (`0.75×..1.20×` scale, zero edge overlap).
- **`KeyMapper.kt`**: Live rebindable hardware keyboard & gamepad input across 12 actions (`WASD`, `Space`, `E`, `Shift`, `Q`, `I`, `L`, `M`, `Esc` + built-in D-Pad/Controller aliases) with automatic conflict swap.
- **`AudioManager.kt`**: Synthesizes 8-bit square/noise/arpeggio SFX plus a live Dorian chiptune background music loop in 1 KB chunks, controlled via independent **Music Volume**, **SFX Volume**, and **Master Mute** sliders.
- **`InventoryManager.kt` & `layout_inventory_grid.xml`**: Scroll-safe landscape `4×4` native `GridLayout` + 4 gear slots (`Weapon`, `Armor`, `Helmet`, `Accessory`) synced directly with `SaveManager.kt`.

---

## :: AUTOMATED APK BUILD PIPELINE (GITHUB ACTIONS)

The root workflow at **`.github/workflows/build-apk.yml`** compiles both **Debug** and **Keystore-Signed Release** APKs automatically on every push, pull request, or manual dispatch—skipping unit tests and lint blockers.

1. **Push or trigger** the `Build Android APK` workflow under the repository **Actions** tab.
2. GitHub Actions provisions **JDK 17**, **Android SDK 34**, and **Gradle 8.7**, generates or decodes `app/oakhollow-release.jks`, and runs:
   ```bash
   gradle assembleDebug assembleRelease -x test -x lint -x testDebugUnitTest -x testReleaseUnitTest --no-daemon --stacktrace
   ```
3. Download your installable `.apk` files from the workflow run's **Artifacts**:
   - `oakhollow-rpg-debug-apk` (`OakhollowRPG-debug.apk`)
   - `oakhollow-rpg-release-apk` (`OakhollowRPG-release.apk`)
4. Pushing any version tag (e.g., `git tag v1.0.0 && git push --tags`) automatically attaches both APKs to a **GitHub Release**.

> **Optional Custom Signing Secrets**: Add `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` in **Repository Settings → Secrets → Actions** to sign releases with your production key. If omitted, CI automatically generates a valid 2048-bit RSA release keystore on the runner.

---

## :: LOCAL APK COMPILATION

```bash
# 1. Generate local release keystore & keystore.properties
bash keystore/generate-keystore.sh

# 2. Build Debug + Signed Release APKs (unit tests & lint skipped)
gradle assembleDebug assembleRelease -x test -x lint -x testDebugUnitTest -x testReleaseUnitTest --no-daemon

# Output APKs:
#   app/build/outputs/apk/debug/app-debug.apk
#   app/build/outputs/apk/release/app-release.apk
```

---

## :: REPOSITORY TREE

```text
├── .github/workflows/build-apk.yml   # Automated Debug + Signed Release APK CI
├── app/
│   ├── build.gradle.kts              # API 27–34 config, R8 shrink, release signing
│   ├── proguard-rules.pro            # Keeps com.oakhollow.rpg.** symbols
│   └── src/main/
│       ├── AndroidManifest.xml       # sensorLandscape lock, zero INTERNET perm
│       ├── java/com/oakhollow/rpg/
│       │   ├── MainActivity.kt       # Lifecycle, key forwarding, XML overlay host
│       │   ├── core/                 # GameConfig, GameView, GameManager
│       │   ├── entities/             # Player, NPC, Enemy (+Pool), LootDrop
│       │   ├── graphics/             # Single 256x256 procedural SpriteAtlas
│       │   ├── systems/              # Time, Audio, KeyMapper, Inventory, Quests, Save, Map
│       │   ├── ui/                   # TouchControls, UIManager, InventoryOverlayController
│       │   └── world/                # WorldManager (Oakhollow Village + Whispering Woods)
│       └── res/layout/layout_inventory_grid.xml
├── keystore/                         # Local keytool generator & properties template
├── build.gradle.kts
├── settings.gradle.kts
└── gradle.properties                 # android.useAndroidX=false (zero overhead)
```
