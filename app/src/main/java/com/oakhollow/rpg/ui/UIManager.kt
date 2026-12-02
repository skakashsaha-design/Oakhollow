package com.oakhollow.rpg.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.entities.Player
import com.oakhollow.rpg.graphics.Renderer3D
import com.oakhollow.rpg.graphics.SpriteAtlas
import com.oakhollow.rpg.systems.DialogueSystem
import com.oakhollow.rpg.systems.GameSettings
import com.oakhollow.rpg.systems.InventoryManager
import com.oakhollow.rpg.systems.ItemManager
import com.oakhollow.rpg.systems.KeyMapper
import com.oakhollow.rpg.systems.MappedAction
import com.oakhollow.rpg.systems.QuestManager
import com.oakhollow.rpg.systems.QuestStatus

enum class ScreenState {
    TITLE,
    PLAYING,
    INVENTORY,
    SHOP,
    QUESTS,
    MAP,
    PAUSE,
    SETTINGS,
    GAME_OVER
}

enum class SettingsTab(val label: String) {
    AUDIO("Audio"),
    GRAPHICS("Graphics"),
    CONTROLS("Controls"),
    KEY_MAPPER("Android Keys")
}

/**
 * High-contrast, non-overlapping landscape RPG UI & HUD system.
 * Uses pre-allocated Paint/Rect primitives (zero per-frame GC churn on 1 GB RAM devices)
 * and renders a live 3D Crystal Emblem on the Title Screen via Renderer3D.
 */
class UIManager {

    private val panelBg = Paint().apply { color = Color.argb(242, 13, 18, 24) }
    private val panelHeaderBg = Paint().apply { color = Color.rgb(24, 34, 44) }
    private val panelBorder = Paint().apply {
        color = Color.rgb(174, 146, 86)
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
    }
    private val innerBorder = Paint().apply {
        color = Color.rgb(52, 68, 82)
        style = Paint.Style.STROKE
        strokeWidth = 1f
    }
    private val slotBg = Paint().apply { color = Color.rgb(26, 34, 42) }
    private val slotSelected = Paint().apply {
        color = Color.rgb(232, 192, 86)
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
    }
    private val barBg = Paint().apply { color = Color.rgb(18, 22, 26) }
    private val hpFill = Paint().apply { color = Color.rgb(188, 52, 54) }
    private val stamFill = Paint().apply { color = Color.rgb(64, 168, 98) }
    private val xpFill = Paint().apply { color = Color.rgb(212, 174, 62) }

    private val btnFill = Paint().apply { color = Color.rgb(34, 44, 54) }
    private val btnAccent = Paint().apply { color = Color.rgb(64, 114, 72) }

    private val textPaint = Paint().apply {
        color = Color.rgb(240, 236, 224)
        textSize = 9f
        isAntiAlias = false
    }
    private val subTextPaint = Paint().apply {
        color = Color.rgb(174, 186, 194)
        textSize = 8f
        isAntiAlias = false
    }
    private val goldTextPaint = Paint().apply {
        color = Color.rgb(242, 206, 92)
        textSize = 8.5f
        isAntiAlias = false
    }
    private val titlePaint = Paint().apply {
        color = Color.rgb(242, 218, 148)
        textSize = 20f
        textAlign = Paint.Align.CENTER
        isAntiAlias = false
    }
    private val iconDst = Rect()
    private val bitmapPaint = Paint().apply { isFilterBitmap = false }

    var selectedInventoryIndex: Int = 0
    var activeSettingsTab: SettingsTab = SettingsTab.AUDIO
    var shopBuyMode: Boolean = true
    var selectedShopIndex: Int = 0
    var currentShopTitle: String = "Merchant Bram's Goods"
    var currentShopStock: List<String> = ItemManager.OAKHOLLOW_SHOP_STOCK

