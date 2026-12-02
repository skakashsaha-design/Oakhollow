package com.oakhollow.rpg.graphics

import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import com.oakhollow.rpg.core.GameConfig
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lightweight 2.5D / 3D Renderer designed for 1 GB RAM Android 8.1 devices:
 * - Zero OpenGL ES shader compilation failures or native library bloat.
 * - Uses Android's built-in [android.graphics.Camera] for 3D perspective projections
 *   (rotating 3D crystal emblems, 3D shrines, and 3D world tilt previews).
 * - Renders extruded 3D wall/roof/cliff depth + soft ground shadows + Y-sorted depth queue.
 * - Pools ambient particles (fireflies, campfire embers, sprint dust, hit sparks).
 */
class Renderer3D {

    private val camera3D = Camera()
    private val matrix3D = Matrix()
    private val srcPts = FloatArray(8)
    private val dstPts = FloatArray(8)
    private val polyPath = Path()

    private val shadowPaint = Paint().apply {
        color = Color.argb(72, 8, 12, 14)
        isAntiAlias = false
    }
    private val extrudeDarkPaint = Paint().apply { isAntiAlias = false }
    private val extrudeBevelPaint = Paint().apply { isAntiAlias = false }
    private val crystalPaint = Paint().apply { isAntiAlias = false }
    private val crystalEdgePaint = Paint().apply {
        color = Color.rgb(198, 248, 232)
        style = Paint.Style.STROKE
        strokeWidth = 1f
        isAntiAlias = false
    }
    private val particlePaint = Paint().apply { isAntiAlias = false }
    private val dstRect = Rect()

    class DepthItem {
        var active: Boolean = false
        var sortY: Float = 0f
        var spriteId: Int = 0
        var screenX: Int = 0
        var screenY: Int = 0
        var width: Int = 16
        var height: Int = 16
        var extrudeHeight: Int = 0
        var extrudeColor: Int = 0
        var hasShadow: Boolean = true
        var markerText: String? = null
        var markerColor: Int = Color.YELLOW
        var hpRatio: Float = -1f
        var windup: Boolean = false
        var is3DCrystal: Boolean = false
    }

    private val depthItems = Array(GameConfig.MAX_RENDER_SORT) { DepthItem() }
    private var depthCount = 0

    class Particle {
        var active: Boolean = false
        var x: Float = 0f
        var y: Float = 0f
        var z: Float = 0f
        var vx: Float = 0f
        var vy: Float = 0f
        var vz: Float = 0f
        var life: Float = 0f
        var maxLife: Float = 1f
        var color: Int = Color.WHITE
        var size: Float = 1.5f
    }

    private val particles = Array(GameConfig.MAX_AMBIENT_PARTICLES) { Particle() }
    private var spinAngle: Float = 0f

    fun clearDepthQueue() {
        depthCount = 0
    }

    fun pushSprite(
        sortY: Float,
        spriteId: Int,
        screenX: Int,
        screenY: Int,
        width: Int = 16,
        height: Int = 16,
        extrudeHeight: Int = 0,
        extrudeColor: Int = 0,
        hasShadow: Boolean = true,
        markerText: String? = null,
        markerColor: Int = Color.rgb(245, 206, 84),
        hpRatio: Float = -1f,
        windup: Boolean = false,
        is3DCrystal: Boolean = false
    ) {
        if (depthCount >= depthItems.size) return
        val item = depthItems[depthCount++]
        item.active = true
        item.sortY = sortY
        item.spriteId = spriteId
        item.screenX = screenX
        item.screenY = screenY
        item.width = width
        item.height = height
        item.extrudeHeight = extrudeHeight
        item.extrudeColor = extrudeColor
        item.hasShadow = hasShadow
        item.markerText = markerText
        item.markerColor = markerColor
        item.hpRatio = hpRatio
        item.windup = windup
        item.is3DCrystal = is3DCrystal
    }

