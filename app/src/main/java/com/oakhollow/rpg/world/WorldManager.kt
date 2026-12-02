package com.oakhollow.rpg.world

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.graphics.GlRenderSnapshot
import com.oakhollow.rpg.graphics.Renderer3D
import com.oakhollow.rpg.graphics.SpriteAtlas
import com.oakhollow.rpg.systems.ItemManager

enum class WorldZoneId(val displayName: String, val isInterior: Boolean) {
    OVERWORLD("Kingdom of Eldoria", false),
    INT_OAKHOLLOW_FORGE("Oakhollow Blacksmith Forge", true),
    INT_OAKHOLLOW_STORE("Bram's General Store", true),
    INT_OAKHOLLOW_INN("The Golden Acorn Inn", true),
    INT_OAKHOLLOW_LIBRARY("Elder Arcane Library", true),
    INT_THORNBROOK_TAVERN("Thornbrook Tavern", true),
    INT_MOSSROCK_CAVERN("Mossrock Deep Cavern", true),
    INT_SHADOW_CRYPT("Shadow Crypt Dungeon", true),
    INT_HIDDEN_TEMPLE("Sapphire Isle Temple", true)
}

enum class InteractableType {
    SIGN,
    HEAL_POINT,
    CHEST,
    DOOR_ENTER,
    DOOR_EXIT,
    CRAFT_STATION,
    SLEEP_BED,
    GATHER_WOOD,
    GATHER_STONE_COPPER,
    GATHER_IRON,
    GATHER_GOLD_CRYSTAL,
    GATHER_HERB,
    GATHER_MUSHROOM,
    FISHING_SPOT,
    BOAT_DOCK,
    FAST_TRAVEL_SHRINE,
    BOSS_ALTAR
}

data class WorldInteractable(
    val id: String,
    val zoneId: WorldZoneId,
    val type: InteractableType,
    val title: String,
    val message: String,
    val worldX: Float,
    val worldY: Float,
    val rewardGold: Int = 25,
    val rewardItemId: String = "healing_potion",
    val targetZone: WorldZoneId? = null,
    val targetSpawnX: Float = 0f,
    val targetSpawnY: Float = 0f,
    var consumed: Boolean = false,
    var cooldownTimer: Float = 0f,
    var propSpriteRestore: Int = 0
)

data class FastTravelPoint(
    val id: String,
    val name: String,
    val areaKey: String,
    val tileX: Int,
    val tileY: Int
)

/**
 * Dual-layer Chunk-Culled World Engine (~98 KB RAM total):
 * - 256x192 (4096x3072 px) Connected Kingdom of Eldoria Overworld with 14+ distinct regions
 *   (Village, Towns, Farms, Dense Woods, Frostpeak Mountains, River, Lake, Waterfall, Beach,
 *   Port Brine, Deep Sea, Sapphire Isle, Solis Desert, Mirewood Swamp, Sunken Ruins,
 *   Abandoned Castle, Bandit Camp, Ancient Battlefield)
 * - 8 Fully Enterable Buildings, Caves, Underground Dungeons & Temples rendered inside a
 *   reusable 24x18 interior buffer with exact exterior door return coordinates.
 * - Dynamic Water / Deep Water boat traversal, Fishing spots, and Respawning Resource Veins.
 */
class WorldManager {

    val overworldWidth = 256
    val overworldHeight = 192
    val interiorWidth = 24
    val interiorHeight = 18

    var activeZone: WorldZoneId = WorldZoneId.OVERWORLD
        private set

    val isInterior: Boolean
        get() = activeZone.isInterior

    val mapWidth: Int
        get() = if (isInterior) interiorWidth else overworldWidth

    val mapHeight: Int
        get() = if (isInterior) interiorHeight else overworldHeight

    // Compact byte buffers (~98 KB for full overworld + <1 KB for interior)
    private val overGround = ByteArray(overworldWidth * overworldHeight)
    private val overProps = ByteArray(overworldWidth * overworldHeight)
    private val intGround = ByteArray(interiorWidth * interiorHeight)
    private val intProps = ByteArray(interiorWidth * interiorHeight)

    private val dstRect = Rect()
    private val bankShadowPaint = Paint().apply { color = Color.argb(65, 14, 24, 34) }
    private var waterAnimTimer = 0f

    val interactables = ArrayList<WorldInteractable>(96)
    val discoveredAreas = HashSet<String>()
    val exploredChunks = BooleanArray((256 / 16) * (192 / 16)) // 16x12 Fog-of-War sectors
    var onTilePropChanged: ((WorldZoneId, Int, Int, Int) -> Unit)? = null

    var returnExteriorX: Float = 36f * GameConfig.TILE_SIZE + 8f
    var returnExteriorY: Float = 114f * GameConfig.TILE_SIZE + 8f

    // Centered on Oakhollow cobble plaza (36, 114)
    val villageSpawnX = 36f * GameConfig.TILE_SIZE + 8f
    val villageSpawnY = 114f * GameConfig.TILE_SIZE + 8f

    val fastTravelPoints = listOf(
        FastTravelPoint("ft_oakhollow", "Oakhollow Square", "Oakhollow Village", 36, 114),
        FastTravelPoint("ft_woods", "Whispering Shrine", "Whispering Woods", 34, 52),
        FastTravelPoint("ft_port", "Port Brine Harbor", "Port Brine", 104, 152),
        FastTravelPoint("ft_ruins", "Sunken Ruins Altar", "Sunken Ruins", 156, 78),
        FastTravelPoint("ft_thornbrook", "Thornbrook Square", "Thornbrook Town", 206, 26),
        FastTravelPoint("ft_battlefield", "Battlefield Shrine", "Ancient Battlefield", 136, 24)
    )

    init {
        buildOverworld()
        discoveredAreas.add("Oakhollow Village")
    }

    private fun overIdx(tx: Int, ty: Int): Int = ty * overworldWidth + tx
    private fun intIdx(tx: Int, ty: Int): Int = ty * interiorWidth + tx

    private fun activeGroundArray(): ByteArray = if (isInterior) intGround else overGround
    private fun activePropArray(): ByteArray = if (isInterior) intProps else overProps

    fun isInBounds(tx: Int, ty: Int): Boolean = tx in 0 until mapWidth && ty in 0 until mapHeight

    fun update(dt: Float) {
        waterAnimTimer += dt * 2.2f
        for (i in 0 until interactables.size) {
            val obj = interactables[i]
            if (obj.consumed && obj.cooldownTimer > 0f) {
                obj.cooldownTimer -= dt
                if (obj.cooldownTimer <= 0f) {
                    obj.consumed = false
                    obj.cooldownTimer = 0f
                    if (obj.propSpriteRestore != 0 && obj.zoneId == activeZone) {
                        val tx = (obj.worldX / GameConfig.TILE_SIZE).toInt()
                        val ty = (obj.worldY / GameConfig.TILE_SIZE).toInt()
                        if (isInBounds(tx, ty)) {
                            activePropArray()[ty * mapWidth + tx] = obj.propSpriteRestore.toByte()
                            onTilePropChanged?.invoke(activeZone, tx, ty, obj.propSpriteRestore)
                        }
                    }
                }
            }
        }
    }

    fun getAreaNameAt(worldX: Float, worldY: Float): String {
        if (isInterior) return activeZone.displayName
        val tx = (worldX / GameConfig.TILE_SIZE).toInt()
        val ty = (worldY / GameConfig.TILE_SIZE).toInt()
        return when {
            ty >= 165 && tx in 150..202 -> "Sapphire Isle"
            ty >= 163 -> "Sapphire Sea"
            tx in 84..122 && ty in 148..162 -> "Port Brine"
            ty >= 152 -> "Suncoast Beach"
            tx in 16..58 && ty in 92..136 -> "Oakhollow Village"
            tx in 60..104 && ty in 98..146 -> "Sunlit Farms"
            tx in 4..48 && ty in 4..36 -> "Mossrock Foothills"
            tx in 49..114 && ty in 4..44 -> "Frostpeak Mountains"
            tx in 115..168 && ty in 4..44 -> "Ancient Battlefield"
            tx in 172..246 && ty in 6..46 -> "Thornbrook Town"
            tx in 100..136 && ty in 66..98 -> "Emerald Lake"
            tx in 106..126 && ty in 4..148 -> "Silverstream River"
            tx in 138..194 && ty in 50..102 -> "Sunken Ruins & Castle"
            tx in 196..248 && ty in 50..106 -> "Solis Desert"
            tx in 150..192 && ty in 108..150 -> "Mirewood Swamp"
            tx in 193..246 && ty in 108..150 -> "Ironjaw Bandit Camp"
            else -> "Whispering Woods"
        }
    }