    fun renderHud(
        canvas: Canvas,
        player: Player,
        inventory: InventoryManager,
        quests: QuestManager,
        areaName: String,
        timeText: String,
        toastMessage: String?,
        dialogue: DialogueSystem
    ) {
        // Top-left hero plaque (6..160, 6..52)
        drawFramedPanel(canvas, 6f, 6f, 160f, 52f)
        canvas.drawRect(7f, 7f, 159f, 19f, panelHeaderBg)

        textPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("${player.name}  Lv.${player.level}", 12f, 16f, textPaint)
        goldTextPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("${player.gold}G", 154f, 16f, goldTextPaint)
        goldTextPaint.textAlign = Paint.Align.LEFT

        drawBar(canvas, 12f, 22f, 92f, 6f, player.hp.toFloat() / player.maxHp.coerceAtLeast(1), hpFill)
        subTextPaint.draw(canvas, "${player.hp}/${player.maxHp}", 108f, 28f)
        drawBar(canvas, 12f, 30f, 92f, 5f, player.stamina / player.maxStamina.coerceAtLeast(1f), stamFill)
        subTextPaint.draw(canvas, "ATK ${player.totalAttack}", 108f, 36f)
        drawBar(canvas, 12f, 37f, 92f, 4f, player.xp.toFloat() / player.xpToNextLevel.coerceAtLeast(1), xpFill)
        subTextPaint.draw(canvas, "DEF ${player.totalDefense}", 108f, 44f)

        val weaponName = inventory.equippedWeaponId?.let { ItemManager.get(it)?.name } ?: "Unarmed"
        subTextPaint.draw(canvas, "Wpn: $weaponName", 12f, 49f)

        // Top-center area + quest tracker (166..330, 6..43)
        drawFramedPanel(canvas, 166f, 6f, 330f, 24f)
        subTextPaint.draw(canvas, "$areaName · $timeText", 172f, 18f)

        val q = quests.getPrimaryTrackedQuest()
        if (q != null) {
            val statusTxt = when (q.status) {
                QuestStatus.AVAILABLE -> "Quest: Talk to ${q.giverName}"
                QuestStatus.ACTIVE -> "${q.title}: ${q.progress}/${q.targetCount}"
                QuestStatus.READY_TO_TURN_IN -> "Return to ${q.giverName}!"
                QuestStatus.COMPLETED -> "All tracked quests clear!"
            }
            canvas.drawRect(166f, 26f, 330f, 42f, panelBg)
            canvas.drawRect(166f, 26f, 330f, 42f, innerBorder)
            goldTextPaint.draw(canvas, statusTxt, 172f, 37f)
        }

        // Toast banner cleanly below HUD (y=55..71)
        if (!toastMessage.isNullOrEmpty()) {
            drawFramedPanel(canvas, 130f, 55f, 350f, 71f)
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(toastMessage, 240f, 66f, textPaint)
            textPaint.textAlign = Paint.Align.LEFT
        }

        // Dialogue overlay (touch controls hidden -> zero overlap)
        if (dialogue.isOpen) {
            drawFramedPanel(canvas, 32f, 180f, 448f, 258f)
            canvas.drawRect(33f, 181f, 447f, 199f, panelHeaderBg)
            goldTextPaint.draw(canvas, dialogue.speaker, 44f, 193f)
            drawWrappedText(canvas, dialogue.currentLine, 44f, 212f, 392f, 12f, textPaint)
            subTextPaint.textAlign = Paint.Align.RIGHT
            val prompt = if (dialogue.hasMoreLines) "Tap anywhere to continue >" else "Tap anywhere to close"
            canvas.drawText(prompt, 438f, 250f, subTextPaint)
            subTextPaint.textAlign = Paint.Align.LEFT
        }
    }

