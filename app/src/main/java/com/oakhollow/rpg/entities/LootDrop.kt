package com.oakhollow.rpg.entities

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.graphics.SpriteAtlas

class LootDrop {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var goldAmount: Int = 0
    var itemId: String? = null
    var itemQuantity: Int = 0
    var lifeTimer: Float = 0f

    private val dstRect = Rect()

    fun spawn(wx: Float, wy: Float, gold: Int, dropItemId: String?, qty: Int) {
        active = true
        x = wx
        y = wy
        goldAmount = gold
        itemId = dropItemId
        itemQuantity = qty
        lifeTimer = 45f
    }

    fun update(dt: Float) {
        if (!active) return
        lifeTimer -= dt
        if (lifeTimer <= 0f) {
            active = false
        }
    }

    fun render(canvas: Canvas, atlas: SpriteAtlas, camX: Float, camY: Float, paint: Paint) {
        if (!active) return
        val sx = (x - camX - 6f).toInt()
        val sy = (y - camY - 6f).toInt()
        dstRect.set(sx, sy, sx + 12, sy + 12)
        canvas.drawBitmap(atlas.bitmap, atlas.getSourceRect(SpriteAtlas.LOOT_POUCH), dstRect, paint)
    }
}

class LootPool {
    val drops: Array<LootDrop> = Array(GameConfig.MAX_LOOT_DROPS) { LootDrop() }

    fun spawnDrop(wx: Float, wy: Float, gold: Int, itemId: String?, qty: Int) {
        for (i in drops.indices) {
            if (!drops[i].active) {
                drops[i].spawn(wx, wy, gold, itemId, qty)
                return
            }
        }
        // Overwrite oldest slot if full
        drops[0].spawn(wx, wy, gold, itemId, qty)
    }

    fun clearAll() {
        for (d in drops) d.active = false
    }
}
