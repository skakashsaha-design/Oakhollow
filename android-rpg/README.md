# Oakhollow RPG — Native Android (Kotlin, API 27+)

A lightweight, strictly offline single-player 2D open-world RPG built natively in Kotlin using `SurfaceView` and `Canvas`—optimized specifically for **1 GB RAM**, **Android 8.1 (API 27)**, and low-end CPUs/GPUs.

## Milestone 1 Contents
- **World**: `Oakhollow Village` (safe hub with houses, fences, lanterns, village well, signpost) connected seamlessly to `Whispering Woods` (clearings, stream with bridge, mossy healing shrine, treasure chest).
- **Time & Brightness**: `TimeManager` updates `globalBrightness` and a flat ARGB tint overlay across Dawn, Day, Dusk, and Night with zero GPU shaders.
- **Enemy AI**: Pooled `Forest Slime` & `Timber Wolf` entities with `IDLE / PATROL / CHASE / WINDUP / ATTACK / RETURN / DEAD` FSM, obstacle wall-slide steering, pairwise separation, and nocturnal aggression.
- **Inventory & Equipment**: `InventoryManager` + `res/layout/layout_inventory_grid.xml` (4x4 grid, 4 gear slots, Use/Equip/Drop) synced directly with `SaveManager` atomic JSON persistence.
- **8-Bit Audio**: `AudioManager` synthesizes unsigned 8-bit PCM SFX (`ENCODING_PCM_8BIT` at 8,000 Hz mono, `< 8 KB` total) using a single reusable `MODE_STREAM` `AudioTrack`.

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
