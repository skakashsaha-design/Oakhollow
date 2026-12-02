package com.oakhollow.rpg.systems

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.entities.NPC
import com.oakhollow.rpg.entities.Player
import com.oakhollow.rpg.world.WorldManager

/**
 * Offline procedural mini-world map renderer (no external map libraries or network calls).
 */
class MapManager {

    private val bgPaint = Paint().apply { color = Color.argb(232, 16, 20, 22) }
    private val borderPaint = Paint().apply {
        color = Color.rgb(122, 108, 78)
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val forestPaint = Paint().apply { color = Color.rgb(42, 68, 44) }
    private val villagePaint = Paint().apply { color = Color.rgb(110, 96, 72) }
    private val waterPaint = Paint().apply { color = Color.rgb(48, 92, 122) }
    private val roadPaint = Paint().apply { color = Color.rgb(138, 112, 78) }
    private val playerDotPaint = Paint().apply { color = Color.rgb(255, 224, 102) }
    private val questDotPaint = Paint().apply { color = Color.rgb(98, 212, 146) }
    private val textPaint = Paint().apply {
        color = Color.rgb(232, 228, 216)
        textSize = 9f
        isAntiAlias = false
    }

    fun renderMapOverlay(
        canvas: Canvas,
        world: WorldManager,
        player: Player,
        guard: NPC,
        questManager: QuestManager
    ) {
        val boxX = 76f
        val boxY = 20f
        val boxW = 328f
        val boxH = 230f

        canvas.drawRect(boxX, boxY, boxX + boxW, boxY + boxH, bgPaint)
        canvas.drawRect(boxX, boxY, boxX + boxW, boxY + boxH, borderPaint)

        textPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("WORLD MAP  (OFFLINE)", boxX + 12f, boxY + 16f, textPaint)

        // Centered map canvas area cleanly above the bottom legend
        val scale = 4.9f
        val mw = world.mapWidth * scale
        val mh = world.mapHeight * scale
        val mapX = boxX + (boxW - mw) * 0.5f
        val mapY = boxY + 24f

        // Whispering Woods backdrop
        canvas.drawRect(mapX, mapY, mapX + mw, mapY + mh, forestPaint)
        // Woodland stream
        canvas.drawRect(mapX + 6f * scale, mapY + 4f * scale, mapX + 8f * scale, mapY + 19f * scale, waterPaint)
        // Roads
        canvas.drawRect(mapX + 23f * scale, mapY + 10f * scale, mapX + 25f * scale, mapY + 25f * scale, roadPaint)
        canvas.drawRect(mapX + 10f * scale, mapY + 12f * scale, mapX + 38f * scale, mapY + 14f * scale, roadPaint)
        // Oakhollow Village footprint
        canvas.drawRect(mapX + 15f * scale, mapY + 20f * scale, mapX + 33f * scale, mapY + 32f * scale, villagePaint)

        // Labels
        textPaint.textSize = 8f
        canvas.drawText("Whispering Woods", mapX + 12f, mapY + 14f, textPaint)
        canvas.drawText("Oakhollow Village", mapX + 16f * scale, mapY + 28f * scale, textPaint)

        // Guard / Quest marker
        val quest = questManager.getQuest(QuestManager.QUEST_TROUBLE_IN_FOREST)
        val gx = mapX + (guard.x / GameConfig.TILE_SIZE) * scale
        val gy = mapY + (guard.y / GameConfig.TILE_SIZE) * scale
        if (quest != null && quest.status != QuestStatus.COMPLETED) {
            canvas.drawCircle(gx, gy, 3.5f, questDotPaint)
        }

        // Player dot
        val px = mapX + (player.x / GameConfig.TILE_SIZE) * scale
        val py = mapY + (player.y / GameConfig.TILE_SIZE) * scale
        canvas.drawCircle(px, py, 3.5f, playerDotPaint)

        // Legend & tap hint
        textPaint.textSize = 8f
        canvas.drawCircle(boxX + 22f, boxY + boxH - 12f, 3f, playerDotPaint)
        canvas.drawText("You", boxX + 29f, boxY + boxH - 9f, textPaint)
        canvas.drawCircle(boxX + 74f, boxY + boxH - 12f, 3f, questDotPaint)
        canvas.drawText("Guard Alden / Quest", boxX + 81f, boxY + boxH - 9f, textPaint)
        textPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("Tap anywhere to close", boxX + boxW - 12f, boxY + boxH - 9f, textPaint)
        textPaint.textAlign = Paint.Align.LEFT
    }
}
