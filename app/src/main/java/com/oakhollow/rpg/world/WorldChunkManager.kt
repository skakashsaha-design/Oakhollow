package com.oakhollow.rpg.world

import com.oakhollow.rpg.core.GameConfig
import kotlin.math.abs

/**
 * 2D Grid Segment (16x16 tiles = 256x256 px) cached inside [WorldChunkManager]'s fixed pool.
 * Reused in-place when segments unload/reload so zero heap allocations happen while exploring.
 */
class WorldChunk {
    var active: Boolean = false
    var zoneId: WorldZoneId = WorldZoneId.OVERWORLD
    var chunkX: Int = -1
    var chunkY: Int = -1
    var lastTouchedFrame: Long = 0L

    val groundTiles = ByteArray(WorldChunkManager.CHUNK_TILES * WorldChunkManager.CHUNK_TILES)
    val propTiles = ByteArray(WorldChunkManager.CHUNK_TILES * WorldChunkManager.CHUNK_TILES)

    fun clear() {
        active = false
        chunkX = -1
        chunkY = -1
        groundTiles.fill(0)
        propTiles.fill(0)
    }

    fun getGround(localX: Int, localY: Int): Int {
        if (localX !in 0 until WorldChunkManager.CHUNK_TILES || localY !in 0 until WorldChunkManager.CHUNK_TILES) {
            return 0
        }
        return groundTiles[localY * WorldChunkManager.CHUNK_TILES + localX].toInt() and 0xFF
    }

    fun getProp(localX: Int, localY: Int): Int {
        if (localX !in 0 until WorldChunkManager.CHUNK_TILES || localY !in 0 until WorldChunkManager.CHUNK_TILES) {
            return 0
        }
        return propTiles[localY * WorldChunkManager.CHUNK_TILES + localX].toInt() and 0xFF
    }

    fun setProp(localX: Int, localY: Int, propId: Int) {
        if (localX in 0 until WorldChunkManager.CHUNK_TILES && localY in 0 until WorldChunkManager.CHUNK_TILES) {
            propTiles[localY * WorldChunkManager.CHUNK_TILES + localX] = propId.toByte()
        }
    }
}

/**
 * Memory-bounded 2D grid chunk streamer for 1 GB RAM Android devices.
 * Divides the 256x192 Kingdom of Eldoria Overworld into a 16x12 grid of 16x16-tile chunks
 * (plus 2x2 grid for active 24x18 interiors) and keeps at most a 3x3 proximity window
 * loaded at any time, unloading distant chunks immediately back into the fixed pool.
 */
class WorldChunkManager {

    companion object {
        const val CHUNK_TILES = 16
        const val CHUNK_PIXEL_SIZE = CHUNK_TILES * GameConfig.TILE_SIZE // 256 px
        const val LOAD_RADIUS_CHUNKS = 1 // 3x3 grid centered on player = max 9 active chunks
        const val MAX_LOADED_CHUNKS = 9
    }

    val chunks: Array<WorldChunk> = Array(MAX_LOADED_CHUNKS) { WorldChunk() }

    var centerChunkX: Int = -1
        private set
    var centerChunkY: Int = -1
        private set
    var activeZone: WorldZoneId = WorldZoneId.OVERWORLD
        private set
    var loadedChunkCount: Int = 0
        private set

    private var frameCounter: Long = 0L

    fun reset() {
        for (c in chunks) c.clear()
        centerChunkX = -1
        centerChunkY = -1
        activeZone = WorldZoneId.OVERWORLD
        loadedChunkCount = 0
        frameCounter = 0L
    }

