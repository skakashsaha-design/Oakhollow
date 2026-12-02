package com.oakhollow.rpg.systems

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.entities.EnemyPool
import com.oakhollow.rpg.entities.EnemyState
import com.oakhollow.rpg.entities.LootPool
import com.oakhollow.rpg.entities.Player
import com.oakhollow.rpg.graphics.Renderer3D
import com.oakhollow.rpg.graphics.SpriteAtlas
import kotlin.math.hypot

enum class SpellId(
    val displayName: String,
    val manaCost: Int,
    val cooldown: Float,
    val basePower: Int,
    val colorInt: Int
) {
    FIREBALL("Fireball", 10, 1.4f, 18, Color.rgb(246, 118, 48)),
    FROST_BOLT("Ice Bolt", 8, 1.2f, 15, Color.rgb(98, 212, 248)),
    LIGHTNING_STRIKE("Lightning", 14, 2.2f, 24, Color.rgb(248, 232, 98)),
    HEALING_LIGHT("Heal Light", 12, 3.0f, 34, Color.rgb(92, 234, 152)),
    EARTH_BARRIER("Earth Shield", 12, 4.5f, 12, Color.rgb(186, 146, 86))
}

class Projectile {
    var active: Boolean = false
    var fromPlayer: Boolean = true
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var damage: Int = 10
    var life: Float = 0f
    var spriteId: Int = SpriteAtlas.PROJ_FIREBALL
    var particleColor: Int = Color.rgb(246, 124, 52)
    var slowEffect: Boolean = false
}

/**
 * Pooled Projectiles + 5 Magic Spells (Fireball, Ice Bolt, Lightning, Healing Light, Earth Barrier)
 * supporting both Spell casting and Bow/Crossbow arrow shots with zero heap allocations.
 */
class MagicSystem {

    val projectiles = Array(GameConfig.MAX_PROJECTILES) { Projectile() }
    val cooldowns = FloatArray(SpellId.values().size)
    var activeSpellIndex: Int = 0
        private set

