package com.oakhollow.rpg.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.systems.GameSettings

enum class HudAction {
    NONE,
    ATTACK,
    INTERACT,
    TOGGLE_RUN,
    QUICK_POTION,
    INVENTORY,
    QUESTS,
    MAP,
    PAUSE
}

/**
 * Right/Left-hand adaptable HUD combat & navigation buttons in 480x270 landscape space.
 * Movement input is handled cleanly by MainActivity's dedicated SurfaceView D-Pad controller
 * so action buttons and directional controls never overlap or steal touches.
 */
class TouchControls {

    var runToggled: Boolean = false

    private val baseBtnRadius = 19f
    private val circlePaint = Paint().apply { isAntiAlias = true }
    private val strokePaint = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f
        isAntiAlias = true
    }
    private val rectPaint = Paint().apply { isAntiAlias = false }
    private val labelPaint = Paint().apply {
        textAlign = Paint.Align.CENTER
        textSize = 8f
        isAntiAlias = false
    }

    private fun mirrorX(x: Float, leftHanded: Boolean): Float {
        return if (leftHanded) GameConfig.VIRTUAL_WIDTH - x else x
    }

    fun handleTouch(
        event: MotionEvent,
        screenW: Float,
        screenH: Float,
        settings: GameSettings
    ): HudAction {
        val actionMasked = event.actionMasked
        if (actionMasked != MotionEvent.ACTION_DOWN && actionMasked != MotionEvent.ACTION_POINTER_DOWN) {
            return HudAction.NONE
        }

        val actionIndex = event.actionIndex
        val scaleX = GameConfig.VIRTUAL_WIDTH / screenW.coerceAtLeast(1f)
        val scaleY = GameConfig.VIRTUAL_HEIGHT / screenH.coerceAtLeast(1f)
        val vx = event.getX(actionIndex) * scaleX
        val vy = event.getY(actionIndex) * scaleY

        val s = settings.controlScale.coerceIn(0.75f, 1.20f)
        val btnR = baseBtnRadius * s
        val lh = settings.leftHandedLayout

        val atkX = mirrorX(436f, lh)
        val actX = mirrorX(374f, lh)
        val runX = mirrorX(440f, lh)
        val potX = mirrorX(380f, lh)

        // Top-right menu bar
        if (hitRect(vx, vy, 336f, 6f, 32f, 18f)) return HudAction.INVENTORY
        if (hitRect(vx, vy, 371f, 6f, 32f, 18f)) return HudAction.QUESTS
        if (hitRect(vx, vy, 406f, 6f, 32f, 18f)) return HudAction.MAP
        if (hitRect(vx, vy, 441f, 6f, 33f, 18f)) return HudAction.PAUSE

        // Thumb combat & utility buttons
        if (hitCircle(vx, vy, atkX, 222f, btnR * 1.15f)) return HudAction.ATTACK
        if (hitCircle(vx, vy, actX, 226f, btnR * 0.98f)) return HudAction.INTERACT
        if (hitCircle(vx, vy, runX, 160f, btnR * 0.86f)) {
            runToggled = !runToggled
            return HudAction.TOGGLE_RUN
        }
        if (hitCircle(vx, vy, potX, 166f, btnR * 0.86f)) return HudAction.QUICK_POTION

        return HudAction.NONE
    }

    private fun hitCircle(px: Float, py: Float, cx: Float, cy: Float, r: Float): Boolean {
        val dx = px - cx
        val dy = py - cy
        return dx * dx + dy * dy <= r * r
    }

    private fun hitRect(px: Float, py: Float, rx: Float, ry: Float, rw: Float, rh: Float): Boolean {
        return px in rx..(rx + rw) && py in ry..(ry + rh)
    }

    fun render(canvas: Canvas, settings: GameSettings, canInteract: Boolean, healCount: Int) {
        val alpha = (settings.controlOpacity * 255).toInt().coerceIn(70, 255)
        val s = settings.controlScale.coerceIn(0.75f, 1.20f)
        val btnR = baseBtnRadius * s
        val lh = settings.leftHandedLayout

        val atkX = mirrorX(436f, lh)
        val actX = mirrorX(374f, lh)
        val runX = mirrorX(440f, lh)
        val potX = mirrorX(380f, lh)

        drawCircleButton(canvas, atkX, 222f, btnR * 1.12f, Color.rgb(146, 44, 46), Color.rgb(236, 176, 146), "ATK", alpha)

        val actFill = if (canInteract) Color.rgb(172, 124, 42) else Color.rgb(40, 48, 56)
        val actStroke = if (canInteract) Color.rgb(252, 220, 118) else Color.rgb(144, 158, 168)
        drawCircleButton(canvas, actX, 226f, btnR * 0.96f, actFill, actStroke, "TALK", alpha)

        val runFill = if (runToggled) Color.rgb(52, 118, 82) else Color.rgb(38, 46, 54)
        drawCircleButton(canvas, runX, 160f, btnR * 0.84f, runFill, Color.rgb(154, 186, 172), "RUN", alpha)

        drawCircleButton(canvas, potX, 166f, btnR * 0.84f, Color.rgb(66, 42, 62), Color.rgb(206, 134, 156), "HP:$healCount", alpha)

        // Top-right compact navigation buttons
        drawTopMenuBtn(canvas, 336f, 6f, 32f, 18f, "BAG", alpha)
        drawTopMenuBtn(canvas, 371f, 6f, 32f, 18f, "QST", alpha)
        drawTopMenuBtn(canvas, 406f, 6f, 32f, 18f, "MAP", alpha)
        drawTopMenuBtn(canvas, 441f, 6f, 33f, 18f, "MENU", alpha)
    }

    private fun drawCircleButton(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        fillRgb: Int,
        strokeRgb: Int,
        label: String,
        alpha: Int
    ) {
        circlePaint.color = Color.argb(alpha, Color.red(fillRgb), Color.green(fillRgb), Color.blue(fillRgb))
        canvas.drawCircle(cx, cy, r, circlePaint)
        strokePaint.color = Color.argb(alpha, Color.red(strokeRgb), Color.green(strokeRgb), Color.blue(strokeRgb))
        canvas.drawCircle(cx, cy, r, strokePaint)
        labelPaint.color = Color.argb(alpha, 244, 240, 232)
        canvas.drawText(label, cx, cy + 3f, labelPaint)
    }

    private fun drawTopMenuBtn(canvas: Canvas, x: Float, y: Float, w: Float, h: Float, label: String, alpha: Int) {
        rectPaint.color = Color.argb((alpha * 0.88f).toInt(), 20, 26, 32)
        canvas.drawRect(x, y, x + w, y + h, rectPaint)
        strokePaint.color = Color.argb(alpha, 154, 138, 92)
        canvas.drawRect(x, y, x + w, y + h, strokePaint)
        labelPaint.color = Color.argb(alpha, 238, 232, 214)
        canvas.drawText(label, x + w * 0.5f, y + 12f, labelPaint)
    }
}
