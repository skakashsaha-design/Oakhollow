package com.oakhollow.rpg.entities

import android.graphics.Color
import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.graphics.Renderer3D
import com.oakhollow.rpg.graphics.SpriteAtlas
import com.oakhollow.rpg.world.WorldManager
import kotlin.math.abs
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
        goldMax = 10
    ),
    WOLF(
        displayName = "Timber Wolf",
        maxHp = 40,
        attackDamage = 11,
        defense = 2,
        speed = 44f,
        detectRange = 108f,
        attackRange = 18f,
        windupDuration = 0.22f,
        attackCooldownDuration = 0.82f,
        xpReward = 35,
        goldMin = 8,
        goldMax = 16
    ),
    GOBLIN(
        displayName = "Goblin Raider",
        maxHp = 48,
        attackDamage = 13,
        defense = 3,
        speed = 40f,
        detectRange = 104f,
        attackRange = 18f,
        windupDuration = 0.24f,
        attackCooldownDuration = 0.85f,
        xpReward = 44,
        goldMin = 12,
        goldMax = 22
    ),
    SKELETON(
        displayName = "Ruin Skeleton",
        maxHp = 58,
        attackDamage = 15,
        defense = 4,
        speed = 36f,
        detectRange = 100f,
        attackRange = 19f,
        windupDuration = 0.28f,
        attackCooldownDuration = 0.90f,
        xpReward = 55,
        goldMin = 14,
        goldMax = 28
    ),
    BANDIT(
        displayName = "Ironjaw Bandit",
        maxHp = 68,
        attackDamage = 18,
        defense = 5,
        speed = 41f,
        detectRange = 112f,
        attackRange = 20f,
        windupDuration = 0.26f,
        attackCooldownDuration = 0.88f,
        xpReward = 68,
        goldMin = 18,
        goldMax = 35
    )
}

/**
 * Pooled enemy entity with proximity activation (1 GB RAM safe on big 128x96 map),
 * obstacle wall-slide steering, lunge attack animation, and nocturnal aggression.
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
    var lungeTimer: Float = 0f
    var hitFlashTimer: Float = 0f
    var respawnTimer: Float = 0f
    var animTimer: Float = 0f
    var patrolDirX: Float = 0f
    var patrolDirY: Float = 0f
    var steerSign: Float = 1f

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
        stateTimer = 0.8f
        windupTimer = 0f
        attackCooldown = 0.4f
        lungeTimer = 0f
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
            respawnTimer = when (type) {
                EnemyType.SLIME -> 18f
                EnemyType.WOLF -> 24f
                else -> 30f
            }
        } else if (state == EnemyState.IDLE || state == EnemyState.PATROL || state == EnemyState.RETURN) {
            state = EnemyState.CHASE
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

        val dxToPlayer = player.x - x
        val dyToPlayer = player.y - y
        // Chunk/proximity culling: skip AI for far-away regions on the 128x96 map
        if (abs(dxToPlayer) > GameConfig.ENTITY_ACTIVE_RADIUS || abs(dyToPlayer) > GameConfig.ENTITY_ACTIVE_RADIUS) {
            return 0
        }

        if (hitFlashTimer > 0f) hitFlashTimer = (hitFlashTimer - dt).coerceAtLeast(0f)
        if (attackCooldown > 0f) attackCooldown = (attackCooldown - dt).coerceAtLeast(0f)
        if (lungeTimer > 0f) lungeTimer = (lungeTimer - dt).coerceAtLeast(0f)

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

        val distToPlayer = hypot(dxToPlayer, dyToPlayer)
        val distFromHome = hypot(x - homeX, y - homeY)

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
                    patrolDirX = -patrolDirX
                    patrolDirY = -patrolDirY
                }
                animTimer += dt * 4f
                if (!player.isDead && distToPlayer <= detectRange) {
                    state = EnemyState.CHASE
                } else if (stateTimer <= 0f || distFromHome > 72f) {
                    stateTimer = 1.0f + (1f - darknessFactor) * 0.6f
                    state = EnemyState.IDLE
                }
            }

            EnemyState.CHASE -> {
                if (player.isDead || distFromHome > 195f || distToPlayer > detectRange * 1.55f) {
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
                lungeTimer = 0.18f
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
                if (!player.isDead && distToPlayer <= detectRange * 0.7f && distFromHome < 125f) {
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

        if (!canX && abs(dx) > 0.01f) {
            val sideStep = abs(dx) * 0.75f * steerSign
            if (!world.checkRectCollision(x, y + sideStep, 5f, 5f)) {
                y += sideStep
                moved = true
            } else {
                steerSign = -steerSign
            }
        } else if (!canY && abs(dy) > 0.01f) {
            val sideStep = abs(dy) * 0.75f * steerSign
            if (!world.checkRectCollision(x + sideStep, y, 5f, 5f)) {
                x += sideStep
                moved = true
            } else {
                steerSign = -steerSign
            }
        }

        return moved
    }

    fun pushToDepthQueue(renderer3D: Renderer3D, player: Player, camX: Float, camY: Float) {
        if (!active || state == EnemyState.DEAD) return
        if (abs(player.x - x) > GameConfig.ENTITY_ACTIVE_RADIUS || abs(player.y - y) > GameConfig.ENTITY_ACTIVE_RADIUS) {
            return
        }

        val frame = (animTimer.toInt() % 2) == 1
        val spriteId = when (type) {
            EnemyType.SLIME -> when {
                hitFlashTimer > 0f -> SpriteAtlas.ENEMY_SLIME_HIT
                frame || lungeTimer > 0f -> SpriteAtlas.ENEMY_SLIME_1
                else -> SpriteAtlas.ENEMY_SLIME_0
            }
            EnemyType.WOLF -> when {
                hitFlashTimer > 0f -> SpriteAtlas.ENEMY_WOLF_HIT
                frame || lungeTimer > 0f -> SpriteAtlas.ENEMY_WOLF_1
                else -> SpriteAtlas.ENEMY_WOLF_0
            }
            EnemyType.GOBLIN -> when {
                hitFlashTimer > 0f -> SpriteAtlas.ENEMY_GOBLIN_HIT
                frame || lungeTimer > 0f -> SpriteAtlas.ENEMY_GOBLIN_1
                else -> SpriteAtlas.ENEMY_GOBLIN_0
            }
            EnemyType.SKELETON -> when {
                hitFlashTimer > 0f -> SpriteAtlas.ENEMY_SKELETON_HIT
                frame || lungeTimer > 0f -> SpriteAtlas.ENEMY_SKELETON_1
                else -> SpriteAtlas.ENEMY_SKELETON_0
            }
            EnemyType.BANDIT -> when {
                hitFlashTimer > 0f -> SpriteAtlas.ENEMY_BANDIT_HIT
                frame || lungeTimer > 0f -> SpriteAtlas.ENEMY_BANDIT_1
                else -> SpriteAtlas.ENEMY_BANDIT_0
            }
        }

        // Lunge hop visual during attack
        val hopY = if (lungeTimer > 0f) -3f else 0f
        val sx = (x - camX - 8f).toInt()
        val sy = (y + hopY - camY - 11f).toInt()

        renderer3D.pushSprite(
            sortY = y + 4f,
            spriteId = spriteId,
            screenX = sx,
            screenY = sy,
            width = 16,
            height = 16,
            hasShadow = true,
            hpRatio = if (hp < type.maxHp) hp.toFloat() / type.maxHp.toFloat() else -1f,
            windup = state == EnemyState.WINDUP
        )
    }
}

/**
 * Fixed-capacity Object Pool distributing all 5 enemy species across Whispering Woods,
 * Mossrock Cavern, Sunken Ruins, and Ironjaw Bandit Camp.
 */
