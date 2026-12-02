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
    CAST_SPELL,
    DODGE,
    TOGGLE_RUN,
    TOGGLE_MOUNT,
    QUICK_POTION,
    INVENTORY,
    CRAFTING,
    SKILLS_MAGIC,
    QUESTS,
    MAP,
    PAUSE
}

/**
 * Right/Left-hand adaptable HUD combat & navigation controls in 480x270 landscape space.
 * Movement input is handled cleanly by MainActivity's dedicated SurfaceView D-Pad controller
 * so action buttons and directional controls never overlap.
 */
class TouchControls {

    var runToggled: Boolean = false

    private val baseBtnRadius = 17.5f
    private val circlePaint = Paint().apply { isAntiAlias = true }
    private val strokePaint = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
        isAntiAlias = true
    }
    private val rectPaint = Paint().apply { isAntiAlias = false }
    private val labelPaint = Paint().apply {
        textAlign = Paint.Align.CENTER
        textSize = 7.6f
        isAntiAlias = false
    }

    private fun mirrorX(x: Float, leftHanded: Boolean): Float {
        return if (leftHanded) GameConfig.VIRTUAL_WIDTH - x else x
    }

    fun handleTouch(
        event: MotionEvent,
        screenW: Float,
        screenH: Float,
        settings: GameSettings,
        showMountBtn: Boolean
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

        // Top-right 6-button navigation bar (x=282..474)
        if (hitRect(vx, vy, 282f, 6f, 29f, 17f)) return HudAction.INVENTORY
        if (hitRect(vx, vy, 314f, 6f, 29f, 17f)) return HudAction.CRAFTING
        if (hitRect(vx, vy, 346f, 6f, 29f, 17f)) return HudAction.SKILLS_MAGIC
        if (hitRect(vx, vy, 378f, 6f, 29f, 17f)) return HudAction.QUESTS
        if (hitRect(vx, vy, 410f, 6f, 29f, 17f)) return HudAction.MAP
        if (hitRect(vx, vy, 442f, 6f, 32f, 17f)) return HudAction.PAUSE

        val s = settings.controlScale.coerceIn(0.75f, 1.20f)
        val btnR = baseBtnRadius * s
        val lh = settings.leftHandedLayout

        val atkX = mirrorX(442f, lh)
        val actX = mirrorX(384f, lh)
        val splX = mirrorX(332f, lh)
        val dgeX = mirrorX(444f, lh)
        val runX = mirrorX(392f, lh)
        val potX = mirrorX(340f, lh)
        val mntX = mirrorX(444f, lh)

        if (hitCircle(vx, vy, atkX, 224f, btnR * 1.15f)) return HudAction.ATTACK
        if (hitCircle(vx, vy, actX, 228f, btnR * 0.96f)) return HudAction.INTERACT
        if (hitCircle(vx, vy, splX, 232f, btnR * 0.85f)) return HudAction.CAST_SPELL

        if (hitCircle(vx, vy, dgeX, 168f, btnR * 0.85f)) return HudAction.DODGE
        if (hitCircle(vx, vy, runX, 174f, btnR * 0.82f)) {
            runToggled = !runToggled
            return HudAction.TOGGLE_RUN
        }
        if (hitCircle(vx, vy, potX, 180f, btnR * 0.82f)) return HudAction.QUICK_POTION
        if (showMountBtn && hitCircle(vx, vy, mntX, 120f, btnR * 0.78f)) return HudAction.TOGGLE_MOUNT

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

    fun render(
        canvas: Canvas,
        settings: GameSettings,
        canInteract: Boolean,
        healCount: Int,
        showMountBtn: Boolean,
        isMountedOrSailing: Boolean,
        isSailing: Boolean
    ) {
        val alpha = (settings.controlOpacity * 255).toInt().coerceIn(70, 255)
        val s = settings.controlScale.coerceIn(0.75f, 1.20f)
        val btnR = baseBtnRadius * s
        val lh = settings.leftHandedLayout

        val atkX = mirrorX(442f, lh)
        val actX = mirrorX(384f, lh)
        val splX = mirrorX(332f, lh)
        val dgeX = mirrorX(444f, lh)
        val runX = mirrorX(392f, lh)
        val potX = mirrorX(340f, lh)
        val mntX = mirrorX(444f, lh)

        drawCircleButton(canvas, atkX, 224f, btnR * 1.12f, Color.rgb(146, 44, 46), Color.rgb(236, 176, 146), "ATK", alpha)

        val actFill = if (canInteract) Color.rgb(172, 124, 42) else Color.rgb(40, 48, 56)
        val actStroke = if (canInteract) Color.rgb(252, 220, 118) else Color.rgb(144, 158, 168)
        drawCircleButton(canvas, actX, 228f, btnR * 0.94f, actFill, actStroke, "ACT", alpha)

        drawCircleButton(canvas, splX, 232f, btnR * 0.82f, Color.rgb(42, 72, 134), Color.rgb(122, 198, 248), "SPL", alpha)
        drawCircleButton(canvas, dgeX, 168f, btnR * 0.82f, Color.rgb(54, 72, 86), Color.rgb(168, 212, 226), "ROLL", alpha)

        val runFill = if (runToggled) Color.rgb(52, 118, 82) else Color.rgb(38, 46, 54)
        drawCircleButton(canvas, runX, 174f, btnR * 0.80f, runFill, Color.rgb(154, 186, 172), "RUN", alpha)

        drawCircleButton(canvas, potX, 180f, btnR * 0.80f, Color.rgb(66, 42, 62), Color.rgb(206, 134, 156), "HP:$healCount", alpha)

        if (showMountBtn) {
            val mFill = if (isMountedOrSailing) Color.rgb(112, 92, 42) else Color.rgb(42, 48, 56)
            val mLbl = if (isSailing) "BOAT" else "RIDE"
            drawCircleButton(canvas, mntX, 120f, btnR * 0.76f, mFill, Color.rgb(228, 198, 118), mLbl, alpha)
        }

        // Top-right 6 compact navigation tabs (zero overlap with center plaque 164..276)
        drawTopMenuBtn(canvas, 282f, 6f, 29f, 17f, "BAG", alpha)
        drawTopMenuBtn(canvas, 314f, 6f, 29f, 17f, "CRF", alpha)
        drawTopMenuBtn(canvas, 346f, 6f, 29f, 17f, "SKL", alpha)
        drawTopMenuBtn(canvas, 378f, 6f, 29f, 17f, "QST", alpha)
        drawTopMenuBtn(canvas, 410f, 6f, 29f, 17f, "MAP", alpha)
        drawTopMenuBtn(canvas, 442f, 6f, 32f, 17f, "MENU", alpha)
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
        canvas.drawText(label, cx, cy + 2.8f, labelPaint)
    }

    private fun drawTopMenuBtn(canvas: Canvas, x: Float, y: Float, w: Float, h: Float, label: String, alpha: Int) {
        rectPaint.color = Color.argb((alpha * 0.88f).toInt(), 20, 26, 32)
        canvas.drawRect(x, y, x + w, y + h, rectPaint)
        strokePaint.color = Color.argb(alpha, 154, 138, 92)
        canvas.drawRect(x, y, x + w, y + h, strokePaint)
        labelPaint.color = Color.argb(alpha, 238, 232, 214)
        canvas.drawText(label, x + w * 0.5f, y + 11.5f, labelPaint)
    }
}
