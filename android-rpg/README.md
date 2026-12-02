# Oakhollow RPG — Native Android (Kotlin, API 27+)

A lightweight, strictly offline single-player 2D open-world RPG built natively in Kotlin using `SurfaceView` and `Canvas`—optimized specifically for **1 GB RAM**, **Android 8.1 (API 27)**, and low-end CPUs/GPUs.

## Milestone 1 Contents
- **Landscape & Zero Overlap**: Locked `sensorLandscape` orientation, single active `ScreenState` screen/modal at a time, and spaced touch controls with optional left-handed layout.
- **Key Mapper & Graphics Settings**: `KeyMapper` supports 12 rebindable keyboard/gamepad actions, while tabbed Settings configure 30/45/60 FPS, Crisp/Soft scaling, Day/Night tint, and Damage popups.
- **8-Bit Sound & Music**: `AudioManager` synthesizes unsigned 8-bit PCM SFX (`ENCODING_PCM_8BIT` at 8,000 Hz mono) plus an on-the-fly chiptune background music loop (`< 9 KB` total) with independent Music/SFX volume and mute.
- **World, Time & Enemy AI**: `Oakhollow Village` + `Whispering Woods`, shader-free `TimeManager` `globalBrightness`, Guard Alden's *"Trouble in the Forest"* quest, and pooled Enemy FSM with obstacle sliding.
- **Inventory & Saves**: Compact landscape `res/layout/layout_inventory_grid.xml` + `InventoryManager` synced with atomic `SaveManager` JSON persistence.

## Building Debug & Signed Release APKs
### Local Keystore + Gradle Build
1. Generate a release keystore (`app/oakhollow-release.jks`) and `keystore.properties`:
   ```bash
   bash keystore/generate-keystore.sh
   ```
2. Build Debug and Signed Release APKs without failing on unit tests or lint:
   ```bash
   gradle assembleDebug assembleRelease -x test -x lint --no-daemon
   ```

### Automated GitHub Actions Workflow
`.github/workflows/build-apk.yml` sets up JDK 17, Android SDK 34, and Gradle 8.7, restores or generates `app/oakhollow-release.jks`, compiles both Debug and Signed Release APKs (`-x test -x lint`), and uploads them as workflow artifacts.
