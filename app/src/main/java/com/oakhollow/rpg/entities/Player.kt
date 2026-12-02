package com.oakhollow.rpg.entities

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import com.oakhollow.rpg.graphics.SpriteAtlas
import com.oakhollow.rpg.world.WorldManager
import kotlin.math.abs

class Player {
    var name: String = "Rowan"
    var x: Float = 24f * 16f
    var y: Float = 25f * 16f

    var level: Int = 1
    var xp: Int = 0
    var xpToNextLevel: Int = 100
    var gold: Int = 15

    var maxHp: Int = 100
    var hp: Int = 100
    var maxStamina: Float = 100f
    var stamina: Float = 100f

    var baseAttack: Int = 6
    var baseDefense: Int = 2
    var bonusAttack: Int = 0
    var bonusDefense: Int = 0

    var walkSpeed: Float = 56f
    var runMultiplier: Float = 1.55f

    // 0 = Down, 1 = Up, 2 = Right, 3 = Left
    var facing: Int = 0
    var isMoving: Boolean = false
    var isRunning: Boolean = false

    var animTimer: Float = 0f
    var attackTimer: Float = 0f
    var attackCooldown: Float = 0f
    var invulnTimer: Float = 0f
    var isDead: Boolean = false

    private val dstRect = Rect()
    private val slashPaint = Paint().apply {
        color = Color.argb(190, 235, 240, 248)
        strokeWidth = 2f
        style = Paint.Style.STROKE
        isAntiAlias = false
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
        gold = 15
        maxHp = 100
        hp = 100
        maxStamina = 100f
        stamina = 100f
        baseAttack = 6
        baseDefense = 2
        bonusAttack = 0
        bonusDefense = 0
        facing = 0
        isDead = false
        attackTimer = 0f
        attackCooldown = 0f
        invulnTimer = 0f
    }

    fun update(
        dt: Float,
        moveX: Float,
        moveY: Float,
        wantsRun: Boolean,
        world: WorldManager
    ) {
        if (isDead) return

        if (attackTimer > 0f) attackTimer = (attackTimer - dt).coerceAtLeast(0f)
        if (attackCooldown > 0f) attackCooldown = (attackCooldown - dt).coerceAtLeast(0f)
        if (invulnTimer > 0f) invulnTimer = (invulnTimer - dt).coerceAtLeast(0f)

        val magSq = moveX * moveX + moveY * moveY
        isMoving = magSq > 0.04f

        if (isMoving && wantsRun && stamina > 4f) {
            isRunning = true
            stamina = (stamina - 28f * dt).coerceAtLeast(0f)
        } else {
            isRunning = false
            stamina = (stamina + 18f * dt).coerceAtMost(maxStamina)
        }

        if (isMoving) {
            // Update facing direction
            facing = if (abs(moveX) > abs(moveY)) {
                if (moveX >= 0f) 2 else 3
            } else {
                if (moveY >= 0f) 0 else 1
            }

            val speed = walkSpeed * (if (isRunning) runMultiplier else 1f)
            val dx = moveX * speed * dt
            val dy = moveY * speed * dt

            // Axis-separated sliding collision
            val halfW = 5f
            val halfH = 5f
            if (!world.checkRectCollision(x + dx, y, halfW, halfH)) {
                x += dx
            }
            if (!world.checkRectCollision(x, y + dy, halfW, halfH)) {
                y += dy
            }

            animTimer += dt * (if (isRunning) 9f else 6f)
        } else {
            animTimer = 0f
        }
    }

    fun triggerAttack(): Boolean {
        if (isDead || attackCooldown > 0f || stamina < 6f) return false
        attackTimer = 0.20f
        attackCooldown = 0.36f
        stamina = (stamina - 6f).coerceAtLeast(0f)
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
            xpToNextLevel = (xpToNextLevel * 1.45f).toInt()
            maxHp += 15
            hp = maxHp
            maxStamina += 10f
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
        hp = (maxHp * 0.75f).toInt().coerceAtLeast(30)
        stamina = maxStamina
        isDead = false
        invulnTimer = 1.2f
    }

    fun render(canvas: Canvas, atlas: SpriteAtlas, camX: Float, camY: Float, paint: Paint) {
        if (invulnTimer > 0f && ((invulnTimer * 16).toInt() % 2 == 0)) {
            return // Blink on hit invulnerability
        }

        val stepFrame = if (!isMoving) 0 else ((animTimer.toInt() % 2) + 1)
        val spriteId = when (facing) {
            0 -> SpriteAtlas.PLAYER_DOWN_0 + stepFrame
            1 -> SpriteAtlas.PLAYER_UP_0 + stepFrame
            2 -> SpriteAtlas.PLAYER_RIGHT_0 + stepFrame
            else -> SpriteAtlas.PLAYER_LEFT_0 + stepFrame
        }

        val sx = (x - camX - 8f).toInt()
        val sy = (y - camY - 11f).toInt()
        dstRect.set(sx, sy, sx + 16, sy + 16)
        canvas.drawBitmap(atlas.bitmap, atlas.getSourceRect(spriteId), dstRect, paint)

        // Lightweight melee swing arc visual
        if (attackTimer > 0f) {
            val cx = x - camX
            val cy = y - camY - 2f
            when (facing) {
                0 -> canvas.drawArc(cx - 12f, cy - 4f, cx + 12f, cy + 16f, 20f, 140f, false, slashPaint)
                1 -> canvas.drawArc(cx - 12f, cy - 16f, cx + 12f, cy + 4f, 200f, 140f, false, slashPaint)
                2 -> canvas.drawArc(cx - 4f, cy - 12f, cx + 16f, cy + 12f, -70f, 140f, false, slashPaint)
                else -> canvas.drawArc(cx - 16f, cy - 12f, cx + 4f, cy + 12f, 110f, 140f, false, slashPaint)
            }
        }
    }
}