    fun renderTitleScreen(canvas: Canvas, hasSave: Boolean, renderer3D: Renderer3D, enable3D: Boolean) {
        canvas.drawColor(Color.argb(185, 8, 12, 16))
        drawFramedPanel(canvas, 96f, 22f, 384f, 248f)
        canvas.drawRect(97f, 23f, 383f, 94f, panelHeaderBg)

        if (enable3D) {
            renderer3D.drawRotating3DCrystal(canvas, 132f, 56f, 16f, Color.rgb(66, 216, 178))
            renderer3D.drawRotating3DCrystal(canvas, 348f, 56f, 16f, Color.rgb(66, 216, 178))
        }

        canvas.drawText("OAKHOLLOW", 240f, 58f, titlePaint)
        subTextPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("3D Depth Open-World Android RPG · 8 Regions", 240f, 76f, subTextPaint)
        subTextPaint.textAlign = Paint.Align.LEFT

        if (hasSave) {
            drawButton(canvas, 165f, 108f, 150f, 24f, "Continue Adventure", true)
        }
        drawButton(canvas, 165f, 138f, 150f, 24f, "New Adventure", !hasSave)
        drawButton(canvas, 165f, 168f, 150f, 24f, "Settings & Android Keys", false)

        subTextPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("Android 8.1+ (API 27) · Landscape · 1 GB RAM Optimized", 240f, 216f, subTextPaint)
        goldTextPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("Offline Native Engine · 5 Enemies · 4 Wild Fauna · 7 NPCs", 240f, 232f, goldTextPaint)
        subTextPaint.textAlign = Paint.Align.LEFT
        goldTextPaint.textAlign = Paint.Align.LEFT
    }

    fun renderShopModal(
        canvas: Canvas,
        atlas: SpriteAtlas,
        player: Player,
        inventory: InventoryManager
    ) {
        canvas.drawColor(Color.argb(175, 8, 10, 14))
        drawFramedPanel(canvas, 44f, 18f, 436f, 252f)
        canvas.drawRect(45f, 19f, 435f, 40f, panelHeaderBg)

        textPaint.draw(canvas, currentShopTitle, 58f, 33f)
        goldTextPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("Gold: ${player.gold}G", 368f, 33f, goldTextPaint)
        goldTextPaint.textAlign = Paint.Align.LEFT
        drawButton(canvas, 380f, 24f, 46f, 16f, "Close", false)

        drawButton(canvas, 58f, 44f, 82f, 16f, "Buy Goods", shopBuyMode)
        drawButton(canvas, 146f, 44f, 82f, 16f, "Sell Bag", !shopBuyMode)

        val itemCount = if (shopBuyMode) currentShopStock.size else inventory.slots.size.coerceAtMost(6)
        if (selectedShopIndex >= itemCount) selectedShopIndex = (itemCount - 1).coerceAtLeast(0)

        for (i in 0 until 6) {
            val ry = 68f + i * 24f
            canvas.drawRect(58f, ry, 270f, ry + 21f, slotBg)
            if (i == selectedShopIndex && i < itemCount) {
                canvas.drawRect(58f, ry, 270f, ry + 21f, slotSelected)
            }
            if (i < itemCount) {
                val itemId = if (shopBuyMode) currentShopStock[i] else inventory.slots[i].itemId
                val def = ItemManager.get(itemId)
                if (def != null) {
                    iconDst.set(62, (ry + 3).toInt(), 78, (ry + 19).toInt())
                    canvas.drawBitmap(atlas.bitmap, atlas.getSourceRect(def.iconSpriteId), iconDst, bitmapPaint)
                    val qtyPrefix = if (!shopBuyMode && inventory.slots[i].quantity > 1) {
                        "x${inventory.slots[i].quantity} "
                    } else ""
                    textPaint.draw(canvas, "$qtyPrefix${def.name}", 82f, ry + 14f)
                    val price = if (shopBuyMode) def.value else (def.value / 2).coerceAtLeast(2)
                    goldTextPaint.textAlign = Paint.Align.RIGHT
                    canvas.drawText("${price}G", 264f, ry + 14f, goldTextPaint)
                    goldTextPaint.textAlign = Paint.Align.LEFT
                }
            }
        }

        // Right inspector panel
        canvas.drawRect(284f, 68f, 422f, 204f, slotBg)
        canvas.drawRect(284f, 68f, 422f, 204f, innerBorder)
        if (itemCount > 0 && selectedShopIndex in 0 until itemCount) {
            val itemId = if (shopBuyMode) currentShopStock[selectedShopIndex] else inventory.slots[selectedShopIndex].itemId
            val def = ItemManager.get(itemId)
            if (def != null) {
                textPaint.draw(canvas, def.name, 292f, 86f)
                subTextPaint.draw(canvas, def.type.name, 292f, 100f)
                drawWrappedText(canvas, def.description, 292f, 118f, 122f, 12f, subTextPaint)
                val price = if (shopBuyMode) def.value else (def.value / 2).coerceAtLeast(2)
                val label = if (shopBuyMode) "Cost: ${price}G" else "Sell for: ${price}G"
                goldTextPaint.draw(canvas, label, 292f, 192f)
            }
        } else {
            subTextPaint.draw(canvas, "No items available.", 292f, 92f)
        }

        val actionText = if (shopBuyMode) "Buy Selected" else "Sell Selected"
        drawButton(canvas, 284f, 214f, 138f, 22f, actionText, true)
    }

