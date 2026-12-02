package com.oakhollow.rpg.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/**
 * Lightweight custom Android [View] HUD overlay rendered above the SurfaceView / GL layers.
 * Displays persistent Health, Stamina, and Mana bars with zero per-frame allocations
 * and only invalidates when vitals, player level/gold, or visibility actually change.
 */
class GameHUD(context: Context) : View(context) {

    private var heroName: String = "Rowan"
    private var heroLevel: Int = 1
    private var heroGold: Int = 45
    private var hp: Int = 115
    private var maxHp: Int = 115
    private var stamina: Int = 100
    private var maxStamina: Int = 100
    private var mana: Int = 60
    private var maxMana: Int = 60

    private var hpStr: String = "HP 115/115"
    private var stStr: String = "ST 100/100"
    private var mpStr: String = "MP 60/60"
    private var headerLeftStr: String = "Rowan Lv.1"
    private var headerRightStr: String = "45G"

    private val density = context.resources.displayMetrics.density

    private val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(232, 13, 18, 24)
    }
    private val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(24, 34, 44)
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(174, 146, 86)
        style = Paint.Style.STROKE
        strokeWidth = (1.4f * density).coerceAtLeast(1.5f)
    }
    private val innerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(52, 68, 82)
        style = Paint.Style.STROKE
        strokeWidth = (0.9f * density).coerceAtLeast(1f)
    }
    private val trackPaint = Paint().apply {
        color = Color.rgb(18, 22, 26)
    }
    private val hpFillPaint = Paint().apply {
        color = Color.rgb(196, 54, 58)
    }
    private val staminaFillPaint = Paint().apply {
        color = Color.rgb(64, 174, 102)
    }
    private val manaFillPaint = Paint().apply {
        color = Color.rgb(62, 148, 232)
    }

    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(240, 236, 224)
        textSize = 11.5f * density
        isFakeBoldText = true
    }
    private val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(242, 206, 92)
        textSize = 11f * density
        textAlign = Paint.Align.RIGHT
        isFakeBoldText = true
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(220, 226, 232)
        textSize = 9.5f * density
    }

    private val panelRect = RectF()
    private val headerRect = RectF()
    private val barRect = RectF()
    private val fillRect = RectF()

    init {
        setWillNotDraw(false)
        isClickable = false
        isFocusable = false
    }

    /**
     * Thread-safe vitals sync called from the game loop; triggers [postInvalidate]
     * strictly when any rendered value changes to avoid idle CPU/GPU overhead.
     */
    fun syncVitals(
        name: String,
        level: Int,
        gold: Int,
        currentHp: Int,
        maxHpVal: Int,
        currentStamina: Int,
        maxStaminaVal: Int,
        currentMana: Int,
        maxManaVal: Int
    ) {
        val safeMaxHp = maxHpVal.coerceAtLeast(1)
        val safeMaxSt = maxStaminaVal.coerceAtLeast(1)
        val safeMaxMp = maxManaVal.coerceAtLeast(1)

        if (heroName == name &&
            heroLevel == level &&
            heroGold == gold &&
            hp == currentHp &&
            maxHp == safeMaxHp &&
            stamina == currentStamina &&
            maxStamina == safeMaxSt &&
            mana == currentMana &&
            maxMana == safeMaxMp
        ) {
            return
        }

        heroName = name
        heroLevel = level
        heroGold = gold
        hp = currentHp.coerceIn(0, safeMaxHp)
        maxHp = safeMaxHp
        stamina = currentStamina.coerceIn(0, safeMaxSt)
        maxStamina = safeMaxSt
        mana = currentMana.coerceIn(0, safeMaxMp)
        maxMana = safeMaxMp

        headerLeftStr = "$heroName Lv.$heroLevel"
        headerRightStr = "${heroGold}G"
        hpStr = "HP $hp/$maxHp"
        stStr = "ST $stamina/$maxStamina"
        mpStr = "MP $mana/$maxMana"

        postInvalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 4f || h <= 4f) return

        val pad = 2f * density
        val radius = 4f * density
        panelRect.set(pad, pad, w - pad, h - pad)
        canvas.drawRoundRect(panelRect, radius, radius, panelPaint)

        val headerH = h * 0.27f
        headerRect.set(pad + 1f, pad + 1f, w - pad - 1f, headerH)
        canvas.drawRoundRect(headerRect, radius * 0.6f, radius * 0.6f, headerPaint)

        canvas.drawRoundRect(panelRect, radius, radius, borderPaint)
        panelRect.inset(2f * density, 2f * density)
        canvas.drawRoundRect(panelRect, radius * 0.7f, radius * 0.7f, innerBorderPaint)

        // Header Text
        val textPadX = 8f * density
        val headerBaseY = headerH * 0.76f
        titlePaint.textSize = (h * 0.145f).coerceIn(9f * density, 13f * density)
        goldPaint.textSize = titlePaint.textSize * 0.95f
        canvas.drawText(headerLeftStr, textPadX, headerBaseY, titlePaint)
        canvas.drawText(headerRightStr, w - textPadX, headerBaseY, goldPaint)

        // 3 Persistent Bars: Health, Stamina, Mana
        val barsTop = headerH + 4f * density
        val availH = (h - barsTop - 5f * density).coerceAtLeast(18f)
        val rowH = availH / 3f
        val barH = (rowH * 0.62f).coerceAtLeast(5f)
        val barW = (w * 0.54f).coerceAtLeast(36f)
        val barLeft = textPadX
        val labelX = barLeft + barW + 6f * density
        labelPaint.textSize = (rowH * 0.66f).coerceIn(8f * density, 11f * density)

        drawHudBar(
            canvas = canvas,
            left = barLeft,
            top = barsTop + (rowH - barH) * 0.5f,
            width = barW,
            height = barH,
            ratio = hp.toFloat() / maxHp.toFloat(),
            fillPaint = hpFillPaint,
            label = hpStr,
            labelX = labelX
        )
        drawHudBar(
            canvas = canvas,
            left = barLeft,
            top = barsTop + rowH + (rowH - barH) * 0.5f,
            width = barW,
            height = barH,
            ratio = stamina.toFloat() / maxStamina.toFloat(),
            fillPaint = staminaFillPaint,
            label = stStr,
            labelX = labelX
        )
        drawHudBar(
            canvas = canvas,
            left = barLeft,
            top = barsTop + rowH * 2f + (rowH - barH) * 0.5f,
            width = barW,
            height = barH,
            ratio = mana.toFloat() / maxMana.toFloat(),
            fillPaint = manaFillPaint,
            label = mpStr,
            labelX = labelX
        )
    }

    private fun drawHudBar(
        canvas: Canvas,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        ratio: Float,
        fillPaint: Paint,
        label: String,
        labelX: Float
    ) {
        barRect.set(left, top, left + width, top + height)
        canvas.drawRect(barRect, trackPaint)
        val clamped = ratio.coerceIn(0f, 1f)
        if (clamped > 0f) {
            fillRect.set(left, top, left + width * clamped, top + height)
            canvas.drawRect(fillRect, fillPaint)
        }
        canvas.drawRect(barRect, innerBorderPaint)
        canvas.drawText(label, labelX, top + height * 0.88f, labelPaint)
    }
}