class EnemyPool {
    val enemies: Array<Enemy> = Array(GameConfig.MAX_ACTIVE_ENEMIES) { Enemy() }

    fun spawnWorldEnemies() {
        for (e in enemies) e.active = false

        val spawns = arrayOf(
            // Whispering Woods: Forest Slimes (near Village North Gate & Woods paths)
            Triple(EnemyType.SLIME, 25f, 47f),
            Triple(EnemyType.SLIME, 32f, 46f),
            Triple(EnemyType.SLIME, 22f, 39f),
            Triple(EnemyType.SLIME, 35f, 36f),
            Triple(EnemyType.SLIME, 19f, 32f),
            Triple(EnemyType.SLIME, 43f, 35f),
            // Deeper Woods & Northern Ridge: Timber Wolves
            Triple(EnemyType.WOLF, 12f, 38f),
            Triple(EnemyType.WOLF, 48f, 28f),
            Triple(EnemyType.WOLF, 52f, 40f),
            Triple(EnemyType.WOLF, 39f, 24f),
            Triple(EnemyType.WOLF, 70f, 16f),
            // Mossrock Cavern: Cave Slimes & Skeletons
            Triple(EnemyType.SLIME, 14f, 18f),
            Triple(EnemyType.SKELETON, 12f, 10f),
            Triple(EnemyType.SKELETON, 25f, 12f),
            Triple(EnemyType.SKELETON, 21f, 7f),
            // Sunken Ruins: Goblin Raiders & Ruin Skeletons
            Triple(EnemyType.GOBLIN, 77f, 34f),
            Triple(EnemyType.GOBLIN, 88f, 41f),
            Triple(EnemyType.GOBLIN, 94f, 31f),
            Triple(EnemyType.SKELETON, 82f, 32f),
            Triple(EnemyType.SKELETON, 92f, 45f),
            // Ironjaw Bandit Camp: Ironjaw Bandits & Goblin scouts
            Triple(EnemyType.BANDIT, 88f, 67f),
            Triple(EnemyType.BANDIT, 96f, 75f),
            Triple(EnemyType.BANDIT, 105f, 68f),
            Triple(EnemyType.BANDIT, 110f, 77f),
            Triple(EnemyType.GOBLIN, 101f, 82f)
        )

        var idx = 0
        for ((type, tx, ty) in spawns) {
            if (idx < enemies.size) {
                enemies[idx++].spawn(type, tx * GameConfig.TILE_SIZE + 8f, ty * GameConfig.TILE_SIZE + 8f)
            }
        }
    }

    fun applySeparation(world: WorldManager, player: Player) {
        val minDist = 11f
        val minDistSq = minDist * minDist
        for (i in 0 until enemies.size) {
            val a = enemies[i]
            if (!a.active || a.state == EnemyState.DEAD) continue
            if (abs(a.x - player.x) > GameConfig.ENTITY_ACTIVE_RADIUS ||
                abs(a.y - player.y) > GameConfig.ENTITY_ACTIVE_RADIUS
            ) continue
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
