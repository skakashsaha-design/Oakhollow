package com.oakhollow.rpg.systems

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.entities.Enemy
import com.oakhollow.rpg.entities.EnemyPool
import com.oakhollow.rpg.entities.EnemyState
import com.oakhollow.rpg.entities.LootPool
import com.oakhollow.rpg.entities.Player
import kotlin.math.hypot
import kotlin.random.Random

class FloatingText {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var text: String = ""
    var color: Int = Color.WHITE
    var timer: Float = 0f
}

/**
 * Handles lightweight real-time melee combat, knockback, pooled floating combat text,
 * XP/gold rewards, loot drops, and quest kill notifications.
 */
class CombatSystem {

    private val floatingTexts = Array(GameConfig.MAX_FLOATING_TEXTS) { FloatingText() }
    private val textPaint = Paint().apply {
        textSize = 9f
        textAlign = Paint.Align.CENTER
        isAntiAlias = false
    }

    fun spawnFloatingText(wx: Float, wy: Float, msg: String, color: Int) {
        for (i in floatingTexts.indices) {
            val ft = floatingTexts[i]
            if (!ft.active) {
                ft.active = true
                ft.x = wx
                ft.y = wy
                ft.text = msg
                ft.color = color
                ft.timer = 0.75f
                return
            }
        }
    }

    fun performPlayerAttack(
        player: Player,
        enemyPool: EnemyPool,
        lootPool: LootPool,
        questManager: QuestManager,
        audioManager: AudioManager
    ) {
        if (!player.triggerAttack()) return
        audioManager.playSfx(AudioManager.SFX_ATTACK)

        val reach = 24f
        var hitX = player.x
        var hitY = player.y
        when (player.facing) {
            0 -> hitY += 12f
            1 -> hitY -= 12f
            2 -> hitX += 12f
            else -> hitX -= 12f
        }

        var hitAny = false
        for (enemy in enemyPool.enemies) {
            if (!enemy.active || enemy.state == EnemyState.DEAD) continue

            val dx = enemy.x - hitX
            val dy = enemy.y - hitY
            val dist = hypot(dx, dy)
            if (dist <= reach) {
                val kx = if (dist > 0.1f) (enemy.x - player.x) / hypot(enemy.x - player.x, enemy.y - player.y) else 0f
                val ky = if (dist > 0.1f) (enemy.y - player.y) / hypot(enemy.x - player.x, enemy.y - player.y) else 0f
                val dmg = enemy.applyDamage(player.totalAttack, kx, ky)
                if (dmg > 0) {
                    hitAny = true
                    spawnFloatingText(enemy.x, enemy.y - 12f, "-$dmg", Color.rgb(245, 224, 130))
                    if (enemy.state == EnemyState.DEAD) {
                        onEnemyDefeated(enemy, player, lootPool, questManager, audioManager)
                    }
                }
            }
        }

        if (hitAny) {
            audioManager.playSfx(AudioManager.SFX_HIT)
        }
    }

    private fun onEnemyDefeated(
        enemy: Enemy,
        player: Player,
        lootPool: LootPool,
        questManager: QuestManager,
        audioManager: AudioManager
    ) {
        val leveled = player.gainXp(enemy.type.xpReward)
        spawnFloatingText(enemy.x, enemy.y - 20f, "+${enemy.type.xpReward} XP", Color.rgb(142, 214, 152))
        if (leveled) {
            spawnFloatingText(player.x, player.y - 20f, "LEVEL ${player.level}!", Color.rgb(255, 220, 102))
            audioManager.playSfx(AudioManager.SFX_LEVEL_UP)
        }

        val gold = Random.nextInt(enemy.type.goldMin, enemy.type.goldMax + 1)
        val roll = Random.nextInt(100)
        val dropItemId = when {
            roll < 28 -> ItemManager.ID_HEALING_POTION
            roll < 72 -> ItemManager.ID_SLIME_GEL
            else -> null
        }
        lootPool.spawnDrop(enemy.x, enemy.y, gold, dropItemId, 1)

        questManager.onEnemyKilled(enemy.type.name)
    }

    fun updateFloatingTexts(dt: Float) {
        for (ft in floatingTexts) {
            if (!ft.active) continue
            ft.y -= 14f * dt
            ft.timer -= dt
            if (ft.timer <= 0f) {
                ft.active = false
            }
        }
    }

    fun renderFloatingTexts(canvas: Canvas, camX: Float, camY: Float, enabled: Boolean = true) {
        if (!enabled) return
        for (ft in floatingTexts) {
            if (!ft.active) continue
            textPaint.color = ft.color
            canvas.drawText(ft.text, ft.x - camX, ft.y - camY, textPaint)
        }
    }
}
