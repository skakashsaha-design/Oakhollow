package com.oakhollow.rpg.entities

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.graphics.SpriteAtlas
import com.oakhollow.rpg.world.WorldManager
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class EnemyState {
    IDLE,
    PATROL,
    CHASE,
    WINDUP,
    ATTACK,
    RETURN,
    DEAD
}

enum class EnemyType(
    val displayName: String,
    val maxHp: Int,
    val attackDamage: Int,
    val defense: Int,
    val speed: Float,
    val detectRange: Float,
    val attackRange: Float,
    val windupDuration: Float,
    val attackCooldownDuration: Float,
    val xpReward: Int,
    val goldMin: Int,
    val goldMax: Int
) {
    SLIME(
        displayName = "Forest Slime",
        maxHp = 26,
        attackDamage = 7,
        defense = 1,
        speed = 28f,
        detectRange = 88f,
        attackRange = 16f,
        windupDuration = 0.28f,
        attackCooldownDuration = 0.95f,
        xpReward = 22,
        goldMin = 4,
        goldMax = 9
    ),
    WOLF(
        displayName = "Timber Wolf",
        maxHp = 38,
        attackDamage = 11,
        defense = 2,
        speed = 42f,
        detectRange = 108f,
        attackRange = 18f,
        windupDuration = 0.22f,
        attackCooldownDuration = 0.85f,
        xpReward = 35,
        goldMin = 7,
        goldMax = 14
    )
}

/**
 * Pooled enemy entity with lightweight finite-state AI:
 * IDLE -> PATROL -> CHASE -> WINDUP (telegraph) -> ATTACK -> RETURN -> DEAD.
 * Supports obstacle wall-slide steering and nocturnal aggression scaling via TimeManager brightness.
 */
class Enemy {
    var active: Boolean = false
    var type: EnemyType = EnemyType.SLIME
    var state: EnemyState = EnemyState.IDLE

    var homeX: Float = 0f
    var homeY: Float = 0f
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f

    var hp: Int = 0
    var stateTimer: Float = 0f
    var windupTimer: Float = 0f
    var attackCooldown: Float = 0f
    var hitFlashTimer: Float = 0f
    var respawnTimer: Float = 0f
    var animTimer: Float = 0f
    var patrolDirX: Float = 0f
    var patrolDirY: Float = 0f
    var steerSign: Float = 1f

    private val dstRect = Rect()
    private val hpBgPaint = Paint().apply { color = Color.rgb(34, 24, 24) }
    private val hpFillPaint = Paint().apply { color = Color.rgb(198, 66, 58) }
    private val telegraphPaint = Paint().apply {
        color = Color.argb(190, 242, 186, 72)
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
    }

    fun spawn(enemyType: EnemyType, spawnX: Float, spawnY: Float) {
        active = true
        type = enemyType
        state = EnemyState.IDLE
        homeX = spawnX
        homeY = spawnY
        x = spawnX
        y = spawnY
        vx = 0f
        vy = 0f
        hp = enemyType.maxHp
        stateTimer = 1.0f
        windupTimer = 0f
        attackCooldown = 0.4f
        hitFlashTimer = 0f
        respawnTimer = 0f
        animTimer = 0f
        steerSign = if (((spawnX + spawnY).toInt() and 1) == 0) 1f else -1f
    }

    fun applyDamage(rawAttack: Int, knockDx: Float, knockDy: Float): Int {
        if (!active || state == EnemyState.DEAD) return 0
        val dmg = (rawAttack - type.defense / 2).coerceAtLeast(1)
        hp = (hp - dmg).coerceAtLeast(0)
        hitFlashTimer = 0.18f
        vx = knockDx * 95f
        vy = knockDy * 95f
        if (hp <= 0) {
            state = EnemyState.DEAD
            respawnTimer = if (type == EnemyType.WOLF) 24f else 18f
        } else {
            // Interrupt windup slightly on heavy knockback, then pursue
            if (state == EnemyState.IDLE || state == EnemyState.PATROL || state == EnemyState.RETURN) {
                state = EnemyState.CHASE
            }
        }
        return dmg
    }

