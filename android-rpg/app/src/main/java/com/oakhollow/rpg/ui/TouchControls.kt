package com.oakhollow.rpg.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.systems.GameSettings
import kotlin.math.hypot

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
 * Multi-touch virtual joystick + large thumb action buttons in 480x270 virtual space.
 * Supports customizable control scale and opacity for small phone screens.
 */
class TouchControls {

    var moveX: Float = 0f
        private set
    var moveY: Float = 0f
        private set
    var runToggled: Boolean = false

    private var joystickPointerId: Int = -1
    private var joyBaseX: Float = 64f
    private var joyBaseY: Float = 204f
    private var joyKnobX: Float = 64f
    private var joyKnobY: Float = 204f

    private var baseJoyRadius = 34f
    private var baseBtnRadius = 21f

    private val circlePaint = Paint().apply { isAntiAlias = true }
    private val strokePaint = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
        isAntiAlias = true
    }
    private val labelPaint = Paint().apply {
        textAlign = Paint.Align.CENTER
        textSize = 8f
        isAntiAlias = false
    }

    fun resetStick() {
        joystickPointerId = -1
        joyKnobX = joyBaseX
        joyKnobY = joyBaseY
        moveX = 0f
        moveY = 0f
    }

    fun handleTouch(
        event: MotionEvent,
        screenW: Float,
        screenH: Float,
        settings: GameSettings
    ): HudAction {
        val actionMasked = event.actionMasked
        val actionIndex = event.actionIndex
        val pointerId = event.getPointerId(actionIndex)

        val scaleX = GameConfig.VIRTUAL_WIDTH / screenW.coerceAtLeast(1f)
        val scaleY = GameConfig.VIRTUAL_HEIGHT / screenH.coerceAtLeast(1f)
        val vx = event.getX(actionIndex) * scaleX
        val vy = event.getY(actionIndex) * scaleY

        val s = settings.controlScale
        val joyR = baseJoyRadius * s
        val btnR = baseBtnRadius * s

        when (actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                // Top-right utility buttons
                if (hitRect(vx, vy, 338f, 6f, 30f, 18f)) return HudAction.INVENTORY
                if (hitRect(vx, vy, 372f, 6f, 30f, 18f)) return HudAction.QUESTS
                if (hitRect(vx, vy, 406f, 6f, 30f, 18f)) return HudAction.MAP
                if (hitRect(vx, vy, 440f, 6f, 32f, 18f)) return HudAction.PAUSE

                // Right-side thumb combat/interact cluster
                if (hitCircle(vx, vy, 434f, 214f, btnR * 1.15f)) return HudAction.ATTACK
                if (hitCircle(vx, vy, 384f, 226f, btnR)) return HudAction.INTERACT
                if (hitCircle(vx, vy, 434f, 162f, btnR * 0.9f)) {
                    runToggled = !runToggled
                    return HudAction.TOGGLE_RUN
                }
                if (hitCircle(vx, vy, 384f, 176f, btnR * 0.9f)) return HudAction.QUICK_POTION

                // Left half activates virtual joystick
                if (vx < GameConfig.VIRTUAL_WIDTH * 0.48f && joystickPointerId == -1) {
                    joystickPointerId = pointerId
                    joyBaseX = vx.coerceIn(38f, 128f)
                    joyBaseY = vy.coerceIn(140f, 232f)
                    updateStick(vx, vy, joyR)
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (joystickPointerId != -1) {
                    val idx = event.findPointerIndex(joystickPointerId)
                    if (idx >= 0) {
                        val mvx = event.getX(idx) * scaleX
                        val mvy = event.getY(idx) * scaleY
                        updateStick(mvx, mvy, joyR)
                    }
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                if (pointerId == joystickPointerId || actionMasked == MotionEvent.ACTION_CANCEL) {
                    resetStick()
                }
            }
        }
        return HudAction.NONE
    }

    private fun updateStick(vx: Float, vy: Float, joyR: Float) {
        val dx = vx - joyBaseX
        val dy = vy - joyBaseY
        val dist = hypot(dx, dy)
        if (dist > joyR && dist > 0.001f) {
            joyKnobX = joyBaseX + (dx / dist) * joyR
            joyKnobY = joyBaseY + (dy / dist) * joyR
            moveX = dx / dist
            moveY = dy / dist
        } else {
            joyKnobX = vx
            joyKnobY = vy
            moveX = dx / joyR
            moveY = dy / joyR
        }
    }

    private fun hitCircle(px: Float, py: Float, cx: Float, cy: Float, r: Float): Boolean {
        val dx = px - cx
        val dy = py - cy
        return dx * dx + dy * dy <= r * r
    }

    private fun hitRect(px: Float, py: Float, rx: Float, ry: Float, rw: Float, rh: Float): Boolean {
        return px in rx..(rx + rw) && py in ry..(ry + rh)
    }

    fun render(canvas: Canvas, settings: GameSettings, canInteract: Boolean, potionCount: Int) {
        val alpha = (settings.controlOpacity * 255).toInt().coerceIn(60, 255)
        val s = settings.controlScale
        val joyR = baseJoyRadius * s
        val btnR = baseBtnRadius * s

        // Virtual joystick base & knob
        circlePaint.color = Color.argb((alpha * 0.45f).toInt(), 20, 26, 28)
        canvas.drawCircle(joyBaseX, joyBaseY, joyR, circlePaint)
        strokePaint.color = Color.argb(alpha, 164, 174, 168)
        canvas.drawCircle(joyBaseX, joyBaseY, joyR, strokePaint)

        circlePaint.color = Color.argb(alpha, 206, 214, 208)
        canvas.drawCircle(joyKnobX, joyKnobY, joyR * 0.38f, circlePaint)

        // Attack button (primary)
        drawCircleButton(canvas, 434f, 214f, btnR * 1.12f, Color.rgb(142, 46, 44), Color.rgb(228, 176, 152), "ATK", alpha)

        // Interact button (highlights amber when an NPC/chest/sign/loot is in range)
        val actFill = if (canInteract) Color.rgb(164, 122, 46) else Color.rgb(44, 52, 56)
        val actStroke = if (canInteract) Color.rgb(246, 214, 118) else Color.rgb(148, 158, 162)
        drawCircleButton(canvas, 384f, 226f, btnR * 0.96f, actFill, actStroke, "ACT", alpha)

        // Run toggle
        val runFill = if (runToggled) Color.rgb(52, 108, 76) else Color.rgb(40, 48, 52)
        drawCircleButton(canvas, 434f, 162f, btnR * 0.84f, runFill, Color.rgb(162, 182, 172), "RUN", alpha)

        // Quick Potion
        val potLabel = if (potionCount > 0) "POT:$potionCount" else "POT:0"
        drawCircleButton(canvas, 384f, 176f, btnR * 0.84f, Color.rgb(66, 44, 54), Color.rgb(198, 132, 140), potLabel, alpha)

        // Top-right menu buttons
        drawTopMenuBtn(canvas, 338f, 6f, 30f, 18f, "INV", alpha)
        drawTopMenuBtn(canvas, 372f, 6f, 30f, 18f, "QST", alpha)
        drawTopMenuBtn(canvas, 406f, 6f, 30f, 18f, "MAP", alpha)
        drawTopMenuBtn(canvas, 440f, 6f, 32f, 18f, "MENU", alpha)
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
        labelPaint.color = Color.argb(alpha, 240, 238, 230)
        canvas.drawText(label, cx, cy + 3f, labelPaint)
    }

    private fun drawTopMenuBtn(canvas: Canvas, x: Float, y: Float, w: Float, h: Float, label: String, alpha: Int) {
        circlePaint.color = Color.argb((alpha * 0.85f).toInt(), 24, 30, 32)
        canvas.drawRect(x, y, x + w, y + h, circlePaint)
        strokePaint.color = Color.argb(alpha, 132, 140, 136)
        canvas.drawRect(x, y, x + w, y + h, strokePaint)
        labelPaint.color = Color.argb(alpha, 232, 228, 214)
        canvas.drawText(label, x + w * 0.5f, y + 12f, labelPaint)
    }
}