    fun renderInventoryModal(
        canvas: Canvas,
        atlas: SpriteAtlas,
        player: Player,
        inventory: InventoryManager
    ) {
        canvas.drawColor(Color.argb(170, 8, 10, 14))
        drawFramedPanel(canvas, 44f, 20f, 436f, 250f)
        textPaint.draw(canvas, "INVENTORY & EQUIPMENT", 56f, 36f)
        drawButton(canvas, 380f, 26f, 46f, 16f, "Close", false)

        val startX = 56f
        val startY = 46f
        val cellSize = 32f
        val gap = 4f

        for (i in 0 until GameConfig.MAX_INVENTORY_SLOTS) {
            val col = i % 4
            val row = i / 4
            val cx = startX + col * (cellSize + gap)
            val cy = startY + row * (cellSize + gap)
            canvas.drawRect(cx, cy, cx + cellSize, cy + cellSize, slotBg)
            if (i == selectedInventoryIndex) {
                canvas.drawRect(cx, cy, cx + cellSize, cy + cellSize, slotSelected)
            }

            if (i < inventory.slots.size) {
                val slot = inventory.slots[i]
                val def = ItemManager.get(slot.itemId)
                if (def != null) {
                    iconDst.set((cx + 4).toInt(), (cy + 4).toInt(), (cx + 28).toInt(), (cy + 28).toInt())
                    canvas.drawBitmap(atlas.bitmap, atlas.getSourceRect(def.iconSpriteId), iconDst, bitmapPaint)
                    if (slot.quantity > 1) {
                        subTextPaint.draw(canvas, "x${slot.quantity}", cx + 16f, cy + 30f)
                    }
                }
            }
        }

        val rx = 216f
        textPaint.draw(canvas, "${player.name} Lv.${player.level} · ATK ${player.totalAttack} DEF ${player.totalDefense}", rx, 54f)
        val wpn = inventory.equippedWeaponId?.let { ItemManager.get(it)?.name } ?: "None"
        val arm = inventory.equippedArmorId?.let { ItemManager.get(it)?.name } ?: "None"
        subTextPaint.draw(canvas, "Wpn: $wpn | Arm: $arm", rx, 72f)
        drawButton(canvas, rx, 82f, 88f, 16f, "Unequip Wpn", false)
        drawButton(canvas, rx + 96f, 82f, 88f, 16f, "Unequip Arm", false)

        canvas.drawRect(rx, 108f, 424f, 204f, slotBg)
        if (selectedInventoryIndex in inventory.slots.indices) {
            val slot = inventory.slots[selectedInventoryIndex]
            val def = ItemManager.get(slot.itemId)
            if (def != null) {
                textPaint.draw(canvas, def.name, rx + 8f, 124f)
                drawWrappedText(canvas, def.description, rx + 8f, 140f, 192f, 11f, subTextPaint)
                goldTextPaint.draw(canvas, "Value: ${def.value}G", rx + 8f, 194f)
            }
        } else {
            subTextPaint.draw(canvas, "Empty slot", rx + 8f, 128f)
        }

        drawButton(canvas, rx, 214f, 96f, 22f, "Use / Equip", true)
        drawButton(canvas, rx + 106f, 214f, 96f, 22f, "Drop Item", false)
    }

