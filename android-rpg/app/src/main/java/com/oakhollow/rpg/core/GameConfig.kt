package com.oakhollow.rpg.core

/**
 * Global tuning constants optimized for 1 GB RAM / Android 8.1 (API 27) devices.
 */
object GameConfig {
    // Low internal virtual resolution scaled crisply to device screen.
    // Keeps software/canvas pixel fill-rate tiny on low-end GPUs.
    const val VIRTUAL_WIDTH = 480
    const val VIRTUAL_HEIGHT = 270

    // Default 30 FPS for steady battery & thermal behavior on 1 GB RAM phones (configurable 30/45/60).
    const val TARGET_FPS = 30
    const val FRAME_TIME_MS = 1000L / TARGET_FPS
    const val MAX_DELTA_SECONDS = 0.05f

    const val TILE_SIZE = 16

    // Entity pooling caps (never allocate enemies/loot/texts during gameplay)
    const val MAX_ACTIVE_ENEMIES = 10
    const val MAX_LOOT_DROPS = 12
    const val MAX_FLOATING_TEXTS = 16
    const val MAX_INVENTORY_SLOTS = 16

    // Day/night lightweight cycle (4 minutes full cycle)
    const val DAY_CYCLE_SECONDS = 240f

    const val SAVE_FILE_NAME = "oakhollow_save_v1.json"
    const val SETTINGS_FILE_NAME = "oakhollow_settings_v1.json"
}
