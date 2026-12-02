```text
  ___   _   _  ___  _  _  ___  _    _    ___  __      __   ___  ___   ___
 / _ \ /_\ | |/ / || |/ _ \| |  | |  / _ \ \ \    / /  | _ \| _ \ / __|
| (_) / _ \| ' <| __ | (_) | |__| |_| (_) | \ \/\/ /   |   /|  _/| (_ |
 \___/_/ \_\_|\_\_||_|\___/|____|____\___/   \_/\_/    |_|_\|_|   \___|
  >> KINGDOM OF ELDORIA // NATIVE ANDROID OPEN-WORLD 2.5D/3D RPG // API 27+ <<
```

# ELDORIA: OAKHOLLOW RPG — NATIVE ANDROID APK EDITION

> **Pure Kotlin · Zero WebViews · Zero External Libraries · Engineered for 1 GB RAM & Android 8.1 Oreo (API 27+)**

`Eldoria: Oakhollow RPG` is a standalone, strictly offline native Android open-world action-RPG built directly on `android.app.Activity`, `SurfaceView`, OpenGL ES 2.0, and low-footprint `Canvas` + `android.graphics.Camera` 3D depth rendering. Every system—`256×192` multi-biome streaming, 8 enterable buildings & dungeons, 12-species monster + boss AI, 50+ weapon/armor catalog, crafting stations, magic spells, boats, mounts, dynamic weather/seasons, 8-bit PCM `AudioTrack` synthesis, Android hardware key mapping, and atomic JSON saves—is tuned for smooth play on 1 GB RAM phones.

---

## :: SYSTEM TELEMETRY & ENGINE SPEC

| MODULE | SPECIFICATION | RUNTIME FOOTPRINT |
| :--- | :--- | :--- |
| **Platform** | Native Android Kotlin (`minSdk = 27`, `targetSdk = 34`) | **0 KB** third-party bloat |
| **Orientation** | Locked `sensorLandscape` + Sticky Immersive Mode | `480×270` virtual `RGB_565` buffer |
| **3D Depth Renderer** | `GlEngine3D` (OpenGL ES 2.0 cubes) + `Renderer3D` (Y-sorted 2.5D) | Pre-allocated `DepthItem[180]` |
| **Open World Scale** | Seamless `256×192` Overworld (`4096×3072` px) + 8 `24×18` Interiors | **~98 KB** ByteArray buffers |
| **Memory Budget** | Single `256×256` pixel atlas + fixed entity/projectile/loot pools | **< 650 KB** core assets + FB |
| **Audio Engine** | Procedural 8-bit PCM `AudioTrack` (`MODE_STREAM`, `8 kHz` mono) | **< 12 KB** SFX + 1 KB music stream |
| **Network & Perms** | Strictly offline, zero manifest permissions declared | **0 bytes** network traffic |

---

## :: OPEN-WORLD EXPANSION SYSTEMS

### 1. Massive Connected World & 8 Enterable Interiors (`WorldManager.kt`)
- **Overworld Biomes & Settlements (`256×192`)**: *Oakhollow Village*, *Sunlit Farms*, *Whispering Woods & Sylvan Boss Glade*, *Mossrock Foothills*, *Frostpeak Snowy Mountains*, *Ancient Battlefield*, *Thornbrook Town*, *Silverstream River*, *Emerald Lake & Waterfall*, *Port Brine Harbor*, *Suncoast Beach*, *Deep Sapphire Sea*, *Sapphire Isle*, *Solis Desert*, *Mirewood Swamp*, *Sunken Ruins & Abandoned Castle*, and *Ironjaw Bandit Camp*.
- **Enterable Spaces (`24×18`)**: *Oakhollow Blacksmith Forge*, *Bram's General Store*, *The Golden Acorn Inn*, *Elder Arcane Library*, *Thornbrook Tavern*, *Mossrock Deep Cavern*, *Shadow Crypt Dungeon*, and *Sapphire Isle Hidden Temple* with beds (`+8h` rest), shelves, anvils, cauldrons, and treasure vaults.
- **Traversal & World Activities**: Sail across lakes and deep ocean by **Boat**, tame and ride **Eldorian Horses**, mine **Copper / Iron / Gold & Crystal veins**, chop **Oak & Pine timber**, gather **Herbs & Mushrooms**, fish **Silverstream Trout & Golden Koi** at sparkling docks, and unlock **Fog-of-War Fast Travel Shrines** via the offline **Atlas**.

