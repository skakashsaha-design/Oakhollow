package com.oakhollow.rpg.world

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.graphics.SpriteAtlas

/**
 * Lightweight chunk-culled tilemap for Milestone 1:
 * - Oakhollow Village (south-center safe hub)
 * - Whispering Woods (surrounding forest with clearings, chest, shrine, and slime territory)
 *
 * Uses flat ByteArrays (~2 KB RAM total) and viewport culling so only visible tiles draw each frame.
 */
class WorldManager {

    val mapWidth = 48
    val mapHeight = 36

    private val groundTiles = ByteArray(mapWidth * mapHeight)
    private val propTiles = ByteArray(mapWidth * mapHeight)

    // Pre-allocated scratch Rect to keep render loop allocation-free
    private val dstRect = Rect()

    val interactables = ArrayList<WorldInteractable>(12)
    val discoveredAreas = HashSet<String>()

    // Spawn coordinates in world pixels
    val villageSpawnX = 24f * GameConfig.TILE_SIZE
    val villageSpawnY = 25f * GameConfig.TILE_SIZE

    init {
        buildMilestoneWorld()
        discoveredAreas.add("Oakhollow Village")
    }

    private fun idx(tx: Int, ty: Int): Int = ty * mapWidth + tx

    fun isInBounds(tx: Int, ty: Int): Boolean = tx in 0 until mapWidth && ty in 0 until mapHeight

    fun getAreaNameAt(worldX: Float, worldY: Float): String {
        val tx = (worldX / GameConfig.TILE_SIZE).toInt()
        val ty = (worldY / GameConfig.TILE_SIZE).toInt()
        return if (tx in 14..33 && ty in 20..31) {
            "Oakhollow Village"
        } else {
            "Whispering Woods"
        }
    }

    fun updateAreaDiscovery(worldX: Float, worldY: Float): String? {
        val area = getAreaNameAt(worldX, worldY)
        return if (discoveredAreas.add(area)) area else null
    }

    fun isSolidAtWorld(worldX: Float, worldY: Float): Boolean {
        val tx = (worldX / GameConfig.TILE_SIZE).toInt()
        val ty = (worldY / GameConfig.TILE_SIZE).toInt()
        if (!isInBounds(tx, ty)) return true

        val i = idx(tx, ty)
        val ground = groundTiles[i].toInt() and 0xFF
        if (ground == SpriteAtlas.TILE_WATER || ground == SpriteAtlas.TILE_STONE_CLIFF) {
            return true
        }
        val prop = propTiles[i].toInt() and 0xFF
        return prop != 0
    }

    fun checkRectCollision(x: Float, y: Float, halfW: Float, halfH: Float): Boolean {
        return isSolidAtWorld(x - halfW, y - halfH) ||
            isSolidAtWorld(x + halfW, y - halfH) ||
            isSolidAtWorld(x - halfW, y + halfH) ||
            isSolidAtWorld(x + halfW, y + halfH)
    }

    fun findNearbyInteractable(px: Float, py: Float, maxDist: Float = 26f): WorldInteractable? {
        var best: WorldInteractable? = null
        var bestDistSq = maxDist * maxDist
        for (i in 0 until interactables.size) {
            val obj = interactables[i]
            val dx = obj.worldX - px
            val dy = obj.worldY - py
            val dSq = dx * dx + dy * dy
            if (dSq <= bestDistSq) {
                bestDistSq = dSq
                best = obj
            }
        }
        return best
    }

    fun markChestOpened(interactableId: String) {
        for (i in 0 until interactables.size) {
            val item = interactables[i]
            if (item.id == interactableId && !item.consumed) {
                item.consumed = true
                val tx = (item.worldX / GameConfig.TILE_SIZE).toInt()
                val ty = (item.worldY / GameConfig.TILE_SIZE).toInt()
                if (isInBounds(tx, ty)) {
                    propTiles[idx(tx, ty)] = SpriteAtlas.PROP_CHEST_OPEN.toByte()
                }
            }
        }
    }

    fun resetInteractables() {
        for (i in 0 until interactables.size) {
            val item = interactables[i]
            if (item.type == InteractableType.CHEST) {
                item.consumed = false
                val tx = (item.worldX / GameConfig.TILE_SIZE).toInt()
                val ty = (item.worldY / GameConfig.TILE_SIZE).toInt()
                if (isInBounds(tx, ty)) {
                    propTiles[idx(tx, ty)] = SpriteAtlas.PROP_CHEST_CLOSED.toByte()
                }
            }
        }
    }

