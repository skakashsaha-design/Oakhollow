package com.oakhollow.rpg.systems

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.entities.NpcManager
import com.oakhollow.rpg.entities.Player
import com.oakhollow.rpg.world.FastTravelPoint
import com.oakhollow.rpg.world.WorldManager
import com.oakhollow.rpg.world.WorldZoneId

/**
 * Offline Kingdom of Eldoria Atlas for the full 256x192 Overworld.
 * Features Fog-of-War shroud over unexplored sectors, Biome & Road visualization,
 * Player/NPC/Quest indicators, and One-Tap Fast Travel to discovered Shrines.
 */
class MapManager {

    private val bgPaint = Paint().apply { color = Color.argb(242, 12, 16, 22) }
    private val headerPaint = Paint().apply { color = Color.rgb(22, 32, 42) }
    private val borderPaint = Paint().apply {
        color = Color.rgb(174, 146, 86)
        style = Paint.Style.STROKE
        strokeWidth = 1.6f
    }

    private val forestPaint = Paint().apply { color = Color.rgb(36, 68, 44) }
    private val grassPaint = Paint().apply { color = Color.rgb(66, 114, 52) }
    private val cavePaint = Paint().apply { color = Color.rgb(58, 62, 70) }
    private val snowPaint = Paint().apply { color = Color.rgb(198, 214, 224) }
    private val battlePaint = Paint().apply { color = Color.rgb(92, 82, 68) }
    private val ruinsPaint = Paint().apply { color = Color.rgb(74, 88, 78) }
    private val desertPaint = Paint().apply { color = Color.rgb(194, 162, 92) }
    private val swampPaint = Paint().apply { color = Color.rgb(52, 74, 58) }
    private val beachPaint = Paint().apply { color = Color.rgb(186, 162, 114) }
    private val farmsPaint = Paint().apply { color = Color.rgb(154, 134, 60) }
    private val villagePaint = Paint().apply { color = Color.rgb(120, 102, 76) }
    private val campPaint = Paint().apply { color = Color.rgb(122, 46, 46) }
    private val waterPaint = Paint().apply { color = Color.rgb(44, 96, 136) }
    private val deepWaterPaint = Paint().apply { color = Color.rgb(26, 58, 98) }
    private val roadPaint = Paint().apply { color = Color.rgb(142, 116, 82) }
    private val bridgePaint = Paint().apply { color = Color.rgb(162, 118, 70) }
    private val fogPaint = Paint().apply { color = Color.argb(208, 12, 15, 20) }

    private val playerDotPaint = Paint().apply { color = Color.rgb(255, 224, 92) }
    private val npcDotPaint = Paint().apply { color = Color.rgb(112, 198, 238) }
    private val questDotPaint = Paint().apply { color = Color.rgb(104, 232, 142) }
    private val shrineDotPaint = Paint().apply { color = Color.rgb(72, 232, 198) }

    private val btnFill = Paint().apply { color = Color.rgb(32, 44, 56) }
    private val btnLocked = Paint().apply { color = Color.rgb(22, 26, 32) }

    private val textPaint = Paint().apply {
        color = Color.rgb(236, 232, 220)
        textSize = 9f
        isAntiAlias = false
    }
    private val labelPaint = Paint().apply {
        color = Color.rgb(220, 226, 222)
        textSize = 7.2f
        isAntiAlias = false
    }
    private val goldPaint = Paint().apply {
        color = Color.rgb(242, 206, 92)
        textSize = 7.8f
        isAntiAlias = false
    }

    fun handleMapTouch(vx: Float, vy: Float, world: WorldManager): FastTravelPoint? {
        // Check Fast Travel buttons on right panel (x=330..446)
        val pts = world.fastTravelPoints
        for (i in pts.indices) {
            val pt = pts[i]
            val by = 60f + i * 26f
            if (vx in 330f..446f && vy in by..(by + 21f)) {
                if (world.discoveredAreas.contains(pt.areaKey)) {
                    return pt
                }
            }
        }
        return null
    }

    fun isCloseClicked(vx: Float, vy: Float): Boolean {
        return (vx in 398f..446f && vy in 20f..36f) || vx < 24f || vx > 456f
    }

