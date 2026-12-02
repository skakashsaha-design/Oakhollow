package com.oakhollow.rpg.entities

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.oakhollow.rpg.graphics.Renderer3D
import com.oakhollow.rpg.graphics.SpriteAtlas
import com.oakhollow.rpg.systems.AabbCollider
import com.oakhollow.rpg.systems.CollisionManager
import com.oakhollow.rpg.systems.SkillManager
import com.oakhollow.rpg.systems.WeaponStyle
import com.oakhollow.rpg.world.WorldManager
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

class Player {
    var name: String = "Rowan"
    var x: Float = 36f * 16f + 8f
    var y: Float = 114f * 16f + 8f

    var level: Int = 1
    var xp: Int = 0
    var xpToNextLevel: Int = 100
    var gold: Int = 45

    var baseMaxHp: Int = 115
    var maxHp: Int = 115
    var hp: Int = 115

    var baseMaxMana: Int = 60
    var maxMana: Int = 60
    var mana: Int = 60
    private var manaRegenAccum: Float = 0f

    var baseMaxStamina: Float = 100f
    var maxStamina: Float = 100f
    var stamina: Float = 100f

    var baseAttack: Int = 7
    var baseDefense: Int = 2
    var bonusAttack: Int = 0
    var bonusDefense: Int = 0
    var bonusSpeed: Float = 0f

    // Skill-derived modifiers synced from SkillManager
    var skillMeleeBonus: Int = 0
    var skillArcheryBonus: Int = 0
    var skillDefenseBonus: Int = 0
    var skillHpBonus: Int = 0
    var skillManaBonus: Int = 0
    var skillStaminaBonus: Float = 0f
    var skillSpeedBonus: Float = 0f

    var walkSpeed: Float = 68f
    var runMultiplier: Float = 1.55f

    // 0 = Down, 1 = Up, 2 = Right, 3 = Left
    var facing: Int = 0
    var isMoving: Boolean = false
    var isRunning: Boolean = false
    var isSwimming: Boolean = false
    var isSailing: Boolean = false
    var isMounted: Boolean = false
    var mountOwned: Boolean = false

    var shieldTimer: Float = 0f
    var dodgeTimer: Float = 0f
    var dodgeCooldown: Float = 0f
    private var dodgeDirX: Float = 0f
    private var dodgeDirY: Float = 1f

    var animTimer: Float = 0f
    var attackTimer: Float = 0f
    var attackCooldown: Float = 0f
    var activeWeaponStyle: WeaponStyle = WeaponStyle.SWORD
    var invulnTimer: Float = 0f
    var dustTimer: Float = 0f
    var isDead: Boolean = false
    var lastTouchedCollider: AabbCollider? = null
    private val resolvedPos = FloatArray(2)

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

    val totalAttack: Int
        get() = baseAttack + bonusAttack + if (activeWeaponStyle == WeaponStyle.BOW) skillArcheryBonus else skillMeleeBonus

    val totalDefense: Int
        get() = baseDefense + bonusDefense + skillDefenseBonus + if (shieldTimer > 0f) 6 else 0

    fun syncSkills(skills: SkillManager) {
        skillMeleeBonus = skills.meleeBonus()
        skillArcheryBonus = skills.archeryBonus()
        skillDefenseBonus = skills.defenseBonus()
        skillHpBonus = skills.bonusHp()
        skillManaBonus = skills.bonusMana()
        skillStaminaBonus = skills.bonusStamina()
        skillSpeedBonus = skills.bonusMoveSpeed()
        maxHp = baseMaxHp + skillHpBonus
        hp = hp.coerceAtMost(maxHp)
        maxMana = baseMaxMana + skillManaBonus
        mana = mana.coerceAtMost(maxMana)
        maxStamina = baseMaxStamina + skillStaminaBonus
        stamina = stamina.coerceAtMost(maxStamina)
    }

