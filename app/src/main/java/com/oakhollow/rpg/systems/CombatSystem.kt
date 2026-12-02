package com.oakhollow.rpg.systems

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.entities.Enemy
import com.oakhollow.rpg.entities.EnemyPool
import com.oakhollow.rpg.entities.EnemyState
import com.oakhollow.rpg.entities.EnemyType
import com.oakhollow.rpg.entities.LootPool
import com.oakhollow.rpg.entities.Player
import com.oakhollow.rpg.graphics.Renderer3D
import com.oakhollow.rpg.graphics.SpriteAtlas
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
 * Handles Melee, Ranged Bow/Crossbow projectiles, Magic Staff strikes,
 * Crit/Hunting loot bonuses, Skill XP, and Boss victory rewards.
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
                ft.timer = 0.78f
                return
            }
        }
    }

    fun performPlayerAttack(
        player: Player,
        activeZone: com.oakhollow.rpg.world.WorldZoneId,
        inventory: InventoryManager,
        enemyPool: EnemyPool,
        lootPool: LootPool,
        questManager: QuestManager,
        skills: SkillManager,
        magicSystem: MagicSystem,
        audioManager: AudioManager,
        renderer3D: Renderer3D,
        onBossDefeated: ((EnemyType) -> Unit)? = null
    ) {
        val weaponDef = inventory.equippedWeaponId?.let { ItemManager.get(it) }
        val style = weaponDef?.weaponStyle ?: WeaponStyle.SWORD
        if (!player.triggerAttack(style)) return

        val dirX = when (player.facing) { 2 -> 1f; 3 -> -1f; else -> 0f }
        val dirY = when (player.facing) { 0 -> 1f; 1 -> -1f; else -> 0f }

        // Ranged Bow / Crossbow projectile path
        if (style == WeaponStyle.BOW) {
            val hasFireArrow = inventory.countItem(ItemManager.ID_FIRE_ARROWS) > 0
            val hasWoodArrow = inventory.countItem(ItemManager.ID_WOOD_ARROWS) > 0
            val damage = when {
                hasFireArrow -> {
                    inventory.consumeItemById(ItemManager.ID_FIRE_ARROWS, 1)
                    player.totalAttack + 4
                }
                hasWoodArrow -> {
                    inventory.consumeItemById(ItemManager.ID_WOOD_ARROWS, 1)
                    player.totalAttack
                }
                else -> (player.totalAttack / 2).coerceAtLeast(3) // improvises twig shot if out of quiver
            }
            val spr = if (hasFireArrow) SpriteAtlas.PROJ_FIREBALL else SpriteAtlas.PROJ_ARROW
            val pCol = if (hasFireArrow) Color.rgb(246, 134, 58) else Color.rgb(226, 208, 156)
            magicSystem.spawnProjectile(true, player.x, player.y, dirX, dirY, 195f, damage, spr, pCol, life = 0.95f)
            audioManager.playSfx(AudioManager.SFX_ATTACK)
            skills.gainSkillXp(SkillType.ARCHERY, 8)
            player.syncSkills(skills)
            return
        }

        // Magic Staff path
        if (style == WeaponStyle.MAGIC_FIRE || style == WeaponStyle.MAGIC_ICE || style == WeaponStyle.MAGIC_HEAL) {
            val manaCost = weaponDef?.manaCost ?: 6
            if (player.mana >= manaCost) {
                player.mana -= manaCost
                audioManager.playSfx(AudioManager.SFX_ATTACK)
                skills.gainSkillXp(SkillType.MAGIC, 10)
                player.syncSkills(skills)
                when (style) {
                    WeaponStyle.MAGIC_FIRE -> {
                        magicSystem.spawnProjectile(true, player.x, player.y, dirX, dirY, 170f, player.totalAttack + skills.magicPowerBonus(), SpriteAtlas.PROJ_FIREBALL, Color.rgb(246, 118, 48))
                        return
                    }
                    WeaponStyle.MAGIC_ICE -> {
                        magicSystem.spawnProjectile(true, player.x, player.y, dirX, dirY, 175f, player.totalAttack + skills.magicPowerBonus(), SpriteAtlas.PROJ_ICEBOLT, Color.rgb(98, 212, 248), slowEffect = true)
                        return
                    }
                    WeaponStyle.MAGIC_HEAL -> {
                        val healed = player.heal((weaponDef?.healAmount ?: 20) + skills.magicPowerBonus())
                        spawnFloatingText(player.x, player.y - 16f, "+$healed HP", Color.rgb(98, 238, 158))
                    }
                    else -> Unit
                }
            }
        }

        // Melee Swing / Thrust
        audioManager.playSfx(AudioManager.SFX_ATTACK)
        val reach = weaponDef?.attackRange ?: 26f
        val offset = reach * 0.5f
        val hitX = player.x + dirX * offset
        val hitY = player.y + dirY * offset

        var hitAny = false
        for (enemy in enemyPool.enemies) {
            if (!enemy.active || enemy.state == EnemyState.DEAD || enemy.zoneId != activeZone) continue

            val dist = hypot(enemy.x - hitX, enemy.y - hitY)
            if (dist <= reach) {
                val pDist = hypot(enemy.x - player.x, enemy.y - player.y).coerceAtLeast(0.1f)
                val kx = (enemy.x - player.x) / pDist
                val ky = (enemy.y - player.y) / pDist
                val dmg = enemy.applyDamage(player.totalAttack, kx, ky)
                if (dmg > 0) {
                    hitAny = true
                    spawnFloatingText(enemy.x, enemy.y - 12f, "-$dmg", Color.rgb(245, 224, 130))
                    for (s in 0 until 3) {
                        renderer3D.spawnParticle(
                            wx = enemy.x,
                            wy = enemy.y,
                            vz = 14f + s * 5f,
                            vx = kx * (24f + s * 8f) + (s - 1) * 14f,
                            vy = ky * (24f + s * 8f),
                            life = 0.28f,
                            color = Color.rgb(252, 228, 128),
                            size = 2f
                        )
                    }
                    if (enemy.state == EnemyState.DEAD) {
                        handleEnemyKillRewards(enemy, player, lootPool, questManager, skills, audioManager, onBossDefeated)
                    }
                }
            }
        }

        if (hitAny) {
            audioManager.playSfx(AudioManager.SFX_HIT)
            skills.gainSkillXp(SkillType.SWORDSMANSHIP, 8)
            player.syncSkills(skills)
        }
    }

    fun handleEnemyKillRewards(
        enemy: Enemy,
        player: Player,
        lootPool: LootPool,
        questManager: QuestManager,
        skills: SkillManager,
        audioManager: AudioManager,
        onBossDefeated: ((EnemyType) -> Unit)? = null
    ) {
        val leveled = player.gainXp(enemy.type.xpReward)
        skills.gainSkillXp(SkillType.HUNTING, if (enemy.isBoss) 35 else 8)
        player.syncSkills(skills)

        spawnFloatingText(enemy.x, enemy.y - 20f, "+${enemy.type.xpReward} XP", Color.rgb(142, 214, 152))
        if (leveled) {
            skills.skillPoints++
            spawnFloatingText(player.x, player.y - 22f, "LEVEL ${player.level}!", Color.rgb(255, 220, 102))
            audioManager.playSfx(AudioManager.SFX_LEVEL_UP)
        }

        val gold = Random.nextInt(enemy.type.goldMin, enemy.type.goldMax + 1)
        val roll = Random.nextInt(100)
        val dropItemId = when (enemy.type) {
            EnemyType.SLIME -> if (roll < 30) ItemManager.ID_HEALING_POTION else if (roll < 75) ItemManager.ID_SLIME_GEL else null
            EnemyType.SPIDER -> if (roll < 32) ItemManager.ID_MANA_TONIC else if (roll < 70) ItemManager.ID_SWAMP_MUSHROOM else null
            EnemyType.WOLF -> if (roll < 28) ItemManager.ID_ROASTED_VENISON else if (roll < 76) ItemManager.ID_WOLF_PELT else null
            EnemyType.BEAR -> if (roll < 45) ItemManager.ID_LEATHER_HIDE else ItemManager.ID_ROASTED_VENISON
            EnemyType.GOBLIN -> if (roll < 35) ItemManager.ID_HEALING_POTION else if (roll < 65) ItemManager.ID_WOOD_ARROWS else null
            EnemyType.SKELETON -> if (roll < 32) ItemManager.ID_GREATER_ELIXIR else if (roll < 74) ItemManager.ID_ANCIENT_RELIC else null
            EnemyType.BANDIT -> if (roll < 38) ItemManager.ID_HEALING_POTION else if (roll < 58) ItemManager.ID_BANDIT_CLEAVER else ItemManager.ID_ROASTED_VENISON
            EnemyType.ORC -> if (roll < 45) ItemManager.ID_IRON_ORE else ItemManager.ID_BATTLE_AXE
            EnemyType.WITCH -> if (roll < 45) ItemManager.ID_MANA_TONIC else ItemManager.ID_RARE_CRYSTAL
            EnemyType.DARK_KNIGHT -> if (roll < 35) ItemManager.ID_ROYAL_OR_ELIXIR() else ItemManager.ID_STEEL_SHIELD
            EnemyType.BOSS_GUARDIAN -> ItemManager.ID_GUARDIAN_HEARTSTONE
            EnemyType.BOSS_TROLL -> ItemManager.ID_WAR_HAMMER
        }
        lootPool.spawnDrop(enemy.x, enemy.y, gold, dropItemId, 1, enemy.zoneId)
        questManager.onEnemyKilled(enemy.type.name)

        if (enemy.isBoss) {
            audioManager.playSfx(AudioManager.SFX_QUEST)
            onBossDefeated?.invoke(enemy.type)
        }
    }

    private fun ItemManager.ID_ROYAL_OR_ELIXIR(): String = ItemManager.ID_GREATER_ELIXIR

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
