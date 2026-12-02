package com.oakhollow.rpg.entities

import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.graphics.Renderer3D
import com.oakhollow.rpg.graphics.SpriteAtlas
import com.oakhollow.rpg.world.WorldManager
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class AnimalSpecies(val speed: Float, val fleeRange: Float) {
    DEER(52f, 64f),
    RABBIT(44f, 52f),
    BOAR(36f, 44f),
    BIRD(48f, 58f)
}

/**
 * Lightweight animated wild fauna (Deer, Rabbit, Boar, Songbird) roaming fields & forests.
 * Pooled with proximity activation so ambient wildlife brings the open world alive at near-zero CPU cost.
 */
class WildAnimal {
    var active: Boolean = false
    var species: AnimalSpecies = AnimalSpecies.DEER
    var homeX: Float = 0f
    var homeY: Float = 0f
    var x: Float = 0f
    var y: Float = 0f
    var dirX: Float = 1f
    var dirY: Float = 0f
    var moveTimer: Float = 0f
    var animTimer: Float = 0f
    var isFleeing: Boolean = false

    fun spawn(type: AnimalSpecies, wx: Float, wy: Float) {
        active = true
        species = type
        homeX = wx
        homeY = wy
        x = wx
        y = wy
        moveTimer = 1.2f
        animTimer = 0f
        isFleeing = false
    }

    fun update(dt: Float, player: Player, world: WorldManager) {
        if (!active) return
        val dxToPlayer = x - player.x
        val dyToPlayer = y - player.y
        if (abs(dxToPlayer) > GameConfig.ENTITY_ACTIVE_RADIUS || abs(dyToPlayer) > GameConfig.ENTITY_ACTIVE_RADIUS) {
            return
        }

        val dist = hypot(dxToPlayer, dyToPlayer)
        if (dist < species.fleeRange && dist > 0.1f) {
            isFleeing = true
            dirX = dxToPlayer / dist
            dirY = dyToPlayer / dist
            moveTimer = 1.1f
        } else {
            moveTimer -= dt
            if (moveTimer <= 0f) {
                isFleeing = false
                if (hypot(x - homeX, y - homeY) > 76f) {
                    val hx = homeX - x
                    val hy = homeY - y
                    val hd = hypot(hx, hy).coerceAtLeast(1f)
                    dirX = hx / hd
                    dirY = hy / hd
                    moveTimer = 1.8f
                } else if (((animTimer * 10f).toInt() % 3) == 0) {
                    // Pause to graze / peck
                    dirX = 0f
                    dirY = 0f
                    moveTimer = 1.4f
                } else {
                    val angle = ((x + y + animTimer * 73f).toInt() and 7) * 0.785398f
                    dirX = cos(angle)
                    dirY = sin(angle)
                    moveTimer = 1.5f
                }
            }
        }

        if (dirX != 0f || dirY != 0f) {
            val spd = if (isFleeing) species.speed * 1.35f else species.speed * 0.55f
            val nx = x + dirX * spd * dt
            val ny = y + dirY * spd * dt
            if (!world.checkRectCollision(nx, y, 4f, 4f)) x = nx else dirX = -dirX
            if (!world.checkRectCollision(x, ny, 4f, 4f)) y = ny else dirY = -dirY
            animTimer += dt * (if (isFleeing) 9f else 5f)
        } else {
            animTimer += dt * 1.5f
        }
    }

    fun pushToDepthQueue(renderer3D: Renderer3D, player: Player, camX: Float, camY: Float) {
        if (!active) return
        if (abs(player.x - x) > GameConfig.ENTITY_ACTIVE_RADIUS || abs(player.y - y) > GameConfig.ENTITY_ACTIVE_RADIUS) {
            return
        }

        val frame = (animTimer.toInt() % 2) == 1
        val spriteId = when (species) {
            AnimalSpecies.DEER -> if (frame) SpriteAtlas.ANIMAL_DEER_1 else SpriteAtlas.ANIMAL_DEER_0
            AnimalSpecies.RABBIT -> if (frame) SpriteAtlas.ANIMAL_RABBIT_1 else SpriteAtlas.ANIMAL_RABBIT_0
            AnimalSpecies.BOAR -> if (frame) SpriteAtlas.ANIMAL_BOAR_1 else SpriteAtlas.ANIMAL_BOAR_0
            AnimalSpecies.BIRD -> if (frame) SpriteAtlas.ANIMAL_BIRD_1 else SpriteAtlas.ANIMAL_BIRD_0
        }

        val hop = if (species == AnimalSpecies.BIRD && isFleeing) -5f else 0f
        renderer3D.pushSprite(
            sortY = y + 3f,
            spriteId = spriteId,
            screenX = (x - camX - 8f).toInt(),
            screenY = (y + hop - camY - 10f).toInt(),
            width = 16,
            height = 16,
            hasShadow = true
        )
    }
}

class AnimalPool {
    val animals: Array<WildAnimal> = Array(GameConfig.MAX_WILD_ANIMALS) { WildAnimal() }

    fun spawnWildlife() {
        for (a in animals) a.active = false

        val placements = arrayOf(
            // Sunlit Fields: Rabbits, Deer, Songbirds
            Triple(AnimalSpecies.RABBIT, 47f, 62f),
            Triple(AnimalSpecies.RABBIT, 53f, 72f),
            Triple(AnimalSpecies.RABBIT, 48f, 79f),
            Triple(AnimalSpecies.DEER, 56f, 82f),
            Triple(AnimalSpecies.BIRD, 44f, 67f),
            // Whispering Woods: Deer, Boars, Songbirds
            Triple(AnimalSpecies.DEER, 18f, 44f),
            Triple(AnimalSpecies.DEER, 36f, 48f),
            Triple(AnimalSpecies.BOAR, 13f, 31f),
            Triple(AnimalSpecies.BOAR, 47f, 42f),
            Triple(AnimalSpecies.BIRD, 29f, 40f),
            // Riverbanks & Eastern Meadow
            Triple(AnimalSpecies.DEER, 72f, 64f),
            Triple(AnimalSpecies.RABBIT, 74f, 76f),
            Triple(AnimalSpecies.BIRD, 65f, 34f),
            Triple(AnimalSpecies.BOAR, 108f, 38f)
        )

        var idx = 0
        for ((sp, tx, ty) in placements) {
            if (idx < animals.size) {
                animals[idx++].spawn(sp, tx * GameConfig.TILE_SIZE + 8f, ty * GameConfig.TILE_SIZE + 8f)
            }
        }
    }
}