    fun resetNewGame(spawnX: Float, spawnY: Float) {
        name = "Rowan"
        x = spawnX
        y = spawnY
        level = 1
        xp = 0
        xpToNextLevel = 100
        gold = 45
        baseMaxHp = 115
        maxHp = 115
        hp = 115
        baseMaxMana = 60
        maxMana = 60
        mana = 60
        baseMaxStamina = 100f
        maxStamina = 100f
        stamina = 100f
        baseAttack = 7
        baseDefense = 2
        bonusAttack = 0
        bonusDefense = 0
        bonusSpeed = 0f
        skillMeleeBonus = 0
        skillArcheryBonus = 0
        skillDefenseBonus = 0
        skillHpBonus = 0
        skillManaBonus = 0
        skillStaminaBonus = 0f
        skillSpeedBonus = 0f
        facing = 0
        isMoving = false
        isRunning = false
        isSwimming = false
        isSailing = false
        isMounted = false
        mountOwned = false
        shieldTimer = 0f
        dodgeTimer = 0f
        dodgeCooldown = 0f
        isDead = false
        attackTimer = 0f
        attackCooldown = 0f
        invulnTimer = 0f
        dustTimer = 0f
    }

    fun triggerDodge(): Boolean {
        if (isDead || isSailing || dodgeCooldown > 0f || dodgeTimer > 0f || stamina < 16f) return false
        stamina -= 16f
        dodgeTimer = 0.24f
        dodgeCooldown = 0.72f
        invulnTimer = invulnTimer.coerceAtLeast(0.26f)
        dodgeDirX = when (facing) { 2 -> 1f; 3 -> -1f; else -> 0f }
        dodgeDirY = when (facing) { 0 -> 1f; 1 -> -1f; else -> 0f }
        return true
    }

    fun toggleMount(isInterior: Boolean): String {
        if (isInterior) return "Cannot mount indoors."
        if (!mountOwned) return "Befriend/tame a wild Horse in Sunlit Farms first!"
        if (isSailing) return "Disembark boat before riding your steed."
        isMounted = !isMounted
        return if (isMounted) "Mounted your Eldorian steed!" else "Dismounted steed."
    }