    fun renderQuestsModal(canvas: Canvas, quests: QuestManager) {
        canvas.drawColor(Color.argb(175, 8, 10, 14))
        drawFramedPanel(canvas, 54f, 14f, 426f, 256f)
        canvas.drawRect(55f, 15f, 425f, 36f, panelHeaderBg)
        textPaint.draw(canvas, "QUEST JOURNAL (OAKHOLLOW & OUTPOST)", 66f, 29f)
        drawButton(canvas, 368f, 19f, 46f, 15f, "Close", false)

        var y = 49f
        for (q in quests.quests) {
            val badge = when (q.status) {
                QuestStatus.AVAILABLE -> "[Talk: ${q.giverName}]"
                QuestStatus.ACTIVE -> "[${q.progress}/${q.targetCount}]"
                QuestStatus.READY_TO_TURN_IN -> "[Return to ${q.giverName}!]"
                QuestStatus.COMPLETED -> "[Completed]"
            }
            val titleColor = when (q.status) {
                QuestStatus.READY_TO_TURN_IN -> Color.rgb(112, 232, 146)
                QuestStatus.COMPLETED -> Color.rgb(138, 146, 152)
                else -> Color.rgb(242, 218, 148)
            }
            textPaint.color = titleColor
            canvas.drawText("${q.title}  $badge", 66f, y, textPaint)
            textPaint.color = Color.rgb(240, 236, 224)

            y += 10.5f
            y = drawWrappedText(canvas, q.description, 66f, y, 348f, 9.5f, subTextPaint)
            val rewardTxt = "Reward: ${q.rewardXp} XP, ${q.rewardGold}G" +
                (q.rewardItemId?.let { ", ${ItemManager.get(it)?.name ?: it}" } ?: "")
            goldTextPaint.draw(canvas, rewardTxt, 66f, y + 1f)
            y += 13f
        }
    }

    fun renderPauseModal(canvas: Canvas) {
        canvas.drawColor(Color.argb(170, 8, 10, 14))
        drawFramedPanel(canvas, 140f, 34f, 340f, 236f)
        canvas.drawRect(141f, 35f, 339f, 56f, panelHeaderBg)
        textPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("GAME PAUSED", 240f, 49f, textPaint)
        textPaint.textAlign = Paint.Align.LEFT

        drawButton(canvas, 170f, 66f, 140f, 24f, "Resume", true)
        drawButton(canvas, 170f, 96f, 140f, 24f, "Save Progress", false)
        drawButton(canvas, 170f, 126f, 140f, 24f, "Load Saved Game", false)
        drawButton(canvas, 170f, 156f, 140f, 24f, "Settings & Android Keys", false)
        drawButton(canvas, 170f, 186f, 140f, 24f, "Quit to Title", false)
    }