    fun renderMapOverlay(
        canvas: Canvas,
        world: WorldManager,
        player: Player,
        npcManager: NpcManager,
        questManager: QuestManager
    ) {
        val boxX = 24f
        val boxY = 14f
        val boxW = 432f
        val boxH = 242f

        canvas.drawRect(boxX, boxY, boxX + boxW, boxY + boxH, bgPaint)
        canvas.drawRect(boxX, boxY, boxX + boxW, boxY + 24f, headerPaint)
        canvas.drawRect(boxX, boxY, boxX + boxW, boxY + boxH, borderPaint)

        textPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("ATLAS OF ELDORIA (256x192 · OFFLINE)", boxX + 12f, boxY + 15f, textPaint)

        // Close button
        canvas.drawRect(398f, 20f, 446f, 36f, btnFill)
        canvas.drawRect(398f, 20f, 446f, 36f, borderPaint)
        textPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("Close", 422f, 31f, textPaint)
        textPaint.textAlign = Paint.Align.LEFT

        val scale = 1.06f
        val mw = world.overworldWidth * scale   // ~271.36
        val mh = world.overworldHeight * scale  // ~203.52
        val mapX = boxX + 12f
        val mapY = boxY + 28f

        // Base Grassland
        canvas.drawRect(mapX, mapY, mapX + mw, mapY + mh, grassPaint)
        // Mossrock Foothills
        canvas.drawRect(mapX + 4f * scale, mapY + 4f * scale, mapX + 48f * scale, mapY + 36f * scale, cavePaint)
        // Frostpeak Snow Mountains
        canvas.drawRect(mapX + 49f * scale, mapY + 4f * scale, mapX + 114f * scale, mapY + 44f * scale, snowPaint)
        // Ancient Battlefield
        canvas.drawRect(mapX + 115f * scale, mapY + 4f * scale, mapX + 168f * scale, mapY + 44f * scale, battlePaint)
        // Thornbrook Town
        canvas.drawRect(mapX + 184f * scale, mapY + 8f * scale, mapX + 234f * scale, mapY + 38f * scale, villagePaint)
        // Whispering Woods
        canvas.drawRect(mapX + 6f * scale, mapY + 38f * scale, mapX + 104f * scale, mapY + 90f * scale, forestPaint)
        // Oakhollow Village
        canvas.drawRect(mapX + 18f * scale, mapY + 94f * scale, mapX + 56f * scale, mapY + 134f * scale, villagePaint)
        // Sunlit Farms
        canvas.drawRect(mapX + 60f * scale, mapY + 100f * scale, mapX + 102f * scale, mapY + 144f * scale, farmsPaint)
        // Sunken Ruins & Castle
        canvas.drawRect(mapX + 138f * scale, mapY + 50f * scale, mapX + 194f * scale, mapY + 102f * scale, ruinsPaint)
        // Solis Desert
        canvas.drawRect(mapX + 196f * scale, mapY + 50f * scale, mapX + 248f * scale, mapY + 106f * scale, desertPaint)
        // Mirewood Swamp
        canvas.drawRect(mapX + 150f * scale, mapY + 108f * scale, mapX + 192f * scale, mapY + 150f * scale, swampPaint)
        // Ironjaw Bandit Camp
        canvas.drawRect(mapX + 196f * scale, mapY + 112f * scale, mapX + 242f * scale, mapY + 144f * scale, campPaint)
        // Suncoast Beach & Deep Sapphire Sea
        canvas.drawRect(mapX, mapY + 152f * scale, mapX + mw, mapY + 163f * scale, beachPaint)
        canvas.drawRect(mapX, mapY + 163f * scale, mapX + mw, mapY + mh, deepWaterPaint)
        // Port Brine
        canvas.drawRect(mapX + 90f * scale, mapY + 148f * scale, mapX + 116f * scale, mapY + 160f * scale, villagePaint)
        // Sapphire Isle
        canvas.drawRect(mapX + 156f * scale, mapY + 168f * scale, mapX + 196f * scale, mapY + 186f * scale, beachPaint)
        canvas.drawRect(mapX + 162f * scale, mapY + 172f * scale, mapX + 190f * scale, mapY + 182f * scale, forestPaint)

        // Silverstream River & Emerald Lake
        canvas.drawRect(mapX + 114f * scale, mapY + 2f * scale, mapX + 119f * scale, mapY + 152f * scale, waterPaint)
        canvas.drawRect(mapX + 104f * scale, mapY + 68f * scale, mapX + 132f * scale, mapY + 94f * scale, waterPaint)

        // Connected Trade Roads & Bridges
        canvas.drawRect(mapX + 35f * scale, mapY + 62f * scale, mapX + 37f * scale, mapY + 152f * scale, roadPaint)
        canvas.drawRect(mapX + 20f * scale, mapY + 113f * scale, mapX + 218f * scale, mapY + 115f * scale, roadPaint)
        canvas.drawRect(mapX + 36f * scale, mapY + 22f * scale, mapX + 206f * scale, mapY + 24f * scale, roadPaint)
        canvas.drawRect(mapX + 104f * scale, mapY + 76f * scale, mapX + 166f * scale, mapY + 78f * scale, roadPaint)
        canvas.drawRect(mapX + 103f * scale, mapY + 115f * scale, mapX + 106f * scale, mapY + 165f * scale, bridgePaint)
        canvas.drawRect(mapX + 205f * scale, mapY + 24f * scale, mapX + 207f * scale, mapY + 115f * scale, roadPaint)

        // Fog-of-War shroud per 16x16 sector
        val sectorW = 16f * scale
        val sectorH = 16f * scale
        for (cy in 0 until 12) {
            for (cx in 0 until 16) {
                if (!world.exploredChunks[cy * 16 + cx]) {
                    val sx = mapX + cx * sectorW
                    val sy = mapY + cy * sectorH
                    canvas.drawRect(sx, sy, sx + sectorW, sy + sectorH, fogPaint)
                }
            }
        }
        canvas.drawRect(mapX, mapY, mapX + mw, mapY + mh, borderPaint)

        // Fast travel shrine pins
        for (pt in world.fastTravelPoints) {
            val sx = mapX + pt.tileX * scale
            val sy = mapY + pt.tileY * scale
            canvas.drawCircle(sx, sy, 2.5f, shrineDotPaint)
        }

        // Overworld NPC / Quest pins
        for (npc in npcManager.npcs) {
            if (npc.zoneId != WorldZoneId.OVERWORLD) continue
            val nx = mapX + (npc.x / GameConfig.TILE_SIZE) * scale
            val ny = mapY + (npc.y / GameConfig.TILE_SIZE) * scale
            val q = questManager.getQuestForNpc(npc.id)
            val isQuestMarker = q != null && q.status != QuestStatus.COMPLETED
            canvas.drawCircle(nx, ny, if (isQuestMarker) 2.6f else 1.9f, if (isQuestMarker) questDotPaint else npcDotPaint)
        }

        // Player dot (use exterior coords if inside a building/dungeon)
        val worldPx = if (world.isInterior) world.returnExteriorX else player.x
        val worldPy = if (world.isInterior) world.returnExteriorY else player.y
        val px = mapX + (worldPx / GameConfig.TILE_SIZE) * scale
        val py = mapY + (worldPy / GameConfig.TILE_SIZE) * scale
        canvas.drawCircle(px, py, 3.6f, playerDotPaint)

        // Fast Travel Panel on Right (x=330..446)
        goldPaint.draw(canvas, "FAST TRAVEL SHRINES", 330f, 52f)
        val pts = world.fastTravelPoints
        for (i in pts.indices) {
            val pt = pts[i]
            val unlocked = world.discoveredAreas.contains(pt.areaKey)
            val by = 60f + i * 26f
            canvas.drawRect(330f, by, 446f, by + 21f, if (unlocked) btnFill else btnLocked)
            canvas.drawRect(330f, by, 446f, by + 21f, borderPaint)
            labelPaint.color = if (unlocked) Color.rgb(236, 232, 220) else Color.rgb(112, 118, 126)
            val txt = if (unlocked) pt.name else "[Undiscovered]"
            canvas.drawText(txt, 336f, by + 13f, labelPaint)
        }
        labelPaint.color = Color.rgb(220, 226, 222)

        // Legend Footer
        val ly = boxY + boxH - 5f
        canvas.drawCircle(boxX + 16f, ly - 2.5f, 2.8f, playerDotPaint)
        canvas.drawText("You", boxX + 22f, ly, labelPaint)
        canvas.drawCircle(boxX + 48f, ly - 2.5f, 2.8f, questDotPaint)
        canvas.drawText("Quest", boxX + 54f, ly, labelPaint)
        canvas.drawCircle(boxX + 86f, ly - 2.5f, 2.6f, shrineDotPaint)
        canvas.drawText("Shrine", boxX + 92f, ly, labelPaint)
        canvas.drawText("Regions Discovered: ${world.discoveredAreas.size}", boxX + 148f, ly, goldPaint)
    }

    private fun Paint.draw(canvas: Canvas, s: String, x: Float, y: Float) {
        canvas.drawText(s, x, y, this)
    }
}