    fun update(
        dt: Float,
        moveX: Float,
        moveY: Float,
        wantsRun: Boolean,
        world: WorldManager,
        renderer3D: Renderer3D,
        collisionManager: CollisionManager? = null
    ) {
        if (isDead) return
        lastTouchedCollider = null

        if (attackTimer > 0f) attackTimer = (attackTimer - dt).coerceAtLeast(0f)
        if (attackCooldown > 0f) attackCooldown = (attackCooldown - dt).coerceAtLeast(0f)
        if (invulnTimer > 0f) invulnTimer = (invulnTimer - dt).coerceAtLeast(0f)
        if (shieldTimer > 0f) shieldTimer = (shieldTimer - dt).coerceAtLeast(0f)
        if (dodgeCooldown > 0f) dodgeCooldown = (dodgeCooldown - dt).coerceAtLeast(0f)

        // Passive mana regeneration (~3 Mana per sec)
        if (mana < maxMana) {
            manaRegenAccum += dt * 3.0f
            if (manaRegenAccum >= 1f) {
                val add = manaRegenAccum.toInt()
                manaRegenAccum -= add
                mana = (mana + add).coerceAtMost(maxMana)
            }
        }

        if (world.isInterior && isMounted) {
            isMounted = false
        }

        val halfW = 4.5f
        val halfH = 4.5f
        val allowShallow = !isMounted
        val allowDeep = isSailing

        // Safety unstuck toward open neighbors using AABB CollisionManager or fallback
        val stuckNow = collisionManager?.checkEntityCollision(x, y, halfW, halfH, allowShallow, allowDeep, world)
            ?: world.checkRectCollision(x, y, halfW, halfH, allowShallow, allowDeep)
        if (stuckNow) {
            val offsets = floatArrayOf(4f, -4f, 8f, -8f, 12f, -12f)
            for (o in offsets) {
                val freeX = !(collisionManager?.checkEntityCollision(x + o, y, halfW, halfH, allowShallow, allowDeep, world)
                    ?: world.checkRectCollision(x + o, y, halfW, halfH, allowShallow, allowDeep))
                if (freeX) {
                    x += o; break
                }
                val freeY = !(collisionManager?.checkEntityCollision(x, y + o, halfW, halfH, allowShallow, allowDeep, world)
                    ?: world.checkRectCollision(x, y + o, halfW, halfH, allowShallow, allowDeep))
                if (freeY) {
                    y += o; break
                }
            }
        }

        // Dodge burst overrides standard movement briefly
        if (dodgeTimer > 0f) {
            dodgeTimer = (dodgeTimer - dt).coerceAtLeast(0f)
            val dSpd = 175f * dt
            if (collisionManager != null) {
                lastTouchedCollider = collisionManager.resolveMovement(
                    x, y, halfW, halfH, dodgeDirX * dSpd, dodgeDirY * dSpd, allowShallow, allowDeep, world, resolvedPos
                )
                x = resolvedPos[0]
                y = resolvedPos[1]
            } else {
                if (!world.checkRectCollision(x + dodgeDirX * dSpd, y, halfW, halfH, allowShallow, allowDeep)) {
                    x += dodgeDirX * dSpd
                }
                if (!world.checkRectCollision(x, y + dodgeDirY * dSpd, halfW, halfH, allowShallow, allowDeep)) {
                    y += dodgeDirY * dSpd
                }
            }
            return
        }

        val inWaterNow = world.isWaterAtWorld(x, y)
        isSwimming = inWaterNow && !isSailing

        val magSq = moveX * moveX + moveY * moveY
        isMoving = magSq > 0.02f

        if (isMoving && wantsRun && stamina > 3f && !isSailing) {
            isRunning = true
            val drain = if (isMounted) 12f else 22f
            stamina = (stamina - drain * dt).coerceAtLeast(0f)
        } else {
            isRunning = false
            stamina = (stamina + 22f * dt).coerceAtMost(maxStamina)
        }

        if (isMoving) {
            facing = if (abs(moveX) > abs(moveY)) {
                if (moveX >= 0f) 2 else 3
            } else {
                if (moveY >= 0f) 0 else 1
            }

            val mag = sqrt(magSq)
            val nx = if (mag > 1f) moveX / mag else moveX
            val ny = if (mag > 1f) moveY / mag else moveY

            val baseSpd = walkSpeed + bonusSpeed + skillSpeedBonus
            val modeMult = when {
                isSailing -> 1.48f
                isSwimming -> 0.56f
                isMounted -> if (isRunning) 1.85f else 1.52f
                isRunning -> runMultiplier
                else -> 1f
            }
            val speed = baseSpd * modeMult
            val dx = nx * speed * dt
            val dy = ny * speed * dt

            if (collisionManager != null) {
                lastTouchedCollider = collisionManager.resolveMovement(
                    x, y, halfW, halfH, dx, dy, allowShallow, allowDeep, world, resolvedPos
                )
                x = resolvedPos[0]
                y = resolvedPos[1]
            } else {
                if (!world.checkRectCollision(x + dx, y, halfW, halfH, allowShallow, allowDeep)) {
                    x += dx
                }
                if (!world.checkRectCollision(x, y + dy, halfW, halfH, allowShallow, allowDeep)) {
                    y += dy
                }
            }

            animTimer += dt * (if (isRunning || isMounted) 10f else 6.5f)
            if (isRunning || isMounted) {
                dustTimer -= dt
                if (dustTimer <= 0f) {
                    dustTimer = if (isSailing) 0.16f else 0.14f
                    val pCol = if (inWaterNow) Color.rgb(168, 224, 246) else Color.rgb(186, 174, 152)
                    renderer3D.spawnParticle(
                        wx = x - nx * 4f,
                        wy = y + 3f,
                        vz = 7f,
                        vx = -nx * 10f,
                        vy = -ny * 10f,
                        life = 0.30f,
                        color = pCol,
                        size = 2f
                    )
                }
            }
        } else {
            animTimer = 0f
        }
    }