    fun updateAreaDiscovery(worldX: Float, worldY: Float): String? {
        if (!isInterior) {
            val cx = ((worldX / GameConfig.TILE_SIZE).toInt() / 16).coerceIn(0, 15)
            val cy = ((worldY / GameConfig.TILE_SIZE).toInt() / 16).coerceIn(0, 11)
            for (dy in -1..1) {
                for (dx in -1..1) {
                    val nx = (cx + dx).coerceIn(0, 15)
                    val ny = (cy + dy).coerceIn(0, 11)
                    exploredChunks[ny * 16 + nx] = true
                }
            }
        }
        val area = getAreaNameAt(worldX, worldY)
        return if (discoveredAreas.add(area)) area else null
    }

    fun isWaterAtWorld(worldX: Float, worldY: Float): Boolean {
        val tx = (worldX / GameConfig.TILE_SIZE).toInt()
        val ty = (worldY / GameConfig.TILE_SIZE).toInt()
        if (!isInBounds(tx, ty)) return false
        val g = activeGroundArray()[ty * mapWidth + tx].toInt() and 0xFF
        return g == SpriteAtlas.TILE_WATER || g == SpriteAtlas.TILE_WATER_ALT || g == SpriteAtlas.TILE_DEEP_WATER
    }

    fun isDeepWaterAtWorld(worldX: Float, worldY: Float): Boolean {
        val tx = (worldX / GameConfig.TILE_SIZE).toInt()
        val ty = (worldY / GameConfig.TILE_SIZE).toInt()
        if (!isInBounds(tx, ty)) return false
        val g = activeGroundArray()[ty * mapWidth + tx].toInt() and 0xFF
        return g == SpriteAtlas.TILE_DEEP_WATER
    }

    fun isSolidAtWorld(worldX: Float, worldY: Float, allowShallowWater: Boolean = false, allowDeepWater: Boolean = false): Boolean {
        val tx = (worldX / GameConfig.TILE_SIZE).toInt()
        val ty = (worldY / GameConfig.TILE_SIZE).toInt()
        if (!isInBounds(tx, ty)) return true

        val i = ty * mapWidth + tx
        val ground = activeGroundArray()[i].toInt() and 0xFF
        if (ground == SpriteAtlas.TILE_STONE_CLIFF) return true
        if (ground == SpriteAtlas.TILE_DEEP_WATER && !allowDeepWater) return true
        if ((ground == SpriteAtlas.TILE_WATER || ground == SpriteAtlas.TILE_WATER_ALT) && !allowShallowWater && !allowDeepWater) {
            return true
        }
        val prop = activePropArray()[i].toInt() and 0xFF
        if (prop == SpriteAtlas.PROP_DOOR_EXIT) return false
        return prop != 0
    }

    fun checkRectCollision(
        x: Float,
        y: Float,
        halfW: Float,
        halfH: Float,
        allowShallowWater: Boolean = false,
        allowDeepWater: Boolean = false
    ): Boolean {
        return isSolidAtWorld(x - halfW, y - halfH, allowShallowWater, allowDeepWater) ||
            isSolidAtWorld(x + halfW, y - halfH, allowShallowWater, allowDeepWater) ||
            isSolidAtWorld(x - halfW, y + halfH, allowShallowWater, allowDeepWater) ||
            isSolidAtWorld(x + halfW, y + halfH, allowShallowWater, allowDeepWater)
    }

    fun isWaterOrOutOfBoundsAtWorld(
        worldX: Float,
        worldY: Float,
        allowShallowWater: Boolean = false,
        allowDeepWater: Boolean = false
    ): Boolean {
        val tx = (worldX / GameConfig.TILE_SIZE).toInt()
        val ty = (worldY / GameConfig.TILE_SIZE).toInt()
        if (!isInBounds(tx, ty)) return true
        val ground = activeGroundArray()[ty * mapWidth + tx].toInt() and 0xFF
        if (ground == SpriteAtlas.TILE_DEEP_WATER && !allowDeepWater) return true
        if ((ground == SpriteAtlas.TILE_WATER || ground == SpriteAtlas.TILE_WATER_ALT) && !allowShallowWater && !allowDeepWater) {
            return true
        }
        return false
    }

    fun checkTerrainWaterOrBounds(
        x: Float,
        y: Float,
        halfW: Float,
        halfH: Float,
        allowShallowWater: Boolean = false,
        allowDeepWater: Boolean = false
    ): Boolean {
        return isWaterOrOutOfBoundsAtWorld(x - halfW, y - halfH, allowShallowWater, allowDeepWater) ||
            isWaterOrOutOfBoundsAtWorld(x + halfW, y - halfH, allowShallowWater, allowDeepWater) ||
            isWaterOrOutOfBoundsAtWorld(x - halfW, y + halfH, allowShallowWater, allowDeepWater) ||
            isWaterOrOutOfBoundsAtWorld(x + halfW, y + halfH, allowShallowWater, allowDeepWater)
    }

    fun copyChunkSlice(
        zone: WorldZoneId,
        chunkX: Int,
        chunkY: Int,
        chunkTiles: Int,
        outGround: ByteArray,
        outProps: ByteArray
    ) {
        val isInt = zone.isInterior
        val w = if (isInt) interiorWidth else overworldWidth
        val h = if (isInt) interiorHeight else overworldHeight
        val gArr = if (isInt) intGround else overGround
        val pArr = if (isInt) intProps else overProps
        val baseTx = chunkX * chunkTiles
        val baseTy = chunkY * chunkTiles

        for (ly in 0 until chunkTiles) {
            val ty = baseTy + ly
            for (lx in 0 until chunkTiles) {
                val tx = baseTx + lx
                val dstIdx = ly * chunkTiles + lx
                if (tx in 0 until w && ty in 0 until h) {
                    val srcIdx = ty * w + tx
                    outGround[dstIdx] = gArr[srcIdx]
                    outProps[dstIdx] = pArr[srcIdx]
                } else {
                    outGround[dstIdx] = 0
                    outProps[dstIdx] = 0
                }
            }
        }
    }