    /**
     * Non-overlapping 4-tab Settings & Android Key Mapper screen inside 44..436, 18..252.
     */
    fun renderSettingsModal(canvas: Canvas, settings: GameSettings, keyMapper: KeyMapper) {
        canvas.drawColor(Color.argb(180, 8, 10, 14))
        drawFramedPanel(canvas, 44f, 18f, 436f, 252f)
        canvas.drawRect(45f, 19f, 435f, 43f, panelHeaderBg)

        textPaint.draw(canvas, "SETTINGS & ANDROID CONTROLS", 58f, 35f)
        drawButton(canvas, 376f, 24f, 48f, 18f, "Back", true)

        val tabWidth = 86f
        val tabGap = 6f
        val tabs = SettingsTab.values()
        for (i in tabs.indices) {
            val tx = 56f + i * (tabWidth + tabGap)
            drawButton(canvas, tx, 48f, tabWidth, 18f, tabs[i].label, activeSettingsTab == tabs[i])
        }

        when (activeSettingsTab) {
            SettingsTab.AUDIO -> {
                subTextPaint.draw(canvas, "Music Volume: ${(settings.musicVolume * 100).toInt()}%", 58f, 95f)
                drawButton(canvas, 310f, 82f, 46f, 20f, "-", false)
                drawButton(canvas, 364f, 82f, 46f, 20f, "+", false)

                subTextPaint.draw(canvas, "Sound FX Volume: ${(settings.sfxVolume * 100).toInt()}%", 58f, 127f)
                drawButton(canvas, 310f, 114f, 46f, 20f, "-", false)
                drawButton(canvas, 364f, 114f, 46f, 20f, "+", false)

                subTextPaint.draw(canvas, "Master Audio: ${if (settings.muted) "Muted" else "Active"}", 58f, 159f)
                drawButton(canvas, 310f, 146f, 100f, 20f, if (settings.muted) "Unmute All" else "Mute All", !settings.muted)

                subTextPaint.draw(canvas, "Procedural 8-Bit AudioTrack Music & SFX · < 9 KB RAM", 58f, 232f)
            }

            SettingsTab.GRAPHICS -> {
                subTextPaint.draw(canvas, "Target Frame Rate: ${settings.targetFps} FPS", 58f, 89f)
                drawButton(canvas, 310f, 76f, 100f, 19f, "Cycle 30/45/60", true)

                subTextPaint.draw(canvas, "3D Engine: ${if (settings.enable3DDepth) "OpenGL ES 2.0 + 3D" else "Flat 2D"}", 58f, 117f)
                drawButton(canvas, 310f, 104f, 100f, 19f, if (settings.enable3DDepth) "GLES 2.0" else "Flat 2D", settings.enable3DDepth)

                subTextPaint.draw(canvas, "Pixel Scaling: ${if (settings.pixelCrisp) "Crisp Nearest" else "Soft Smooth"}", 58f, 145f)
                drawButton(canvas, 310f, 132f, 100f, 19f, if (settings.pixelCrisp) "Crisp" else "Soft", settings.pixelCrisp)

                subTextPaint.draw(canvas, "Day / Night Tint: ${if (settings.dayNightTintEnabled) "On" else "Off"}", 58f, 173f)
                drawButton(canvas, 310f, 160f, 100f, 19f, if (settings.dayNightTintEnabled) "Enabled" else "Off", settings.dayNightTintEnabled)

                subTextPaint.draw(canvas, "Damage Popups: ${if (settings.showDamageNumbers) "On" else "Off"}", 58f, 201f)
                drawButton(canvas, 310f, 188f, 100f, 19f, if (settings.showDamageNumbers) "Enabled" else "Off", settings.showDamageNumbers)

                subTextPaint.draw(canvas, "480x270 Landscape RGB_565 · 3D Depth Optimized for 1 GB RAM", 58f, 234f)
            }

            SettingsTab.CONTROLS -> {
                subTextPaint.draw(canvas, "Touch Button Size: ${(settings.controlScale * 100).toInt()}%", 58f, 91f)
                drawButton(canvas, 310f, 78f, 46f, 20f, "-", false)
                drawButton(canvas, 364f, 78f, 46f, 20f, "+", false)

                subTextPaint.draw(canvas, "Touch Opacity: ${(settings.controlOpacity * 100).toInt()}%", 58f, 121f)
                drawButton(canvas, 310f, 108f, 46f, 20f, "-", false)
                drawButton(canvas, 364f, 108f, 46f, 20f, "+", false)

                subTextPaint.draw(canvas, "On-Screen D-Pad: ${if (settings.useDpadControls) "8-Way (Diagonals)" else "4-Way Cardinal"}", 58f, 151f)
                drawButton(canvas, 310f, 138f, 100f, 20f, if (settings.useDpadControls) "8-Way" else "4-Way", settings.useDpadControls)

                subTextPaint.draw(canvas, "Thumb Layout: ${if (settings.leftHandedLayout) "Left-Handed" else "Right-Handed"}", 58f, 181f)
                drawButton(canvas, 310f, 168f, 100f, 20f, "Swap Hands", settings.leftHandedLayout)

                subTextPaint.draw(canvas, "SurfaceView D-Pad + Android Gamepad/Hardware Keys", 58f, 232f)
            }

            SettingsTab.KEY_MAPPER -> {
                val actions = MappedAction.values()
                for (i in actions.indices) {
                    val action = actions[i]
                    val col = i / 6
                    val row = i % 6
                    val rx = 56f + col * 188f
                    val ry = 76f + row * 22f
                    val isBinding = keyMapper.awaitingRebind == action

                    subTextPaint.draw(canvas, action.label, rx, ry + 13f)
                    drawButton(canvas, rx + 94f, ry + 1f, 84f, 18f, keyMapper.getKeyLabel(action), isBinding)
                }

                drawButton(canvas, 56f, 218f, 108f, 20f, "Android Defaults", false)
                val hint = if (keyMapper.awaitingRebind != null) {
                    "Press Android Gamepad/D-Pad button (Back cancels)"
                } else {
                    "Tap a slot, then press Android D-Pad/Gamepad/Volume key"
                }
                subTextPaint.draw(canvas, hint, 172f, 231f)
            }
        }
    }