    fun triggerAttack(style: WeaponStyle): Boolean {
        if (isDead || attackCooldown > 0f || stamina < 4f) return false
        activeWeaponStyle = style
        attackTimer = when (style) {
            WeaponStyle.DAGGER -> 0.18f
            WeaponStyle.HAMMER -> 0.30f
            else -> 0.24f
        }
        attackCooldown = when (style) {
            WeaponStyle.DAGGER -> 0.24f
            WeaponStyle.BOW -> 0.38f
            WeaponStyle.HAMMER -> 0.44f
            else -> 0.33f
        }
        stamina = (stamina - 4f).coerceAtLeast(0f)
        return true
    }

    fun takeDamage(rawDamage: Int): Int {
        if (isDead || invulnTimer > 0f) return 0
        val reduced = (rawDamage - totalDefense / 2).coerceAtLeast(1)
        hp = (hp - reduced).coerceAtLeast(0)
        invulnTimer = 0.65f
        if (hp == 0) {
            isDead = true
            isSailing = false
            isMounted = false
        }
        return reduced
    }

    fun heal(amount: Int): Int {
        if (isDead || amount <= 0) return 0
        val before = hp
        hp = (hp + amount).coerceAtMost(maxHp)
        return hp - before
    }

    fun restoreMana(amount: Int): Int {
        if (isDead || amount <= 0) return 0
        val before = mana
        mana = (mana + amount).coerceAtMost(maxMana)
        return mana - before
    }