    fun findNearbyInteractable(px: Float, py: Float, maxDist: Float = 30f): WorldInteractable? {
        var best: WorldInteractable? = null
        var bestDistSq = maxDist * maxDist
        for (i in 0 until interactables.size) {
            val obj = interactables[i]
            if (obj.zoneId != activeZone) continue
            if (obj.consumed && obj.cooldownTimer > 0f) continue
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

    fun markInteractableConsumed(interactableId: String, respawnSeconds: Float = 0f, swapToSprite: Int = 0) {
        for (i in 0 until interactables.size) {
            val item = interactables[i]
            if (item.id == interactableId && !item.consumed) {
                item.consumed = true
                item.cooldownTimer = respawnSeconds
                val tx = (item.worldX / GameConfig.TILE_SIZE).toInt()
                val ty = (item.worldY / GameConfig.TILE_SIZE).toInt()
                if (item.zoneId == activeZone && isInBounds(tx, ty)) {
                    activePropArray()[ty * mapWidth + tx] = swapToSprite.toByte()
                    onTilePropChanged?.invoke(activeZone, tx, ty, swapToSprite)
                }
                if (item.zoneId == WorldZoneId.OVERWORLD && tx in 0 until overworldWidth && ty in 0 until overworldHeight) {
                    overProps[overIdx(tx, ty)] = swapToSprite.toByte()
                    onTilePropChanged?.invoke(WorldZoneId.OVERWORLD, tx, ty, swapToSprite)
                }
            }
        }
    }

    fun markChestOpened(interactableId: String) {
        markInteractableConsumed(interactableId, 0f, SpriteAtlas.PROP_CHEST_OPEN)
    }

    fun resetInteractables() {
        for (i in 0 until interactables.size) {
            val item = interactables[i]
            if (item.type == InteractableType.CHEST || item.cooldownTimer > 0f) {
                item.consumed = false
                item.cooldownTimer = 0f
                val tx = (item.worldX / GameConfig.TILE_SIZE).toInt()
                val ty = (item.worldY / GameConfig.TILE_SIZE).toInt()
                val sprite = if (item.type == InteractableType.CHEST) SpriteAtlas.PROP_CHEST_CLOSED else item.propSpriteRestore
                if (item.zoneId == WorldZoneId.OVERWORLD && tx in 0 until overworldWidth && ty in 0 until overworldHeight && sprite != 0) {
                    overProps[overIdx(tx, ty)] = sprite.toByte()
                }
            }
        }
    }

    fun enterZone(zone: WorldZoneId, returnX: Float, returnY: Float) {
        if (zone == WorldZoneId.OVERWORLD) {
            exitToOverworld()
            return
        }
        if (!isInterior) {
            returnExteriorX = returnX
            returnExteriorY = returnY
        }
        activeZone = zone
        buildInterior(zone)
        discoveredAreas.add(zone.displayName)
    }

    fun exitToOverworld() {
        activeZone = WorldZoneId.OVERWORLD
    }

    fun loadSavedZoneState(zone: WorldZoneId, extX: Float, extY: Float) {
        returnExteriorX = extX
        returnExteriorY = extY
        activeZone = zone
        if (zone.isInterior) {
            buildInterior(zone)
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
        val w = mapWidth
        val h = mapHeight
        val gArr = activeGroundArray()
        val pArr = activePropArray()
        val ts = GameConfig.TILE_SIZE
        val startCol = ((camX / ts).toInt() - 1).coerceAtLeast(0)
        val endCol = (((camX + GameConfig.VIRTUAL_WIDTH) / ts).toInt() + 1).coerceAtMost(w - 1)
        val startRow = ((camY / ts).toInt() - 1).coerceAtLeast(0)
        val endRow = (((camY + GameConfig.VIRTUAL_HEIGHT) / ts).toInt() + 2).coerceAtMost(h - 1)

        val ox = camX.toInt()
        val oy = camY.toInt()
        val waterAlt = (waterAnimTimer.toInt() % 2) == 1
        val fireAlt = ((waterAnimTimer * 2.5f).toInt() % 2) == 1

        for (ty in startRow..endRow) {
            val screenY = ty * ts - oy
            for (tx in startCol..endCol) {
                val screenX = tx * ts - ox
                val i = ty * w + tx

                dstRect.set(screenX, screenY, screenX + ts, screenY + ts)
                var groundId = gArr[i].toInt() and 0xFF
                if (groundId == SpriteAtlas.TILE_WATER && waterAlt) {
                    groundId = SpriteAtlas.TILE_WATER_ALT
                }
                canvas.drawBitmap(atlas.bitmap, atlas.getSourceRect(groundId), dstRect, paint)

                if (enable3D && (groundId == SpriteAtlas.TILE_WATER || groundId == SpriteAtlas.TILE_WATER_ALT || groundId == SpriteAtlas.TILE_DEEP_WATER)) {
                    if (ty > 0) {
                        val above = gArr[(ty - 1) * w + tx].toInt() and 0xFF
                        if (above != SpriteAtlas.TILE_WATER && above != SpriteAtlas.TILE_DEEP_WATER) {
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

                var propId = pArr[i].toInt() and 0xFF
                if (propId != 0) {
                    if (propId == SpriteAtlas.PROP_CAMPFIRE_0 && fireAlt) {
                        propId = SpriteAtlas.PROP_CAMPFIRE_1
                    }
                    val extrudeH = when (propId) {
                        SpriteAtlas.PROP_HOUSE_ROOF, SpriteAtlas.PROP_HOUSE_WALL,
                        SpriteAtlas.PROP_HOUSE_DOOR, SpriteAtlas.PROP_RUIN_PILLAR,
                        SpriteAtlas.PROP_CAVE_ARCH, SpriteAtlas.PROP_CASTLE_WALL,
                        SpriteAtlas.PROP_STATUE, SpriteAtlas.PROP_BOOKSHELF -> 5
                        SpriteAtlas.PROP_TENT, SpriteAtlas.PROP_SHRINE,
                        SpriteAtlas.PROP_WELL, SpriteAtlas.PROP_FENCE,
                        SpriteAtlas.PROP_ROCK, SpriteAtlas.PROP_BARREL,
                        SpriteAtlas.PROP_ORE_CRYSTAL, SpriteAtlas.PROP_IRON_VEIN,
                        SpriteAtlas.PROP_COPPER_VEIN, SpriteAtlas.PROP_CAULDRON,
                        SpriteAtlas.PROP_BOSS_ALTAR, SpriteAtlas.PROP_WEAPON_RACK -> 3
                        else -> 0
                    }
                    val extrudeCol = when (propId) {
                        SpriteAtlas.PROP_HOUSE_ROOF -> Color.rgb(74, 34, 24)
                        SpriteAtlas.PROP_HOUSE_WALL, SpriteAtlas.PROP_HOUSE_DOOR -> Color.rgb(110, 96, 78)
                        SpriteAtlas.PROP_RUIN_PILLAR, SpriteAtlas.PROP_CASTLE_WALL, SpriteAtlas.PROP_STATUE -> Color.rgb(66, 72, 74)
                        SpriteAtlas.PROP_CAVE_ARCH, SpriteAtlas.PROP_ROCK, SpriteAtlas.PROP_IRON_VEIN, SpriteAtlas.PROP_COPPER_VEIN -> Color.rgb(44, 48, 54)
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
                        hasShadow = propId != SpriteAtlas.PROP_FENCE && propId != SpriteAtlas.PROP_DOOR_EXIT,
                        is3DCrystal = propId == SpriteAtlas.PROP_SHRINE || propId == SpriteAtlas.PROP_BOSS_ALTAR
                    )
                }
            }
        }
    }

    fun pushEnvironmentalGlCubes(
        camX: Float,
        camY: Float,
        spinDeg: Float,
        snapshot: GlRenderSnapshot
    ) {
        val w = mapWidth
        val h = mapHeight
        val pArr = activePropArray()
        val ts = GameConfig.TILE_SIZE
        val startCol = ((camX / ts).toInt() - 1).coerceAtLeast(0)
        val endCol = (((camX + GameConfig.VIRTUAL_WIDTH) / ts).toInt() + 1).coerceAtMost(w - 1)
        val startRow = ((camY / ts).toInt() - 1).coerceAtLeast(0)
        val endRow = (((camY + GameConfig.VIRTUAL_HEIGHT) / ts).toInt() + 2).coerceAtMost(h - 1)

        for (ty in startRow..endRow) {
            val cy = ty * ts + 8f
            for (tx in startCol..endCol) {
                val propId = pArr[ty * w + tx].toInt() and 0xFF
                if (propId == 0) continue
                val cx = tx * ts + 8f

                when (propId) {
                    SpriteAtlas.PROP_RUIN_PILLAR, SpriteAtlas.PROP_CASTLE_WALL -> {
                        snapshot.pushCube(cx, cy, 0f, 13f, 12f, 5f, Color.rgb(92, 98, 96))
                        snapshot.pushCube(cx, cy, 5f, 10f, 9f, 10f, Color.rgb(124, 132, 128))
                    }
                    SpriteAtlas.PROP_STATUE -> {
                        snapshot.pushCube(cx, cy, 0f, 10f, 10f, 5f, Color.rgb(98, 104, 108))
                        snapshot.pushCube(cx, cy, 5f, 7f, 7f, 10f, Color.rgb(162, 170, 178))
                    }
                    SpriteAtlas.PROP_ROCK, SpriteAtlas.PROP_IRON_VEIN, SpriteAtlas.PROP_COPPER_VEIN -> {
                        snapshot.pushCube(cx, cy, 0f, 12f, 11f, 7f, Color.rgb(92, 96, 102))
                        snapshot.pushCube(cx + 1f, cy - 1f, 7f, 7f, 6f, 4f, Color.rgb(112, 116, 124))
                    }
                    SpriteAtlas.PROP_ORE_CRYSTAL -> {
                        snapshot.pushCube(cx, cy, 0f, 11f, 10f, 4f, Color.rgb(66, 72, 82))
                        snapshot.pushCube(cx, cy, 5f, 6.5f, 6.5f, 8f, Color.rgb(92, 224, 242), 0.96f, spinDeg, 24f)
                    }
                    SpriteAtlas.PROP_SHRINE, SpriteAtlas.PROP_BOSS_ALTAR -> {
                        snapshot.pushCube(cx, cy, 0f, 11f, 11f, 6f, Color.rgb(120, 126, 122))
                        val col = if (propId == SpriteAtlas.PROP_BOSS_ALTAR) Color.rgb(232, 84, 72) else Color.rgb(68, 226, 184)
                        snapshot.pushCube(cx, cy, 8f, 5.5f, 5.5f, 6.5f, col, 0.96f, spinDeg, 26f)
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
                    SpriteAtlas.PROP_BARREL, SpriteAtlas.PROP_CAULDRON -> {
                        snapshot.pushCube(cx, cy, 0f, 9f, 9f, 9f, Color.rgb(122, 88, 56))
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
                    SpriteAtlas.PROP_WELL, SpriteAtlas.PROP_BOAT -> {
                        snapshot.pushCube(cx, cy, 0f, 12f, 10f, 5.5f, Color.rgb(122, 104, 82))
                    }
                }
            }
        }
    }

    private fun setOverGround(tx: Int, ty: Int, tile: Int) {
        if (tx in 0 until overworldWidth && ty in 0 until overworldHeight) {
            overGround[overIdx(tx, ty)] = tile.toByte()
        }
    }

    private fun setOverProp(tx: Int, ty: Int, prop: Int) {
        if (tx in 0 until overworldWidth && ty in 0 until overworldHeight) {
            overProps[overIdx(tx, ty)] = prop.toByte()
        }
    }

    private fun clearOverProp(tx: Int, ty: Int) {
        if (tx in 0 until overworldWidth && ty in 0 until overworldHeight) {
            overProps[overIdx(tx, ty)] = 0
        }
    }

    private fun fillOverGround(x1: Int, y1: Int, x2: Int, y2: Int, tile: Int) {
        for (y in y1..y2) {
            for (x in x1..x2) {
                setOverGround(x, y, tile)
            }
        }
    }

    private fun drawHouse(topX: Int, topY: Int) {
        for (x in topX..(topX + 2)) {
            setOverProp(x, topY, SpriteAtlas.PROP_HOUSE_ROOF)
            setOverProp(x, topY + 1, SpriteAtlas.PROP_HOUSE_WALL)
        }
        setOverProp(topX + 1, topY + 1, SpriteAtlas.PROP_HOUSE_DOOR)
        clearOverProp(topX + 1, topY + 2)
    }

    private fun registerResource(
        id: String,
        zone: WorldZoneId,
        type: InteractableType,
        title: String,
        tx: Int,
        ty: Int,
        prop: Int
    ) {
        if (zone == WorldZoneId.OVERWORLD) {
            setOverProp(tx, ty, prop)
        }
        interactables.add(
            WorldInteractable(
                id = id,
                zoneId = zone,
                type = type,
                title = title,
                message = "Gather $title",
                worldX = tx * GameConfig.TILE_SIZE + 8f,
                worldY = ty * GameConfig.TILE_SIZE + 8f,
                propSpriteRestore = prop
            )
        )
    }

    private fun buildOverworld() {
        interactables.clear()

        // 1. Base Biome Terrain across 256x192 Kingdom of Eldoria
        for (y in 0 until overworldHeight) {
            for (x in 0 until overworldWidth) {
                val checker = ((x * 7 + y * 13) and 3)
                val tile = when {
                    y >= 163 -> SpriteAtlas.TILE_DEEP_WATER
                    y >= 152 -> SpriteAtlas.TILE_SAND_BEACH
                    x in 4..48 && y in 4..36 -> SpriteAtlas.TILE_CAVE_FLOOR
                    x in 49..114 && y in 4..44 -> SpriteAtlas.TILE_SNOW
                    x in 115..168 && y in 4..44 -> if (checker == 0) SpriteAtlas.TILE_RUIN_FLOOR else SpriteAtlas.TILE_DIRT
                    x in 138..194 && y in 50..102 -> SpriteAtlas.TILE_RUIN_FLOOR
                    x in 196..248 && y in 50..106 -> SpriteAtlas.TILE_SAND_BEACH
                    x in 150..192 && y in 108..150 -> SpriteAtlas.TILE_SWAMP
                    y in 38..90 && x < 106 -> if (checker == 0) SpriteAtlas.TILE_GRASS_B else SpriteAtlas.TILE_FOREST_FLOOR
                    else -> if (checker == 0) SpriteAtlas.TILE_GRASS_B else SpriteAtlas.TILE_GRASS_A
                }
                setOverGround(x, y, tile)
            }
        }

        // 2. Sapphire Isle across Deep Sea (x=156..196, y=168..186)
        fillOverGround(156, 168, 196, 186, SpriteAtlas.TILE_SAND_BEACH)
        fillOverGround(162, 172, 190, 182, SpriteAtlas.TILE_GRASS_A)
        fillOverGround(174, 176, 178, 184, SpriteAtlas.TILE_COBBLE)

        // 3. Silverstream River (x=114..119) & Emerald Lake (x=104..132, y=68..94) + Waterfall
        for (y in 2..151) {
            val bend = ((y / 9) % 3) - 1
            val rx = 115 + bend
            for (dx in 0..3) setOverGround(rx + dx, y, SpriteAtlas.TILE_WATER)
        }
        fillOverGround(104, 68, 132, 94, SpriteAtlas.TILE_WATER)
        fillOverGround(112, 74, 124, 88, SpriteAtlas.TILE_DEEP_WATER)
        // Waterfall tumbling from northern mountain shelf
        setOverProp(116, 44, SpriteAtlas.PROP_WATERFALL)
        setOverProp(117, 44, SpriteAtlas.PROP_WATERFALL)

        // 4. Oakhollow Starter Village (x=18..56, y=94..134)
        fillOverGround(18, 94, 56, 134, SpriteAtlas.TILE_GRASS_A)
        fillOverGround(32, 110, 40, 118, SpriteAtlas.TILE_COBBLE)
        fillOverGround(35, 62, 37, 152, SpriteAtlas.TILE_DIRT)  // North-South Avenue to Forest & Coast
        fillOverGround(20, 113, 218, 115, SpriteAtlas.TILE_DIRT) // East-West Trade Highway

        // 5. Connected Highway Network & 4 Wooden River Bridges
        fillOverGround(26, 26, 28, 94, SpriteAtlas.TILE_DIRT)    // Woods -> Mossrock Foothills
        fillOverGround(36, 22, 206, 24, SpriteAtlas.TILE_DIRT)   // Northern Frostpeak -> Battlefield -> Thornbrook
        fillOverGround(104, 76, 166, 78, SpriteAtlas.TILE_DIRT)  // Woods -> Sunken Ruins
        fillOverGround(102, 115, 106, 156, SpriteAtlas.TILE_DIRT)// Highway South -> Port Brine
        fillOverGround(166, 24, 168, 115, SpriteAtlas.TILE_DIRT) // Ruins -> Bandit/Swamp Road
        fillOverGround(205, 24, 207, 115, SpriteAtlas.TILE_DIRT) // Thornbrook -> Desert -> Bandit Camp

        // Bridges over Silverstream River & Emerald Lake
        for (by in arrayOf(22, 23, 24, 76, 77, 78, 113, 114, 115, 141, 142)) {
            for (bx in 102..134) {
                if (overGround[overIdx(bx, by)].toInt() and 0xFF == SpriteAtlas.TILE_WATER ||
                    overGround[overIdx(bx, by)].toInt() and 0xFF == SpriteAtlas.TILE_DEEP_WATER
                ) {
                    setOverGround(bx, by, SpriteAtlas.TILE_WOOD)
                }
            }
        }
        // Port Brine Harbor Wooden Pier reaching out into coast (x=103..105, y=156..165)
        fillOverGround(103, 156, 105, 165, SpriteAtlas.TILE_WOOD)

        // 6. Outer World Boundary
        for (x in 0 until overworldWidth) {
            setOverProp(x, 0, if (x <= 114) SpriteAtlas.PROP_ROCK else SpriteAtlas.PROP_PINE_TREE)
            if (x < 150 || x > 202) {
                // Coast south is water, leave open ocean
            }
        }
        for (y in 0 until 152) {
            setOverProp(0, y, if (y <= 40) SpriteAtlas.PROP_ROCK else SpriteAtlas.PROP_PINE_TREE)
            setOverProp(overworldWidth - 1, y, if (y in 50..106) SpriteAtlas.PROP_CACTUS else SpriteAtlas.PROP_PINE_TREE)
        }

        // 7. Mossrock Cavern Mouth (x=25..27, y=26) -> Enterable Cave Dungeon
        for (x in 8..44) {
            if (x !in 25..27) setOverProp(x, 34, SpriteAtlas.PROP_ROCK)
        }
        for (y in 8..34) setOverProp(44, y, SpriteAtlas.PROP_ROCK)
        setOverProp(24, 25, SpriteAtlas.PROP_CAVE_ARCH)
        setOverProp(28, 25, SpriteAtlas.PROP_CAVE_ARCH)
        setOverProp(26, 25, SpriteAtlas.PROP_HOUSE_DOOR) // Cave Doorway
        interactables.add(
            WorldInteractable(
                id = "door_mossrock_cavern",
                zoneId = WorldZoneId.OVERWORLD,
                type = InteractableType.DOOR_ENTER,
                title = "Mossrock Deep Cavern",
                message = "Enter the underground Mossrock Cavern?",
                worldX = 26f * GameConfig.TILE_SIZE + 8f,
                worldY = 26f * GameConfig.TILE_SIZE + 8f,
                targetZone = WorldZoneId.INT_MOSSROCK_CAVERN,
                targetSpawnX = 12f * GameConfig.TILE_SIZE + 8f,
                targetSpawnY = 15f * GameConfig.TILE_SIZE + 8f
            )
        )

        // 8. Oakhollow Village Buildings (All Enterable!)
        for (x in 18..56) {
            if (x !in 35..37) setOverProp(x, 94, SpriteAtlas.PROP_FENCE)
            if (x !in 35..37) setOverProp(x, 134, SpriteAtlas.PROP_FENCE)
        }
        for (y in 94..134) {
            setOverProp(18, y, SpriteAtlas.PROP_FENCE)
            if (y !in 113..115) setOverProp(56, y, SpriteAtlas.PROP_FENCE)
        }

        drawHouse(22, 100) // Blacksmith Forge
        setOverProp(25, 102, SpriteAtlas.PROP_ANVIL)
        setOverProp(26, 102, SpriteAtlas.PROP_BARREL)
        interactables.add(
            WorldInteractable(
                id = "door_forge",
                zoneId = WorldZoneId.OVERWORLD,
                type = InteractableType.DOOR_ENTER,
                title = "Blacksmith Forge",
                message = "Enter Toren's Forge",
                worldX = 23f * GameConfig.TILE_SIZE + 8f,
                worldY = 102f * GameConfig.TILE_SIZE + 8f,
                targetZone = WorldZoneId.INT_OAKHOLLOW_FORGE,
                targetSpawnX = 12f * GameConfig.TILE_SIZE + 8f,
                targetSpawnY = 15f * GameConfig.TILE_SIZE + 8f
            )
        )

        drawHouse(46, 100) // General Store
        setOverProp(49, 102, SpriteAtlas.PROP_STALL)
        interactables.add(
            WorldInteractable(
                id = "door_store",
                zoneId = WorldZoneId.OVERWORLD,
                type = InteractableType.DOOR_ENTER,
                title = "General Store",
                message = "Enter Bram's Store",
                worldX = 47f * GameConfig.TILE_SIZE + 8f,
                worldY = 102f * GameConfig.TILE_SIZE + 8f,
                targetZone = WorldZoneId.INT_OAKHOLLOW_STORE,
                targetSpawnX = 12f * GameConfig.TILE_SIZE + 8f,
                targetSpawnY = 15f * GameConfig.TILE_SIZE + 8f
            )
        )

        drawHouse(22, 120) // Oakhollow Inn
        setOverProp(25, 122, SpriteAtlas.PROP_LANTERN)
        interactables.add(
            WorldInteractable(
                id = "door_inn",
                zoneId = WorldZoneId.OVERWORLD,
                type = InteractableType.DOOR_ENTER,
                title = "The Golden Acorn Inn",
                message = "Enter Inn & Tavern",
                worldX = 23f * GameConfig.TILE_SIZE + 8f,
                worldY = 122f * GameConfig.TILE_SIZE + 8f,
                targetZone = WorldZoneId.INT_OAKHOLLOW_INN,
                targetSpawnX = 12f * GameConfig.TILE_SIZE + 8f,
                targetSpawnY = 15f * GameConfig.TILE_SIZE + 8f
            )
        )

        drawHouse(46, 120) // Elder Library
        setOverProp(49, 122, SpriteAtlas.PROP_STATUE)
        interactables.add(
            WorldInteractable(
                id = "door_library",
                zoneId = WorldZoneId.OVERWORLD,
                type = InteractableType.DOOR_ENTER,
                title = "Elder Arcane Library",
                message = "Enter Arcane Library",
                worldX = 47f * GameConfig.TILE_SIZE + 8f,
                worldY = 122f * GameConfig.TILE_SIZE + 8f,
                targetZone = WorldZoneId.INT_OAKHOLLOW_LIBRARY,
                targetSpawnX = 12f * GameConfig.TILE_SIZE + 8f,
                targetSpawnY = 15f * GameConfig.TILE_SIZE + 8f
            )
        )

        // Square Landmarks & Healing Well
        setOverProp(32, 110, SpriteAtlas.PROP_WELL)
        setOverProp(40, 110, SpriteAtlas.PROP_SIGN)
        setOverProp(34, 96, SpriteAtlas.PROP_LANTERN)
        setOverProp(38, 96, SpriteAtlas.PROP_LANTERN)
        interactables.add(
            WorldInteractable(
                id = "village_well",
                zoneId = WorldZoneId.OVERWORLD,
                type = InteractableType.HEAL_POINT,
                title = "Oakhollow Spring Well",
                message = "Pure spring water restores HP, Mana, and Stamina.",
                worldX = 32f * GameConfig.TILE_SIZE + 8f,
                worldY = 110f * GameConfig.TILE_SIZE + 8f
            )
        )
        interactables.add(
            WorldInteractable(
                id = "village_sign",
                zoneId = WorldZoneId.OVERWORLD,
                type = InteractableType.SIGN,
                title = "Eldoria Crossroads",
                message = "North: Whispering Woods, Sylvan Glade, Mossrock Cavern & Frostpeak. South: Port Brine Boats. East: Farms, Ruins, Desert & Thornbrook.",
                worldX = 40f * GameConfig.TILE_SIZE + 8f,
                worldY = 110f * GameConfig.TILE_SIZE + 8f
            )
        )

        // 9. Whispering Woods + Sylvan Boss Glade (x=22..48, y=48..84)
        for (ty in 42..88 step 4) {
            for (tx in 6..96 step 5) {
                if (tx in 33..39 || tx in 24..30) continue
                if (ty in 74..80) continue
                if (tx in 18..32 && ty in 54..66) continue // Boss Glade clearing
                val tree = if ((tx + ty) % 2 == 0) SpriteAtlas.PROP_OAK_TREE else SpriteAtlas.PROP_PINE_TREE
                setOverProp(tx, ty, tree)
            }
        }
        // Sylvan Root-Guardian Boss Altar in Glade (24, 60)
        setOverProp(24, 56, SpriteAtlas.PROP_BOSS_ALTAR)
        interactables.add(
            WorldInteractable(
                id = "altar_sylvan_boss",
                zoneId = WorldZoneId.OVERWORLD,
                type = InteractableType.BOSS_ALTAR,
                title = "Sylvan Grove Altar",
                message = "An ancient corrupted shrine hums with dark roots!",
                worldX = 24f * GameConfig.TILE_SIZE + 8f,
                worldY = 56f * GameConfig.TILE_SIZE + 8f
            )
        )
        setOverProp(34, 52, SpriteAtlas.PROP_SHRINE)
        interactables.add(
            WorldInteractable(
                id = "woods_shrine",
                zoneId = WorldZoneId.OVERWORLD,
                type = InteractableType.HEAL_POINT,
                title = "Whispering Shrine",
                message = "Forest starlight mends your body & spirit.",
                worldX = 34f * GameConfig.TILE_SIZE + 8f,
                worldY = 52f * GameConfig.TILE_SIZE + 8f
            )
        )

        // 10. Sunlit Farms (x=64..96, y=104..142)
        fillOverGround(66, 102, 82, 110, SpriteAtlas.TILE_WHEAT)
        fillOverGround(66, 120, 82, 130, SpriteAtlas.TILE_WHEAT)
        fillOverGround(84, 120, 96, 132, SpriteAtlas.TILE_FARM_SOIL)
        drawHouse(72, 134)
        setOverProp(74, 106, SpriteAtlas.PROP_SCARECROW)
        setOverProp(74, 125, SpriteAtlas.PROP_SCARECROW)

        // 11. Port Brine Coast & Boats (x=88..118, y=150..162)
        fillOverGround(90, 148, 116, 158, SpriteAtlas.TILE_COBBLE)
        drawHouse(92, 149)
        setOverProp(98, 153, SpriteAtlas.PROP_STALL)
        setOverProp(106, 154, SpriteAtlas.PROP_BARREL)
        setOverProp(103, 165, SpriteAtlas.PROP_BOAT)
        interactables.add(
            WorldInteractable(
                id = "dock_port_brine",
                zoneId = WorldZoneId.OVERWORLD,
                type = InteractableType.BOAT_DOCK,
                title = "Port Brine Harbor Boat",
                message = "Board rowboat to sail across Sapphire Sea to Sapphire Isle!",
                worldX = 104f * GameConfig.TILE_SIZE + 8f,
                worldY = 165f * GameConfig.TILE_SIZE + 8f
            )
        )
        // Boat Dock on Emerald Lake
        setOverProp(104, 84, SpriteAtlas.PROP_BOAT)
        interactables.add(
            WorldInteractable(
                id = "dock_emerald_lake",
                zoneId = WorldZoneId.OVERWORLD,
                type = InteractableType.BOAT_DOCK,
                title = "Emerald Lake Skiff",
                message = "Board wooden skiff across Emerald Lake.",
                worldX = 104f * GameConfig.TILE_SIZE + 8f,
                worldY = 84f * GameConfig.TILE_SIZE + 8f
            )
        )

        // 12. Sapphire Isle & Hidden Temple (with return Boat Dock at northern beach 162,168)
        setOverProp(162, 168, SpriteAtlas.PROP_BOAT)
        interactables.add(
            WorldInteractable(
                id = "dock_sapphire_isle",
                zoneId = WorldZoneId.OVERWORLD,
                type = InteractableType.BOAT_DOCK,
                title = "Sapphire Isle Skiff",
                message = "Board skiff to sail north across Sapphire Sea back to mainland!",
                worldX = 162f * GameConfig.TILE_SIZE + 8f,
                worldY = 168f * GameConfig.TILE_SIZE + 8f
            )
        )
        for (px in 168..184) {
            if (px != 176) setOverProp(px, 173, SpriteAtlas.PROP_CASTLE_WALL)
        }
        setOverProp(176, 173, SpriteAtlas.PROP_HOUSE_DOOR)
        setOverProp(172, 173, SpriteAtlas.PROP_STATUE)
        setOverProp(180, 173, SpriteAtlas.PROP_STATUE)
        interactables.add(
            WorldInteractable(
                id = "door_hidden_temple",
                zoneId = WorldZoneId.OVERWORLD,
                type = InteractableType.DOOR_ENTER,
                title = "Sapphire Hidden Temple",
                message = "Step inside the ancient island sanctuary",
                worldX = 176f * GameConfig.TILE_SIZE + 8f,
                worldY = 174f * GameConfig.TILE_SIZE + 8f,
                targetZone = WorldZoneId.INT_HIDDEN_TEMPLE,
                targetSpawnX = 12f * GameConfig.TILE_SIZE + 8f,
                targetSpawnY = 15f * GameConfig.TILE_SIZE + 8f
            )
        )

        // 13. Sunken Ruins & Abandoned Castle (x=144..188, y=54..96)
        val castleCorners = arrayOf(154 to 58, 160 to 58, 174 to 58, 180 to 58, 154 to 86, 180 to 86)
        for ((cx, cy) in castleCorners) setOverProp(cx, cy, SpriteAtlas.PROP_CASTLE_WALL)
        val ruinPillars = arrayOf(148 to 68, 148 to 82, 186 to 68, 186 to 82, 164 to 68, 172 to 68)
        for ((px, py) in ruinPillars) setOverProp(px, py, SpriteAtlas.PROP_RUIN_PILLAR)
        setOverProp(168, 66, SpriteAtlas.PROP_HOUSE_DOOR) // Crypt Entrance
        interactables.add(
            WorldInteractable(
                id = "door_shadow_crypt",
                zoneId = WorldZoneId.OVERWORLD,
                type = InteractableType.DOOR_ENTER,
                title = "Shadow Crypt Dungeon",
                message = "Descend into the Forgotten Shadow Crypt",
                worldX = 168f * GameConfig.TILE_SIZE + 8f,
                worldY = 67f * GameConfig.TILE_SIZE + 8f,
                targetZone = WorldZoneId.INT_SHADOW_CRYPT,
                targetSpawnX = 12f * GameConfig.TILE_SIZE + 8f,
                targetSpawnY = 15f * GameConfig.TILE_SIZE + 8f
            )
        )
        setOverProp(156, 78, SpriteAtlas.PROP_SHRINE)
        interactables.add(
            WorldInteractable(
                id = "ruins_shrine",
                zoneId = WorldZoneId.OVERWORLD,
                type = InteractableType.HEAL_POINT,
                title = "Elven Sun Altar",
                message = "Radiant sunstone energy heals your wounds.",
                worldX = 156f * GameConfig.TILE_SIZE + 8f,
                worldY = 78f * GameConfig.TILE_SIZE + 8f
            )
        )

        // 14. Solis Desert Cacti & Ruins (x=202..244, y=54..102)
        for (cy in 56..98 step 8) {
            for (cx in 212..242 step 7) {
                setOverProp(cx, cy, SpriteAtlas.PROP_CACTUS)
            }
        }

        // 15. Ironjaw Bandit Camp (x=196..242, y=112..144)
        for (x in 196..242) {
            if (x !in 204..208) setOverProp(x, 112, SpriteAtlas.PROP_FENCE)
            setOverProp(x, 144, SpriteAtlas.PROP_FENCE)
        }
        for (y in 112..144) {
            if (y !in 124..128) setOverProp(196, y, SpriteAtlas.PROP_FENCE)
            setOverProp(242, y, SpriteAtlas.PROP_FENCE)
        }
        val tents = arrayOf(202 to 118, 228 to 118, 202 to 136, 228 to 136)
        for ((tx, ty) in tents) setOverProp(tx, ty, SpriteAtlas.PROP_TENT)
        setOverProp(216, 128, SpriteAtlas.PROP_CAMPFIRE_0)

        // 16. Thornbrook Town (x=184..234, y=8..38)
        fillOverGround(184, 8, 234, 38, SpriteAtlas.TILE_GRASS_A)
        fillOverGround(196, 18, 218, 30, SpriteAtlas.TILE_COBBLE)
        for (x in 184..234) {
            setOverProp(x, 8, SpriteAtlas.PROP_FENCE)
            if (x !in 204..208) setOverProp(x, 38, SpriteAtlas.PROP_FENCE)
        }
        for (y in 8..38) {
            if (y !in 22..25) setOverProp(184, y, SpriteAtlas.PROP_FENCE)
            setOverProp(234, y, SpriteAtlas.PROP_FENCE)
        }
        drawHouse(192, 12) // Thornbrook Tavern
        drawHouse(218, 12)
        interactables.add(
            WorldInteractable(
                id = "door_thornbrook_tavern",
                zoneId = WorldZoneId.OVERWORLD,
                type = InteractableType.DOOR_ENTER,
                title = "Thornbrook Tavern",
                message = "Enter Thornbrook Tavern",
                worldX = 193f * GameConfig.TILE_SIZE + 8f,
                worldY = 14f * GameConfig.TILE_SIZE + 8f,
                targetZone = WorldZoneId.INT_THORNBROOK_TAVERN,
                targetSpawnX = 12f * GameConfig.TILE_SIZE + 8f,
                targetSpawnY = 15f * GameConfig.TILE_SIZE + 8f
            )
        )
        setOverProp(214, 21, SpriteAtlas.PROP_STALL)
        setOverProp(206, 26, SpriteAtlas.PROP_SHRINE)
        interactables.add(
            WorldInteractable(
                id = "thornbrook_shrine",
                zoneId = WorldZoneId.OVERWORLD,
                type = InteractableType.HEAL_POINT,
                title = "Thornbrook Sanctuary",
                message = "Town sanctuary fountain restores full vitality.",
                worldX = 206f * GameConfig.TILE_SIZE + 8f,
                worldY = 26f * GameConfig.TILE_SIZE + 8f
            )
        )

        // 17. Ancient Battlefield Shrines & Pillars (x=120..164, y=8..38)
        setOverProp(136, 24, SpriteAtlas.PROP_SHRINE)
        setOverProp(128, 14, SpriteAtlas.PROP_RUIN_PILLAR)
        setOverProp(146, 14, SpriteAtlas.PROP_RUIN_PILLAR)
        setOverProp(128, 34, SpriteAtlas.PROP_STATUE)
        setOverProp(146, 34, SpriteAtlas.PROP_STATUE)
        interactables.add(
            WorldInteractable(
                id = "battlefield_shrine",
                zoneId = WorldZoneId.OVERWORLD,
                type = InteractableType.HEAL_POINT,
                title = "Valor Monument",
                message = "Honor of fallen knights revitalizes you.",
                worldX = 136f * GameConfig.TILE_SIZE + 8f,
                worldY = 24f * GameConfig.TILE_SIZE + 8f
            )
        )

        // 18. Resource Nodes: Wood, Copper, Iron, Gold/Crystal, Herbs, Mushrooms & Fishing Spots
        registerResource("res_wood_1", WorldZoneId.OVERWORLD, InteractableType.GATHER_WOOD, "Oak Timber", 42, 74, SpriteAtlas.PROP_OAK_TREE)
        registerResource("res_wood_2", WorldZoneId.OVERWORLD, InteractableType.GATHER_WOOD, "Oak Timber", 54, 62, SpriteAtlas.PROP_OAK_TREE)
        registerResource("res_wood_3", WorldZoneId.OVERWORLD, InteractableType.GATHER_WOOD, "Pine Timber", 22, 46, SpriteAtlas.PROP_PINE_TREE)
        registerResource("res_wood_4", WorldZoneId.OVERWORLD, InteractableType.GATHER_WOOD, "Oak Timber", 84, 58, SpriteAtlas.PROP_OAK_TREE)

        registerResource("res_copper_1", WorldZoneId.OVERWORLD, InteractableType.GATHER_STONE_COPPER, "Copper & Stone Vein", 18, 28, SpriteAtlas.PROP_COPPER_VEIN)
        registerResource("res_copper_2", WorldZoneId.OVERWORLD, InteractableType.GATHER_STONE_COPPER, "Copper & Stone Vein", 32, 20, SpriteAtlas.PROP_COPPER_VEIN)
        registerResource("res_iron_1", WorldZoneId.OVERWORLD, InteractableType.GATHER_IRON, "Iron Ore Vein", 64, 18, SpriteAtlas.PROP_IRON_VEIN)
        registerResource("res_iron_2", WorldZoneId.OVERWORLD, InteractableType.GATHER_IRON, "Iron Ore Vein", 92, 16, SpriteAtlas.PROP_IRON_VEIN)
        registerResource("res_gold_1", WorldZoneId.OVERWORLD, InteractableType.GATHER_GOLD_CRYSTAL, "Gold & Crystal Vein", 224, 72, SpriteAtlas.PROP_ORE_CRYSTAL)

        registerResource("res_herb_1", WorldZoneId.OVERWORLD, InteractableType.GATHER_HERB, "Silverleaf Herb", 58, 108, SpriteAtlas.PROP_HERB_PLANT)
        registerResource("res_herb_2", WorldZoneId.OVERWORLD, InteractableType.GATHER_HERB, "Silverleaf Herb", 44, 78, SpriteAtlas.PROP_HERB_PLANT)
        registerResource("res_herb_3", WorldZoneId.OVERWORLD, InteractableType.GATHER_HERB, "Silverleaf Herb", 90, 110, SpriteAtlas.PROP_HERB_PLANT)

        registerResource("res_mush_1", WorldZoneId.OVERWORLD, InteractableType.GATHER_MUSHROOM, "Glowcap Mushroom", 160, 128, SpriteAtlas.PROP_MUSHROOM)
        registerResource("res_mush_2", WorldZoneId.OVERWORLD, InteractableType.GATHER_MUSHROOM, "Glowcap Mushroom", 174, 134, SpriteAtlas.PROP_MUSHROOM)
        registerResource("res_mush_3", WorldZoneId.OVERWORLD, InteractableType.GATHER_MUSHROOM, "Glowcap Mushroom", 156, 140, SpriteAtlas.PROP_MUSHROOM)

        // Glowing Fishing Spots on Shorelines
        val fishSpots = arrayOf(112 to 108, 104 to 86, 114 to 52, 101 to 162, 170 to 168)
        for ((idx, pair) in fishSpots.withIndex()) {
            setOverGround(pair.first, pair.second, SpriteAtlas.TILE_FISHING_SPOT)
            interactables.add(
                WorldInteractable(
                    id = "fish_spot_$idx",
                    zoneId = WorldZoneId.OVERWORLD,
                    type = InteractableType.FISHING_SPOT,
                    title = "Fishing Spot",
                    message = "Cast your fishing rod",
                    worldX = pair.first * GameConfig.TILE_SIZE + 8f,
                    worldY = pair.second * GameConfig.TILE_SIZE + 8f
                )
            )
        }

        // 19. Overworld Treasure Chests
        val chests = listOf(
            Triple("chest_woods", 48 to 54, Triple(40, ItemManager.ID_HEALING_POTION, "Found 40G & Healing Potion!")),
            Triple("chest_farms", 88 to 136, Triple(35, ItemManager.ID_RANGER_BOOTS, "Found 35G & Ranger Boots!")),
            Triple("chest_frostpeak", 84 to 12, Triple(75, ItemManager.ID_STEEL_SWORD, "Found 75G & Steel Sword!")),
            Triple("chest_ruins", 178 to 88, Triple(90, ItemManager.ID_WOLF_FANG_RING, "Found 90G & Wolf Fang Ring!")),
            Triple("chest_desert", 232 to 82, Triple(85, ItemManager.ID_SUNSTONE_AMULET, "Found 85G & Sunstone Amulet!")),
            Triple("chest_bandit", 236 to 136, Triple(120, ItemManager.ID_BANDIT_CLEAVER, "Found 120G & Bandit Cleaver!")),
            Triple("chest_isle", 184 to 178, Triple(110, ItemManager.ID_LONGBOW, "Found 110G & Sylvan Longbow!"))
        )
        for ((id, pos, reward) in chests) {
            setOverProp(pos.first, pos.second, SpriteAtlas.PROP_CHEST_CLOSED)
            interactables.add(
                WorldInteractable(
                    id = id,
                    zoneId = WorldZoneId.OVERWORLD,
                    type = InteractableType.CHEST,
                    title = "Treasure Chest",
                    message = reward.third,
                    worldX = pos.first * GameConfig.TILE_SIZE + 8f,
                    worldY = pos.second * GameConfig.TILE_SIZE + 8f,
                    rewardGold = reward.first,
                    rewardItemId = reward.second
                )
            )
        }

        // Guarantee Oakhollow Spawn Plaza (34..38, 112..116) is 100% open
        for (sy in 112..116) {
            for (sx in 34..38) {
                clearOverProp(sx, sy)
            }
        }
    }

    /**
     * Generates the 24x18 interior map for any enterable building, tavern, forge, cavern, or temple.
     */
    private fun buildInterior(zone: WorldZoneId) {
        val isCaveOrDungeon = zone == WorldZoneId.INT_MOSSROCK_CAVERN || zone == WorldZoneId.INT_SHADOW_CRYPT
        val floorTile = when {
            zone == WorldZoneId.INT_MOSSROCK_CAVERN -> SpriteAtlas.TILE_CAVE_FLOOR
            zone == WorldZoneId.INT_SHADOW_CRYPT || zone == WorldZoneId.INT_HIDDEN_TEMPLE -> SpriteAtlas.TILE_STONE_FLOOR
            else -> SpriteAtlas.TILE_WOOD_FLOOR
        }
        val wallProp = when {
            isCaveOrDungeon -> SpriteAtlas.PROP_ROCK
            zone == WorldZoneId.INT_HIDDEN_TEMPLE -> SpriteAtlas.PROP_CASTLE_WALL
            else -> SpriteAtlas.PROP_HOUSE_WALL
        }

        for (y in 0 until interiorHeight) {
            for (x in 0 until interiorWidth) {
                val i = intIdx(x, y)
                intGround[i] = floorTile.toByte()
                val isBorder = x == 0 || y == 0 || x == interiorWidth - 1 || y == interiorHeight - 1
                intProps[i] = if (isBorder) wallProp.toByte() else 0
            }
        }

        // Exit Door mat at bottom center (12, 16)
        intProps[intIdx(12, 17)] = SpriteAtlas.PROP_DOOR_EXIT.toByte()
        intProps[intIdx(12, 16)] = 0
        registerInteriorIfMissing(
            WorldInteractable(
                id = "exit_${zone.name}",
                zoneId = zone,
                type = InteractableType.DOOR_EXIT,
                title = "Exit Outside",
                message = "Step outside to Eldoria",
                worldX = 12f * GameConfig.TILE_SIZE + 8f,
                worldY = 16.5f * GameConfig.TILE_SIZE
            )
        )

        when (zone) {
            WorldZoneId.INT_OAKHOLLOW_FORGE -> {
                setIntProp(6, 5, SpriteAtlas.PROP_ANVIL)
                setIntProp(8, 5, SpriteAtlas.PROP_WEAPON_RACK)
                setIntProp(16, 5, SpriteAtlas.PROP_WEAPON_RACK)
                setIntProp(18, 6, SpriteAtlas.PROP_BARREL)
                setIntProp(5, 8, SpriteAtlas.PROP_CAMPFIRE_0)
                registerInteriorIfMissing(WorldInteractable("forge_station", zone, InteractableType.CRAFT_STATION, "Blacksmith Anvil", "Forge weapons & steel armor.", 6f * 16f + 8f, 6f * 16f, rewardItemId = "BLACKSMITH"))
            }
            WorldZoneId.INT_OAKHOLLOW_STORE -> {
                setIntProp(6, 5, SpriteAtlas.PROP_STALL)
                setIntProp(15, 5, SpriteAtlas.PROP_BARREL)
                setIntProp(16, 5, SpriteAtlas.PROP_BARREL)
                setIntProp(10, 9, SpriteAtlas.PROP_TABLE)
                setIntProp(17, 11, SpriteAtlas.PROP_CHEST_CLOSED)
                registerInteriorIfMissing(WorldInteractable("int_store_chest", zone, InteractableType.CHEST, "Merchant Backroom Chest", "Found 20G & Campfire Kit!", 17f * 16f + 8f, 11f * 16f + 8f, 20, ItemManager.ID_CAMPFIRE_KIT))
            }
            WorldZoneId.INT_OAKHOLLOW_INN -> {
                setIntProp(5, 4, SpriteAtlas.PROP_BED)
                setIntProp(7, 4, SpriteAtlas.PROP_BED)
                setIntProp(16, 5, SpriteAtlas.PROP_CAMPFIRE_0)
                setIntProp(11, 9, SpriteAtlas.PROP_TABLE)
                setIntProp(12, 9, SpriteAtlas.PROP_TABLE)
                setIntProp(18, 12, SpriteAtlas.PROP_BARREL)
                registerInteriorIfMissing(WorldInteractable("inn_bed", zone, InteractableType.SLEEP_BED, "Warm Feather Bed", "Rest until morning (Full HP, Mana & +8h)?", 6f * 16f, 5f * 16f + 8f))
                registerInteriorIfMissing(WorldInteractable("inn_hearth", zone, InteractableType.CRAFT_STATION, "Cooking Hearth", "Cook savory meals & stews.", 16f * 16f + 8f, 6f * 16f, rewardItemId = "COOKING"))
            }
            WorldZoneId.INT_OAKHOLLOW_LIBRARY -> {
                for (bx in arrayOf(5, 6, 7, 15, 16, 17)) setIntProp(bx, 3, SpriteAtlas.PROP_BOOKSHELF)
                setIntProp(12, 7, SpriteAtlas.PROP_CAULDRON)
                setIntProp(7, 10, SpriteAtlas.PROP_TABLE)
                registerInteriorIfMissing(WorldInteractable("lib_cauldron", zone, InteractableType.CRAFT_STATION, "Alchemy Cauldron", "Brew Potions, Mana Tonics & Staves.", 12f * 16f + 8f, 8f * 16f, rewardItemId = "ALCHEMY"))
                registerInteriorIfMissing(WorldInteractable("lib_lore", zone, InteractableType.SIGN, "Chronicles of Eldoria", "Book of Seals: Two ancient powers stir — the corrupted Sylvan Root-Guardian in Whispering Glade, and the Cave Troll Warlord deep beneath Mossrock.", 6f * 16f + 8f, 4f * 16f + 8f))
            }
            WorldZoneId.INT_THORNBROOK_TAVERN -> {
                setIntProp(5, 4, SpriteAtlas.PROP_BED)
                setIntProp(17, 5, SpriteAtlas.PROP_CAMPFIRE_0)
                setIntProp(10, 9, SpriteAtlas.PROP_TABLE)
                setIntProp(13, 9, SpriteAtlas.PROP_TABLE)
                setIntProp(18, 11, SpriteAtlas.PROP_BARREL)
                registerInteriorIfMissing(WorldInteractable("tb_bed", zone, InteractableType.SLEEP_BED, "Tavern Loft Bed", "Rest & restore full HP, Mana, Stamina (+8h)?", 5f * 16f + 8f, 5f * 16f + 8f))
                registerInteriorIfMissing(WorldInteractable("tb_hearth", zone, InteractableType.CRAFT_STATION, "Tavern Hearth", "Cook rations & Eldorian Stew.", 17f * 16f + 8f, 6f * 16f, rewardItemId = "COOKING"))
            }
            WorldZoneId.INT_MOSSROCK_CAVERN -> {
                setIntProp(6, 5, SpriteAtlas.PROP_ORE_CRYSTAL)
                setIntProp(17, 5, SpriteAtlas.PROP_ORE_CRYSTAL)
                setIntProp(12, 4, SpriteAtlas.PROP_BOSS_ALTAR)
                setIntProp(5, 11, SpriteAtlas.PROP_IRON_VEIN)
                setIntProp(18, 11, SpriteAtlas.PROP_CHEST_CLOSED)
                registerInteriorIfMissing(WorldInteractable("cavern_iron_int", zone, InteractableType.GATHER_IRON, "Deep Iron Seam", "Mine Iron Ore", 5f * 16f + 8f, 11f * 16f + 8f))
                registerInteriorIfMissing(WorldInteractable("cavern_crystal_int", zone, InteractableType.GATHER_GOLD_CRYSTAL, "Arcane Crystal", "Harvest Arcane Crystal", 6f * 16f + 8f, 5f * 16f + 8f))
                registerInteriorIfMissing(WorldInteractable("cavern_boss_chest", zone, InteractableType.CHEST, "Warlord's Hoard", "Found 150G & Crag War Hammer!", 18f * 16f + 8f, 11f * 16f + 8f, 150, ItemManager.ID_WAR_HAMMER))
            }
            WorldZoneId.INT_SHADOW_CRYPT -> {
                setIntProp(6, 5, SpriteAtlas.PROP_RUIN_PILLAR)
                setIntProp(17, 5, SpriteAtlas.PROP_RUIN_PILLAR)
                setIntProp(6, 11, SpriteAtlas.PROP_RUIN_PILLAR)
                setIntProp(17, 11, SpriteAtlas.PROP_RUIN_PILLAR)
                setIntProp(12, 4, SpriteAtlas.PROP_STATUE)
                setIntProp(12, 6, SpriteAtlas.PROP_CHEST_CLOSED)
                registerInteriorIfMissing(WorldInteractable("crypt_chest", zone, InteractableType.CHEST, "Royal Vault Sarcophagus", "Found 180G & Royal Knight Plate!", 12f * 16f + 8f, 6f * 16f + 8f, 180, ItemManager.ID_HEAVY_KNIGHT_ARMOR))
            }
            WorldZoneId.INT_HIDDEN_TEMPLE -> {
                setIntProp(7, 5, SpriteAtlas.PROP_STATUE)
                setIntProp(16, 5, SpriteAtlas.PROP_STATUE)
                setIntProp(12, 4, SpriteAtlas.PROP_SHRINE)
                setIntProp(12, 6, SpriteAtlas.PROP_CHEST_CLOSED)
                registerInteriorIfMissing(WorldInteractable("temple_altar", zone, InteractableType.HEAL_POINT, "Sanctuary of the Sun", "Ancient sapphire light restores everything!", 12f * 16f + 8f, 4f * 16f + 8f))
                registerInteriorIfMissing(WorldInteractable("temple_relic_chest", zone, InteractableType.CHEST, "Sacred Elven Pedestal", "Found 200G & Runed Elven Blade!", 12f * 16f + 8f, 6f * 16f + 8f, 200, ItemManager.ID_RUNED_BLADE))
            }
            WorldZoneId.OVERWORLD -> Unit
        }

        // Sync already-opened interior chests on re-entry
        for (i in 0 until interactables.size) {
            val obj = interactables[i]
            if (obj.zoneId == zone && obj.consumed && obj.type == InteractableType.CHEST) {
                val tx = (obj.worldX / GameConfig.TILE_SIZE).toInt()
                val ty = (obj.worldY / GameConfig.TILE_SIZE).toInt()
                setIntProp(tx, ty, SpriteAtlas.PROP_CHEST_OPEN)
            }
        }
    }

    private fun setIntProp(tx: Int, ty: Int, prop: Int) {
        if (tx in 0 until interiorWidth && ty in 0 until interiorHeight) {
            intProps[intIdx(tx, ty)] = prop.toByte()
        }
    }

    private fun registerInteriorIfMissing(item: WorldInteractable) {
        for (i in 0 until interactables.size) {
            if (interactables[i].id == item.id) return
        }
        interactables.add(item)
    }
}
