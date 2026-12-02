package com.oakhollow.rpg.world

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.graphics.GlRenderSnapshot
import com.oakhollow.rpg.graphics.Renderer3D
import com.oakhollow.rpg.graphics.SpriteAtlas

/**
 * Large 128x96 (2048x1536 px) seamless open world stored in compact ByteArrays (~24 KB RAM total).
 * Features 8 connected regions with viewport culling and 2.5D/3D Y-sorted structure depth:
 * 1. Oakhollow Village      5. Silverstream River (3 bridges)
 * 2. Sunlit Fields          6. Sunken Ruins
 * 3. Whispering Woods       7. Ironjaw Bandit Camp
 * 4. Mossrock Cavern        8. Thornbrook Outpost (2nd Settlement)
 */
class WorldManager {

    val mapWidth = 128
    val mapHeight = 96

    private val groundTiles = ByteArray(mapWidth * mapHeight)
    private val propTiles = ByteArray(mapWidth * mapHeight)

    private val dstRect = Rect()
    private val bankShadowPaint = Paint().apply { color = Color.argb(65, 14, 24, 34) }
    private var waterAnimTimer = 0f

    val interactables = ArrayList<WorldInteractable>(20)
    val discoveredAreas = HashSet<String>()

    // Centered on open cobblestone tile (28, 66) — guaranteed collision-free
    val villageSpawnX = 28f * GameConfig.TILE_SIZE + 8f
    val villageSpawnY = 66f * GameConfig.TILE_SIZE + 8f

    init {
        buildOpenWorld()
        discoveredAreas.add("Oakhollow Village")
    }

    private fun idx(tx: Int, ty: Int): Int = ty * mapWidth + tx

    fun isInBounds(tx: Int, ty: Int): Boolean = tx in 0 until mapWidth && ty in 0 until mapHeight

    fun update(dt: Float) {
        waterAnimTimer += dt * 2.2f
    }

