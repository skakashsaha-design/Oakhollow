package com.oakhollow.rpg.entities

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.oakhollow.rpg.graphics.Renderer3D
import com.oakhollow.rpg.graphics.SpriteAtlas
import com.oakhollow.rpg.world.WorldManager
import kotlin.math.abs

class Player {
    var name: String = "Rowan"
    var x: Float = 28f * 16f + 8f
    var y: Float = 66f * 16f + 8f

    var level: Int = 1
    var xp: Int = 0
    var xpToNextLevel: Int = 100
    var gold: Int = 35

    var maxHp: Int = 110
    var hp: Int = 110
    var maxStamina: Float = 100f
    var stamina: Float = 100f

    var baseAttack: Int = 7
    var baseDefense: Int = 2
    var bonusAttack: Int = 0
    var bonusDefense: Int = 0

    var walkSpeed: Float = 66f
    var runMultiplier: Float = 1.55f

    // 0 = Down, 1 = Up, 2 = Right, 3 = Left
    var facing: Int = 0
    var isMoving: Boolean = false
    var isRunning: Boolean = false

    var animTimer: Float = 0f
    var attackTimer: Float = 0f
    var attackCooldown: Float = 0f
    var invulnTimer: Float = 0f
    var dustTimer: Float = 0f
    var isDead: Boolean = false

    private val slashArcBounds = RectF()
    private val slashPaint = Paint().apply {
        color = Color.argb(215, 240, 246, 255)
        strokeWidth = 2.4f
        style = Paint.Style.STROKE
        isAntiAlias = true
    }
    private val slashTrailPaint = Paint().apply {
        color = Color.argb(120, 124, 212, 232)
        strokeWidth = 4.2f
        style = Paint.Style.STROKE
        isAntiAlias = true
    }

    val totalAttack: Int get() = baseAttack + bonusAttack
    val totalDefense: Int get() = baseDefense + bonusDefense

    fun resetNewGame(spawnX: Float, spawnY: Float) {
        name = "Rowan"
        x = spawnX
        y = spawnY
        level = 1
        xp = 0
        xpToNextLevel = 100
        gold = 35
        maxHp = 110
        hp = 110
        maxStamina = 100f
        stamina = 100f
        baseAttack = 7
        baseDefense = 2
        bonusAttack = 0
        bonusDefense = 0
        facing = 0
        isMoving = false
        isRunning = false
        isDead = false
        attackTimer = 0f
        attackCooldown = 0f
        invulnTimer = 0f
        dustTimer = 0f
    }

    fun update(
        dt: Float,
        moveX: Float,
        moveY: Float,
        wantsRun: Boolean,
        world: WorldManager,
        renderer3D: Renderer3D
    ) {
        if (isDead) return

        if (attackTimer > 0f) attackTimer = (attackTimer - dt).coerceAtLeast(0f)
        if (attackCooldown > 0f) attackCooldown = (attackCooldown - dt).coerceAtLeast(0f)
        if (invulnTimer > 0f) invulnTimer = (invulnTimer - dt).coerceAtLeast(0f)

        val halfW = 4.5f
        val halfH = 4.5f

        // Safety unstuck: if ever overlapping an obstacle edge, nudge toward nearest clear cardinal neighbor
        if (world.checkRectCollision(x, y, halfW, halfH)) {
            val offsets = floatArrayOf(4f, -4f, 8f, -8f, 12f, -12f)
            for (o in offsets) {
                if (!world.checkRectCollision(x + o, y, halfW, halfH)) {
                    x += o
                    break
                }
                if (!world.checkRectCollision(x, y + o, halfW, halfH)) {
                    y += o
                    break
                }
            }
        }

        val magSq = moveX * moveX + moveY * moveY
        isMoving = magSq > 0.02f

        if (isMoving && wantsRun && stamina > 3f) {
            isRunning = true
            stamina = (stamina - 24f * dt).coerceAtLeast(0f)
        } else {
            isRunning = false
            stamina = (stamina + 20f * dt).coerceAtMost(maxStamina)
        }

        if (isMoving) {
            facing = if (abs(moveX) > abs(moveY)) {
                if (moveX >= 0f) 2 else 3
            } else {
                if (moveY >= 0f) 0 else 1
            }

            // Normalize diagonal magnitude so diagonal runs match cardinal speed
            val mag = kotlin.math.sqrt(magSq)
            val nx = if (mag > 1f) moveX / mag else moveX
            val ny = if (mag > 1f) moveY / mag else moveY

            val speed = walkSpeed * (if (isRunning) runMultiplier else 1f)
            val dx = nx * speed * dt
            val dy = ny * speed * dt

            if (!world.checkRectCollision(x + dx, y, halfW, halfH)) {
                x += dx
            }
            if (!world.checkRectCollision(x, y + dy, halfW, halfH)) {
                y += dy
            }

            animTimer += dt * (if (isRunning) 10f else 6.5f)
            if (isRunning) {
                dustTimer -= dt
                if (dustTimer <= 0f) {
                    dustTimer = 0.14f
                    renderer3D.spawnParticle(
                        wx = x - nx * 4f,
                        wy = y + 3f,
                        vz = 8f,
                        vx = -nx * 10f,
                        vy = -ny * 10f,
                        life = 0.32f,
                        color = Color.rgb(186, 174, 152),
                        size = 2f
                    )
                }
            }
        } else {
            animTimer = 0f
        }
    }

