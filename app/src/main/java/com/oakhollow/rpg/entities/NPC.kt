package com.oakhollow.rpg.entities

import android.graphics.Color
import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.graphics.Renderer3D
import com.oakhollow.rpg.graphics.SpriteAtlas
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sign

enum class NpcRole {
    GUARD,
    MERCHANT,
    BLACKSMITH,
    HEALER,
    VILLAGER,
    QUEST_GIVER
}

/**
 * Lightweight animated NPC with scheduled behavior and 3D depth sorting.
 */
class NPC(
    val id: String,
    val name: String,
    val role: NpcRole,
    val anchorX: Float,
    val anchorY: Float,
    val patrolSpan: Float = 16f,
    val shopId: String? = null
) {
    var x: Float = anchorX
    var y: Float = anchorY
    private var patrolOffset: Float = 0f
    private var patrolDir: Float = 1f
    private var animTimer: Float = 0f

    fun update(dt: Float, isNight: Boolean) {
        if (role == NpcRole.BLACKSMITH || role == NpcRole.MERCHANT || role == NpcRole.HEALER) {
            // Stationary craft/shop animation (hammering, waving, tending)
            animTimer += dt * (if (role == NpcRole.BLACKSMITH) 3.2f else 1.8f)
            return
        }

        if (isNight && role == NpcRole.GUARD) {
            val dx = anchorX - x
            if (abs(dx) > 1f) {
                x += sign(dx) * 14f * dt
                animTimer += dt * 4f
            } else {
                x = anchorX
                animTimer = 0f
            }
            return
        }

        if (patrolSpan > 0f) {
            patrolOffset += patrolDir * 11f * dt
            if (patrolOffset > patrolSpan) {
                patrolOffset = patrolSpan
                patrolDir = -1f
            } else if (patrolOffset < -patrolSpan) {
                patrolOffset = -patrolSpan
                patrolDir = 1f
            }
            x = anchorX + patrolOffset
            animTimer += dt * 4f
        }
    }

    fun pushToDepthQueue(
        renderer3D: Renderer3D,
        player: Player,
        camX: Float,
        camY: Float,
        questMarker: String?
    ) {
        if (abs(player.x - x) > GameConfig.ENTITY_ACTIVE_RADIUS || abs(player.y - y) > GameConfig.ENTITY_ACTIVE_RADIUS) {
            return
        }

        val frame = (animTimer.toInt() % 2) == 1
        val spriteId = when (role) {
            NpcRole.GUARD -> if (frame) SpriteAtlas.NPC_GUARD_1 else SpriteAtlas.NPC_GUARD_0
            NpcRole.MERCHANT -> if (frame) SpriteAtlas.NPC_MERCHANT_1 else SpriteAtlas.NPC_MERCHANT_0
            NpcRole.BLACKSMITH -> if (frame) SpriteAtlas.NPC_BLACKSMITH_1 else SpriteAtlas.NPC_BLACKSMITH_0
            NpcRole.HEALER -> if (frame) SpriteAtlas.NPC_HEALER_1 else SpriteAtlas.NPC_HEALER_0
            NpcRole.VILLAGER -> if (frame) SpriteAtlas.NPC_FARMER_1 else SpriteAtlas.NPC_FARMER_0
            NpcRole.QUEST_GIVER -> if (frame) SpriteAtlas.NPC_ELDER_1 else SpriteAtlas.NPC_ELDER_0
        }

        val marker = questMarker ?: when (role) {
            NpcRole.MERCHANT -> "SHOP"
            NpcRole.HEALER -> "+HP"
            else -> null
        }
        val markerColor = when (marker) {
            "!" -> Color.rgb(252, 214, 78)
            "?" -> Color.rgb(112, 232, 146)
            "SHOP" -> Color.rgb(122, 206, 242)
            "+HP" -> Color.rgb(122, 234, 166)
            else -> Color.rgb(236, 232, 220)
        }

        renderer3D.pushSprite(
            sortY = y + 4f,
            spriteId = spriteId,
            screenX = (x - camX - 8f).toInt(),
            screenY = (y - camY - 12f).toInt(),
            width = 16,
            height = 16,
            hasShadow = true,
            markerText = marker,
            markerColor = markerColor
        )
    }
}

/**
 * Holds all world NPCs across Oakhollow Village, Sunlit Fields, and Thornbrook Outpost.
 */
class NpcManager {
    val npcs: List<NPC> = listOf(
        NPC(
            id = "guard_alden",
            name = "Guard Alden",
            role = NpcRole.GUARD,
            anchorX = 28f * GameConfig.TILE_SIZE + 8f,
            anchorY = 53f * GameConfig.TILE_SIZE + 8f,
            patrolSpan = 14f
        ),
        NPC(
            id = "merchant_bram",
            name = "Merchant Bram",
            role = NpcRole.MERCHANT,
            anchorX = 35f * GameConfig.TILE_SIZE + 8f,
            anchorY = 62f * GameConfig.TILE_SIZE + 8f,
            patrolSpan = 0f,
            shopId = "oakhollow_shop"
        ),
        NPC(
            id = "blacksmith_toren",
            name = "Blacksmith Toren",
            role = NpcRole.BLACKSMITH,
            anchorX = 22f * GameConfig.TILE_SIZE + 8f,
            anchorY = 59f * GameConfig.TILE_SIZE + 8f,
            patrolSpan = 0f
        ),
        NPC(
            id = "healer_lyra",
            name = "Healer Lyra",
            role = NpcRole.HEALER,
            anchorX = 35f * GameConfig.TILE_SIZE + 8f,
            anchorY = 73f * GameConfig.TILE_SIZE + 8f,
            patrolSpan = 0f
        ),
        NPC(
            id = "farmer_owen",
            name = "Farmer Owen",
            role = NpcRole.VILLAGER,
            anchorX = 49f * GameConfig.TILE_SIZE + 8f,
            anchorY = 69f * GameConfig.TILE_SIZE + 8f,
            patrolSpan = 12f
        ),
        NPC(
            id = "elder_mara",
            name = "Elder Mara",
            role = NpcRole.QUEST_GIVER,
            anchorX = 102f * GameConfig.TILE_SIZE + 8f,
            anchorY = 16f * GameConfig.TILE_SIZE + 8f,
            patrolSpan = 10f
        ),
        NPC(
            id = "trader_kira",
            name = "Trader Kira",
            role = NpcRole.MERCHANT,
            anchorX = 108f * GameConfig.TILE_SIZE + 8f,
            anchorY = 13f * GameConfig.TILE_SIZE + 8f,
            patrolSpan = 0f,
            shopId = "outpost_shop"
        )
    )

    fun updateAll(dt: Float, isNight: Boolean) {
        for (i in npcs.indices) {
            npcs[i].update(dt, isNight)
        }
    }

    fun findNearby(px: Float, py: Float, maxDist: Float = 28f): NPC? {
        var best: NPC? = null
        var bestDist = maxDist
        for (i in npcs.indices) {
            val npc = npcs[i]
            val d = hypot(npc.x - px, npc.y - py)
            if (d <= bestDist) {
                bestDist = d
                best = npc
            }
        }
        return best
    }

    fun getById(id: String): NPC? {
        for (i in npcs.indices) {
            if (npcs[i].id == id) return npcs[i]
        }
        return null
    }
}
