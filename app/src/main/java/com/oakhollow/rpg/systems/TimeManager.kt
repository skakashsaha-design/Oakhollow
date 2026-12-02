package com.oakhollow.rpg.systems

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.oakhollow.rpg.core.GameConfig

enum class DayPhase(val label: String) {
    DAWN("Dawn"),
    DAY("Day"),
    DUSK("Dusk"),
    NIGHT("Night")
}

/**
 * Lightweight day/night cycle controller for Canvas rendering.
 * Updates scalar [globalBrightness] (0.36f..1.0f), [overlayColor], and tracks elapsed days
 * with [advanceHours] support for sleeping at Inns/Campfires.
 */
class TimeManager {

    var elapsedSeconds: Float = 45f
        private set

    var globalBrightness: Float = 1.0f
        private set

    var phase: DayPhase = DayPhase.DAY
        private set

    var overlayColor: Int = Color.TRANSPARENT
        private set

    var onDayRolledOver: (() -> Unit)? = null

    val isNight: Boolean
        get() = phase == DayPhase.NIGHT

    val isDuskOrNight: Boolean
        get() = phase == DayPhase.DUSK || phase == DayPhase.NIGHT

    init {
        recalculateState()
    }

    fun reset() {
        elapsedSeconds = 45f
        recalculateState()
    }

    fun setTimeSeconds(seconds: Float) {
        val cycle = GameConfig.DAY_CYCLE_SECONDS
        elapsedSeconds = ((seconds % cycle) + cycle) % cycle
        recalculateState()
    }

    fun advanceHours(hours: Float) {
        val addSec = (hours / 24f) * GameConfig.DAY_CYCLE_SECONDS
        val sum = elapsedSeconds + addSec
        if (sum >= GameConfig.DAY_CYCLE_SECONDS) {
            onDayRolledOver?.invoke()
        }
        elapsedSeconds = sum % GameConfig.DAY_CYCLE_SECONDS
        recalculateState()
    }

    fun update(dt: Float) {
        val next = elapsedSeconds + dt
        if (next >= GameConfig.DAY_CYCLE_SECONDS) {
            elapsedSeconds = next % GameConfig.DAY_CYCLE_SECONDS
            onDayRolledOver?.invoke()
        } else {
            elapsedSeconds = next
        }
        recalculateState()
    }

    fun normalizedTime(): Float {
        return (elapsedSeconds / GameConfig.DAY_CYCLE_SECONDS).coerceIn(0f, 1f)
    }

    fun formatClock(): String {
        val totalMinutes = (normalizedTime() * 24f * 60f).toInt() % (24 * 60)
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        val hStr = if (hours < 10) "0$hours" else "$hours"
        val mStr = if (minutes < 10) "0$minutes" else "$minutes"
        return "$hStr:$mStr"
    }

    fun renderBrightnessOverlay(canvas: Canvas, paint: Paint, isInterior: Boolean = false) {
        if (isInterior) return
        val alpha = Color.alpha(overlayColor)
        if (alpha <= 2) return
        paint.color = overlayColor
        canvas.drawRect(
            0f,
            0f,
            GameConfig.VIRTUAL_WIDTH.toFloat(),
            GameConfig.VIRTUAL_HEIGHT.toFloat(),
            paint
        )
    }

    private fun recalculateState() {
        val t = normalizedTime()

        when {
            t < 0.20f -> {
                phase = DayPhase.NIGHT
                globalBrightness = 0.36f
                overlayColor = Color.argb(122, 10, 16, 42)
            }
            t < 0.32f -> {
                phase = DayPhase.DAWN
                val k = (t - 0.20f) / 0.12f
                globalBrightness = lerp(0.36f, 1.0f, k)
                val alpha = lerp(122f, 0f, k).toInt().coerceIn(0, 122)
                val r = lerp(10f, 92f, k).toInt().coerceIn(0, 255)
                val g = lerp(16f, 54f, k).toInt().coerceIn(0, 255)
                val b = lerp(42f, 36f, k).toInt().coerceIn(0, 255)
                overlayColor = Color.argb(alpha, r, g, b)
            }
            t < 0.68f -> {
                phase = DayPhase.DAY
                globalBrightness = 1.0f
                overlayColor = Color.TRANSPARENT
            }
            t < 0.80f -> {
                phase = DayPhase.DUSK
                val k = (t - 0.68f) / 0.12f
                globalBrightness = lerp(1.0f, 0.36f, k)
                val alpha = lerp(0f, 122f, k).toInt().coerceIn(0, 122)
                val r = lerp(110f, 10f, k).toInt().coerceIn(0, 255)
                val g = lerp(58f, 16f, k).toInt().coerceIn(0, 255)
                val b = lerp(34f, 42f, k).toInt().coerceIn(0, 255)
                overlayColor = Color.argb(alpha, r, g, b)
            }
            else -> {
                phase = DayPhase.NIGHT
                globalBrightness = 0.36f
                overlayColor = Color.argb(122, 10, 16, 42)
            }
        }
    }

    private fun lerp(a: Float, b: Float, t: Float): Float {
        return a + (b - a) * t.coerceIn(0f, 1f)
    }
}
