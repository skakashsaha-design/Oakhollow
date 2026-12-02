package com.oakhollow.rpg.systems

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.entities.NpcManager
import com.oakhollow.rpg.entities.Player
import com.oakhollow.rpg.world.WorldManager

/**
 * Offline World Atlas renderer for the full 128x96 open world.
 * Displays all 8 regions, river & 3 bridges, player marker, NPCs, and Quest targets.
 */
class MapManager {

    private val bgPaint = Paint().apply { color = Color.argb(238, 14, 18, 24) }
    private val borderPaint = Paint().apply {
        color = Color.rgb(174, 146, 86)
        style = Paint.Style.STROKE
        strokeWidth = 1.8f
    }
    private val forestPaint = Paint().apply { color = Color.rgb(38, 66, 44) }
    private val cavePaint = Paint().apply { color = Color.rgb(54, 58, 66) }
    private val ruinsPaint = Paint().apply { color = Color.rgb(74, 88, 78) }
    private val fieldsPaint = Paint().apply { color = Color.rgb(142, 124, 58) }
    private val villagePaint = Paint().apply { color = Color.rgb(112, 96, 72) }
    private val campPaint = Paint().apply { color = Color.rgb(118, 48, 46) }
    private val waterPaint = Paint().apply { color = Color.rgb(44, 96, 134) }
    private val roadPaint = Paint().apply { color = Color.rgb(138, 112, 78) }
    private val bridgePaint = Paint().apply { color = Color.rgb(154, 114, 68) }

    private val playerDotPaint = Paint().apply { color = Color.rgb(255, 224, 92) }
    private val npcDotPaint = Paint().apply { color = Color.rgb(112, 198, 238) }
    private val questDotPaint = Paint().apply { color = Color.rgb(104, 232, 142) }
    private val textPaint = Paint().apply {
        color = Color.rgb(236, 232, 220)
        textSize = 9f
        isAntiAlias = false
    }
    private val labelPaint = Paint().apply {
        color = Color.rgb(220, 226, 222)
        textSize = 7.5f
        isAntiAlias = false
    }

