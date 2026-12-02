```text
  ___   _   _  ___  _  _  ___  _    _    ___  __      __   ___  ___   ___
 / _ \ /_\ | |/ / || |/ _ \| |  | |  / _ \ \ \    / /  | _ \| _ \ / __|
| (_) / _ \| ' <| __ | (_) | |__| |_| (_) | \ \/\/ /   |   /|  _/| (_ |
 \___/_/ \_\_|\_\_||_|\___/|____|____\___/   \_/\_/    |_|_\|_|   \___|
  >> NATIVE ANDROID OPEN-WORLD 2.5D/3D RPG // API 27+ // 1 GB RAM ENGINE <<
```

# OAKHOLLOW RPG — NATIVE ANDROID APK EDITION

> **Pure Kotlin · Zero WebViews · Zero Third-Party Libraries · Engineered for 1 GB RAM & Android 8.1 Oreo (API 27+)**

`Oakhollow RPG` is a standalone, strictly offline native Android open-world action-RPG built directly on `android.app.Activity`, `SurfaceView`, and hardware-friendly `Canvas` + `android.graphics.Camera` 3D depth rendering. Every subsystem—terrain streaming, extruded 3D geometry, wildlife/enemy AI, 8-bit DSP audio, Android gamepad/D-pad key mapping, and atomic JSON saves—is tuned for ultra-low memory pressure, zero garbage-collection stutters, and minimal APK size.

---

## :: SYSTEM TELEMETRY & TARGET SPEC

| MODULE | SPECIFICATION | RUNTIME FOOTPRINT |
| :--- | :--- | :--- |
| **Platform** | Native Android Kotlin (`minSdk = 27`, `targetSdk = 34`) | **0 KB** third-party bloat |
| **Orientation** | Locked `sensorLandscape` + Sticky Immersive Mode | `480×270` virtual `RGB_565` buffer |
| **3D Depth Renderer** | `Renderer3D` (`android.graphics.Camera` + Y-sorted extrusion + shadows) | Pre-allocated `DepthItem[160]` |
| **World Scale** | Seamless `128×96` tiles (`2048×1536` px) across **8 Regions** | **~24 KB** ByteArray tilemap |
| **Memory Budget** | Single `256×256` atlas + fixed enemy/animal/loot pools | **~259 KB** FB + **~262 KB** Atlas |
| **Audio Engine** | Procedural 8-bit PCM `AudioTrack` (`MODE_STREAM`, `8 kHz` mono) | **< 9 KB** SFX + 1 KB music stream |
| **Network & Perms** | Strictly offline, zero manifest permissions declared | **0 bytes** network traffic |

---

## :: CORE ARCHITECTURE

### 1. Landscape-Locked Non-Overlapping Engine & 3D Depth
- **`MainActivity.kt` & `AndroidManifest.xml`**: Enforces `SCREEN_ORIENTATION_SENSOR_LANDSCAPE`, API 27–34 sticky immersive fullscreen, `largeHeap="false"`, zero network permissions, OpenGL ES 2.0 declaration, a dedicated `SurfaceView` Canvas on-screen D-Pad controller (`DpadSurfaceView`), and Android hardware D-Pad / Gamepad (`KeyEvent` & `AXIS_X`/`AXIS_Y`) forwarding.
- **`GameView.kt`**: Renders onto a `480×270` `RGB_565` bitmap scaled smoothly or crisply (`Crisp Nearest` / `Soft`) at user-selectable **30 / 45 / 60 FPS**.
- **`GlEngine3D.kt`**: Translucent OpenGL ES 2.0 `GLSurfaceView` rendering pooled 3D shaded cubes and rotating monolith crystals for environmental objects (trees, houses, pillars, rocks, shrines, barrels, chests, tents) synchronized to the camera with zero per-frame allocations.
- **`Renderer3D.kt`**: Projects rotating 3D octahedron crystals via `android.graphics.Camera`, extrudes walls/roofs/pillars/caves/tents in 2.5D/3D depth with ground oval shadows, sorts draw order by Y-depth, and pools 3D particles (fireflies, sprint dust, sword hit sparks).
- **`GameManager.kt` & `UIManager.kt`**: Enforces strictly **one active `ScreenState` at a time** (`TITLE`, `PLAYING`, `INVENTORY`, `SHOP`, `QUESTS`, `MAP`, `PAUSE`, `SETTINGS`, `GAME_OVER`)—zero overlapping screens.

