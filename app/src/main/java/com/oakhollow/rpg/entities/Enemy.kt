package com.oakhollow.rpg.entities

import android.graphics.Color
import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.graphics.Renderer3D
import com.oakhollow.rpg.graphics.SpriteAtlas
import com.oakhollow.rpg.systems.MagicSystem
import com.oakhollow.rpg.world.WorldManager
import com.oakhollow.rpg.world.WorldZoneId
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
    val goldMax: Int,
    val isRangedCaster: Boolean = false,
    val isBossType: Boolean = false
) {
    SLIME("Forest Slime", 26, 7, 1, 28f, 88f, 16f, 0.28f, 0.95f, 22, 4, 10),
    SPIDER("Venom Spider", 34, 10, 2, 43f, 96f, 17f, 0.22f, 0.78f, 30, 7, 14),
    WOLF("Timber Wolf", 40, 11, 2, 45f, 108f, 18f, 0.22f, 0.82f, 35, 8, 16),
    GOBLIN("Goblin Raider", 48, 13, 3, 40f, 104f, 18f, 0.24f, 0.85f, 44, 12, 22),
    SKELETON("Ruin Skeleton", 58, 15, 4, 36f, 100f, 19f, 0.28f, 0.90f, 55, 14, 28),
    BANDIT("Ironjaw Bandit", 68, 18, 5, 41f, 112f, 20f, 0.26f, 0.88f, 68, 18, 35),
    ORC("Crag Orc", 84, 21, 6, 37f, 110f, 21f, 0.30f, 0.96f, 86, 22, 42),
    WITCH("Mirewood Witch", 62, 16, 3, 34f, 132f, 92f, 0.34f, 1.35f, 78, 20, 38, isRangedCaster = true),
    DARK_KNIGHT("Shadow Dark Knight", 105, 24, 9, 38f, 118f, 22f, 0.32f, 1.00f, 120, 32, 58),
    BEAR("Highland Grizzly", 92, 22, 6, 42f, 102f, 20f, 0.28f, 0.95f, 95, 16, 32),

    // Multi-phase Open World & Dungeon Bosses
    BOSS_GUARDIAN("Sylvan Root-Guardian", 280, 26, 7, 36f, 150f, 28f, 0.42f, 1.05f, 360, 140, 210, isBossType = true),
    BOSS_TROLL("Cave Troll Warlord", 360, 32, 9, 34f, 155f, 30f, 0.48f, 1.15f, 480, 190, 280, isBossType = true)
}

/**
 * Pooled enemy entity supporting zone isolation (overworld + interiors), chill debuff,
 * ranged casters, and multi-phase Boss battles with radial projectile & shockwave attacks.
 */
class Enemy {
    var active: Boolean = false
    var zoneId: WorldZoneId = WorldZoneId.OVERWORLD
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
    var slowTimer: Float = 0f
    var respawnTimer: Float = 0f
    var animTimer: Float = 0f
    var patrolDirX: Float = 0f
    var patrolDirY: Float = 0f
    var steerSign: Float = 1f

    var bossPhase: Int = 1
    var bossSpecialTimer: Float = 4.5f

    val isBoss: Boolean
        get() = type.isBossType

    fun spawn(enemyType: EnemyType, spawnX: Float, spawnY: Float, zone: WorldZoneId = WorldZoneId.OVERWORLD) {
        active = true
        zoneId = zone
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
        slowTimer = 0f
        respawnTimer = 0f
        animTimer = 0f
        bossPhase = 1
        bossSpecialTimer = 4.0f
        steerSign = if (((spawnX + spawnY).toInt() and 1) == 0) 1f else -1f
    }