    private val shieldPaint = Paint().apply {
        color = Color.argb(145, 198, 162, 86)
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    val activeSpell: SpellId
        get() = SpellId.values()[activeSpellIndex]

    fun cycleSpell(): SpellId {
        activeSpellIndex = (activeSpellIndex + 1) % SpellId.values().size
        return activeSpell
    }

    fun selectSpell(index: Int) {
        if (index in SpellId.values().indices) {
            activeSpellIndex = index
        }
    }

    fun spawnProjectile(
        fromPlayer: Boolean,
        x: Float,
        y: Float,
        dirX: Float,
        dirY: Float,
        speed: Float,
        damage: Int,
        spriteId: Int,
        particleColor: Int,
        life: Float = 1.1f,
        slowEffect: Boolean = false
    ) {
        for (p in projectiles) {
            if (!p.active) {
                p.active = true
                p.fromPlayer = fromPlayer
                p.x = x
                p.y = y
                p.vx = dirX * speed
                p.vy = dirY * speed
                p.damage = damage
                p.spriteId = spriteId
                p.particleColor = particleColor
                p.life = life
                p.slowEffect = slowEffect
                return
            }
        }
    }

    fun castActiveSpell(
        player: Player,
        skills: SkillManager,
        audioManager: AudioManager,
        renderer3D: Renderer3D,
        combatSystem: CombatSystem
    ): String? {
        val spell = activeSpell
        val cdLeft = cooldowns[spell.ordinal]
        if (cdLeft > 0f) {
            return "${spell.displayName} ready in ${cdLeft.toInt() + 1}s"
        }
        if (player.mana < spell.manaCost) {
            return "Need ${spell.manaCost} Mana for ${spell.displayName}."
        }

        player.mana -= spell.manaCost
        cooldowns[spell.ordinal] = spell.cooldown
        audioManager.playSfx(AudioManager.SFX_ATTACK)
        skills.gainSkillXp(SkillType.MAGIC, 14)

        val power = spell.basePower + skills.magicPowerBonus() + player.level
        val dirX = when (player.facing) { 2 -> 1f; 3 -> -1f; else -> 0f }
        val dirY = when (player.facing) { 0 -> 1f; 1 -> -1f; else -> 0f }

        when (spell) {
            SpellId.FIREBALL -> {
                spawnProjectile(true, player.x, player.y, dirX, dirY, 165f, power, SpriteAtlas.PROJ_FIREBALL, spell.colorInt)
            }
            SpellId.FROST_BOLT -> {
                spawnProjectile(true, player.x, player.y, dirX, dirY, 175f, power, SpriteAtlas.PROJ_ICEBOLT, spell.colorInt, slowEffect = true)
            }
            SpellId.LIGHTNING_STRIKE -> {
                spawnProjectile(true, player.x, player.y, dirX, dirY, 225f, power + 4, SpriteAtlas.PROJ_LIGHTNING, spell.colorInt, life = 0.75f)
            }
            SpellId.HEALING_LIGHT -> {
                val healed = player.heal(power)
                combatSystem.spawnFloatingText(player.x, player.y - 16f, "+$healed HP", spell.colorInt)
                for (i in 0 until 6) {
                    renderer3D.spawnParticle(player.x + (i - 3) * 3f, player.y, 12f, 0f, -14f, 0.55f, spell.colorInt, 2.2f)
                }
            }
            SpellId.EARTH_BARRIER -> {
                player.shieldTimer = 8.0f
                combatSystem.spawnFloatingText(player.x, player.y - 16f, "SHIELD +DEF", spell.colorInt)
            }
        }
        return null
    }

    fun update(
        dt: Float,
        activeZone: com.oakhollow.rpg.world.WorldZoneId,
        player: Player,
        enemyPool: EnemyPool,
        lootPool: LootPool,
        questManager: QuestManager,
        skills: SkillManager,
        audioManager: AudioManager,
        renderer3D: Renderer3D,
        combatSystem: CombatSystem,
        onBossDefeated: ((com.oakhollow.rpg.entities.EnemyType) -> Unit)? = null,
        worldSolidCheck: (Float, Float) -> Boolean
    ) {
        for (i in cooldowns.indices) {
            if (cooldowns[i] > 0f) {
                cooldowns[i] = (cooldowns[i] - dt).coerceAtLeast(0f)
            }
        }

        for (p in projectiles) {
            if (!p.active) continue
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.life -= dt

            if (p.life <= 0f || worldSolidCheck(p.x, p.y)) {
                p.active = false
                continue
            }

            if (p.fromPlayer) {
                for (enemy in enemyPool.enemies) {
                    if (!enemy.active || enemy.state == EnemyState.DEAD || enemy.zoneId != activeZone) continue
                    val dist = hypot(enemy.x - p.x, enemy.y - p.y)
                    if (dist <= 13f) {
                        val mag = hypot(p.vx, p.vy).coerceAtLeast(1f)
                        val dmg = enemy.applyDamage(p.damage, p.vx / mag, p.vy / mag)
                        if (p.slowEffect) {
                            enemy.slowTimer = 2.6f
                        }
                        if (dmg > 0) {
                            audioManager.playSfx(AudioManager.SFX_HIT)
                            combatSystem.spawnFloatingText(enemy.x, enemy.y - 12f, "-$dmg", p.particleColor)
                            for (s in 0 until 4) {
                                renderer3D.spawnParticle(enemy.x, enemy.y, 14f, (s - 1.5f) * 18f, -12f, 0.3f, p.particleColor, 2f)
                            }
                            if (enemy.state == EnemyState.DEAD) {
                                combatSystem.handleEnemyKillRewards(enemy, player, lootPool, questManager, skills, audioManager, onBossDefeated)
                            }
                        }
                        p.active = false
                        break
                    }
                }
            } else {
                val dist = hypot(player.x - p.x, player.y - p.y)
                if (dist <= 10f && !player.isDead) {
                    val dmg = player.takeDamage(p.damage)
                    if (dmg > 0) {
                        audioManager.playSfx(AudioManager.SFX_HIT)
                        combatSystem.spawnFloatingText(player.x, player.y - 14f, "-$dmg", Color.rgb(235, 92, 88))
                    }
                    p.active = false
                }
            }
        }
    }

    fun pushToDepthQueue(renderer3D: Renderer3D, camX: Float, camY: Float) {
        for (p in projectiles) {
            if (!p.active) continue
            renderer3D.pushSprite(
                sortY = p.y + 4f,
                spriteId = p.spriteId,
                screenX = (p.x - camX - 6f).toInt(),
                screenY = (p.y - camY - 9f).toInt(),
                width = 12,
                height = 12,
                hasShadow = true
            )
        }
    }

    fun renderPlayerShieldAura(canvas: Canvas, player: Player, camX: Float, camY: Float) {
        if (player.shieldTimer > 0f && !player.isDead) {
            canvas.drawCircle(player.x - camX, player.y - camY - 3f, 11f, shieldPaint)
        }
    }
}
