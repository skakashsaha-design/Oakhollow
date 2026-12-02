package com.oakhollow.rpg.entities

import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.graphics.Renderer3D
import com.oakhollow.rpg.graphics.SpriteAtlas
import com.oakhollow.rpg.world.WorldZoneId
import kotlin.math.sin

class LootDrop {
    var active: Boolean = false
    var zoneId: WorldZoneId = WorldZoneId.OVERWORLD
    var x: Float = 0f
    var y: Float = 0f
    var goldAmount: Int = 0
    var itemId: String? = null
    var itemQuantity: Int = 0
    var lifeTimer: Float = 0f
    private var bobPhase: Float = 0f

    fun spawn(wx: Float, wy: Float, gold: Int, dropItemId: String?, qty: Int, zone: WorldZoneId = WorldZoneId.OVERWORLD) {
        active = true
        zoneId = zone
        x = wx
        y = wy
        goldAmount = gold
        itemId = dropItemId
        itemQuantity = qty
        lifeTimer = 45f
        bobPhase = 0f
    }

    fun update(dt: Float) {
        if (!active) return
        lifeTimer -= dt
        bobPhase += dt * 4.5f
        if (lifeTimer <= 0f) {
            active = false
        }
    }

    fun pushToDepthQueue(renderer3D: Renderer3D, activeZone: WorldZoneId, camX: Float, camY: Float) {
        if (!active || zoneId != activeZone) return
        val bobY = sin(bobPhase.toDouble()).toFloat() * 1.5f
        val sx = (x - camX - 6f).toInt()
        val sy = (y + bobY - camY - 6f).toInt()
        renderer3D.pushSprite(
            sortY = y + 2f,
            spriteId = SpriteAtlas.LOOT_POUCH,
            screenX = sx,
            screenY = sy,
            width = 12,
            height = 12,
            hasShadow = true
        )
    }
}

class LootPool {
    val drops: Array<LootDrop> = Array(GameConfig.MAX_LOOT_DROPS) { LootDrop() }

    fun spawnDrop(wx: Float, wy: Float, gold: Int, itemId: String?, qty: Int, zone: WorldZoneId = WorldZoneId.OVERWORLD) {
        for (i in drops.indices) {
            if (!drops[i].active) {
                drops[i].spawn(wx, wy, gold, itemId, qty, zone)
                return
            }
        }
        drops[0].spawn(wx, wy, gold, itemId, qty, zone)
    }

    fun clearAll() {
        for (d in drops) d.active = false
    }
}