    fun getAreaNameAt(worldX: Float, worldY: Float): String {
        val tx = (worldX / GameConfig.TILE_SIZE).toInt()
        val ty = (worldY / GameConfig.TILE_SIZE).toInt()
        return when {
            tx in 16..42 && ty in 52..78 -> "Oakhollow Village"
            tx in 4..34 && ty in 2..25 -> "Mossrock Cavern"
            tx in 58..69 && ty in 2..93 -> "Silverstream River"
            tx in 86..123 && ty in 3..25 -> "Thornbrook Outpost"
            tx in 70..104 && ty in 26..54 -> "Sunken Ruins"
            tx in 76..124 && ty in 55..92 -> "Ironjaw Bandit Camp"
            tx in 43..75 && ty in 55..92 -> "Sunlit Fields"
            else -> "Whispering Woods"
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
        // Allow walking over campfires? No, solid so player doesn't stand inside fire
        return prop != 0
    }

    fun checkRectCollision(x: Float, y: Float, halfW: Float, halfH: Float): Boolean {
        return isSolidAtWorld(x - halfW, y - halfH) ||
            isSolidAtWorld(x + halfW, y - halfH) ||
            isSolidAtWorld(x - halfW, y + halfH) ||
            isSolidAtWorld(x + halfW, y + halfH)
    }

    fun findNearbyInteractable(px: Float, py: Float, maxDist: Float = 28f): WorldInteractable? {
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

    fun renderGroundAndPushProps(
        canvas: Canvas,
        atlas: SpriteAtlas,
        renderer3D: Renderer3D,
        camX: Float,
        camY: Float,
        paint: Paint,
        enable3D: Boolean
    ) {
        val ts = GameConfig.TILE_SIZE
        val startCol = ((camX / ts).toInt() - 1).coerceAtLeast(0)
        val endCol = (((camX + GameConfig.VIRTUAL_WIDTH) / ts).toInt() + 1).coerceAtMost(mapWidth - 1)
        val startRow = ((camY / ts).toInt() - 1).coerceAtLeast(0)
        val endRow = (((camY + GameConfig.VIRTUAL_HEIGHT) / ts).toInt() + 2).coerceAtMost(mapHeight - 1)

        val ox = camX.toInt()
        val oy = camY.toInt()
        val waterAlt = (waterAnimTimer.toInt() % 2) == 1
        val fireAlt = ((waterAnimTimer * 2.5f).toInt() % 2) == 1

        for (ty in startRow..endRow) {
            val screenY = ty * ts - oy
            for (tx in startCol..endCol) {
                val screenX = tx * ts - ox
                val i = idx(tx, ty)

                dstRect.set(screenX, screenY, screenX + ts, screenY + ts)
                var groundId = groundTiles[i].toInt() and 0xFF
                if (groundId == SpriteAtlas.TILE_WATER && waterAlt) {
                    groundId = SpriteAtlas.TILE_WATER_ALT
                }
                canvas.drawBitmap(atlas.bitmap, atlas.getSourceRect(groundId), dstRect, paint)

                // Recessed 3D riverbank / cliff edge lip
                if (enable3D && (groundId == SpriteAtlas.TILE_WATER || groundId == SpriteAtlas.TILE_WATER_ALT)) {
                    if (ty > 0) {
                        val above = groundTiles[idx(tx, ty - 1)].toInt() and 0xFF
                        if (above != SpriteAtlas.TILE_WATER) {
                            canvas.drawRect(
                                screenX.toFloat(),
                                screenY.toFloat(),
                                (screenX + ts).toFloat(),
                                (screenY + 3).toFloat(),
                                bankShadowPaint
                            )
                        }
                    }
                }

                var propId = propTiles[i].toInt() and 0xFF
                if (propId != 0) {
                    if (propId == SpriteAtlas.PROP_CAMPFIRE_0 && fireAlt) {
                        propId = SpriteAtlas.PROP_CAMPFIRE_1
                    }
                    val extrudeH = when (propId) {
                        SpriteAtlas.PROP_HOUSE_ROOF, SpriteAtlas.PROP_HOUSE_WALL,
                        SpriteAtlas.PROP_HOUSE_DOOR, SpriteAtlas.PROP_RUIN_PILLAR,
                        SpriteAtlas.PROP_CAVE_ARCH -> 5
                        SpriteAtlas.PROP_TENT, SpriteAtlas.PROP_SHRINE,
                        SpriteAtlas.PROP_WELL, SpriteAtlas.PROP_FENCE,
                        SpriteAtlas.PROP_ROCK, SpriteAtlas.PROP_BARREL,
                        SpriteAtlas.PROP_ORE_CRYSTAL -> 3
                        else -> 0
                    }
                    val extrudeCol = when (propId) {
                        SpriteAtlas.PROP_HOUSE_ROOF -> Color.rgb(74, 34, 24)
                        SpriteAtlas.PROP_HOUSE_WALL, SpriteAtlas.PROP_HOUSE_DOOR -> Color.rgb(110, 96, 78)
                        SpriteAtlas.PROP_RUIN_PILLAR -> Color.rgb(66, 72, 66)
                        SpriteAtlas.PROP_CAVE_ARCH, SpriteAtlas.PROP_ROCK -> Color.rgb(44, 48, 54)
                        SpriteAtlas.PROP_TENT -> Color.rgb(86, 32, 28)
                        else -> Color.rgb(58, 46, 34)
                    }
                    renderer3D.pushSprite(
                        sortY = (ty + 1) * ts.toFloat(),
                        spriteId = propId,
                        screenX = screenX,
                        screenY = screenY,
                        width = ts,
                        height = ts,
                        extrudeHeight = extrudeH,
                        extrudeColor = extrudeCol,
                        hasShadow = propId != SpriteAtlas.PROP_FENCE,
                        is3DCrystal = propId == SpriteAtlas.PROP_SHRINE
                    )
                }
            }
        }
    }

    /**
     * Feeds visible environmental objects as lightweight 3D cube primitives into the OpenGL ES 2.0 snapshot.
     * Strictly bounded by viewport tiles (~30x17) and MAX_GL_CUBES for 1 GB RAM / Android 8.1 speed.
     */
    fun pushEnvironmentalGlCubes(
        camX: Float,
        camY: Float,
        spinDeg: Float,
        snapshot: GlRenderSnapshot
    ) {
        val ts = GameConfig.TILE_SIZE
        val startCol = ((camX / ts).toInt() - 1).coerceAtLeast(0)
        val endCol = (((camX + GameConfig.VIRTUAL_WIDTH) / ts).toInt() + 1).coerceAtMost(mapWidth - 1)
        val startRow = ((camY / ts).toInt() - 1).coerceAtLeast(0)
        val endRow = (((camY + GameConfig.VIRTUAL_HEIGHT) / ts).toInt() + 2).coerceAtMost(mapHeight - 1)

        for (ty in startRow..endRow) {
            val cy = ty * ts + 8f
            for (tx in startCol..endCol) {
                val propId = propTiles[idx(tx, ty)].toInt() and 0xFF
                if (propId == 0) continue
                val cx = tx * ts + 8f

                when (propId) {
                    SpriteAtlas.PROP_RUIN_PILLAR -> {
                        snapshot.pushCube(cx, cy, 0f, 11f, 11f, 4f, Color.rgb(92, 98, 92))
                        snapshot.pushCube(cx, cy, 4f, 8f, 8f, 11f, Color.rgb(124, 132, 124))
                    }
                    SpriteAtlas.PROP_ROCK -> {
                        snapshot.pushCube(cx, cy, 0f, 12f, 11f, 7f, Color.rgb(92, 96, 102))
                        snapshot.pushCube(cx + 1f, cy - 1f, 7f, 7f, 6f, 4f, Color.rgb(112, 116, 124))
                    }
                    SpriteAtlas.PROP_ORE_CRYSTAL -> {
                        snapshot.pushCube(cx, cy, 0f, 11f, 10f, 4f, Color.rgb(66, 72, 82))
                        snapshot.pushCube(cx, cy, 5f, 6.5f, 6.5f, 8f, Color.rgb(92, 224, 242), 0.96f, spinDeg, 24f)
                    }
                    SpriteAtlas.PROP_SHRINE -> {
                        snapshot.pushCube(cx, cy, 0f, 11f, 11f, 6f, Color.rgb(120, 126, 122))
                        snapshot.pushCube(cx, cy, 8f, 5.5f, 5.5f, 6.5f, Color.rgb(68, 226, 184), 0.96f, spinDeg, 26f)
                    }
                    SpriteAtlas.PROP_HOUSE_ROOF -> {
                        snapshot.pushCube(cx, cy, 6f, 15.5f, 14f, 8f, Color.rgb(138, 72, 52))
                    }
                    SpriteAtlas.PROP_HOUSE_WALL -> {
                        snapshot.pushCube(cx, cy, 0f, 15.5f, 13.5f, 10f, Color.rgb(184, 172, 148))
                    }
                    SpriteAtlas.PROP_TENT -> {
                        snapshot.pushCube(cx, cy, 0f, 13f, 12f, 7f, Color.rgb(142, 56, 48))
                        snapshot.pushCube(cx, cy, 7f, 8f, 9f, 4f, Color.rgb(168, 72, 60))
                    }
                    SpriteAtlas.PROP_BARREL -> {
                        snapshot.pushCube(cx, cy, 0f, 9f, 9f, 9f, Color.rgb(132, 88, 50))
                    }
                    SpriteAtlas.PROP_CHEST_CLOSED -> {
                        snapshot.pushCube(cx, cy, 0f, 11f, 9f, 7f, Color.rgb(136, 90, 44))
                    }
                    SpriteAtlas.PROP_OAK_TREE -> {
                        snapshot.pushCube(cx, cy + 1f, 0f, 5f, 5f, 6f, Color.rgb(92, 58, 36))
                        snapshot.pushCube(cx, cy, 6f, 13f, 12f, 8f, Color.rgb(52, 92, 48))
                    }
                    SpriteAtlas.PROP_PINE_TREE -> {
                        snapshot.pushCube(cx, cy + 1f, 0f, 4.5f, 4.5f, 5f, Color.rgb(78, 50, 32))
                        snapshot.pushCube(cx, cy, 5f, 12f, 11f, 6f, Color.rgb(38, 74, 48))
                        snapshot.pushCube(cx, cy, 11f, 7.5f, 7f, 5f, Color.rgb(52, 96, 62))
                    }
                    SpriteAtlas.PROP_WELL -> {
                        snapshot.pushCube(cx, cy, 0f, 12f, 11f, 6f, Color.rgb(112, 112, 110))
                    }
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

    private fun clearProp(tx: Int, ty: Int) {
        if (isInBounds(tx, ty)) propTiles[idx(tx, ty)] = 0
    }

    private fun fillRectGround(x1: Int, y1: Int, x2: Int, y2: Int, tile: Int) {
        for (y in y1..y2) {
            for (x in x1..x2) {
                setGround(x, y, tile)
            }
        }
    }

    private fun drawHouse(topX: Int, topY: Int) {
        for (x in topX..(topX + 2)) {
            setProp(x, topY, SpriteAtlas.PROP_HOUSE_ROOF)
            setProp(x, topY + 1, SpriteAtlas.PROP_HOUSE_WALL)
        }
        setProp(topX + 1, topY + 1, SpriteAtlas.PROP_HOUSE_DOOR)
    }

    private fun buildOpenWorld() {
        // 1. Base terrain biome pass across 128x96
        for (y in 0 until mapHeight) {
            for (x in 0 until mapWidth) {
                val checker = ((x * 7 + y * 13) and 3)
                val tile = when {
                    x <= 34 && y <= 25 -> SpriteAtlas.TILE_CAVE_FLOOR
                    x >= 70 && x <= 104 && y in 26..54 -> SpriteAtlas.TILE_RUIN_FLOOR
                    x in 43..75 && y >= 55 -> if (checker == 0) SpriteAtlas.TILE_GRASS_B else SpriteAtlas.TILE_GRASS_A
                    y < 52 && x < 60 -> if (checker == 0) SpriteAtlas.TILE_GRASS_B else SpriteAtlas.TILE_FOREST_FLOOR
                    else -> if (checker == 0) SpriteAtlas.TILE_GRASS_B else SpriteAtlas.TILE_GRASS_A
                }
                setGround(x, y, tile)
            }
        }

        // 2. Winding Silverstream River (north-south around x = 60..64)
        for (y in 2..93) {
            val bend = ((y / 7) % 3) - 1
            val rx = 61 + bend
            setGround(rx, y, SpriteAtlas.TILE_WATER)
            setGround(rx + 1, y, SpriteAtlas.TILE_WATER)
            setGround(rx + 2, y, SpriteAtlas.TILE_WATER)
        }

        // 3. Oakhollow Village (x = 17..41, y = 53..77)
        fillRectGround(17, 53, 41, 77, SpriteAtlas.TILE_GRASS_A)
        fillRectGround(25, 62, 31, 69, SpriteAtlas.TILE_COBBLE)
        // Main village avenues
        fillRectGround(27, 42, 29, 75, SpriteAtlas.TILE_DIRT)
        fillRectGround(19, 65, 52, 67, SpriteAtlas.TILE_DIRT)
        // Restore cobblestone plaza under spawn & square
        fillRectGround(25, 62, 31, 69, SpriteAtlas.TILE_COBBLE)

        // 4. Connected Road Network across the 128x96 world
        // North road from Oakhollow -> Whispering Woods -> Mossrock Cavern mouth
        fillRectGround(27, 25, 29, 53, SpriteAtlas.TILE_DIRT)
        fillRectGround(18, 25, 29, 27, SpriteAtlas.TILE_DIRT)
        // East-west Whispering Woods trail across North Bridge -> Sunken Ruins -> Thornbrook Outpost
        fillRectGround(28, 20, 104, 21, SpriteAtlas.TILE_DIRT)
        fillRectGround(102, 14, 105, 21, SpriteAtlas.TILE_DIRT)
        // Central Woods -> Central Bridge -> Sunken Ruins
        fillRectGround(29, 44, 88, 45, SpriteAtlas.TILE_DIRT)
        // South road through Sunlit Fields -> South Bridge -> Ironjaw Bandit Camp
        fillRectGround(50, 66, 98, 67, SpriteAtlas.TILE_DIRT)
        fillRectGround(84, 45, 86, 67, SpriteAtlas.TILE_DIRT)

        // 3 Wooden Bridges across Silverstream River
        for (by in arrayOf(20, 21, 44, 45, 66, 67)) {
            for (bx in 59..65) {
                setGround(bx, by, SpriteAtlas.TILE_WOOD)
            }
        }

        // 5. Outer border trees & rocky rim
        for (x in 0 until mapWidth) {
            setProp(x, 0, if (x <= 35) SpriteAtlas.PROP_ROCK else SpriteAtlas.PROP_PINE_TREE)
            setProp(x, mapHeight - 1, SpriteAtlas.PROP_OAK_TREE)
        }
        for (y in 0 until mapHeight) {
            setProp(0, y, if (y <= 26) SpriteAtlas.PROP_ROCK else SpriteAtlas.PROP_PINE_TREE)
            setProp(mapWidth - 1, y, SpriteAtlas.PROP_PINE_TREE)
        }

        // 6. Mossrock Cavern cliffs & cave mouth (x = 4..34, y = 2..25)
        for (x in 1..35) {
            if (x !in 18..20) {
                setProp(x, 25, SpriteAtlas.PROP_ROCK)
            }
        }
        for (y in 1..25) {
            setProp(35, y, SpriteAtlas.PROP_ROCK)
        }
        setProp(17, 25, SpriteAtlas.PROP_CAVE_ARCH)
        setProp(21, 25, SpriteAtlas.PROP_CAVE_ARCH)
        // Glowing crystals & cave boulders inside cavern
        val crystals = arrayOf(7 to 7, 13 to 12, 26 to 8, 29 to 18, 9 to 19)
        for ((cx, cy) in crystals) setProp(cx, cy, SpriteAtlas.PROP_ORE_CRYSTAL)
        val caveRocks = arrayOf(12 to 6, 18 to 11, 24 to 15, 14 to 20, 29 to 10)
        for ((rx, ry) in caveRocks) setProp(rx, ry, SpriteAtlas.PROP_ROCK)
        setProp(9, 8, SpriteAtlas.PROP_CHEST_CLOSED)

        // 7. Oakhollow Village Perimeter Fences & Buildings
        for (x in 17..41) {
            if (x !in 27..29) setProp(x, 53, SpriteAtlas.PROP_FENCE)
            setProp(x, 77, SpriteAtlas.PROP_FENCE)
        }
        for (y in 53..77) {
            setProp(17, y, SpriteAtlas.PROP_FENCE)
            if (y !in 65..67) setProp(41, y, SpriteAtlas.PROP_FENCE)
        }

        // Village Houses, Blacksmith Forge, Market Stall, Healer Cottage
        drawHouse(20, 56) // Blacksmith House
        setProp(23, 59, SpriteAtlas.PROP_ANVIL)
        setProp(24, 59, SpriteAtlas.PROP_BARREL)

        drawHouse(34, 56) // Merchant House
        setProp(35, 61, SpriteAtlas.PROP_STALL)
        setProp(36, 61, SpriteAtlas.PROP_BARREL)

        drawHouse(20, 71) // Village Cottage
        drawHouse(34, 71) // Healer's Cottage

        // Village Square Landmarks (all safely away from spawn 28, 66)
        setProp(25, 62, SpriteAtlas.PROP_WELL)
        setProp(30, 62, SpriteAtlas.PROP_SIGN)
        setProp(26, 54, SpriteAtlas.PROP_LANTERN)
        setProp(30, 54, SpriteAtlas.PROP_LANTERN)
        setProp(40, 64, SpriteAtlas.PROP_LANTERN)
        setProp(40, 68, SpriteAtlas.PROP_LANTERN)

        // 8. Sunlit Wheat Fields (x = 44..57, y = 57..88)
        fillRectGround(45, 58, 55, 63, SpriteAtlas.TILE_WHEAT)
        fillRectGround(45, 70, 55, 76, SpriteAtlas.TILE_WHEAT)
        fillRectGround(46, 78, 54, 83, SpriteAtlas.TILE_FARM_SOIL)
        drawHouse(48, 84) // Farmer Owen's Barn
        setProp(50, 60, SpriteAtlas.PROP_SCARECROW)
        setProp(50, 73, SpriteAtlas.PROP_SCARECROW)
        setProp(45, 86, SpriteAtlas.PROP_CHEST_CLOSED)

        // 9. Whispering Woods Trees, Bushes, Shrine & Chest
        for (ty in 28..50 step 4) {
            for (tx in 6..56 step 5) {
                if (tx in 25..31) continue // keep north road wide open
                if (ty in 42..46) continue // keep east-west trail open
                if ((tx + ty) % 3 != 0) {
                    val tree = if ((tx * 3 + ty) % 2 == 0) SpriteAtlas.PROP_OAK_TREE else SpriteAtlas.PROP_PINE_TREE
                    setProp(tx, ty, tree)
                }
            }
        }
        val woodBushes = arrayOf(15 to 34, 22 to 40, 35 to 33, 42 to 39, 50 to 31, 14 to 48)
        for ((bx, by) in woodBushes) setProp(bx, by, SpriteAtlas.PROP_BUSH)
        // Woodland Healing Shrine & Chest
        setProp(16, 33, SpriteAtlas.PROP_SHRINE)
        setProp(46, 32, SpriteAtlas.PROP_CHEST_CLOSED)

        // 10. Sunken Ruins (x = 72..100, y = 28..52)
        val pillars = arrayOf(
            75 to 30, 81 to 30, 89 to 30, 95 to 30,
            75 to 38, 95 to 38,
            75 to 48, 81 to 48, 89 to 48, 95 to 48
        )
        for ((px, py) in pillars) setProp(px, py, SpriteAtlas.PROP_RUIN_PILLAR)
        setProp(85, 34, SpriteAtlas.PROP_SHRINE)
        setProp(92, 34, SpriteAtlas.PROP_CHEST_CLOSED)

        // 11. Ironjaw Bandit Camp (x = 80..118, y = 60..86)
        for (x in 80..118) {
            if (x !in 92..96) setProp(x, 60, SpriteAtlas.PROP_FENCE)
            setProp(x, 86, SpriteAtlas.PROP_FENCE)
        }
        for (y in 60..86) {
            if (y !in 65..68) setProp(80, y, SpriteAtlas.PROP_FENCE)
            setProp(118, y, SpriteAtlas.PROP_FENCE)
        }
        val tents = arrayOf(86 to 64, 108 to 64, 86 to 78, 108 to 78)
        for ((tx, ty) in tents) setProp(tx, ty, SpriteAtlas.PROP_TENT)
        setProp(98, 72, SpriteAtlas.PROP_CAMPFIRE_0)
        setProp(100, 72, SpriteAtlas.PROP_BARREL)
        setProp(112, 74, SpriteAtlas.PROP_CHEST_CLOSED)

        // 12. Thornbrook Outpost — 2nd Settlement (x = 90..120, y = 5..23)
        fillRectGround(90, 5, 120, 23, SpriteAtlas.TILE_GRASS_A)
        fillRectGround(98, 12, 112, 18, SpriteAtlas.TILE_COBBLE)
        for (x in 90..120) {
            setProp(x, 5, SpriteAtlas.PROP_FENCE)
            if (x !in 102..105) setProp(x, 23, SpriteAtlas.PROP_FENCE)
        }
        for (y in 5..23) {
            if (y !in 19..21) setProp(90, y, SpriteAtlas.PROP_FENCE)
            setProp(120, y, SpriteAtlas.PROP_FENCE)
        }
        drawHouse(94, 7)
        drawHouse(112, 7)
        setProp(108, 12, SpriteAtlas.PROP_STALL)
        setProp(104, 15, SpriteAtlas.PROP_CAMPFIRE_0)
        setProp(96, 15, SpriteAtlas.PROP_SHRINE)
        setProp(101, 22, SpriteAtlas.PROP_LANTERN)
        setProp(106, 22, SpriteAtlas.PROP_LANTERN)

        // Guarantee player spawn & 3x3 around it are 100% open
        for (sy in 65..67) {
            for (sx in 27..29) {
                clearProp(sx, sy)
            }
        }

        // 13. Register Interactables
        interactables.clear()
        interactables.add(
            WorldInteractable(
                id = "village_sign",
                type = InteractableType.SIGN,
                title = "Oakhollow Crossroads",
                message = "North: Whispering Woods & Mossrock Cavern. East: Sunlit Fields, Silverstream Bridges, Ruins & Thornbrook Outpost.",
                worldX = 30f * GameConfig.TILE_SIZE + 8f,
                worldY = 62f * GameConfig.TILE_SIZE + 8f
            )
        )
        interactables.add(
            WorldInteractable(
                id = "village_well",
                type = InteractableType.HEAL_POINT,
                title = "Oakhollow Spring Well",
                message = "Fresh spring water restores your HP and Stamina.",
                worldX = 25f * GameConfig.TILE_SIZE + 8f,
                worldY = 62f * GameConfig.TILE_SIZE + 8f
            )
        )
        interactables.add(
            WorldInteractable(
                id = "woods_shrine",
                type = InteractableType.HEAL_POINT,
                title = "Whispering Shrine",
                message = "Ancient forest light mends your wounds.",
                worldX = 16f * GameConfig.TILE_SIZE + 8f,
                worldY = 33f * GameConfig.TILE_SIZE + 8f
            )
        )
        interactables.add(
            WorldInteractable(
                id = "ruins_shrine",
                type = InteractableType.HEAL_POINT,
                title = "Elven Sun Altar",
                message = "Warm emerald energy restores your strength.",
                worldX = 85f * GameConfig.TILE_SIZE + 8f,
                worldY = 34f * GameConfig.TILE_SIZE + 8f
            )
        )
        interactables.add(
            WorldInteractable(
                id = "outpost_shrine",
                type = InteractableType.HEAL_POINT,
                title = "Thornbrook Sanctuary",
                message = "The outpost's healing spring refreshes you.",
                worldX = 96f * GameConfig.TILE_SIZE + 8f,
                worldY = 15f * GameConfig.TILE_SIZE + 8f
            )
        )
        interactables.add(
            WorldInteractable(
                id = "woods_chest_1",
                type = InteractableType.CHEST,
                title = "Forest Supply Chest",
                message = "Found 30 Gold and a Healing Potion!",
                worldX = 46f * GameConfig.TILE_SIZE + 8f,
                worldY = 32f * GameConfig.TILE_SIZE + 8f,
                rewardGold = 30,
                rewardItemId = "healing_potion"
            )
        )
        interactables.add(
            WorldInteractable(
                id = "fields_chest",
                type = InteractableType.CHEST,
                title = "Barn Loft Cache",
                message = "Found 25 Gold and Herbal Bread!",
                worldX = 45f * GameConfig.TILE_SIZE + 8f,
                worldY = 86f * GameConfig.TILE_SIZE + 8f,
                rewardGold = 25,
                rewardItemId = "herbal_bread"
            )
        )
        interactables.add(
            WorldInteractable(
                id = "cavern_chest",
                type = InteractableType.CHEST,
                title = "Miner's Crystal Chest",
                message = "Found 55 Gold and a Greater Elixir!",
                worldX = 9f * GameConfig.TILE_SIZE + 8f,
                worldY = 8f * GameConfig.TILE_SIZE + 8f,
                rewardGold = 55,
                rewardItemId = "greater_elixir"
            )
        )
        interactables.add(
            WorldInteractable(
                id = "ruins_chest",
                type = InteractableType.CHEST,
                title = "Elven Reliquary",
                message = "Found 75 Gold and a Wolf Fang Ring!",
                worldX = 92f * GameConfig.TILE_SIZE + 8f,
                worldY = 34f * GameConfig.TILE_SIZE + 8f,
                rewardGold = 75,
                rewardItemId = "wolf_fang_ring"
            )
        )
        interactables.add(
            WorldInteractable(
                id = "bandit_chest",
                type = InteractableType.CHEST,
                title = "Ironjaw Stash Chest",
                message = "Found 90 Gold and a Bandit Cleaver!",
                worldX = 112f * GameConfig.TILE_SIZE + 8f,
                worldY = 74f * GameConfig.TILE_SIZE + 8f,
                rewardGold = 90,
                rewardItemId = "bandit_cleaver"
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
    val rewardGold: Int = 25,
    val rewardItemId: String = "healing_potion",
    var consumed: Boolean = false
)