### 2. Combat, Magic, Weapons, Armor, Crafting & Bosses
- **50+ Items & 6 Gear Slots (`ItemManager.kt`, `InventoryManager.kt`)**: Swords, Greatsword, Daggers, Axes, War Hammer, Mace, Spears, Halberd, Bows, Crossbow, Fire/Ice/Healing Staves across **5 Rarity Tiers** (*Common → Legendary*), plus 6 equipment slots (*Weapon, Shield, Armor, Helmet, Boots/Gloves, Accessory*).
- **4 Crafting Stations (`CraftingManager.kt`)**: *Survival Craft*, *Blacksmith Forge*, *Alchemy Table*, and *Cooking Hearth*.
- **8 Skills & 5 Spells (`SkillManager.kt`, `MagicSystem.kt`)**: Auto-leveling *Swordsmanship, Archery, Defense, Magic, Hunting, Crafting, Fishing, Survival* + active **Fireball, Ice Bolt, Lightning Strike, Healing Light, Earth Shield**, and **Dodge Roll** (`ROLL`) invulnerability.
- **10 Enemies + 2 Multi-Phase Bosses (`Enemy.kt`, `CombatSystem.kt`)**: *Slime, Venom Spider, Timber Wolf, Goblin, Skeleton, Bandit, Crag Orc, Mirewood Witch (ranged caster), Dark Knight, Highland Grizzly*, and multi-phase bosses **Sylvan Root-Guardian** & **Cave Troll Warlord**.
- **Weather, Seasons & Day/Night (`WeatherManager.kt`, `TimeManager.kt`)**: Dynamic *Spring / Summer / Autumn / Winter* progression with *Clear, Overcast, Rain, Storm (lightning), Misty Fog, Breezy, and Snowfall* scalable via **Graphics Presets** (*Very Low / Low / Medium*).

### 3. Android-First Controls, Key Mapper & Non-Overlapping HUD
- **`MainActivity.kt` (`DpadSurfaceView`) + `TouchControls.kt`**: Zero-overlap Android SurfaceView 8-way/4-way D-Pad, customizable scale/opacity/handedness, combat triggers (`ATK`, `ACT`, `SPL`, `ROLL`, `RUN`, `HP`, `RIDE`/`BOAT`), and single-active modal screens (`UIManager.kt`).
- **`KeyMapper.kt`**: Rebindable Android D-Pad & Bluetooth/USB Gamepad buttons (`A/B/X/Y/L1/R1/L2/R2/START/SELECT` + analog stick).

---

## :: AUTOMATED APK BUILD PIPELINE (GITHUB ACTIONS)

The root workflow at **`.github/workflows/build-apk.yml`** compiles both **Debug** and **Keystore-Signed Release** APKs automatically on every push, pull request, or manual dispatch—skipping unit tests and lint blockers.

1. Trigger **`Build Android APK`** in your repository **Actions** tab (or push a commit).
2. Download the compiled APKs from **Artifacts**:
   - `oakhollow-rpg-debug-apk` (`OakhollowRPG-debug.apk`)
   - `oakhollow-rpg-release-apk` (`OakhollowRPG-release.apk`)
3. Push any version tag (`git tag v2.0.0 && git push --tags`) to attach both APKs automatically to a **GitHub Release**.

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
│       │   ├── entities/             # Player, NPC (15), Enemy (+2 Bosses), WildAnimal (8), LootDrop
│       │   ├── graphics/             # GlEngine3D (GLES 2.0 cubes), SpriteAtlas (256x256), Renderer3D
│       │   ├── systems/              # Crafting, Skills, Magic, Weather, Time, Audio, KeyMapper, Inventory, Items, Quests, Save, Map, Dialogue
│       │   ├── ui/                   # TouchControls, UIManager, InventoryOverlayController
│       │   └── world/                # WorldManager (256x192 map + 8 enterable interiors)
│       └── res/layout/layout_inventory_grid.xml
├── keystore/                         # Local keytool generator & properties template
├── build.gradle.kts
├── settings.gradle.kts
└── gradle.properties                 # android.useAndroidX=false (zero overhead)
```