    fun flushDepthQueue(
        canvas: Canvas,
        atlas: SpriteAtlas,
        paint: Paint,
        enable3D: Boolean,
        markerPaint: Paint,
        hpBgPaint: Paint,
        hpFillPaint: Paint,
        telegraphPaint: Paint
    ) {
        // Lightweight insertion sort (zero allocations, super fast for <= 160 visible items)
        for (i in 1 until depthCount) {
            val key = depthItems[i]
            val keyY = key.sortY
            var j = i - 1
            while (j >= 0 && depthItems[j].sortY > keyY) {
                depthItems[j + 1] = depthItems[j]
                j--
            }
            depthItems[j + 1] = key
        }

        for (i in 0 until depthCount) {
            val item = depthItems[i]
            val sx = item.screenX
            val sy = item.screenY
            val w = item.width
            val h = item.height

            if (enable3D && item.hasShadow) {
                canvas.drawOval(
                    (sx + 2).toFloat(),
                    (sy + h - 4).toFloat(),
                    (sx + w - 2).toFloat(),
                    (sy + h + 1).toFloat(),
                    shadowPaint
                )
            }

            if (enable3D && item.extrudeHeight > 0) {
                val topLift = item.extrudeHeight
                extrudeDarkPaint.color = item.extrudeColor
                canvas.drawRect(
                    sx.toFloat(),
                    (sy + h - topLift).toFloat(),
                    (sx + w).toFloat(),
                    (sy + h).toFloat(),
                    extrudeDarkPaint
                )
                extrudeBevelPaint.color = Color.argb(46, 255, 255, 255)
                canvas.drawRect(
                    sx.toFloat(),
                    (sy - topLift).toFloat(),
                    (sx + w).toFloat(),
                    (sy - topLift + 2).toFloat(),
                    extrudeBevelPaint
                )
                dstRect.set(sx, sy - topLift, sx + w, sy + h - topLift)
            } else {
                dstRect.set(sx, sy, sx + w, sy + h)
            }

            canvas.drawBitmap(atlas.bitmap, atlas.getSourceRect(item.spriteId), dstRect, paint)

            if (enable3D && item.is3DCrystal) {
                drawRotating3DCrystal(
                    canvas = canvas,
                    cx = sx + w * 0.5f,
                    cy = sy - (if (enable3D) 4f else 0f),
                    radius = 5.5f,
                    baseColor = Color.rgb(64, 214, 178)
                )
            }

            if (item.windup) {
                canvas.drawCircle(sx + w * 0.5f, sy + h * 0.55f, 9f, telegraphPaint)
            }

            if (item.hpRatio in 0f..0.999f) {
                val barW = 14f
                val bx = sx + w * 0.5f - barW * 0.5f
                val by = (dstRect.top - 4).toFloat()
                canvas.drawRect(bx, by, bx + barW, by + 2.5f, hpBgPaint)
                canvas.drawRect(bx, by, bx + barW * item.hpRatio, by + 2.5f, hpFillPaint)
            }

            val m = item.markerText
            if (m != null) {
                markerPaint.color = item.markerColor
                canvas.drawText(m, sx + w * 0.5f, (dstRect.top - 3).toFloat(), markerPaint)
            }
        }
    }

    fun updateParticles(dt: Float) {
        spinAngle = (spinAngle + dt * 78f) % 360f
        for (p in particles) {
            if (!p.active) continue
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z = (p.z + p.vz * dt).coerceAtLeast(0f)
            p.life -= dt
            if (p.life <= 0f) p.active = false
        }
    }

    fun spawnParticle(
        wx: Float,
        wy: Float,
        vz: Float,
        vx: Float,
        vy: Float,
        life: Float,
        color: Int,
        size: Float = 1.5f
    ) {
        for (p in particles) {
            if (!p.active) {
                p.active = true
                p.x = wx
                p.y = wy
                p.z = 2f
                p.vx = vx
                p.vy = vy
                p.vz = vz
                p.life = life
                p.maxLife = life.coerceAtLeast(0.05f)
                p.color = color
                p.size = size
                return
            }
        }
    }