    fun render(canvas: Canvas, atlas: SpriteAtlas, camX: Float, camY: Float, paint: Paint) {
        val ts = GameConfig.TILE_SIZE
        val startCol = ((camX / ts).toInt() - 1).coerceAtLeast(0)
        val endCol = (((camX + GameConfig.VIRTUAL_WIDTH) / ts).toInt() + 1).coerceAtMost(mapWidth - 1)
        val startRow = ((camY / ts).toInt() - 1).coerceAtLeast(0)
        val endRow = (((camY + GameConfig.VIRTUAL_HEIGHT) / ts).toInt() + 1).coerceAtMost(mapHeight - 1)

        val ox = camX.toInt()
        val oy = camY.toInt()

        for (ty in startRow..endRow) {
            val screenY = ty * ts - oy
            for (tx in startCol..endCol) {
                val screenX = tx * ts - ox
                val i = idx(tx, ty)

                dstRect.set(screenX, screenY, screenX + ts, screenY + ts)
                val groundId = groundTiles[i].toInt() and 0xFF
                canvas.drawBitmap(atlas.bitmap, atlas.getSourceRect(groundId), dstRect, paint)

                val propId = propTiles[i].toInt() and 0xFF
                if (propId != 0) {
                    canvas.drawBitmap(atlas.bitmap, atlas.getSourceRect(propId), dstRect, paint)
                }
            }
        }
    }

    private fun setGround(tx: Int, ty: Int, tile: Int) {
        if (isInBounds(tx, ty)) groundTiles[idx(tx, ty)] = tile.toByte()
    }

    private fun setProp(tx: Int, ty: Int, prop: Int) {
        if (isInBounds(tx, ty)) propTiles[idx(tx, ty)] = prop.toByte()
    }

    private fun fillRectGround(x1: Int, y1: Int, x2: Int, y2: Int, tile: Int) {
        for (y in y1..y2) {
            for (x in x1..x2) {
                setGround(x, y, tile)
            }
        }
    }

    private fun drawHouse(topX: Int, topY: Int) {
        // 3x2 roof + 3x1 wall with door
        for (x in topX..(topX + 2)) {
            setProp(x, topY, SpriteAtlas.PROP_HOUSE_ROOF)
            setProp(x, topY + 1, SpriteAtlas.PROP_HOUSE_WALL)
        }
        setProp(topX + 1, topY + 1, SpriteAtlas.PROP_HOUSE_DOOR)
    }