    fun applyDamage(rawAttack: Int, knockDx: Float, knockDy: Float): Int {
        if (!active || state == EnemyState.DEAD) return 0
        val dmg = (rawAttack - type.defense / 2).coerceAtLeast(1)
        hp = (hp - dmg).coerceAtLeast(0)
        hitFlashTimer = 0.18f
        val kbScale = if (isBoss) 32f else 95f
        vx = knockDx * kbScale
        vy = knockDy * kbScale
        if (hp <= 0) {
            state = EnemyState.DEAD
            respawnTimer = when {
                isBoss -> 95f
                type == EnemyType.SLIME || type == EnemyType.SPIDER -> 18f
                type == EnemyType.WOLF -> 24f
                else -> 30f
            }
        } else {
            if (isBoss && bossPhase == 1 && hp <= type.maxHp / 2) {
                bossPhase = 2
                bossSpecialTimer = 0.4f
            }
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
        globalBrightness: Float,
        magicSystem: MagicSystem? = null,
        renderer3D: Renderer3D? = null
    ): Int {
        if (!active) return 0
        if (zoneId != world.activeZone) return 0

        if (state == EnemyState.DEAD) {
            respawnTimer -= dt
            if (respawnTimer <= 0f) {
                spawn(type, homeX, homeY, zoneId)
            }
            return 0
        }

        val dxToPlayer = player.x - x
        val dyToPlayer = player.y - y
        if (abs(dxToPlayer) > GameConfig.ENTITY_ACTIVE_RADIUS || abs(dyToPlayer) > GameConfig.ENTITY_ACTIVE_RADIUS) {
            return 0
        }

        if (hitFlashTimer > 0f) hitFlashTimer = (hitFlashTimer - dt).coerceAtLeast(0f)
        if (slowTimer > 0f) slowTimer = (slowTimer - dt).coerceAtLeast(0f)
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
        val detectRange = type.detectRange * (1.0f + darknessFactor * 0.22f)
        val chillScale = if (slowTimer > 0f) 0.52f else 1.0f
        val rageScale = if (isBoss && bossPhase == 2) 1.24f else 1.0f
        val speedScale = (1.0f + darknessFactor * 0.12f) * chillScale * rageScale

        var dealtPlayerDamage = 0

        // Boss special ability cycle (radial crystal / boulder burst in Phase 1 & 2)
        if (isBoss && state == EnemyState.CHASE && !player.isDead && magicSystem != null) {
            bossSpecialTimer -= dt
            if (bossSpecialTimer <= 0f) {
                bossSpecialTimer = if (bossPhase == 2) 3.4f else 5.2f
                val burstCount = if (bossPhase == 2) 8 else 4
                val pSprite = if (type == EnemyType.BOSS_GUARDIAN) SpriteAtlas.PROJ_ICEBOLT else SpriteAtlas.PROJ_FIREBALL
                val pColor = if (type == EnemyType.BOSS_GUARDIAN) Color.rgb(122, 232, 166) else Color.rgb(246, 134, 62)
                for (b in 0 until burstCount) {
                    val ang = (b.toFloat() / burstCount) * (Math.PI * 2.0)
                    magicSystem.spawnProjectile(
                        fromPlayer = false,
                        x = x,
                        y = y,
                        dirX = cos(ang).toFloat(),
                        dirY = sin(ang).toFloat(),
                        speed = 92f,
                        damage = (type.attackDamage * 0.65f).toInt(),
                        spriteId = pSprite,
                        particleColor = pColor,
                        life = 1.4f
                    )
                }
                renderer3D?.spawnParticle(x, y, 16f, 0f, -12f, 0.45f, pColor, 4f)
            }
        }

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
                val step = type.speed * 0.55f * speedScale * dt
                val moved = moveWithSteering(patrolDirX * step, patrolDirY * step, world)
                if (!moved) {
                    patrolDirX = -patrolDirX
                    patrolDirY = -patrolDirY
                }
                animTimer += dt * 4f
                if (!player.isDead && distToPlayer <= detectRange) {
                    state = EnemyState.CHASE
                } else if (stateTimer <= 0f || distFromHome > 82f) {
                    stateTimer = 1.0f + (1f - darknessFactor) * 0.6f
                    state = EnemyState.IDLE
                }
            }

            EnemyState.CHASE -> {
                val maxLeash = if (isBoss) 260f else 210f
                if (player.isDead || distFromHome > maxLeash || distToPlayer > detectRange * 1.6f) {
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
                lungeTimer = 0.20f
                if (type.isRangedCaster && magicSystem != null && !player.isDead && distToPlayer > 1f) {
                    val nx = dxToPlayer / distToPlayer
                    val ny = dyToPlayer / distToPlayer
                    magicSystem.spawnProjectile(
                        fromPlayer = false,
                        x = x,
                        y = y,
                        dirX = nx,
                        dirY = ny,
                        speed = 112f,
                        damage = type.attackDamage,
                        spriteId = SpriteAtlas.PROJ_FIREBALL,
                        particleColor = Color.rgb(198, 108, 242),
                        life = 1.35f
                    )
                } else if (!player.isDead && distToPlayer <= type.attackRange * 1.45f) {
                    val rawDmg = if (isBoss && bossPhase == 2) type.attackDamage + 5 else type.attackDamage
                    dealtPlayerDamage = player.takeDamage(rawDmg)
                    hitFlashTimer = 0.08f
                }
                attackCooldown = type.attackCooldownDuration
                state = EnemyState.CHASE
            }

            EnemyState.RETURN -> {
                val hx = homeX - x
                val hy = homeY - y
                val hd = hypot(hx, hy)
                if (!player.isDead && distToPlayer <= detectRange * 0.7f && distFromHome < 135f) {
                    state = EnemyState.CHASE
                } else if (hd < 6f) {
                    hp = type.maxHp
                    bossPhase = 1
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

    fun pushToDepthQueue(renderer3D: Renderer3D, player: Player, activeZone: WorldZoneId, camX: Float, camY: Float) {
        if (!active || state == EnemyState.DEAD || zoneId != activeZone) return
        if (abs(player.x - x) > GameConfig.ENTITY_ACTIVE_RADIUS || abs(player.y - y) > GameConfig.ENTITY_ACTIVE_RADIUS) {
            return
        }

        val frame = (animTimer.toInt() % 2) == 1
        val spriteId = when (type) {
            EnemyType.SLIME -> if (hitFlashTimer > 0f) SpriteAtlas.ENEMY_SLIME_HIT else if (frame || lungeTimer > 0f) SpriteAtlas.ENEMY_SLIME_1 else SpriteAtlas.ENEMY_SLIME_0
            EnemyType.SPIDER -> if (hitFlashTimer > 0f) SpriteAtlas.ENEMY_SPIDER_HIT else if (frame || lungeTimer > 0f) SpriteAtlas.ENEMY_SPIDER_1 else SpriteAtlas.ENEMY_SPIDER_0
            EnemyType.WOLF -> if (hitFlashTimer > 0f) SpriteAtlas.ENEMY_WOLF_HIT else if (frame || lungeTimer > 0f) SpriteAtlas.ENEMY_WOLF_1 else SpriteAtlas.ENEMY_WOLF_0
            EnemyType.GOBLIN -> if (hitFlashTimer > 0f) SpriteAtlas.ENEMY_GOBLIN_HIT else if (frame || lungeTimer > 0f) SpriteAtlas.ENEMY_GOBLIN_1 else SpriteAtlas.ENEMY_GOBLIN_0
            EnemyType.SKELETON -> if (hitFlashTimer > 0f) SpriteAtlas.ENEMY_SKELETON_HIT else if (frame || lungeTimer > 0f) SpriteAtlas.ENEMY_SKELETON_1 else SpriteAtlas.ENEMY_SKELETON_0
            EnemyType.BANDIT -> if (hitFlashTimer > 0f) SpriteAtlas.ENEMY_BANDIT_HIT else if (frame || lungeTimer > 0f) SpriteAtlas.ENEMY_BANDIT_1 else SpriteAtlas.ENEMY_BANDIT_0
            EnemyType.ORC -> if (hitFlashTimer > 0f) SpriteAtlas.ENEMY_ORC_HIT else if (frame || lungeTimer > 0f) SpriteAtlas.ENEMY_ORC_1 else SpriteAtlas.ENEMY_ORC_0
            EnemyType.WITCH -> if (hitFlashTimer > 0f) SpriteAtlas.ENEMY_WITCH_HIT else if (frame || lungeTimer > 0f) SpriteAtlas.ENEMY_WITCH_1 else SpriteAtlas.ENEMY_WITCH_0
            EnemyType.DARK_KNIGHT -> if (hitFlashTimer > 0f) SpriteAtlas.ENEMY_DARK_KNIGHT_HIT else if (frame || lungeTimer > 0f) SpriteAtlas.ENEMY_DARK_KNIGHT_1 else SpriteAtlas.ENEMY_DARK_KNIGHT_0
            EnemyType.BEAR -> if (frame) SpriteAtlas.ANIMAL_BEAR_1 else SpriteAtlas.ANIMAL_BEAR_0
            EnemyType.BOSS_GUARDIAN -> if (hitFlashTimer > 0f) SpriteAtlas.BOSS_GUARDIAN_HIT else if (frame || lungeTimer > 0f) SpriteAtlas.BOSS_GUARDIAN_1 else SpriteAtlas.BOSS_GUARDIAN_0
            EnemyType.BOSS_TROLL -> if (hitFlashTimer > 0f) SpriteAtlas.BOSS_TROLL_HIT else if (frame || lungeTimer > 0f) SpriteAtlas.BOSS_TROLL_1 else SpriteAtlas.BOSS_TROLL_0
        }

        val size = if (isBoss) 24 else 16
        val half = size / 2
        val hopY = if (lungeTimer > 0f) -3f else 0f
        val sx = (x - camX - half).toInt()
        val sy = (y + hopY - camY - (half + 3)).toInt()

        renderer3D.pushSprite(
            sortY = y + 4f,
            spriteId = spriteId,
            screenX = sx,
            screenY = sy,
            width = size,
            height = size,
            hasShadow = true,
            hpRatio = if (hp < type.maxHp && !isBoss) hp.toFloat() / type.maxHp.toFloat() else -1f,
            windup = state == EnemyState.WINDUP,
            markerText = if (isBoss) "BOSS" else if (slowTimer > 0f) "SLOW" else null,
            markerColor = if (isBoss) Color.rgb(255, 114, 96) else Color.rgb(112, 218, 248)
        )
    }
}

private data class EnemySpawnSpec(
    val type: EnemyType,
    val tx: Float,
    val ty: Float,
    val zone: WorldZoneId = WorldZoneId.OVERWORLD
)

/**
 * Fixed 64-slot Enemy Pool populating all Kingdom of Eldoria regions + Interior Dungeons & 2 Multi-Phase Bosses.
 */
class EnemyPool {
    val enemies: Array<Enemy> = Array(GameConfig.MAX_ACTIVE_ENEMIES) { Enemy() }

    fun spawnWorldEnemies() {
        for (e in enemies) e.active = false

        val spawns = arrayOf(
            // Whispering Woods: Forest Slimes & Timber Wolves
            EnemySpawnSpec(EnemyType.SLIME, 34f, 84f),
            EnemySpawnSpec(EnemyType.SLIME, 39f, 82f),
            EnemySpawnSpec(EnemyType.SLIME, 30f, 75f),
            EnemySpawnSpec(EnemyType.SLIME, 45f, 72f),
            EnemySpawnSpec(EnemyType.SLIME, 28f, 67f),
            EnemySpawnSpec(EnemyType.SLIME, 50f, 68f),
            EnemySpawnSpec(EnemyType.WOLF, 16f, 62f),
            EnemySpawnSpec(EnemyType.WOLF, 56f, 52f),
            EnemySpawnSpec(EnemyType.WOLF, 76f, 64f),
            EnemySpawnSpec(EnemyType.WOLF, 66f, 84f),
            EnemySpawnSpec(EnemyType.SPIDER, 14f, 48f),
            EnemySpawnSpec(EnemyType.SPIDER, 44f, 44f),

            // Boss #1: Sylvan Root-Guardian inside Whispering Boss Glade (24, 60)
            EnemySpawnSpec(EnemyType.BOSS_GUARDIAN, 24f, 60f),

            // Mossrock Foothills & Frostpeak Mountains: Bears, Wolves, Orcs
            EnemySpawnSpec(EnemyType.WOLF, 20f, 22f),
            EnemySpawnSpec(EnemyType.BEAR, 36f, 16f),
            EnemySpawnSpec(EnemyType.BEAR, 62f, 16f),
            EnemySpawnSpec(EnemyType.ORC, 76f, 28f),
            EnemySpawnSpec(EnemyType.ORC, 92f, 16f),

            // Ancient Battlefield: Skeletons & Dark Knights
            EnemySpawnSpec(EnemyType.SKELETON, 128f, 20f),
            EnemySpawnSpec(EnemyType.SKELETON, 142f, 28f),
            EnemySpawnSpec(EnemyType.SKELETON, 154f, 16f),
            EnemySpawnSpec(EnemyType.DARK_KNIGHT, 136f, 14f),
            EnemySpawnSpec(EnemyType.DARK_KNIGHT, 150f, 34f),

            // Sunken Ruins & Abandoned Castle: Goblins & Skeletons
            EnemySpawnSpec(EnemyType.GOBLIN, 144f, 62f),
            EnemySpawnSpec(EnemyType.GOBLIN, 152f, 86f),
            EnemySpawnSpec(EnemyType.GOBLIN, 176f, 76f),
            EnemySpawnSpec(EnemyType.SKELETON, 160f, 72f),
            EnemySpawnSpec(EnemyType.SKELETON, 174f, 92f),
            EnemySpawnSpec(EnemyType.DARK_KNIGHT, 168f, 72f),

            // Solis Desert: Skeletons, Spiders & Orcs
            EnemySpawnSpec(EnemyType.SPIDER, 210f, 74f),
            EnemySpawnSpec(EnemyType.SKELETON, 222f, 86f),
            EnemySpawnSpec(EnemyType.ORC, 232f, 66f),

            // Mirewood Swamp: Spiders, Slimes & Mirewood Witches
            EnemySpawnSpec(EnemyType.SPIDER, 162f, 120f),
            EnemySpawnSpec(EnemyType.SPIDER, 174f, 138f),
            EnemySpawnSpec(EnemyType.SLIME, 158f, 134f),
            EnemySpawnSpec(EnemyType.WITCH, 170f, 124f),
            EnemySpawnSpec(EnemyType.WITCH, 182f, 134f),

            // Ironjaw Bandit Camp: Bandits, Goblins & Orc Captains
            EnemySpawnSpec(EnemyType.BANDIT, 204f, 124f),
            EnemySpawnSpec(EnemyType.BANDIT, 212f, 132f),
            EnemySpawnSpec(EnemyType.BANDIT, 224f, 124f),
            EnemySpawnSpec(EnemyType.BANDIT, 232f, 132f),
            EnemySpawnSpec(EnemyType.GOBLIN, 206f, 138f),
            EnemySpawnSpec(EnemyType.ORC, 222f, 138f),

            // Sapphire Isle Beach Guards
            EnemySpawnSpec(EnemyType.GOBLIN, 166f, 176f),
            EnemySpawnSpec(EnemyType.SKELETON, 186f, 176f),

            // Interior Dungeon Boss #2: Cave Troll Warlord inside Mossrock Deep Cavern
            EnemySpawnSpec(EnemyType.SLIME, 8f, 9f, WorldZoneId.INT_MOSSROCK_CAVERN),
            EnemySpawnSpec(EnemyType.SPIDER, 16f, 9f, WorldZoneId.INT_MOSSROCK_CAVERN),
            EnemySpawnSpec(EnemyType.BOSS_TROLL, 12f, 6f, WorldZoneId.INT_MOSSROCK_CAVERN),

            // Interior Dungeon: Shadow Crypt Guards
            EnemySpawnSpec(EnemyType.SKELETON, 8f, 8f, WorldZoneId.INT_SHADOW_CRYPT),
            EnemySpawnSpec(EnemyType.SKELETON, 16f, 8f, WorldZoneId.INT_SHADOW_CRYPT),
            EnemySpawnSpec(EnemyType.DARK_KNIGHT, 12f, 8f, WorldZoneId.INT_SHADOW_CRYPT)
        )

        var idx = 0
        for (s in spawns) {
            if (idx < enemies.size) {
                enemies[idx++].spawn(
                    s.type,
                    s.tx * GameConfig.TILE_SIZE + 8f,
                    s.ty * GameConfig.TILE_SIZE + 8f,
                    s.zone
                )
            }
        }
    }

    fun getEngagedBoss(zoneId: WorldZoneId, player: Player): Enemy? {
        for (e in enemies) {
            if (!e.active || !e.isBoss || e.state == EnemyState.DEAD || e.zoneId != zoneId) continue
            val d = hypot(e.x - player.x, e.y - player.y)
            if (d <= 190f || e.state == EnemyState.CHASE || e.hp < e.type.maxHp) {
                return e
            }
        }
        return null
    }

    fun applySeparation(world: WorldManager, player: Player) {
        val minDist = 11f
        val minDistSq = minDist * minDist
        val zone = world.activeZone
        for (i in 0 until enemies.size) {
            val a = enemies[i]
            if (!a.active || a.state == EnemyState.DEAD || a.zoneId != zone) continue
            if (abs(a.x - player.x) > GameConfig.ENTITY_ACTIVE_RADIUS ||
                abs(a.y - player.y) > GameConfig.ENTITY_ACTIVE_RADIUS
            ) continue
            for (j in i + 1 until enemies.size) {
                val b = enemies[j]
                if (!b.active || b.state == EnemyState.DEAD || b.zoneId != zone) continue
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