    fun renderParticles(canvas: Canvas, camX: Float, camY: Float, enable3D: Boolean) {
        for (p in particles) {
            if (!p.active) continue
            val ratio = (p.life / p.maxLife).coerceIn(0f, 1f)
            val sx = p.x - camX
            val sy = p.y - camY - (if (enable3D) p.z else 0f)
            if (sx < -8f || sy < -8f || sx > GameConfig.VIRTUAL_WIDTH + 8f || sy > GameConfig.VIRTUAL_HEIGHT + 8f) {
                continue
            }
            particlePaint.color = Color.argb(
                (ratio * 220).toInt().coerceIn(0, 255),
                Color.red(p.color),
                Color.green(p.color),
                Color.blue(p.color)
            )
            canvas.drawRect(sx, sy, sx + p.size, sy + p.size, particlePaint)
        }
    }

    /**
     * Uses Android's 3D Camera + Matrix projection to draw a rotating 3D octahedron crystal
     * (used on Title Screen emblem, World Shrines, and Quest Relics).
     */
    fun drawRotating3DCrystal(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        baseColor: Int,
        tiltDeg: Float = 22f
    ) {
        // Project 4 equatorial vertices + top/bottom apex through android.graphics.Camera
        val rad = Math.toRadians(spinAngle.toDouble())
        val r = radius
        val h = radius * 1.45f

        for (face in 0 until 4) {
            val a1 = rad + face * (Math.PI / 2.0)
            val a2 = rad + (face + 1) * (Math.PI / 2.0)

            val x1 = (cos(a1) * r).toFloat()
            val z1 = (sin(a1) * r).toFloat()
            val x2 = (cos(a2) * r).toFloat()
            val z2 = (sin(a2) * r).toFloat()

            // Backface culling in 3D space (cross-product check on visible side)
            if (z1 + z2 < -0.2f * r) continue

            // Apply 3D camera pitch via android.graphics.Camera matrix
            camera3D.save()
            camera3D.rotateX(tiltDeg)
            camera3D.getMatrix(matrix3D)
            camera3D.restore()

            srcPts[0] = 0f; srcPts[1] = -h
            srcPts[2] = x1; srcPts[3] = z1 * 0.35f
            srcPts[4] = x2; srcPts[5] = z2 * 0.35f
            srcPts[6] = 0f; srcPts[7] = h
            matrix3D.mapPoints(dstPts, srcPts)

            val shade = (0.65f + 0.35f * ((z1 + z2) / (2f * r)).coerceIn(0f, 1f))
            val cr = (Color.red(baseColor) * shade).toInt().coerceIn(0, 255)
            val cg = (Color.green(baseColor) * shade).toInt().coerceIn(0, 255)
            val cb = (Color.blue(baseColor) * shade).toInt().coerceIn(0, 255)
            crystalPaint.color = Color.rgb(cr, cg, cb)

            // Upper 3D pyramid face
            polyPath.reset()
            polyPath.moveTo(cx + dstPts[0], cy + dstPts[1])
            polyPath.lineTo(cx + dstPts[2], cy + dstPts[3])
            polyPath.lineTo(cx + dstPts[4], cy + dstPts[5])
            polyPath.close()
            canvas.drawPath(polyPath, crystalPaint)
            canvas.drawPath(polyPath, crystalEdgePaint)

            // Lower 3D pyramid face (slightly deeper shadow)
            crystalPaint.color = Color.rgb((cr * 0.72f).toInt(), (cg * 0.72f).toInt(), (cb * 0.72f).toInt())
            polyPath.reset()
            polyPath.moveTo(cx + dstPts[6], cy + dstPts[7])
            polyPath.lineTo(cx + dstPts[2], cy + dstPts[3])
            polyPath.lineTo(cx + dstPts[4], cy + dstPts[5])
            polyPath.close()
            canvas.drawPath(polyPath, crystalPaint)
            canvas.drawPath(polyPath, crystalEdgePaint)
        }
    }
}
