package com.oakhollow.rpg.systems

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.oakhollow.rpg.core.GameConfig

enum class WeatherType(val label: String) {
    SUNNY("Clear"),
    CLOUDY("Overcast"),
    RAINY("Rain"),
    STORMY("Storm"),
    FOGGY("Misty"),
    WINDY("Breezy"),
    SNOWY("Snowfall")
}

enum class Season(val label: String) {
    SPRING("Spring"),
    SUMMER("Summer"),
    AUTUMN("Autumn"),
    WINTER("Winter")
}

enum class GraphicsQuality(val label: String, val particleScale: Float) {
    VERY_LOW("Very Low (1GB Safe)", 0.35f),
    LOW("Low (Balanced)", 0.65f),
    MEDIUM("Medium (Rich FX)", 1.0f)
}

private class WeatherParticle {
    var x: Float = 0f
    var y: Float = 0f
    var speed: Float = 90f
}

/**
 * Lightweight dynamic Weather & Seasonal Calendar controller.
 * Uses a single tiny fixed pool [WeatherParticle[28]] scaled by GraphicsQuality
 * and respects indoor zones (never rains inside caves or houses).
 */
class WeatherManager {

    var currentWeather: WeatherType = WeatherType.SUNNY
    var currentSeason: Season = Season.SPRING
    var dayOfSeason: Int = 1

    private var weatherTimer: Float = 55f
    private var thunderFlashTimer: Float = 0f
    private var nextStormStrike: Float = 9f
    private var seedCounter: Int = 17

    private val drops = Array(GameConfig.MAX_WEATHER_DROPS) { WeatherParticle() }
    private val tintPaint = Paint()
    private val streakPaint = Paint().apply { strokeWidth = 1.2f; isAntiAlias = false }
    private val fogPaint = Paint()

    init {
        for (i in drops.indices) {
            drops[i].x = ((i * 53) % GameConfig.VIRTUAL_WIDTH).toFloat()
            drops[i].y = ((i * 37) % GameConfig.VIRTUAL_HEIGHT).toFloat()
            drops[i].speed = 75f + (i % 5) * 18f
        }
    }

    fun reset() {
        currentWeather = WeatherType.SUNNY
        currentSeason = Season.SPRING
        dayOfSeason = 1
        weatherTimer = 55f
        thunderFlashTimer = 0f
    }

    fun advanceDay() {
        dayOfSeason++
        if (dayOfSeason > 10) {
            dayOfSeason = 1
            val vals = Season.values()
            currentSeason = vals[(currentSeason.ordinal + 1) % vals.size]
        }
    }

    fun update(dt: Float, areaName: String, isInterior: Boolean, onThunderStrike: (() -> Unit)? = null) {
        if (thunderFlashTimer > 0f) {
            thunderFlashTimer = (thunderFlashTimer - dt).coerceAtLeast(0f)
        }

        if (isInterior) return

        // Force snowy weather in Frostpeak snow zones or Winter chill
        val isSnowZone = areaName.contains("Frostpeak") || areaName.contains("Snow")
        if (isSnowZone && currentWeather != WeatherType.SNOWY && currentWeather != WeatherType.WINDY) {
            currentWeather = WeatherType.SNOWY
        }

        weatherTimer -= dt
        if (weatherTimer <= 0f) {
            weatherTimer = 42f + (nextRand() % 38)
            pickNextWeather(isSnowZone)
        }

        if (currentWeather == WeatherType.STORMY) {
            nextStormStrike -= dt
            if (nextStormStrike <= 0f) {
                nextStormStrike = 7f + (nextRand() % 10)
                thunderFlashTimer = 0.24f
                onThunderStrike?.invoke()
            }
        }

        val windX = when (currentWeather) {
            WeatherType.STORMY -> -54f
            WeatherType.RAINY -> -28f
            WeatherType.WINDY -> -72f
            WeatherType.SNOWY -> -16f
            else -> 0f
        }
        val fallY = when (currentWeather) {
            WeatherType.STORMY -> 185f
            WeatherType.RAINY -> 145f
            WeatherType.SNOWY -> 34f
            WeatherType.WINDY -> 12f
            else -> 0f
        }

        if (fallY > 0f || windX != 0f) {
            for (p in drops) {
                p.x += windX * dt
                p.y += (fallY + p.speed * 0.25f) * dt
                if (p.y > GameConfig.VIRTUAL_HEIGHT) p.y -= GameConfig.VIRTUAL_HEIGHT
                if (p.x < 0f) p.x += GameConfig.VIRTUAL_WIDTH
                if (p.x >= GameConfig.VIRTUAL_WIDTH) p.x -= GameConfig.VIRTUAL_WIDTH
            }
        }
    }