    private fun buildMilestoneWorld() {
        // 1. Base Whispering Woods ground
        for (y in 0 until mapHeight) {
            for (x in 0 until mapWidth) {
                val checker = ((x * 7 + y * 13) % 5)
                val tile = when {
                    y < 19 || x < 13 || x > 34 -> {
                        if (checker == 0) SpriteAtlas.TILE_GRASS_B else SpriteAtlas.TILE_FOREST_FLOOR
                    }
                    checker == 0 -> SpriteAtlas.TILE_GRASS_B
                    else -> SpriteAtlas.TILE_GRASS_A
                }
                setGround(x, y, tile)
            }
        }

        // 2. Oakhollow Village central square & dirt roads
        fillRectGround(15, 21, 32, 30, SpriteAtlas.TILE_GRASS_A)
        fillRectGround(21, 23, 26, 27, SpriteAtlas.TILE_COBBLE)
        // North road into Whispering Woods
        fillRectGround(23, 10, 24, 23, SpriteAtlas.TILE_DIRT)
        // East-west forest paths
        fillRectGround(10, 12, 37, 13, SpriteAtlas.TILE_DIRT)
        fillRectGround(16, 25, 31, 25, SpriteAtlas.TILE_DIRT)

        // Small woodland stream on west forest edge
        for (y in 4..18) {
            val streamX = 6 + if (y % 4 == 0) 1 else 0
            setGround(streamX, y, SpriteAtlas.TILE_WATER)
            setGround(streamX + 1, y, SpriteAtlas.TILE_WATER)
        }
        // Wooden bridge across stream
        setGround(6, 12, SpriteAtlas.TILE_WOOD)
        setGround(7, 12, SpriteAtlas.TILE_WOOD)
        setGround(6, 13, SpriteAtlas.TILE_WOOD)
        setGround(7, 13, SpriteAtlas.TILE_WOOD)

        // 3. Border cliffs & dense outer trees
        for (x in 0 until mapWidth) {
            setProp(x, 0, SpriteAtlas.PROP_PINE_TREE)
            setProp(x, mapHeight - 1, SpriteAtlas.PROP_OAK_TREE)
        }
        for (y in 0 until mapHeight) {
            setProp(0, y, SpriteAtlas.PROP_PINE_TREE)
            setProp(mapWidth - 1, y, SpriteAtlas.PROP_PINE_TREE)
        }

        // 4. Village perimeter fence with North Gate at x=23..24
        for (x in 15..32) {
            if (x != 23 && x != 24) {
                setProp(x, 20, SpriteAtlas.PROP_FENCE)
            }
            setProp(x, 31, SpriteAtlas.PROP_FENCE)
        }
        for (y in 20..31) {
            setProp(15, y, SpriteAtlas.PROP_FENCE)
            setProp(32, y, SpriteAtlas.PROP_FENCE)
        }

        // Village buildings & landmarks
        drawHouse(17, 22)
        drawHouse(28, 22)
        drawHouse(18, 27)
        setProp(23, 25, SpriteAtlas.PROP_WELL)
        setProp(22, 21, SpriteAtlas.PROP_LANTERN)
        setProp(25, 21, SpriteAtlas.PROP_LANTERN)
        setProp(25, 24, SpriteAtlas.PROP_SIGN)

        // 5. Whispering Woods trees, rocks, bushes (keeping clearings open for combat)
        val treeCoords = arrayOf(
            3 to 3, 9 to 3, 12 to 5, 16 to 4, 20 to 3, 27 to 4, 31 to 3, 36 to 5, 42 to 4,
            4 to 8, 11 to 8, 15 to 9, 19 to 7, 28 to 8, 33 to 7, 39 to 8, 44 to 9,
            10 to 16, 14 to 16, 19 to 16, 28 to 16, 33 to 16, 38 to 15, 43 to 16,
            4 to 22, 8 to 23, 11 to 26, 7 to 29, 36 to 22, 40 to 24, 38 to 29, 43 to 27
        )
        for ((tx, ty) in treeCoords) {
            val treeType = if ((tx + ty) % 2 == 0) SpriteAtlas.PROP_OAK_TREE else SpriteAtlas.PROP_PINE_TREE
            setProp(tx, ty, treeType)
        }

        val bushCoords = arrayOf(
            13 to 10, 17 to 14, 26 to 14, 30 to 10, 35 to 11, 9 to 20, 40 to 19
        )
        for ((bx, by) in bushCoords) {
            setProp(bx, by, SpriteAtlas.PROP_BUSH)
        }

        val rockCoords = arrayOf(
            18 to 5, 29 to 6, 41 to 11, 12 to 14, 34 to 18
        )
        for ((rx, ry) in rockCoords) {
            setProp(rx, ry, SpriteAtlas.PROP_ROCK)
        }

        // Chest & Healing Shrine in Whispering Woods
        setProp(37, 7, SpriteAtlas.PROP_CHEST_CLOSED)
        setProp(11, 6, SpriteAtlas.PROP_SHRINE)

        // Interactive objects
        interactables.clear()
        interactables.add(
            WorldInteractable(
                id = "village_sign",
                type = InteractableType.SIGN,
                title = "Oakhollow Crossroads",
                message = "North: Whispering Woods (Slimes spotted!). South: Oakhollow Square.",
                worldX = 25f * GameConfig.TILE_SIZE + 8f,
                worldY = 24f * GameConfig.TILE_SIZE + 8f
            )
        )
        interactables.add(
            WorldInteractable(
                id = "village_well",
                type = InteractableType.HEAL_POINT,
                title = "Village Well",
                message = "Cool spring water restores your vitality.",
                worldX = 23f * GameConfig.TILE_SIZE + 8f,
                worldY = 25f * GameConfig.TILE_SIZE + 8f
            )
        )
        interactables.add(
            WorldInteractable(
                id = "woods_shrine",
                type = InteractableType.HEAL_POINT,
                title = "Mossy Forest Shrine",
                message = "Ancient warmth mends your wounds and restores stamina.",
                worldX = 11f * GameConfig.TILE_SIZE + 8f,
                worldY = 6f * GameConfig.TILE_SIZE + 8f
            )
        )
        interactables.add(
            WorldInteractable(
                id = "woods_chest_1",
                type = InteractableType.CHEST,
                title = "Weathered Supply Chest",
                message = "Found an Iron Sword and 25 Gold inside!",
                worldX = 37f * GameConfig.TILE_SIZE + 8f,
                worldY = 7f * GameConfig.TILE_SIZE + 8f
            )
        )
    }
}

enum class InteractableType {
    SIGN,
    HEAL_POINT,
    CHEST
}

data class WorldInteractable(
    val id: String,
    val type: InteractableType,
    val title: String,
    val message: String,
    val worldX: Float,
    val worldY: Float,
    var consumed: Boolean = false
)