### 2. Expansive 8-Region Open World, Wildlife, Enemies, NPCs & Shops
- **`WorldManager.kt`**: `128×96` connected world spanning **Oakhollow Village**, **Sunlit Fields**, **Whispering Woods**, **Mossrock Cavern**, **Silverstream River** (3 bridges & animated water), **Sunken Ruins**, **Ironjaw Bandit Camp**, and **Thornbrook Outpost** with chests, healing shrines, and crossroads signs.
- **`Enemy.kt` & `CombatSystem.kt`**: Proximity-culled `EnemyPool(26)` featuring **5 animated enemy types** (*Forest Slime*, *Timber Wolf*, *Goblin Raider*, *Ruin Skeleton*, *Ironjaw Bandit*) with lunge hops, attack windup telegraphs, knockback, hit sparks, and dual-layer player sword slash arcs.
- **`WildAnimal.kt`**: Proximity-culled `AnimalPool(16)` adding animated **Deer**, **Rabbits**, **Wild Boars**, and **Songbirds** that graze, hop, and flee when approached.
- **`NPC.kt`, `QuestManager.kt` & `ItemManager.kt`**: **7 animated NPCs** (*Guard Alden*, *Merchant Bram*, *Blacksmith Toren*, *Healer Lyra*, *Farmer Owen*, *Elder Mara*, *Trader Kira*) offering **4 multi-region quests**, free healing, and **Buy/Sell Merchant Shops** stocked across **17 items** (Weapons, Armor, Helmets, Accessories, Potions, Food, Loot/Relics).
- **`TimeManager.kt`**: Shader-free Dawn / Day / Dusk / Night progression computing scalar `globalBrightness` (`0.36f..1.0f`) and nocturnal enemy aggression scaling.

### 3. Android-First Controls, Key Mapper, Graphics & 8-Bit Sound/Music
- **`TouchControls.kt`**: Instant-response virtual Analog Stick or toggleable **8-Way Android D-Pad**, left/right-hand swap, adjustable scale/opacity, and clearly spaced `ATK`, `TALK`, `RUN`, `HP` buttons.
- **`KeyMapper.kt`**: Android-native default bindings (`D-PAD`, `PAD A/B/X/Y/L1/R1/START/SELECT`, plus Gamepad analog stick) with live conflict-safe rebinding.
- **`AudioManager.kt`**: Synthesizes 8-bit square/noise/arpeggio SFX plus a live Dorian chiptune background music loop in 1 KB chunks, controlled via **Music Volume**, **SFX Volume**, and **Master Mute**.
- **`InventoryManager.kt` & `layout_inventory_grid.xml`**: Scroll-safe landscape `4×4` native `GridLayout` + 4 gear slots (`Weapon`, `Armor`, `Helmet`, `Accessory`) synced with `SaveManager.kt`.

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
│       ├── AndroidManifest.xml       # sensorLandscape lock, zero permissions
│       ├── java/com/oakhollow/rpg/
│       │   ├── MainActivity.kt       # Lifecycle, SurfaceView D-Pad, GL layer, key/pad forwarding
│       │   ├── core/                 # GameConfig, GameView, GameManager
│       │   ├── entities/             # Player, NPC, Enemy (+Pool), WildAnimal, LootDrop
│       │   ├── graphics/             # GlEngine3D (GLES 2.0 cubes), SpriteAtlas, Renderer3D
│       │   ├── systems/              # Time, Audio, KeyMapper, Inventory, Items, Quests, Save, Map
│       │   ├── ui/                   # TouchControls, UIManager, InventoryOverlayController
│       │   └── world/                # WorldManager (128x96 map, 8 connected regions)
│       └── res/layout/layout_inventory_grid.xml
├── keystore/                         # Local keytool generator & properties template
├── build.gradle.kts
├── settings.gradle.kts
└── gradle.properties                 # android.useAndroidX=false (zero overhead)
```
