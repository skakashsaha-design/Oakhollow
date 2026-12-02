package com.oakhollow.rpg.core

/**
 * Global tuning constants optimized for 1 GB RAM / Android 8.1 (API 27+) devices
 * (Samsung Galaxy A2 Core target class).
 */
object GameConfig {
    // Low internal 16:9 landscape virtual resolution scaled crisply to screen.
    const val VIRTUAL_WIDTH = 480
    const val VIRTUAL_HEIGHT = 270

    // Default 30 FPS for steady battery & thermal behavior (user-adjustable 30/45/60).
    const val TARGET_FPS = 30
    const val MAX_DELTA_SECONDS = 0.05f

    const val TILE_SIZE = 16

    // Fixed object pools (zero runtime heap churn on 1 GB RAM phones)
    const val MAX_ACTIVE_ENEMIES = 64
    const val MAX_WILD_ANIMALS = 28
    const val MAX_LOOT_DROPS = 24
    const val MAX_FLOATING_TEXTS = 20
    const val MAX_PROJECTILES = 20
    const val MAX_INVENTORY_SLOTS = 24
    const val MAX_RENDER_SORT = 180
    const val MAX_AMBIENT_PARTICLES = 28
    const val MAX_WEATHER_DROPS = 28

    // Active simulation radius around player (world pixels) for chunk-based CPU efficiency
    const val ENTITY_ACTIVE_RADIUS = 380f

    // Day/night lightweight cycle (4 minutes full cycle)
    const val DAY_CYCLE_SECONDS = 240f

    const val SAVE_FILE_NAME = "oakhollow_save_v3.json"
    const val LEGACY_SAVE_FILE_NAME = "oakhollow_save_v2.json"
    const val SETTINGS_FILE_NAME = "oakhollow_settings_v3.json"
}