    fun renderMapOverlay(
        canvas: Canvas,
        world: WorldManager,
        player: Player,
        npcManager: NpcManager,
        questManager: QuestManager
    ) {
        val boxX = 56f
        val boxY = 16f
        val boxW = 368f
        val boxH = 238f

        canvas.drawRect(boxX, boxY, boxX + boxW, boxY + boxH, bgPaint)
        canvas.drawRect(boxX, boxY, boxX + boxW, boxY + boxH, borderPaint)

        textPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("ATLAS OF OAKHOLLOW  (OFFLINE · 8 REGIONS)", boxX + 12f, boxY + 15f, textPaint)

        val scale = 1.92f
        val mw = world.mapWidth * scale   // ~245.76
        val mh = world.mapHeight * scale  // ~184.32
        val mapX = boxX + (boxW - mw) * 0.5f
        val mapY = boxY + 24f

        // Base Whispering Woods
        canvas.drawRect(mapX, mapY, mapX + mw, mapY + mh, forestPaint)
        // Mossrock Cavern (NW)
        canvas.drawRect(mapX + 2f * scale, mapY + 2f * scale, mapX + 35f * scale, mapY + 25f * scale, cavePaint)
        // Sunken Ruins (Center-East)
        canvas.drawRect(mapX + 70f * scale, mapY + 26f * scale, mapX + 104f * scale, mapY + 54f * scale, ruinsPaint)
        // Sunlit Fields (South-Center)
        canvas.drawRect(mapX + 43f * scale, mapY + 56f * scale, mapX + 58f * scale, mapY + 89f * scale, fieldsPaint)
        // Oakhollow Village (SW-Center)
        canvas.drawRect(mapX + 17f * scale, mapY + 53f * scale, mapX + 41f * scale, mapY + 77f * scale, villagePaint)
        // Ironjaw Bandit Camp (SE)
        canvas.drawRect(mapX + 80f * scale, mapY + 60f * scale, mapX + 118f * scale, mapY + 86f * scale, campPaint)
        // Thornbrook Outpost (NE)
        canvas.drawRect(mapX + 90f * scale, mapY + 5f * scale, mapX + 120f * scale, mapY + 23f * scale, villagePaint)

        // Silverstream River
        canvas.drawRect(mapX + 60f * scale, mapY + 2f * scale, mapX + 64f * scale, mapY + 94f * scale, waterPaint)
        // Roads & 3 Bridges
        canvas.drawRect(mapX + 27f * scale, mapY + 25f * scale, mapX + 29f * scale, mapY + 75f * scale, roadPaint)
        canvas.drawRect(mapX + 28f * scale, mapY + 20f * scale, mapX + 105f * scale, mapY + 22f * scale, roadPaint)
        canvas.drawRect(mapX + 29f * scale, mapY + 44f * scale, mapX + 88f * scale, mapY + 46f * scale, roadPaint)
        canvas.drawRect(mapX + 19f * scale, mapY + 66f * scale, mapX + 98f * scale, mapY + 68f * scale, roadPaint)
        for (by in arrayOf(20f, 44f, 66f)) {
            canvas.drawRect(mapX + 59f * scale, mapY + by * scale, mapX + 65f * scale, mapY + (by + 2f) * scale, bridgePaint)
        }

        // Region Labels
        canvas.drawText("Mossrock Cavern", mapX + 5f * scale, mapY + 13f * scale, labelPaint)
        canvas.drawText("Whispering Woods", mapX + 10f * scale, mapY + 37f * scale, labelPaint)
        canvas.drawText("Oakhollow", mapX + 19f * scale, mapY + 62f * scale, labelPaint)
        canvas.drawText("Fields", mapX + 44f * scale, mapY + 78f * scale, labelPaint)
        canvas.drawText("Sunken Ruins", mapX + 73f * scale, mapY + 38f * scale, labelPaint)
        canvas.drawText("Thornbrook", mapX + 93f * scale, mapY + 15f * scale, labelPaint)
        canvas.drawText("Bandit Camp", mapX + 84f * scale, mapY + 75f * scale, labelPaint)

        // NPC & Quest markers
        for (npc in npcManager.npcs) {
            val nx = mapX + (npc.x / GameConfig.TILE_SIZE) * scale
            val ny = mapY + (npc.y / GameConfig.TILE_SIZE) * scale
            val q = questManager.getQuestForNpc(npc.id)
            val isQuestMarker = q != null && q.status != QuestStatus.COMPLETED
            canvas.drawCircle(nx, ny, if (isQuestMarker) 3f else 2.2f, if (isQuestMarker) questDotPaint else npcDotPaint)
        }

        // Player dot
        val px = mapX + (player.x / GameConfig.TILE_SIZE) * scale
        val py = mapY + (player.y / GameConfig.TILE_SIZE) * scale
        canvas.drawCircle(px, py, 3.6f, playerDotPaint)

        // Legend row cleanly below map (y = 240)
        val ly = boxY + boxH - 11f
        canvas.drawCircle(boxX + 16f, ly - 2.5f, 3f, playerDotPaint)
        canvas.drawText("You", boxX + 23f, ly, labelPaint)
        canvas.drawCircle(boxX + 56f, ly - 2.5f, 3f, questDotPaint)
        canvas.drawText("Quest", boxX + 63f, ly, labelPaint)
        canvas.drawCircle(boxX + 104f, ly - 2.5f, 2.5f, npcDotPaint)
        canvas.drawText("NPC / Shop", boxX + 111f, ly, labelPaint)
        labelPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("Discovered: ${world.discoveredAreas.size}/8 · Tap to close", boxX + boxW - 12f, ly, labelPaint)
        labelPaint.textAlign = Paint.Align.LEFT
    }
}