    fun renderGameOverModal(canvas: Canvas) {
        canvas.drawColor(Color.argb(180, 26, 10, 12))
        drawFramedPanel(canvas, 130f, 74f, 350f, 196f)
        textPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("YOU FELL IN BATTLE", 240f, 104f, textPaint)
        subTextPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("Oakhollow guards carried you back to the village.", 240f, 124f, subTextPaint)
        textPaint.textAlign = Paint.Align.LEFT
        subTextPaint.textAlign = Paint.Align.LEFT
        drawButton(canvas, 170f, 146f, 140f, 26f, "Respawn in Village", true)
    }

    fun inRect(vx: Float, vy: Float, x: Float, y: Float, w: Float, h: Float): Boolean {
        return vx in x..(x + w) && vy in y..(y + h)
    }

    private fun drawFramedPanel(canvas: Canvas, l: Float, t: Float, r: Float, b: Float) {
        canvas.drawRect(l, t, r, b, panelBg)
        canvas.drawRect(l, t, r, b, panelBorder)
        canvas.drawRect(l + 2f, t + 2f, r - 2f, b - 2f, innerBorder)
    }

    private fun drawBar(canvas: Canvas, x: Float, y: Float, w: Float, h: Float, ratio: Float, fill: Paint) {
        canvas.drawRect(x, y, x + w, y + h, barBg)
        val clamped = ratio.coerceIn(0f, 1f)
        if (clamped > 0f) {
            canvas.drawRect(x, y, x + w * clamped, y + h, fill)
        }
    }

    private fun drawButton(canvas: Canvas, x: Float, y: Float, w: Float, h: Float, label: String, accent: Boolean) {
        canvas.drawRect(x, y, x + w, y + h, if (accent) btnAccent else btnFill)
        canvas.drawRect(x, y, x + w, y + h, panelBorder)
        textPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(label, x + w * 0.5f, y + h * 0.67f, textPaint)
        textPaint.textAlign = Paint.Align.LEFT
    }

    private fun Paint.draw(canvas: Canvas, text: String, x: Float, y: Float) {
        canvas.drawText(text, x, y, this)
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        lineHeight: Float,
        paint: Paint
    ): Float {
        val words = text.split(" ")
        val line = StringBuilder()
        var y = startY
        for (word in words) {
            val test = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(test) > maxWidth && line.isNotEmpty()) {
                canvas.drawText(line.toString(), x, y, paint)
                line.clear()
                line.append(word)
                y += lineHeight
            } else {
                line.clear()
                line.append(test)
            }
        }
        if (line.isNotEmpty()) {
            canvas.drawText(line.toString(), x, y, paint)
            y += lineHeight
        }
        return y
    }
}
