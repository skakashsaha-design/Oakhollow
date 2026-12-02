package com.oakhollow.rpg.systems

import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.graphics.SpriteAtlas
import com.oakhollow.rpg.world.WorldChunkManager
import com.oakhollow.rpg.world.WorldManager
import com.oakhollow.rpg.world.WorldZoneId

enum class ColliderKind {
    BUILDING,
    ENVIRONMENT_OBJECT,
    SOLID_CLIFF
}

class AabbCollider {
    var active: Boolean = false
    var tileX: Int = 0
    var tileY: Int = 0
    var propId: Int = 0
    var kind: ColliderKind = ColliderKind.ENVIRONMENT_OBJECT
    var minX: Float = 0f
    var minY: Float = 0f
    var maxX: Float = 0f
    var maxY: Float = 0f
}

/**
 * Lightweight pooled Axis-Aligned Bounding Box (AABB) collision engine.
 * Indexes static environment objects, trees, boulders, fences, and buildings strictly inside
 * currently loaded [WorldChunkManager] segments for constant low RAM usage on 1 GB phones.
 */
class CollisionManager {

    companion object {
        const val MAX_STATIC_COLLIDERS = 768
    }

    val colliders: Array<AabbCollider> = Array(MAX_STATIC_COLLIDERS) { AabbCollider() }
    var activeColliderCount: Int = 0
        private set

    fun intersects(
        aMinX: Float,
        aMinY: Float,
        aMaxX: Float,
        aMaxY: Float,
        bMinX: Float,
        bMinY: Float,
        bMaxX: Float,
        bMaxY: Float
    ): Boolean {
        return aMinX < bMaxX && aMaxX > bMinX && aMinY < bMaxY && aMaxY > bMinY
    }

    fun clear() {
        for (i in 0 until activeColliderCount) {
            colliders[i].active = false
        }
        activeColliderCount = 0
    }

    /**
     * Rebuilds the AABB index strictly from the currently active 2D chunks loaded in memory.
     */
    fun rebuildFromActiveChunks(chunkManager: WorldChunkManager, world: WorldManager) {
        clear()
        val ts = GameConfig.TILE_SIZE.toFloat()
        val mapW = world.mapWidth
        val mapH = world.mapHeight

        for (chunk in chunkManager.chunks) {
            if (!chunk.active || chunk.zoneId != world.activeZone) continue
            val baseTx = chunk.chunkX * WorldChunkManager.CHUNK_TILES
            val baseTy = chunk.chunkY * WorldChunkManager.CHUNK_TILES

            for (ly in 0 until WorldChunkManager.CHUNK_TILES) {
                val ty = baseTy + ly
                if (ty !in 0 until mapH) continue
                for (lx in 0 until WorldChunkManager.CHUNK_TILES) {
                    val tx = baseTx + lx
                    if (tx !in 0 until mapW) continue

                    val propId = chunk.getProp(lx, ly)
                    val groundId = chunk.getGround(lx, ly)

                    if (propId == SpriteAtlas.PROP_DOOR_EXIT) continue

                    if (propId != 0) {
                        val kind = classifyPropKind(propId)
                        val pad = if (kind == ColliderKind.BUILDING) 0.4f else 1.4f
                        val wx = tx * ts
                        val wy = ty * ts
                        pushCollider(
                            tx = tx,
                            ty = ty,
                            propId = propId,
                            kind = kind,
                            minX = wx + pad,
                            minY = wy + pad,
                            maxX = wx + ts - pad,
                            maxY = wy + ts - pad
                        )
                    } else if (groundId == SpriteAtlas.TILE_STONE_CLIFF) {
                        val wx = tx * ts
                        val wy = ty * ts
                        pushCollider(
                            tx = tx,
                            ty = ty,
                            propId = 0,
                            kind = ColliderKind.SOLID_CLIFF,
                            minX = wx,
                            minY = wy,
                            maxX = wx + ts,
                            maxY = wy + ts
                        )
                    }
                }
            }
        }
    }