    fun gainXp(amount: Int): Boolean {
        xp += amount
        var leveledUp = false
        while (xp >= xpToNextLevel) {
            xp -= xpToNextLevel
            level += 1
            xpToNextLevel = (xpToNextLevel * 1.38f).toInt()
            baseMaxHp += 16
            maxHp = baseMaxHp + skillHpBonus
            hp = maxHp
            baseMaxMana += 6
            maxMana = baseMaxMana + skillManaBonus
            mana = maxMana
            baseMaxStamina += 8f
            maxStamina = baseMaxStamina + skillStaminaBonus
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
        hp = (maxHp * 0.85f).toInt().coerceAtLeast(50)
        mana = maxMana
        stamina = maxStamina
        isDead = false
        isSailing = false
        isMounted = false
        invulnTimer = 1.4f
    }

    fun pushToDepthQueue(renderer3D: Renderer3D, camX: Float, camY: Float) {
        if (invulnTimer > 0f && ((invulnTimer * 16).toInt() % 2 == 0) && dodgeTimer <= 0f) {
            return
        }

        val spriteId = when {
            isSailing -> if (facing == 3) SpriteAtlas.PLAYER_BOAT_LEFT else SpriteAtlas.PLAYER_BOAT_RIGHT
            isMounted -> if (facing == 3) SpriteAtlas.PLAYER_MOUNT_LEFT else SpriteAtlas.PLAYER_MOUNT_RIGHT
            attackTimer > 0.08f -> when (facing) {
                0 -> SpriteAtlas.PLAYER_ATK_DOWN
                1 -> SpriteAtlas.PLAYER_ATK_UP
                2 -> SpriteAtlas.PLAYER_ATK_RIGHT
                else -> SpriteAtlas.PLAYER_ATK_LEFT
            }
            else -> {
                val stepFrame = if (!isMoving) 0 else ((animTimer.toInt() % 2) + 1)
                when (facing) {
                    0 -> SpriteAtlas.PLAYER_DOWN_0 + stepFrame
                    1 -> SpriteAtlas.PLAYER_UP_0 + stepFrame
                    2 -> SpriteAtlas.PLAYER_RIGHT_0 + stepFrame
                    else -> SpriteAtlas.PLAYER_LEFT_0 + stepFrame
                }
            }
        }

        val lunge = if (attackTimer > 0.12f) 2.5f else 0f
        val lx = when (facing) { 2 -> lunge; 3 -> -lunge; else -> 0f }
        val ly = when (facing) { 0 -> lunge; 1 -> -lunge; else -> 0f }
        val dodgeHop = if (dodgeTimer > 0f) -3.5f else 0f

        val sx = (x + lx - camX - 8f).toInt()
        val sy = (y + ly + dodgeHop - camY - (if (isSwimming) 9f else 12f)).toInt()

        renderer3D.pushSprite(
            sortY = y + 4f,
            spriteId = spriteId,
            screenX = sx,
            screenY = sy,
            width = 16,
            height = if (isSwimming) 12 else 16,
            hasShadow = !isSwimming && !isSailing
        )
    }

    fun renderAttackSlashOverlay(canvas: Canvas, camX: Float, camY: Float) {
        if (attackTimer <= 0f) return
        val progress = 1f - (attackTimer / 0.24f).coerceIn(0f, 1f)
        val cx = x - camX
        val cy = y - camY - 3f

        when (activeWeaponStyle) {
            WeaponStyle.BOW -> {
                slashPaint.color = Color.argb(215, 224, 194, 118)
                val ox = when (facing) { 2 -> 10f; 3 -> -10f; else -> 0f }
                val oy = when (facing) { 0 -> 10f; 1 -> -10f; else -> 0f }
                canvas.drawLine(cx, cy, cx + ox, cy + oy, slashPaint)
            }
            WeaponStyle.SPEAR -> {
                slashPaint.color = Color.argb(230, 220, 240, 255)
                val reach = 14f + progress * 12f
                val tx = cx + when (facing) { 2 -> reach; 3 -> -reach; else -> 0f }
                val ty = cy + when (facing) { 0 -> reach; 1 -> -reach; else -> 0f }
                canvas.drawLine(cx, cy, tx, ty, slashPaint)
            }
            WeaponStyle.MAGIC_FIRE, WeaponStyle.MAGIC_ICE, WeaponStyle.MAGIC_HEAL -> {
                val auraCol = when (activeWeaponStyle) {
                    WeaponStyle.MAGIC_FIRE -> Color.argb(190, 248, 128, 54)
                    WeaponStyle.MAGIC_ICE -> Color.argb(190, 108, 220, 252)
                    else -> Color.argb(190, 98, 238, 158)
                }
                slashPaint.color = auraCol
                canvas.drawCircle(cx, cy, 8f + progress * 7f, slashPaint)
            }
            else -> {
                slashPaint.color = when (activeWeaponStyle) {
                    WeaponStyle.AXE -> Color.argb(225, 252, 186, 108)
                    WeaponStyle.HAMMER -> Color.argb(225, 246, 138, 92)
                    WeaponStyle.DAGGER -> Color.argb(225, 178, 152, 246)
                    else -> Color.argb(215, 240, 246, 255)
                }
                val sweep = 135f * (0.45f + progress * 0.55f)
                when (facing) {
                    0 -> slashArcBounds.set(cx - 14f, cy - 4f, cx + 14f, cy + 18f)
                    1 -> slashArcBounds.set(cx - 14f, cy - 18f, cx + 14f, cy + 4f)
                    2 -> slashArcBounds.set(cx - 4f, cy - 14f, cx + 18f, cy + 14f)
                    else -> slashArcBounds.set(cx - 18f, cy - 14f, cx + 4f, cy + 14f)
                }
                val startAngle = when (facing) { 0 -> 20f; 1 -> 200f; 2 -> -65f; else -> 115f }
                canvas.drawArc(slashArcBounds, startAngle, sweep, false, slashTrailPaint)
                canvas.drawArc(slashArcBounds, startAngle + 10f, sweep * 0.78f, false, slashPaint)
            }
        }
    }
}
