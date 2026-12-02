package com.oakhollow.rpg

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.RectF
import android.media.AudioManager as AndroidAudioManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.InputDevice
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import com.oakhollow.rpg.core.GameManager
import com.oakhollow.rpg.core.GameView
import com.oakhollow.rpg.graphics.GlEnvironmentSurfaceView
import com.oakhollow.rpg.ui.GameHUD
import com.oakhollow.rpg.ui.InventoryOverlayController
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Main entry Activity for Oakhollow RPG.
 * - Locked landscape orientation (sensorLandscape) & sticky immersive fullscreen (API 27–34)
 * - Hosts the RGB_565 2D SurfaceView, translucent OpenGL ES 2.0 3D cube environment layer,
 *   a dedicated SurfaceView Canvas D-Pad controller, and pre-inflated XML inventory overlay.
 */
class MainActivity : Activity() {

    private lateinit var gameManager: GameManager
    private lateinit var gameView: GameView
    private lateinit var glEnvironmentView: GlEnvironmentSurfaceView
    private lateinit var gameHudView: GameHUD
    private lateinit var dpadSurfaceView: DpadSurfaceView
    private lateinit var inventoryController: InventoryOverlayController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        volumeControlStream = AndroidAudioManager.STREAM_MUSIC

        gameManager = GameManager(applicationContext)
        gameView = GameView(this, gameManager)
        glEnvironmentView = GlEnvironmentSurfaceView(this)
        dpadSurfaceView = DpadSurfaceView(this) { dx, dy ->
            gameManager.setDpadInput(dx, dy)
        }

        gameManager.glCubeRenderer = glEnvironmentView.renderer
        gameManager.onRequestGlRender = {
            glEnvironmentView.requestRender()
        }

