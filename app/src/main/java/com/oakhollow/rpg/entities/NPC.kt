package com.oakhollow.rpg.entities

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import com.oakhollow.rpg.graphics.SpriteAtlas

enum class NpcRole {
    GUARD,
    VILLAGER,
    MERCHANT,
    HEALER
}

/**
 * Lightweight NPC with simple scheduled anchor behavior (no expensive A* pathfinding).
 */
class NPC(
    val id: String,
    val name: String,
    val role: NpcRole,
    val anchorX: Float,
    val anchorY: Float
) {
    var x: Float = anchorX
    var y: Float = anchorY
    private var patrolOffset: Float = 0f
    private var patrolDir: Float = 1f
    private var animTimer: Float = 0f

    private val dstRect = Rect()
    private val markerPaint = Paint().apply {
        color = Color.rgb(240, 200, 74)
        textSize = 9f
        textAlign = Paint.Align.CENTER
        isAntiAlias = false
    }

    fun update(dt: Float, isNight: Boolean) {
        if (isNight) {
            // At night, Guard Alden stands steady watch near the village lantern post
            val dx = anchorX - x
            if (kotlin.math.abs(dx) > 1f) {
                x += kotlin.math.sign(dx) * 14f * dt
                animTimer += dt * 4f
            } else {
                x = anchorX
                animTimer = 0f
            }
            return
        }

        // Gentle daytime gate patrol (+/- 18 px)
        patrolOffset += patrolDir * 12f * dt
        if (patrolOffset > 18f) {
            patrolOffset = 18f
            patrolDir = -1f
        } else if (patrolOffset < -18f) {
            patrolOffset = -18f
            patrolDir = 1f
        }
        x = anchorX + patrolOffset
        animTimer += dt * 4f
    }

    fun render(
        canvas: Canvas,
        atlas: SpriteAtlas,
        camX: Float,
        camY: Float,
        paint: Paint,
        showQuestMarker: String?
    ) {
        val spriteId = if ((animTimer.toInt() % 2) == 1) {
            SpriteAtlas.NPC_GUARD_1
        } else {
            SpriteAtlas.NPC_GUARD_0
        }

        val sx = (x - camX - 8f).toInt()
        val sy = (y - camY - 11f).toInt()
        dstRect.set(sx, sy, sx + 16, sy + 16)
        canvas.drawBitmap(atlas.bitmap, atlas.getSourceRect(spriteId), dstRect, paint)

        if (showQuestMarker != null) {
            canvas.drawText(showQuestMarker, x - camX, sy - 2f, markerPaint)
        }
    }
}
