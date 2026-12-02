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
 * Updates a scalar [globalBrightness] (0.36f..1.0f) and pre-computed ARGB [overlayColor]
 * so the game simulates dawn, day, dusk, and night transitions without shaders or per-pixel lighting.
 */
class TimeManager {

    var elapsedSeconds: Float = 45f
        private set

    /**
     * Global scene brightness in [0.36f, 1.0f]:
     * - 1.00f during full daylight
     * - 0.36f at midnight
     */
    var globalBrightness: Float = 1.0f
        private set

    var phase: DayPhase = DayPhase.DAY
        private set

    /**
     * Pre-computed ARGB overlay color derived from [globalBrightness] and [phase].
     * Drawn once per frame with a single flat Canvas rect/color pass (zero shaders).
     */
    var overlayColor: Int = Color.TRANSPARENT
        private set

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

    fun update(dt: Float) {
        elapsedSeconds = (elapsedSeconds + dt) % GameConfig.DAY_CYCLE_SECONDS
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

    /**
     * Applies the global brightness simulation onto the virtual Canvas using a single flat tint rect.
     * Avoids ColorMatrixColorFilter or PorterDuff shaders to keep frame times fast on 1 GB RAM GPUs.
     */
    fun renderBrightnessOverlay(canvas: Canvas, paint: Paint) {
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

        // 0.00..0.20 Night | 0.20..0.32 Dawn | 0.32..0.68 Day | 0.68..0.80 Dusk | 0.80..1.00 Night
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