    fun update(
        dt: Float,
        player: Player,
        world: WorldManager,
        globalBrightness: Float
    ): Int {
        if (!active) return 0

        if (state == EnemyState.DEAD) {
            respawnTimer -= dt
            if (respawnTimer <= 0f) {
                spawn(type, homeX, homeY)
            }
            return 0
        }

        if (hitFlashTimer > 0f) hitFlashTimer = (hitFlashTimer - dt).coerceAtLeast(0f)
        if (attackCooldown > 0f) attackCooldown = (attackCooldown - dt).coerceAtLeast(0f)

        // Decay knockback velocity cleanly
        if (vx != 0f || vy != 0f) {
            val nextX = x + vx * dt
            val nextY = y + vy * dt
            if (!world.checkRectCollision(nextX, y, 5f, 5f)) x = nextX
            if (!world.checkRectCollision(x, nextY, 5f, 5f)) y = nextY
            vx *= 0.78f
            vy *= 0.78f
            if (hypot(vx, vy) < 4f) {
                vx = 0f
                vy = 0f
            }
        }

        val dxToPlayer = player.x - x
        val dyToPlayer = player.y - y
        val distToPlayer = hypot(dxToPlayer, dyToPlayer)
        val distFromHome = hypot(x - homeX, y - homeY)

        // Darker twilight/night expands enemy awareness and pursuit speed slightly
        val darknessFactor = ((1.0f - globalBrightness) / 0.64f).coerceIn(0f, 1f)
        val detectRange = type.detectRange * (1.0f + darknessFactor * 0.25f)
        val speedScale = 1.0f + darknessFactor * 0.14f

        var dealtPlayerDamage = 0

        when (state) {
            EnemyState.IDLE -> {
                stateTimer -= dt
                if (!player.isDead && distToPlayer <= detectRange) {
                    state = EnemyState.CHASE
                } else if (stateTimer <= 0f) {
                    val angle = ((x + y + animTimer * 100f).toInt() and 7) * 0.785398f
                    patrolDirX = cos(angle)
                    patrolDirY = sin(angle)
                    stateTimer = 1.6f + (1f - darknessFactor) * 0.5f
                    state = EnemyState.PATROL
                }
            }

            EnemyState.PATROL -> {
                stateTimer -= dt
                val step = type.speed * 0.55f * dt
                val moved = moveWithSteering(patrolDirX * step, patrolDirY * step, world)
                if (!moved) {
                    // Bounce off tree/rock instead of grinding against collision
                    patrolDirX = -patrolDirX
                    patrolDirY = -patrolDirY
                }
                animTimer += dt * 4f
                if (!player.isDead && distToPlayer <= detectRange) {
                    state = EnemyState.CHASE
                } else if (stateTimer <= 0f || distFromHome > 68f) {
                    stateTimer = 1.0f + (1f - darknessFactor) * 0.6f
                    state = EnemyState.IDLE
                }
            }

            EnemyState.CHASE -> {
                if (player.isDead || distFromHome > 175f || distToPlayer > detectRange * 1.5f) {
                    state = EnemyState.RETURN
                } else if (distToPlayer <= type.attackRange && attackCooldown <= 0f) {
                    state = EnemyState.WINDUP
                    windupTimer = type.windupDuration
                } else if (distToPlayer > type.attackRange * 0.85f && distToPlayer > 0.01f) {
                    val nx = dxToPlayer / distToPlayer
                    val ny = dyToPlayer / distToPlayer
                    val step = type.speed * speedScale * dt
                    moveWithSteering(nx * step, ny * step, world)
                    animTimer += dt * 7f
                }
            }

            EnemyState.WINDUP -> {
                windupTimer -= dt
                if (player.isDead || distToPlayer > type.attackRange * 1.65f) {
                    state = EnemyState.CHASE
                } else if (windupTimer <= 0f) {
                    state = EnemyState.ATTACK
                }
            }

            EnemyState.ATTACK -> {
                if (!player.isDead && distToPlayer <= type.attackRange * 1.45f) {
                    dealtPlayerDamage = player.takeDamage(type.attackDamage)
                    hitFlashTimer = 0.08f
                }
                attackCooldown = type.attackCooldownDuration
                state = EnemyState.CHASE
            }

            EnemyState.RETURN -> {
                val hx = homeX - x
                val hy = homeY - y
                val hd = hypot(hx, hy)
                if (!player.isDead && distToPlayer <= detectRange * 0.7f && distFromHome < 120f) {
                    state = EnemyState.CHASE
                } else if (hd < 6f) {
                    hp = type.maxHp
                    state = EnemyState.IDLE
                    stateTimer = 1.0f
                } else {
                    val step = type.speed * dt
                    moveWithSteering((hx / hd) * step, (hy / hd) * step, world)
                    animTimer += dt * 5f
                }
            }

            EnemyState.DEAD -> Unit
        }

        return dealtPlayerDamage
    }

    /**
     * Lightweight axis-separated + perpendicular obstacle slide so enemies smoothly steer
     * around forest trees and boulders without A* pathfinding overhead.
     */
    private fun moveWithSteering(dx: Float, dy: Float, world: WorldManager): Boolean {
        var moved = false
        val canX = !world.checkRectCollision(x + dx, y, 5f, 5f)
        val canY = !world.checkRectCollision(x, y + dy, 5f, 5f)

        if (canX) {
            x += dx
            moved = true
        }
        if (canY) {
            y += dy
            moved = true
        }

        // If primary direction is blocked along one axis, nudge orthogonally around obstacle
        if (!canX && kotlin.math.abs(dx) > 0.01f) {
            val sideStep = kotlin.math.abs(dx) * 0.75f * steerSign
            if (!world.checkRectCollision(x, y + sideStep, 5f, 5f)) {
                y += sideStep
                moved = true
            } else {
                steerSign = -steerSign
            }
        } else if (!canY && kotlin.math.abs(dy) > 0.01f) {
            val sideStep = kotlin.math.abs(dy) * 0.75f * steerSign
            if (!world.checkRectCollision(x + sideStep, y, 5f, 5f)) {
                x += sideStep
                moved = true
            } else {
                steerSign = -steerSign
            }
        }

        return moved
    }

