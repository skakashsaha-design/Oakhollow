# Oakhollow RPG — Native Android (Kotlin, API 27+)

A lightweight, strictly offline single-player 2D open-world RPG built natively in Kotlin using `SurfaceView` and `Canvas`—optimized specifically for **1 GB RAM**, **Android 8.1 (API 27)**, and low-end CPUs/GPUs.

## Milestone 1 Contents
- **World**: `Oakhollow Village` (safe hub with houses, fences, lanterns, village well, signpost) connected seamlessly to `Whispering Woods` (clearings, stream with bridge, mossy healing shrine, treasure chest).
- **Player**: Name, HP, Stamina, Level, XP, Gold, Attack, Defense, walking/sprinting, melee swing, taking damage, healing, leveling up, and village respawn.
- **NPC & Quest**: `Guard Alden` patrolling the north gate with Quest *"Trouble in the Forest"* (defeat 5 Forest Slimes -> return for `100 XP + 50 Gold + Leather Armor`).
- **Combat & Enemies**: Pooled `Forest Slime` entities with `IDLE / PATROL / CHASE / ATTACK / RETURN / DEAD` FSM, knockback, floating damage numbers, XP, and loot pouches.
- **Inventory & Equipment**: 16-slot inventory + 4 equipment slots (`Iron Sword`, `Healing Potion`, `Herbal Bread`, `Slime Gel`, `Leather Armor`).
- **Save/Load & Audio**: Atomic local JSON saves in `context.filesDir` (`New Game`, `Continue`, `Save`, `Load`), plus zero-asset procedural PCM `AudioTrack` SFX.
- **Touch Controls**: Multi-touch virtual joystick + `ATK`, `ACT`, `RUN`, `POT` buttons with adjustable scale & opacity.

## Building the APK
1. Open the `/android-rpg` directory in **Android Studio** (Hedgehog / Koala or newer).
2. Let Gradle sync (uses `compileSdk = 34`, `minSdk = 27`, Kotlin `1.9.24`, zero heavy dependencies).
3. Click **Build > Build Bundle(s) / APK(s) > Build APK(s)** or run `./gradlew assembleDebug`.