    private fun pushCollider(
        tx: Int,
        ty: Int,
        propId: Int,
        kind: ColliderKind,
        minX: Float,
        minY: Float,
        maxX: Float,
        maxY: Float
    ) {
        if (activeColliderCount >= MAX_STATIC_COLLIDERS) return
        val c = colliders[activeColliderCount++]
        c.active = true
        c.tileX = tx
        c.tileY = ty
        c.propId = propId
        c.kind = kind
        c.minX = minX
        c.minY = minY
        c.maxX = maxX
        c.maxY = maxY
    }

    private fun classifyPropKind(propId: Int): ColliderKind {
        return when (propId) {
            SpriteAtlas.PROP_HOUSE_ROOF,
            SpriteAtlas.PROP_HOUSE_WALL,
            SpriteAtlas.PROP_HOUSE_DOOR,
            SpriteAtlas.PROP_CASTLE_WALL,
            SpriteAtlas.PROP_CAVE_ARCH,
            SpriteAtlas.PROP_TENT -> ColliderKind.BUILDING
            else -> ColliderKind.ENVIRONMENT_OBJECT
        }
    }

    /**
     * Checks whether the entity's AABB overlaps any loaded static building/environment AABB.
     */
    fun findOverlappingCollider(cx: Float, cy: Float, halfW: Float, halfH: Float): AabbCollider? {
        val eMinX = cx - halfW
        val eMinY = cy - halfH
        val eMaxX = cx + halfW
        val eMaxY = cy + halfH

        for (i in 0 until activeColliderCount) {
            val c = colliders[i]
            if (!c.active) continue
            if (intersects(eMinX, eMinY, eMaxX, eMaxY, c.minX, c.minY, c.maxX, c.maxY)) {
                return c
            }
        }
        return null
    }

    /**
     * Full AABB + terrain water/bounds collision check.
     */
    fun checkEntityCollision(
        cx: Float,
        cy: Float,
        halfW: Float,
        halfH: Float,
        allowShallowWater: Boolean,
        allowDeepWater: Boolean,
        world: WorldManager
    ): Boolean {
        if (world.checkTerrainWaterOrBounds(cx, cy, halfW, halfH, allowShallowWater, allowDeepWater)) {
            return true
        }
        if (activeColliderCount > 0) {
            return findOverlappingCollider(cx, cy, halfW, halfH) != null
        }
        return world.checkRectCollision(cx, cy, halfW, halfH, allowShallowWater, allowDeepWater)
    }

    /**
     * Resolves X-then-Y sliding AABB movement against static buildings, environment objects,
     * water, and world boundaries. Writes resolved coordinates into [outPos] and returns any
     * collided [AabbCollider] for object/building bump feedback.
     */
    fun resolveMovement(
        startX: Float,
        startY: Float,
        halfW: Float,
        halfH: Float,
        dx: Float,
        dy: Float,
        allowShallowWater: Boolean,
        allowDeepWater: Boolean,
        world: WorldManager,
        outPos: FloatArray
    ): AabbCollider? {
        var rx = startX
        var ry = startY
        var touched: AabbCollider? = null

        if (dx != 0f) {
            val candX = startX + dx
            val boxHit = if (activeColliderCount > 0) findOverlappingCollider(candX, ry, halfW, halfH) else null
            val terrainBlocked = world.checkTerrainWaterOrBounds(candX, ry, halfW, halfH, allowShallowWater, allowDeepWater)
            if (boxHit == null && !terrainBlocked && (activeColliderCount > 0 || !world.checkRectCollision(candX, ry, halfW, halfH, allowShallowWater, allowDeepWater))) {
                rx = candX
            } else if (boxHit != null) {
                touched = boxHit
            }
        }

        if (dy != 0f) {
            val candY = startY + dy
            val boxHit = if (activeColliderCount > 0) findOverlappingCollider(rx, candY, halfW, halfH) else null
            val terrainBlocked = world.checkTerrainWaterOrBounds(rx, candY, halfW, halfH, allowShallowWater, allowDeepWater)
            if (boxHit == null && !terrainBlocked && (activeColliderCount > 0 || !world.checkRectCollision(rx, candY, halfW, halfH, allowShallowWater, allowDeepWater))) {
                ry = candY
            } else if (boxHit != null && touched == null) {
                touched = boxHit
            }
        }

        outPos[0] = rx
        outPos[1] = ry
        return touched
    }
}