    fun render(canvas: Canvas, atlas: SpriteAtlas, camX: Float, camY: Float, paint: Paint) {
        if (!active || state == EnemyState.DEAD) return

        val spriteId = when (type) {
            EnemyType.SLIME -> when {
                hitFlashTimer > 0f -> SpriteAtlas.ENEMY_SLIME_HIT
                (animTimer.toInt() % 2) == 1 -> SpriteAtlas.ENEMY_SLIME_1
                else -> SpriteAtlas.ENEMY_SLIME_0
            }
            EnemyType.WOLF -> when {
                hitFlashTimer > 0f -> SpriteAtlas.ENEMY_WOLF_HIT
                (animTimer.toInt() % 2) == 1 -> SpriteAtlas.ENEMY_WOLF_1
                else -> SpriteAtlas.ENEMY_WOLF_0
            }
        }

        val sx = (x - camX - 8f).toInt()
        val sy = (y - camY - 10f).toInt()
        dstRect.set(sx, sy, sx + 16, sy + 16)
        canvas.drawBitmap(atlas.bitmap, atlas.getSourceRect(spriteId), dstRect, paint)

        // Attack telegraph ring during WINDUP
        if (state == EnemyState.WINDUP) {
            canvas.drawCircle(x - camX, y - camY, 9f, telegraphPaint)
        }

        // Compact HP bar above damaged enemy
        if (hp < type.maxHp) {
            val barW = 14f
            val barX = x - camX - barW * 0.5f
            val barY = sy - 3f
            canvas.drawRect(barX, barY, barX + barW, barY + 2f, hpBgPaint)
            val fill = (hp.toFloat() / type.maxHp.toFloat()).coerceIn(0f, 1f)
            canvas.drawRect(barX, barY, barX + barW * fill, barY + 2f, hpFillPaint)
        }
    }
}

/**
 * Fixed-capacity Object Pool for enemies so 1 GB RAM phones incur zero GC churn.
 */
class EnemyPool {
    val enemies: Array<Enemy> = Array(GameConfig.MAX_ACTIVE_ENEMIES) { Enemy() }

    fun spawnMilestoneSlimes() {
        for (e in enemies) e.active = false

        val slimeSpawns = arrayOf(
            20f * GameConfig.TILE_SIZE to 15f * GameConfig.TILE_SIZE,
            27f * GameConfig.TILE_SIZE to 15f * GameConfig.TILE_SIZE,
            17f * GameConfig.TILE_SIZE to 11f * GameConfig.TILE_SIZE,
            25f * GameConfig.TILE_SIZE to 9f * GameConfig.TILE_SIZE,
            32f * GameConfig.TILE_SIZE to 11f * GameConfig.TILE_SIZE,
            13f * GameConfig.TILE_SIZE to 8f * GameConfig.TILE_SIZE,
            36f * GameConfig.TILE_SIZE to 9f * GameConfig.TILE_SIZE
        )
        var idx = 0
        for (spawn in slimeSpawns) {
            if (idx < enemies.size) {
                enemies[idx++].spawn(EnemyType.SLIME, spawn.first, spawn.second)
            }
        }

        // Two Timber Wolves prowling deeper northwest & northeast Whispering Woods
        if (idx < enemies.size) {
            enemies[idx++].spawn(EnemyType.WOLF, 10f * GameConfig.TILE_SIZE, 5f * GameConfig.TILE_SIZE)
        }
        if (idx < enemies.size) {
            enemies[idx].spawn(EnemyType.WOLF, 39f * GameConfig.TILE_SIZE, 5f * GameConfig.TILE_SIZE)
        }
    }

    /**
     * Lightweight O(N^2) separation pass (N <= 10) so active enemies do not stack on one pixel.
     */
    fun applySeparation(world: WorldManager) {
        val minDist = 11f
        val minDistSq = minDist * minDist
        for (i in 0 until enemies.size) {
            val a = enemies[i]
            if (!a.active || a.state == EnemyState.DEAD) continue
            for (j in i + 1 until enemies.size) {
                val b = enemies[j]
                if (!b.active || b.state == EnemyState.DEAD) continue
                val dx = b.x - a.x
                val dy = b.y - a.y
                val dSq = dx * dx + dy * dy
                if (dSq in 0.001f..minDistSq) {
                    val d = hypot(dx, dy)
                    val push = (minDist - d) * 0.5f
                    val nx = (dx / d) * push
                    val ny = (dy / d) * push
                    if (!world.checkRectCollision(a.x - nx, a.y - ny, 5f, 5f)) {
                        a.x -= nx
                        a.y -= ny
                    }
                    if (!world.checkRectCollision(b.x + nx, b.y + ny, 5f, 5f)) {
                        b.x += nx
                        b.y += ny
                    }
                }
            }
        }
    }
}