        val rootContainer = FrameLayout(this)
        rootContainer.addView(
            gameView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        rootContainer.addView(
            glEnvironmentView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val density = resources.displayMetrics.density
        gameHudView = GameHUD(this).apply {
            visibility = View.GONE
        }
        val initialHudParams = FrameLayout.LayoutParams(
            (240f * density).toInt(),
            (82f * density).toInt(),
            Gravity.TOP or Gravity.START
        ).apply {
            setMargins((10f * density).toInt(), (10f * density).toInt(), 0, 0)
        }
        rootContainer.addView(gameHudView, initialHudParams)

        val baseDpadPx = (146f * density).toInt()
        val marginPx = (12f * density).toInt()
        val dpadParams = FrameLayout.LayoutParams(baseDpadPx, baseDpadPx, Gravity.BOTTOM or Gravity.START).apply {
            setMargins(marginPx, marginPx, marginPx, marginPx)
        }
        dpadSurfaceView.visibility = View.GONE
        rootContainer.addView(dpadSurfaceView, dpadParams)

        val inventoryOverlayView = LayoutInflater.from(this)
            .inflate(R.layout.layout_inventory_grid, rootContainer, false)
        rootContainer.addView(inventoryOverlayView)

        inventoryController = InventoryOverlayController(this, inventoryOverlayView, gameManager)
        gameManager.hasNativeGameHud = true
        gameManager.onHudVisibilityChanged = { visible ->
            runOnUiThread {
                val targetVis = if (visible) View.VISIBLE else View.GONE
                if (gameHudView.visibility != targetVis) {
                    gameHudView.visibility = targetVis
                }
            }
        }
        gameManager.onHudVitalsChanged = { name, level, gold, hp, maxHp, stamina, maxStamina, mana, maxMana ->
            gameHudView.syncVitals(name, level, gold, hp, maxHp, stamina, maxStamina, mana, maxMana)
        }
        gameManager.onHudBoundsChanged = { left, top, width, height ->
            runOnUiThread {
                val lp = gameHudView.layoutParams as FrameLayout.LayoutParams
                if (lp.width != width || lp.height != height || lp.leftMargin != left || lp.topMargin != top) {
                    lp.width = width
                    lp.height = height
                    lp.leftMargin = left
                    lp.topMargin = top
                    gameHudView.layoutParams = lp
                }
            }
        }
        gameManager.onInventoryVisibilityChanged = { visible ->
            runOnUiThread {
                inventoryController.setVisible(visible)
            }
        }
        gameManager.onDpadStateChanged = { visible, leftHanded, opacity, scale, eightWay ->
            runOnUiThread {
                val targetSize = (146f * scale.coerceIn(0.75f, 1.20f) * density).toInt()
                val lp = dpadSurfaceView.layoutParams as FrameLayout.LayoutParams
                val targetGravity = Gravity.BOTTOM or (if (leftHanded) Gravity.END else Gravity.START)
                if (lp.width != targetSize || lp.height != targetSize || lp.gravity != targetGravity) {
                    lp.width = targetSize
                    lp.height = targetSize
                    lp.gravity = targetGravity
                    dpadSurfaceView.layoutParams = lp
                }
                dpadSurfaceView.updateConfig(opacity, eightWay)
                val targetVis = if (visible) View.VISIBLE else View.GONE
                if (dpadSurfaceView.visibility != targetVis) {
                    dpadSurfaceView.visibility = targetVis
                    if (!visible) dpadSurfaceView.resetInput()
                }
            }
        }
        gameManager.syncDpadOverlay(force = true)
        gameManager.syncHudOverlay(force = true)

        setContentView(rootContainer)
        applyImmersiveMode()
    }

    override fun onResume() {
        super.onResume()
        applyImmersiveMode()
        gameManager.onAppResume()
        glEnvironmentView.onResume()
        gameView.resumeLoop()
        gameManager.syncDpadOverlay(force = true)
        gameManager.syncHudOverlay(force = true)
    }

    override fun onPause() {
        dpadSurfaceView.resetInput()
        gameView.pauseLoop()
        glEnvironmentView.onPause()
        gameManager.onAppPause()
        super.onPause()
    }

    override fun onDestroy() {
        inventoryController.release()
        gameManager.release()
        super.onDestroy()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (event.repeatCount == 0 && gameManager.onAndroidKeyDown(keyCode)) {
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (gameManager.onAndroidKeyUp(keyCode)) {
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if ((event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK &&
            event.action == MotionEvent.ACTION_MOVE
        ) {
            val ax = event.getAxisValue(MotionEvent.AXIS_X)
            val ay = event.getAxisValue(MotionEvent.AXIS_Y)
            gameManager.onGamepadStickMove(ax, ay)
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (gameManager.handleBackPressed()) {
            return
        }
        super.onBackPressed()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            dpadSurfaceView.resetInput()
            gameManager.clearHeldInputs()
            applyImmersiveMode()
        }
    }

    @Suppress("DEPRECATION")
    private fun applyImmersiveMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let { controller ->
                controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                controller.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                )
        }
    }

    /**
     * Lightweight on-screen D-Pad controller rendered directly onto a transparent SurfaceView Canvas.
     * Redraws only when touch state or configuration changes (0% idle CPU, zero heap allocations).
     */
    class DpadSurfaceView(
        context: Context,
        private val onDirectionChanged: (Float, Float) -> Unit
    ) : SurfaceView(context), SurfaceHolder.Callback {

        private var surfaceReady = false
        private var activePointerId = -1
        private var dirX = 0f
        private var dirY = 0f
        private var opacity = 0.78f
        private var allowDiagonal = true

        private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val padPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val activePadPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val armRect = RectF()
        private val arrowPath = Path()

        init {
            holder.addCallback(this)
            holder.setFormat(PixelFormat.TRANSPARENT)
            setZOrderOnTop(true)
            isFocusable = false
        }

        fun updateConfig(controlOpacity: Float, eightWay: Boolean) {
            val clamped = controlOpacity.coerceIn(0.35f, 1.0f)
            if (opacity != clamped || allowDiagonal != eightWay) {
                opacity = clamped
                allowDiagonal = eightWay
                drawDpadCanvas()
            }
        }

        fun resetInput() {
            activePointerId = -1
            if (dirX != 0f || dirY != 0f) {
                dirX = 0f
                dirY = 0f
                onDirectionChanged(0f, 0f)
                drawDpadCanvas()
            }
        }

        override fun surfaceCreated(holder: SurfaceHolder) {
            surfaceReady = true
            drawDpadCanvas()
        }

        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            surfaceReady = true
            drawDpadCanvas()
        }

        override fun surfaceDestroyed(holder: SurfaceHolder) {
            surfaceReady = false
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                    val idx = event.actionIndex
                    if (activePointerId == -1) {
                        activePointerId = event.getPointerId(idx)
                        updateDirectionFromTouch(event.getX(idx), event.getY(idx))
                    }
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (activePointerId != -1) {
                        val idx = event.findPointerIndex(activePointerId)
                        if (idx >= 0) {
                            updateDirectionFromTouch(event.getX(idx), event.getY(idx))
                        }
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                    val idx = event.actionIndex
                    if (event.getPointerId(idx) == activePointerId || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                        resetInput()
                    }
                    return true
                }
            }
            return super.onTouchEvent(event)
        }

        private fun updateDirectionFromTouch(tx: Float, ty: Float) {
            val cx = width * 0.5f
            val cy = height * 0.5f
            val radius = (width.coerceAtMost(height) * 0.46f).coerceAtLeast(1f)
            val dx = tx - cx
            val dy = ty - cy
            val dist = hypot(dx, dy)

            var nextX = 0f
            var nextY = 0f
            if (dist >= radius * 0.20f) {
                if (allowDiagonal) {
                    val deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
                    val sector = (((deg + 360.0 + 22.5) % 360.0) / 45.0).toInt()
                    when (sector) {
                        0 -> { nextX = 1f; nextY = 0f }
                        1 -> { nextX = 1f; nextY = 1f }
                        2 -> { nextX = 0f; nextY = 1f }
                        3 -> { nextX = -1f; nextY = 1f }
                        4 -> { nextX = -1f; nextY = 0f }
                        5 -> { nextX = -1f; nextY = -1f }
                        6 -> { nextX = 0f; nextY = -1f }
                        else -> { nextX = 1f; nextY = -1f }
                    }
                } else {
                    if (abs(dx) >= abs(dy)) {
                        nextX = if (dx >= 0f) 1f else -1f
                    } else {
                        nextY = if (dy >= 0f) 1f else -1f
                    }
                }
            }

            if (nextX != dirX || nextY != dirY) {
                dirX = nextX
                dirY = nextY
                onDirectionChanged(dirX, dirY)
                drawDpadCanvas()
            }
        }

        private fun drawDpadCanvas() {
            if (!surfaceReady || !holder.surface.isValid) return
            val canvas: Canvas = try {
                holder.lockCanvas() ?: return
            } catch (_: IllegalStateException) {
                return
            }

            try {
                canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
                val w = width.toFloat()
                val h = height.toFloat()
                if (w <= 4f || h <= 4f) return

                val cx = w * 0.5f
                val cy = h * 0.5f
                val r = w.coerceAtMost(h) * 0.45f
                val alpha = (opacity * 255).toInt().coerceIn(75, 255)

                basePaint.color = Color.argb((alpha * 0.42f).toInt(), 16, 22, 28)
                canvas.drawCircle(cx, cy, r, basePaint)

                strokePaint.color = Color.argb(alpha, 168, 144, 86)
                canvas.drawCircle(cx, cy, r, strokePaint)

                padPaint.color = Color.argb((alpha * 0.86f).toInt(), 30, 38, 46)
                activePadPaint.color = Color.argb(alpha, 198, 158, 66)
                arrowPaint.color = Color.argb(alpha, 238, 232, 212)

                val armHalfW = r * 0.28f
                val innerGap = r * 0.24f
                val outerLen = r * 0.90f
                val cornerR = r * 0.10f

                // UP arm
                armRect.set(cx - armHalfW, cy - outerLen, cx + armHalfW, cy - innerGap)
                drawArm(canvas, armRect, cornerR, dirY < 0f, 0)
                // DOWN arm
                armRect.set(cx - armHalfW, cy + innerGap, cx + armHalfW, cy + outerLen)
                drawArm(canvas, armRect, cornerR, dirY > 0f, 1)
                // LEFT arm
                armRect.set(cx - outerLen, cy - armHalfW, cx - innerGap, cy + armHalfW)
                drawArm(canvas, armRect, cornerR, dirX < 0f, 2)
                // RIGHT arm
                armRect.set(cx + innerGap, cy - armHalfW, cx + outerLen, cy + armHalfW)
                drawArm(canvas, armRect, cornerR, dirX > 0f, 3)

                // Center brass hub
                canvas.drawCircle(cx, cy, r * 0.20f, padPaint)
                canvas.drawCircle(cx, cy, r * 0.20f, strokePaint)
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }
        }

        private fun drawArm(canvas: Canvas, rect: RectF, radius: Float, active: Boolean, dir: Int) {
            canvas.drawRoundRect(rect, radius, radius, if (active) activePadPaint else padPaint)
            canvas.drawRoundRect(rect, radius, radius, strokePaint)

            val mx = rect.centerX()
            val my = rect.centerY()
            val s = rect.width().coerceAtMost(rect.height()) * 0.26f
            arrowPath.reset()
            when (dir) {
                0 -> { // UP
                    arrowPath.moveTo(mx, my - s)
                    arrowPath.lineTo(mx - s, my + s * 0.7f)
                    arrowPath.lineTo(mx + s, my + s * 0.7f)
                }
                1 -> { // DOWN
                    arrowPath.moveTo(mx, my + s)
                    arrowPath.lineTo(mx - s, my - s * 0.7f)
                    arrowPath.lineTo(mx + s, my - s * 0.7f)
                }
                2 -> { // LEFT
                    arrowPath.moveTo(mx - s, my)
                    arrowPath.lineTo(mx + s * 0.7f, my - s)
                    arrowPath.lineTo(mx + s * 0.7f, my + s)
                }
                else -> { // RIGHT
                    arrowPath.moveTo(mx + s, my)
                    arrowPath.lineTo(mx - s * 0.7f, my - s)
                    arrowPath.lineTo(mx - s * 0.7f, my + s)
                }
            }
            arrowPath.close()
            canvas.drawPath(arrowPath, arrowPaint)
        }
    }
}