    fun triggerAttack(): Boolean {
        if (isDead || attackCooldown > 0f || stamina < 5f) return false
        attackTimer = 0.24f
        attackCooldown = 0.34f
        stamina = (stamina - 5f).coerceAtLeast(0f)
        return true
    }

    fun takeDamage(rawDamage: Int): Int {
        if (isDead || invulnTimer > 0f) return 0
        val reduced = (rawDamage - totalDefense / 2).coerceAtLeast(1)
        hp = (hp - reduced).coerceAtLeast(0)
        invulnTimer = 0.65f
        if (hp == 0) {
            isDead = true
        }
        return reduced
    }

    fun heal(amount: Int): Int {
        if (isDead || amount <= 0) return 0
        val before = hp
        hp = (hp + amount).coerceAtMost(maxHp)
        return hp - before
    }

    fun gainXp(amount: Int): Boolean {
        xp += amount
        var leveledUp = false
        while (xp >= xpToNextLevel) {
            xp -= xpToNextLevel
            level += 1
            xpToNextLevel = (xpToNextLevel * 1.42f).toInt()
            maxHp += 18
            hp = maxHp
            maxStamina += 12f
            stamina = maxStamina
            baseAttack += 2
            baseDefense += 1
            leveledUp = true
        }
        return leveledUp
    }

    fun respawn(spawnX: Float, spawnY: Float) {
        x = spawnX
        y = spawnY
        hp = (maxHp * 0.80f).toInt().coerceAtLeast(40)
        stamina = maxStamina
        isDead = false
        invulnTimer = 1.2f
    }

    fun pushToDepthQueue(renderer3D: Renderer3D, camX: Float, camY: Float) {
        if (invulnTimer > 0f && ((invulnTimer * 16).toInt() % 2 == 0)) {
            return
        }

        val spriteId = if (attackTimer > 0.08f) {
            when (facing) {
                0 -> SpriteAtlas.PLAYER_ATK_DOWN
                1 -> SpriteAtlas.PLAYER_ATK_UP
                2 -> SpriteAtlas.PLAYER_ATK_RIGHT
                else -> SpriteAtlas.PLAYER_ATK_LEFT
            }
        } else {
            val stepFrame = if (!isMoving) 0 else ((animTimer.toInt() % 2) + 1)
            when (facing) {
                0 -> SpriteAtlas.PLAYER_DOWN_0 + stepFrame
                1 -> SpriteAtlas.PLAYER_UP_0 + stepFrame
                2 -> SpriteAtlas.PLAYER_RIGHT_0 + stepFrame
                else -> SpriteAtlas.PLAYER_LEFT_0 + stepFrame
            }
        }

        // Subtle lunge offset during attack animation
        val lunge = if (attackTimer > 0.12f) 2.5f else 0f
        val lx = when (facing) { 2 -> lunge; 3 -> -lunge; else -> 0f }
        val ly = when (facing) { 0 -> lunge; 1 -> -lunge; else -> 0f }

        val sx = (x + lx - camX - 8f).toInt()
        val sy = (y + ly - camY - 12f).toInt()

        renderer3D.pushSprite(
            sortY = y + 4f,
            spriteId = spriteId,
            screenX = sx,
            screenY = sy,
            width = 16,
            height = 16,
            hasShadow = true
        )
    }

    fun renderAttackSlashOverlay(canvas: Canvas, camX: Float, camY: Float) {
        if (attackTimer <= 0f) return
        val progress = 1f - (attackTimer / 0.24f).coerceIn(0f, 1f)
        val cx = x - camX
        val cy = y - camY - 3f
        val sweep = 135f * (0.45f + progress * 0.55f)
        when (facing) {
            0 -> slashArcBounds.set(cx - 14f, cy - 4f, cx + 14f, cy + 18f)
            1 -> slashArcBounds.set(cx - 14f, cy - 18f, cx + 14f, cy + 4f)
            2 -> slashArcBounds.set(cx - 4f, cy - 14f, cx + 18f, cy + 14f)
            else -> slashArcBounds.set(cx - 18f, cy - 14f, cx + 4f, cy + 14f)
        }
        val startAngle = when (facing) {
            0 -> 20f
            1 -> 200f
            2 -> -65f
            else -> 115f
        }
        canvas.drawArc(slashArcBounds, startAngle, sweep, false, slashTrailPaint)
        canvas.drawArc(slashArcBounds, startAngle + 10f, sweep * 0.78f, false, slashPaint)
    }
}