    private fun pickNextWeather(isSnowZone: Boolean) {
        val roll = nextRand() % 100
        currentWeather = when {
            isSnowZone || currentSeason == Season.WINTER -> when {
                roll < 55 -> WeatherType.SNOWY
                roll < 80 -> WeatherType.CLOUDY
                else -> WeatherType.WINDY
            }
            currentSeason == Season.AUTUMN -> when {
                roll < 28 -> WeatherType.SUNNY
                roll < 50 -> WeatherType.WINDY
                roll < 72 -> WeatherType.FOGGY
                roll < 90 -> WeatherType.RAINY
                else -> WeatherType.STORMY
            }
            else -> when {
                roll < 42 -> WeatherType.SUNNY
                roll < 62 -> WeatherType.CLOUDY
                roll < 76 -> WeatherType.WINDY
                roll < 88 -> WeatherType.RAINY
                roll < 95 -> WeatherType.FOGGY
                else -> WeatherType.STORMY
            }
        }
    }

    fun render(canvas: Canvas, quality: GraphicsQuality, isInterior: Boolean) {
        if (isInterior) return

        // Ambient weather veil
        val veilColor = when (currentWeather) {
            WeatherType.CLOUDY -> Color.argb(26, 48, 56, 72)
            WeatherType.RAINY -> Color.argb(44, 24, 38, 62)
            WeatherType.STORMY -> Color.argb(66, 16, 22, 40)
            WeatherType.FOGGY -> Color.argb(68, 178, 192, 198)
            WeatherType.SNOWY -> Color.argb(24, 200, 220, 240)
            else -> 0
        }
        if (veilColor != 0) {
            tintPaint.color = veilColor
            canvas.drawRect(0f, 0f, GameConfig.VIRTUAL_WIDTH.toFloat(), GameConfig.VIRTUAL_HEIGHT.toFloat(), tintPaint)
        }

        if (thunderFlashTimer > 0f) {
            val flashAlpha = ((thunderFlashTimer / 0.24f) * 140f).toInt().coerceIn(0, 140)
            fogPaint.color = Color.argb(flashAlpha, 232, 242, 255)
            canvas.drawRect(0f, 0f, GameConfig.VIRTUAL_WIDTH.toFloat(), GameConfig.VIRTUAL_HEIGHT.toFloat(), fogPaint)
        }

        val activeDrops = (drops.size * quality.particleScale).toInt().coerceIn(4, drops.size)
        when (currentWeather) {
            WeatherType.RAINY, WeatherType.STORMY -> {
                streakPaint.color = Color.argb(145, 168, 206, 238)
                val dx = if (currentWeather == WeatherType.STORMY) -4f else -2f
                val dy = if (currentWeather == WeatherType.STORMY) 11f else 8f
                for (i in 0 until activeDrops) {
                    val p = drops[i]
                    canvas.drawLine(p.x, p.y, p.x + dx, p.y + dy, streakPaint)
                }
            }
            WeatherType.SNOWY -> {
                streakPaint.color = Color.argb(195, 244, 248, 255)
                for (i in 0 until activeDrops) {
                    val p = drops[i]
                    canvas.drawRect(p.x, p.y, p.x + 2f, p.y + 2f, streakPaint)
                }
            }
            WeatherType.WINDY -> {
                streakPaint.color = Color.argb(135, 198, 212, 146)
                for (i in 0 until (activeDrops / 2).coerceAtLeast(3)) {
                    val p = drops[i]
                    canvas.drawLine(p.x, p.y, p.x - 5f, p.y + 1.5f, streakPaint)
                }
            }
            else -> Unit
        }
    }

    private fun nextRand(): Int {
        seedCounter = (seedCounter * 1103515245 + 12345) and 0x7FFFFFFF
        return seedCounter
    }
}
