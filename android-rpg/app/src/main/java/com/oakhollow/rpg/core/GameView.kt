package com.oakhollow.rpg.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView

/**
 * Lightweight Landscape SurfaceView hosting a configurable 30/45/60 FPS loop.
 * Renders into a 480x270 (16:9 landscape) RGB_565 Bitmap buffer first, then blits scaled to screen.
 */
class GameView(
    context: Context,
    private val gameManager: GameManager
) : SurfaceView(context), SurfaceHolder.Callback, Runnable {

    @Volatile
    private var running = false
    private var renderThread: Thread? = null

    private val virtualBitmap: Bitmap = Bitmap.createBitmap(
        GameConfig.VIRTUAL_WIDTH,
        GameConfig.VIRTUAL_HEIGHT,
        Bitmap.Config.RGB_565 // Half the memory of ARGB_8888 for 1 GB RAM devices
    )
    private val virtualCanvas = Canvas(virtualBitmap)
    private val blitPaint = Paint().apply {
        isFilterBitmap = false
        isDither = false
    }
    private val srcRect = Rect(0, 0, GameConfig.VIRTUAL_WIDTH, GameConfig.VIRTUAL_HEIGHT)
    private val dstRect = Rect()

    init {
        holder.addCallback(this)
        isFocusable = true
        isFocusableInTouchMode = true
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        dstRect.set(0, 0, width, height)
        gameManager.onViewportReady(width, height)
        resumeLoop()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        dstRect.set(0, 0, width, height)
        gameManager.onViewportReady(width, height)
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        pauseLoop()
    }

    fun resumeLoop() {
        if (running || !holder.surface.isValid) return
        running = true
        renderThread = Thread(this, "OakhollowLoop").also { it.start() }
    }

    fun pauseLoop() {
        running = false
        val thread = renderThread
        renderThread = null
        if (thread != null) {
            try {
                thread.join(400)
            } catch (_: InterruptedException) {
                // Ignore interrupt during shutdown
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val w = width.coerceAtLeast(1)
        val h = height.coerceAtLeast(1)
        // Enforce landscape touch mapping; ignore transient pre-rotation portrait surfaces
        if (w < h) return true

        val vx = (event.x / w) * GameConfig.VIRTUAL_WIDTH
        val vy = (event.y / h) * GameConfig.VIRTUAL_HEIGHT
        gameManager.onTouchEvent(event, vx, vy, w.toFloat(), h.toFloat())
        return true
    }

    override fun run() {
        var lastTimeNs = System.nanoTime()

        while (running) {
            val frameStartNs = System.nanoTime()
            val rawDt = (frameStartNs - lastTimeNs) / 1_000_000_000f
            lastTimeNs = frameStartNs
            val dt = rawDt.coerceIn(0.001f, GameConfig.MAX_DELTA_SECONDS)

            // Sync graphics settings dynamically with zero allocation
            val filterBitmap = !gameManager.isPixelCrispEnabled()
            if (blitPaint.isFilterBitmap != filterBitmap) {
                blitPaint.isFilterBitmap = filterBitmap
            }

            gameManager.update(dt)

            val screenCanvas: Canvas? = try {
                holder.lockCanvas()
            } catch (_: IllegalStateException) {
                null
            }

            if (screenCanvas != null) {
                try {
                    gameManager.render(virtualCanvas)
                    screenCanvas.drawBitmap(virtualBitmap, srcRect, dstRect, blitPaint)
                } finally {
                    holder.unlockCanvasAndPost(screenCanvas)
                }
            }

            val targetFps = gameManager.getTargetFps().coerceIn(30, 60)
            val targetFrameMs = 1000L / targetFps
            val elapsedMs = (System.nanoTime() - frameStartNs) / 1_000_000L
            val sleepMs = targetFrameMs - elapsedMs
            if (sleepMs > 1L) {
                try {
                    Thread.sleep(sleepMs)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }
    }
}
