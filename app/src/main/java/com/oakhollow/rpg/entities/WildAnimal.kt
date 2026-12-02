package com.oakhollow.rpg.entities

import android.graphics.Color
import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.graphics.Renderer3D
import com.oakhollow.rpg.graphics.SpriteAtlas
import com.oakhollow.rpg.world.WorldManager
import com.oakhollow.rpg.world.WorldZoneId
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class AnimalSpecies(val displayName: String, val speed: Float, val fleeRange: Float, val aquatic: Boolean = false) {
    DEER("Forest Deer", 52f, 64f),
    RABBIT("Meadow Rabbit", 44f, 52f),
    BOAR("Wild Boar", 36f, 44f),
    BIRD("Songbird", 48f, 58f),
    FOX("Red Fox", 50f, 62f),
    BEAR("Brown Cub Bear", 34f, 48f),
    HORSE("Wild Eldorian Horse", 44f, 0f),
    FISH("River Trout", 28f, 32f, aquatic = true)
}

/**
 * Lightweight animated wild fauna across all biomes (Deer, Rabbit, Boar, Bird, Fox, Bear,
 * tameable Horses for riding, and Fish swimming inside Silverstream River & Emerald Lake).
 */
class WildAnimal {
    var active: Boolean = false
    var zoneId: WorldZoneId = WorldZoneId.OVERWORLD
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

    fun spawn(type: AnimalSpecies, wx: Float, wy: Float, zone: WorldZoneId = WorldZoneId.OVERWORLD) {
        active = true
        zoneId = zone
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
        if (!active || zoneId != world.activeZone) return
        val dxToPlayer = x - player.x
        val dyToPlayer = y - player.y
        if (abs(dxToPlayer) > GameConfig.ENTITY_ACTIVE_RADIUS || abs(dyToPlayer) > GameConfig.ENTITY_ACTIVE_RADIUS) {
            return
        }

        val dist = hypot(dxToPlayer, dyToPlayer)
        if (species.fleeRange > 0f && dist < species.fleeRange && dist > 0.1f) {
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
            val canX = if (species.aquatic) world.isWaterAtWorld(nx, y) else !world.checkRectCollision(nx, y, 4f, 4f)
            val canY = if (species.aquatic) world.isWaterAtWorld(x, ny) else !world.checkRectCollision(x, ny, 4f, 4f)
            if (canX) x = nx else dirX = -dirX
            if (canY) y = ny else dirY = -dirY
            animTimer += dt * (if (isFleeing) 9f else 5f)
        } else {
            animTimer += dt * 1.5f
        }
    }

    fun pushToDepthQueue(renderer3D: Renderer3D, player: Player, activeZone: WorldZoneId, camX: Float, camY: Float) {
        if (!active || zoneId != activeZone) return
        if (abs(player.x - x) > GameConfig.ENTITY_ACTIVE_RADIUS || abs(player.y - y) > GameConfig.ENTITY_ACTIVE_RADIUS) {
            return
        }

        val frame = (animTimer.toInt() % 2) == 1
        val spriteId = when (species) {
            AnimalSpecies.DEER -> if (frame) SpriteAtlas.ANIMAL_DEER_1 else SpriteAtlas.ANIMAL_DEER_0
            AnimalSpecies.RABBIT -> if (frame) SpriteAtlas.ANIMAL_RABBIT_1 else SpriteAtlas.ANIMAL_RABBIT_0
            AnimalSpecies.BOAR -> if (frame) SpriteAtlas.ANIMAL_BOAR_1 else SpriteAtlas.ANIMAL_BOAR_0
            AnimalSpecies.BIRD -> if (frame) SpriteAtlas.ANIMAL_BIRD_1 else SpriteAtlas.ANIMAL_BIRD_0
            AnimalSpecies.FOX -> if (frame) SpriteAtlas.ANIMAL_FOX_1 else SpriteAtlas.ANIMAL_FOX_0
            AnimalSpecies.BEAR -> if (frame) SpriteAtlas.ANIMAL_BEAR_1 else SpriteAtlas.ANIMAL_BEAR_0
            AnimalSpecies.HORSE -> if (frame) SpriteAtlas.ANIMAL_HORSE_1 else SpriteAtlas.ANIMAL_HORSE_0
            AnimalSpecies.FISH -> if (frame) SpriteAtlas.ANIMAL_FISH_1 else SpriteAtlas.ANIMAL_FISH_0
        }

        val hop = if (species == AnimalSpecies.BIRD && isFleeing) -5f else 0f
        renderer3D.pushSprite(
            sortY = y + 3f,
            spriteId = spriteId,
            screenX = (x - camX - 8f).toInt(),
            screenY = (y + hop - camY - 10f).toInt(),
            width = 16,
            height = 16,
            hasShadow = !species.aquatic,
            markerText = if (species == AnimalSpecies.HORSE) "MOUNT" else null,
            markerColor = Color.rgb(242, 206, 92)
        )
    }
}

class AnimalPool {
    val animals: Array<WildAnimal> = Array(GameConfig.MAX_WILD_ANIMALS) { WildAnimal() }

    fun spawnWildlife() {
        for (a in animals) a.active = false

        val placements = arrayOf(
            // Sunlit Farms: Rabbits, Deer, Tameable Horses!
            Triple(AnimalSpecies.RABBIT, 68f, 112f),
            Triple(AnimalSpecies.RABBIT, 78f, 126f),
            Triple(AnimalSpecies.RABBIT, 86f, 118f),
            Triple(AnimalSpecies.DEER, 92f, 134f),
            Triple(AnimalSpecies.HORSE, 66f, 136f),
            Triple(AnimalSpecies.HORSE, 80f, 138f),
            Triple(AnimalSpecies.BIRD, 62f, 115f),

            // Whispering Woods: Deer, Foxes, Boars, Songbirds
            Triple(AnimalSpecies.DEER, 42f, 82f),
            Triple(AnimalSpecies.DEER, 64f, 68f),
            Triple(AnimalSpecies.FOX, 48f, 64f),
            Triple(AnimalSpecies.FOX, 74f, 52f),
            Triple(AnimalSpecies.BOAR, 20f, 74f),
            Triple(AnimalSpecies.BOAR, 82f, 44f),
            Triple(AnimalSpecies.BIRD, 36f, 72f),

            // Frostpeak & Foothills
            Triple(AnimalSpecies.BEAR, 56f, 26f),
            Triple(AnimalSpecies.FOX, 98f, 30f),

            // Port Coast & Emerald Lake Fish
            Triple(AnimalSpecies.BIRD, 96f, 155f),
            Triple(AnimalSpecies.FISH, 115f, 82f),
            Triple(AnimalSpecies.FISH, 122f, 74f),
            Triple(AnimalSpecies.FISH, 116f, 108f),
            Triple(AnimalSpecies.FISH, 117f, 132f)
        )

        var idx = 0
        for ((sp, tx, ty) in placements) {
            if (idx < animals.size) {
                animals[idx++].spawn(sp, tx * GameConfig.TILE_SIZE + 8f, ty * GameConfig.TILE_SIZE + 8f)
            }
        }
    }

    fun findNearbyTameableHorse(px: Float, py: Float, zone: WorldZoneId): WildAnimal? {
        for (a in animals) {
            if (a.active && a.zoneId == zone && a.species == AnimalSpecies.HORSE) {
                if (hypot(a.x - px, a.y - py) <= 30f) return a
            }
        }
        return null
    }
}
