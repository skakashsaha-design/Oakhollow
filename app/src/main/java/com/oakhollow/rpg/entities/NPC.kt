package com.oakhollow.rpg.entities

import android.graphics.Color
import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.graphics.Renderer3D
import com.oakhollow.rpg.graphics.SpriteAtlas
import com.oakhollow.rpg.world.WorldZoneId
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sign

enum class NpcRole {
    GUARD,
    MERCHANT,
    BLACKSMITH,
    HEALER,
    VILLAGER,
    QUEST_GIVER,
    INNKEEPER,
    FISHERMAN,
    MAGE
}

/**
 * Animated Kingdom of Eldoria NPC supporting Overworld towns/roads AND Enterable Interiors.
 */
class NPC(
    val id: String,
    val name: String,
    val role: NpcRole,
    val anchorX: Float,
    val anchorY: Float,
    val patrolSpan: Float = 16f,
    val shopId: String? = null,
    val zoneId: WorldZoneId = WorldZoneId.OVERWORLD,
    val stationTag: String? = null,
    val rumorLine: String = "The Crown Seal fractured into two shards—one in Whispering Glade, one deep beneath Mossrock."
) {
    var x: Float = anchorX
    var y: Float = anchorY
    private var patrolOffset: Float = 0f
    private var patrolDir: Float = 1f
    private var animTimer: Float = 0f

    fun update(dt: Float, isNight: Boolean, activeZone: WorldZoneId) {
        if (zoneId != activeZone) return

        if (role == NpcRole.BLACKSMITH || role == NpcRole.MERCHANT || role == NpcRole.HEALER ||
            role == NpcRole.INNKEEPER || role == NpcRole.MAGE
        ) {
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
        activeZone: WorldZoneId,
        camX: Float,
        camY: Float,
        questMarker: String?
    ) {
        if (zoneId != activeZone) return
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
            NpcRole.INNKEEPER -> if (frame) SpriteAtlas.NPC_INNKEEPER_1 else SpriteAtlas.NPC_INNKEEPER_0
            NpcRole.FISHERMAN -> if (frame) SpriteAtlas.NPC_FISHERMAN_1 else SpriteAtlas.NPC_FISHERMAN_0
            NpcRole.MAGE -> if (frame) SpriteAtlas.NPC_MAGE_1 else SpriteAtlas.NPC_MAGE_0
        }

        val marker = questMarker ?: when (role) {
            NpcRole.MERCHANT -> "SHOP"
            NpcRole.HEALER -> "+HP"
            NpcRole.BLACKSMITH -> "FORGE"
            NpcRole.INNKEEPER -> "INN"
            NpcRole.MAGE -> "ALCH"
            else -> null
        }
        val markerColor = when (marker) {
            "!" -> Color.rgb(252, 214, 78)
            "?" -> Color.rgb(112, 232, 146)
            "SHOP" -> Color.rgb(122, 206, 242)
            "+HP", "INN" -> Color.rgb(122, 234, 166)
            "FORGE", "ALCH" -> Color.rgb(246, 178, 92)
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
 * Holds 15 named NPCs spanning Overworld settlements/ports/wilds AND Enterable Building interiors.
 */
class NpcManager {
    val npcs: List<NPC> = listOf(
        // Oakhollow Overworld
        NPC("guard_alden", "Guard Alden", NpcRole.GUARD, 36f * 16f + 8f, 95f * 16f + 8f, 16f,
            rumorLine = "Forest Slimes surged near the north woods, and dark roots choke Sylvan Glade."),
        NPC("healer_lyra", "Healer Lyra", NpcRole.HEALER, 39f * 16f + 8f, 114f * 16f + 8f, 0f,
            rumorLine = "Silverleaf Herbs grow east of the village. My shrine well can mend any traveler."),
        NPC("woodcutter_garrick", "Garrick the Woodsman", NpcRole.VILLAGER, 44f * 16f + 8f, 88f * 16f + 8f, 14f,
            rumorLine = "Fell marked oak trees north of here for timber to craft bows and campfires!"),
        NPC("farmer_owen", "Farmer Owen", NpcRole.VILLAGER, 74f * 16f + 8f, 116f * 16f + 8f, 14f,
            rumorLine = "Wild horses graze south of my wheat fields—walk right up and tame one!"),
        NPC("hunter_sybil", "Hunter Sybil", NpcRole.QUEST_GIVER, 58f * 16f + 8f, 74f * 16f + 8f, 10f,
            rumorLine = "Keep an eye on Frostpeak's iron veins and Sunken Ruins' haunted crypt."),

        // Port Brine Fishing Village
        NPC("fisherman_corin", "Fisherman Corin", NpcRole.FISHERMAN, 96f * 16f + 8f, 152f * 16f + 8f, 8f,
            shopId = "port_shop", rumorLine = "Cast your rod at sparkling water spots, or sail my harbor boat south to Sapphire Isle!"),
        NPC("noble_cedric", "Noble Cedric", NpcRole.QUEST_GIVER, 104f * 16f + 8f, 152f * 16f + 8f, 6f,
            rumorLine = "An ancient Hidden Temple rests on Sapphire Isle across the deep southern sea."),

        // Thornbrook Town
        NPC("elder_mara", "Elder Mara", NpcRole.QUEST_GIVER, 204f * 16f + 8f, 24f * 16f + 8f, 12f,
            rumorLine = "Thornbrook stands watch over the Battlefield and Solis Desert. Defeat both great Bosses to restore Eldoria's Crown!"),
        NPC("trader_kira", "Trader Kira", NpcRole.MERCHANT, 214f * 16f + 8f, 22f * 16f + 8f, 0f,
            shopId = "outpost_shop", rumorLine = "High-grade bows, staves, and mana tonics straight from Thornbrook artisans!"),
        NPC("captain_thorne", "Captain Thorne", NpcRole.GUARD, 206f * 16f + 8f, 37f * 16f + 8f, 14f,
            rumorLine = "Ironjaw Bandits lurk south through Solis Desert. Bring a shield and Healing Potions!"),

        // Enterable Building Interiors
        NPC("blacksmith_toren", "Blacksmith Toren", NpcRole.BLACKSMITH, 12f * 16f + 8f, 6f * 16f + 8f, 0f,
            shopId = "blacksmith_shop", zoneId = WorldZoneId.INT_OAKHOLLOW_FORGE, stationTag = "BLACKSMITH",
            rumorLine = "Bring iron or gold ore to my anvil, or browse my forged swords and plate!"),
        NPC("merchant_bram", "Merchant Bram", NpcRole.MERCHANT, 12f * 16f + 8f, 6f * 16f + 8f, 0f,
            shopId = "oakhollow_shop", zoneId = WorldZoneId.INT_OAKHOLLOW_STORE,
            rumorLine = "Fresh potions, hunting bows, arrows, and leather armor stocked daily."),
        NPC("innkeeper_bryn", "Innkeeper Bryn", NpcRole.INNKEEPER, 12f * 16f + 8f, 6f * 16f + 8f, 0f,
            zoneId = WorldZoneId.INT_OAKHOLLOW_INN, stationTag = "COOKING",
            rumorLine = "Sleep in my feather bed to heal completely, or cook your trout at the hearth!"),
        NPC("mage_alaric", "Mage Alaric", NpcRole.MAGE, 12f * 16f + 8f, 5f * 16f + 8f, 0f,
            zoneId = WorldZoneId.INT_OAKHOLLOW_LIBRARY, stationTag = "ALCHEMY",
            rumorLine = "Use the Alchemy Cauldron to brew elixirs or fire staves from Arcane Crystals!"),
        NPC("tavern_keep", "Tavern Keeper Rona", NpcRole.INNKEEPER, 12f * 16f + 8f, 6f * 16f + 8f, 0f,
            zoneId = WorldZoneId.INT_THORNBROOK_TAVERN, stationTag = "COOKING",
            rumorLine = "Rest your weary bones before descending into the Shadow Crypt or Bandit Camp.")
    )

    fun updateAll(dt: Float, isNight: Boolean, activeZone: WorldZoneId) {
        for (i in npcs.indices) {
            npcs[i].update(dt, isNight, activeZone)
        }
    }

    fun findNearby(px: Float, py: Float, activeZone: WorldZoneId, maxDist: Float = 28f): NPC? {
        var best: NPC? = null
        var bestDist = maxDist
        for (i in npcs.indices) {
            val npc = npcs[i]
            if (npc.zoneId != activeZone) continue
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