    /**
     * Loads chunks within [LOAD_RADIUS_CHUNKS] of the player's current 2D grid cell and unloads
     * out-of-range segments. Returns true if the active chunk window changed (e.g. player crossed
     * a chunk border or changed zone), allowing CollisionManager to refresh static AABBs cleanly.
     */
    fun syncChunksAroundPlayer(playerX: Float, playerY: Float, world: WorldManager): Boolean {
        frameCounter++
        val zone = world.activeZone
        val gridCols = ((world.mapWidth + CHUNK_TILES - 1) / CHUNK_TILES).coerceAtLeast(1)
        val gridRows = ((world.mapHeight + CHUNK_TILES - 1) / CHUNK_TILES).coerceAtLeast(1)

        val tx = (playerX / GameConfig.TILE_SIZE).toInt().coerceIn(0, world.mapWidth - 1)
        val ty = (playerY / GameConfig.TILE_SIZE).toInt().coerceIn(0, world.mapHeight - 1)
        val pcx = (tx / CHUNK_TILES).coerceIn(0, gridCols - 1)
        val pcy = (ty / CHUNK_TILES).coerceIn(0, gridRows - 1)

        if (loadedChunkCount > 0 && zone == activeZone && pcx == centerChunkX && pcy == centerChunkY) {
            return false
        }

        activeZone = zone
        centerChunkX = pcx
        centerChunkY = pcy

        // 1. Unload distant or wrong-zone chunks immediately back into the reusable pool
        for (c in chunks) {
            if (!c.active) continue
            val outOfZone = c.zoneId != zone
            val tooFar = abs(c.chunkX - pcx) > LOAD_RADIUS_CHUNKS || abs(c.chunkY - pcy) > LOAD_RADIUS_CHUNKS
            if (outOfZone || tooFar) {
                c.clear()
            }
        }

        // 2. Load any missing chunks inside the 2D grid proximity window
        val minCx = (pcx - LOAD_RADIUS_CHUNKS).coerceAtLeast(0)
        val maxCx = (pcx + LOAD_RADIUS_CHUNKS).coerceAtMost(gridCols - 1)
        val minCy = (pcy - LOAD_RADIUS_CHUNKS).coerceAtLeast(0)
        val maxCy = (pcy + LOAD_RADIUS_CHUNKS).coerceAtMost(gridRows - 1)

        for (cy in minCy..maxCy) {
            for (cx in minCx..maxCx) {
                val existing = findLoadedChunk(zone, cx, cy)
                if (existing != null) {
                    existing.lastTouchedFrame = frameCounter
                } else {
                    val slot = acquireChunkSlot()
                    slot.active = true
                    slot.zoneId = zone
                    slot.chunkX = cx
                    slot.chunkY = cy
                    slot.lastTouchedFrame = frameCounter
                    world.copyChunkSlice(zone, cx, cy, CHUNK_TILES, slot.groundTiles, slot.propTiles)
                }
            }
        }

        var count = 0
        for (c in chunks) {
            if (c.active) count++
        }
        loadedChunkCount = count
        return true
    }

    fun syncModifiedTileProp(zone: WorldZoneId, tx: Int, ty: Int, propId: Int) {
        val cx = tx / CHUNK_TILES
        val cy = ty / CHUNK_TILES
        val chunk = findLoadedChunk(zone, cx, cy) ?: return
        chunk.setProp(tx % CHUNK_TILES, ty % CHUNK_TILES, propId)
    }

    fun findLoadedChunk(zone: WorldZoneId, chunkX: Int, chunkY: Int): WorldChunk? {
        for (c in chunks) {
            if (c.active && c.zoneId == zone && c.chunkX == chunkX && c.chunkY == chunkY) {
                return c
            }
        }
        return null
    }

    fun isChunkLoadedForTile(zone: WorldZoneId, tx: Int, ty: Int): Boolean {
        if (tx < 0 || ty < 0) return false
        return findLoadedChunk(zone, tx / CHUNK_TILES, ty / CHUNK_TILES) != null
    }

    private fun acquireChunkSlot(): WorldChunk {
        for (c in chunks) {
            if (!c.active) return c
        }
        // Fallback LRU eviction if radius were ever expanded
        var oldest = chunks[0]
        for (i in 1 until chunks.size) {
            if (chunks[i].lastTouchedFrame < oldest.lastTouchedFrame) {
                oldest = chunks[i]
            }
        }
        oldest.clear()
        return oldest
    }
}
