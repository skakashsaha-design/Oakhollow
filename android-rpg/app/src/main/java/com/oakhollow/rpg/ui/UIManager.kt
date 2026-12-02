package com.oakhollow.rpg.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.entities.Player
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
    KEY_MAPPER("Key Mapper")
}

/**
 * Lightweight Canvas-drawn RPG HUD & non-overlapping landscape modal system.
 * Uses pre-allocated Paint/Rect objects so 1 GB RAM devices experience zero UI GC spikes.
 */
class UIManager {

    private val panelBg = Paint().apply { color = Color.argb(236, 16, 20, 22) }
    private val panelBorder = Paint().apply {
        color = Color.rgb(138, 122, 86)
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
    }
    private val slotBg = Paint().apply { color = Color.rgb(34, 40, 44) }
    private val slotSelected = Paint().apply {
        color = Color.rgb(218, 184, 88)
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
    }
    private val barBg = Paint().apply { color = Color.rgb(24, 24, 28) }
    private val hpFill = Paint().apply { color = Color.rgb(176, 48, 48) }
    private val stamFill = Paint().apply { color = Color.rgb(66, 152, 88) }
    private val xpFill = Paint().apply { color = Color.rgb(198, 164, 64) }

    private val btnFill = Paint().apply { color = Color.rgb(42, 50, 54) }
    private val btnAccent = Paint().apply { color = Color.rgb(74, 114, 68) }

    private val textPaint = Paint().apply {
        color = Color.rgb(236, 232, 220)
        textSize = 9f
        isAntiAlias = false
    }
    private val subTextPaint = Paint().apply {
        color = Color.rgb(172, 178, 174)
        textSize = 8f
        isAntiAlias = false
    }
    private val titlePaint = Paint().apply {
        color = Color.rgb(236, 214, 156)
        textSize = 20f
        textAlign = Paint.Align.CENTER
        isAntiAlias = false
    }
    private val iconDst = Rect()
    private val bitmapPaint = Paint().apply { isFilterBitmap = false }

    var selectedInventoryIndex: Int = 0
    var activeSettingsTab: SettingsTab = SettingsTab.AUDIO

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
        // Top-left status cluster (6..156, 6..50)
        canvas.drawRect(6f, 6f, 156f, 50f, panelBg)
        canvas.drawRect(6f, 6f, 156f, 50f, panelBorder)

        textPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("${player.name}  Lv.${player.level}", 12f, 16f, textPaint)
        subTextPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("${player.gold}G", 150f, 16f, subTextPaint)
        subTextPaint.textAlign = Paint.Align.LEFT

        drawBar(canvas, 12f, 20f, 92f, 6f, player.hp.toFloat() / player.maxHp.coerceAtLeast(1), hpFill)
        subTextPaint.draw(canvas, "${player.hp}/${player.maxHp}", 108f, 26f)
        drawBar(canvas, 12f, 29f, 92f, 5f, player.stamina / player.maxStamina.coerceAtLeast(1f), stamFill)
        drawBar(canvas, 12f, 37f, 92f, 4f, player.xp.toFloat() / player.xpToNextLevel.coerceAtLeast(1), xpFill)

        val weaponName = inventory.equippedWeaponId?.let { ItemManager.get(it)?.name } ?: "Unarmed"
        subTextPaint.draw(canvas, "Wpn: $weaponName", 12f, 47f)

        // Top-center area + quest tracker (164..330, 6..41)
        canvas.drawRect(164f, 6f, 330f, 24f, panelBg)
        canvas.drawRect(164f, 6f, 330f, 24f, panelBorder)
        subTextPaint.draw(canvas, "$areaName · $timeText", 170f, 18f)

        val q = quests.getPrimaryTrackedQuest()
        if (q != null) {
            val statusTxt = when (q.status) {
                QuestStatus.AVAILABLE -> "Talk to Guard Alden (North Gate)"
                QuestStatus.ACTIVE -> "${q.title}: ${q.progress}/${q.targetCount}"
                QuestStatus.READY_TO_TURN_IN -> "${q.title}: Return to Alden!"
                QuestStatus.COMPLETED -> "Quest Complete!"
            }
            canvas.drawRect(164f, 26f, 330f, 41f, panelBg)
            subTextPaint.draw(canvas, statusTxt, 170f, 36f)
        }

        // Toast banner cleanly below top HUD boxes (y=54..70)
        if (!toastMessage.isNullOrEmpty()) {
            canvas.drawRect(140f, 54f, 340f, 70f, panelBg)
            canvas.drawRect(140f, 54f, 340f, 70f, panelBorder)
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(toastMessage, 240f, 65f, textPaint)
            textPaint.textAlign = Paint.Align.LEFT
        }

        // Dialogue box (touch controls hidden when dialogue is open -> zero overlap)
        if (dialogue.isOpen) {
            canvas.drawRect(36f, 182f, 444f, 258f, panelBg)
            canvas.drawRect(36f, 182f, 444f, 258f, panelBorder)
            textPaint.color = Color.rgb(236, 206, 118)
            canvas.drawText(dialogue.speaker, 46f, 198f, textPaint)
            textPaint.color = Color.rgb(236, 232, 220)
            drawWrappedText(canvas, dialogue.currentLine, 46f, 214f, 386f, 12f, textPaint)
            subTextPaint.textAlign = Paint.Align.RIGHT
            val prompt = if (dialogue.hasMoreLines) "Tap to continue >" else "Tap to close"
            canvas.drawText(prompt, 434f, 250f, subTextPaint)
            subTextPaint.textAlign = Paint.Align.LEFT
        }
    }

    fun renderTitleScreen(canvas: Canvas, hasSave: Boolean) {
        canvas.drawColor(Color.argb(180, 10, 14, 16))
        canvas.drawRect(110f, 30f, 370f, 240f, panelBg)
        canvas.drawRect(110f, 30f, 370f, 240f, panelBorder)

        canvas.drawText("OAKHOLLOW", 240f, 68f, titlePaint)
        subTextPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("Offline Landscape Pixel RPG · Milestone 1", 240f, 84f, subTextPaint)
        subTextPaint.textAlign = Paint.Align.LEFT

        if (hasSave) {
            drawButton(canvas, 165f, 104f, 150f, 26f, "Continue Adventure", true)
        }
        drawButton(canvas, 165f, 138f, 150f, 26f, "New Game", !hasSave)
        drawButton(canvas, 165f, 172f, 150f, 26f, "Settings & Key Mapper", false)

        subTextPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("Android 8.1+ (API 27) · 1 GB RAM Optimized", 240f, 222f, subTextPaint)
        subTextPaint.textAlign = Paint.Align.LEFT
    }

    fun renderInventoryModal(
        canvas: Canvas,
        atlas: SpriteAtlas,
        player: Player,
        inventory: InventoryManager
    ) {
        canvas.drawColor(Color.argb(165, 8, 10, 12))
        canvas.drawRect(44f, 20f, 436f, 250f, panelBg)
        canvas.drawRect(44f, 20f, 436f, 250f, panelBorder)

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
        textPaint.draw(canvas, "${player.name}  Lv.${player.level}", rx, 54f)
        subTextPaint.draw(canvas, "HP: ${player.hp}/${player.maxHp}   Gold: ${player.gold}G", rx, 66f)
        subTextPaint.draw(canvas, "ATK: ${player.totalAttack} (${player.baseAttack}+${player.bonusAttack})   DEF: ${player.totalDefense}", rx, 78f)

        val wpn = inventory.equippedWeaponId?.let { ItemManager.get(it)?.name } ?: "None"
        val arm = inventory.equippedArmorId?.let { ItemManager.get(it)?.name } ?: "None"
        subTextPaint.draw(canvas, "Weapon: $wpn", rx, 94f)
        subTextPaint.draw(canvas, "Armor:  $arm", rx, 106f)

        drawButton(canvas, rx, 114f, 88f, 16f, "Unequip Wpn", false)
        drawButton(canvas, rx + 96f, 114f, 88f, 16f, "Unequip Arm", false)

        canvas.drawRect(rx, 138f, 424f, 206f, slotBg)
        if (selectedInventoryIndex in inventory.slots.indices) {
            val slot = inventory.slots[selectedInventoryIndex]
            val def = ItemManager.get(slot.itemId)
            if (def != null) {
                textPaint.draw(canvas, def.name, rx + 8f, 152f)
                drawWrappedText(canvas, def.description, rx + 8f, 166f, 192f, 11f, subTextPaint)
                subTextPaint.draw(canvas, "Value: ${def.value}G", rx + 8f, 198f)
            }
        } else {
            subTextPaint.draw(canvas, "Empty slot", rx + 8f, 156f)
        }

        drawButton(canvas, rx, 214f, 96f, 22f, "Use / Equip", true)
        drawButton(canvas, rx + 106f, 214f, 96f, 22f, "Drop Item", false)
    }

    fun renderQuestsModal(canvas: Canvas, quests: QuestManager) {
        canvas.drawColor(Color.argb(165, 8, 10, 12))
        canvas.drawRect(74f, 34f, 406f, 236f, panelBg)
        canvas.drawRect(74f, 34f, 406f, 236f, panelBorder)
        textPaint.draw(canvas, "QUEST LOG", 88f, 52f)
        drawButton(canvas, 348f, 40f, 46f, 16f, "Close", false)

        var y = 76f
        for (q in quests.quests) {
            val badge = when (q.status) {
                QuestStatus.AVAILABLE -> "[Available]"
                QuestStatus.ACTIVE -> "[Active ${q.progress}/${q.targetCount}]"
                QuestStatus.READY_TO_TURN_IN -> "[Return to Guard Alden]"
                QuestStatus.COMPLETED -> "[Completed]"
            }
            textPaint.draw(canvas, "${q.title}  $badge", 88f, y)
            y += 14f
            y = drawWrappedText(canvas, q.description, 88f, y, 304f, 11f, subTextPaint)
            val rewardTxt = "Reward: ${q.rewardXp} XP, ${q.rewardGold} Gold" +
                (q.rewardItemId?.let { ", ${ItemManager.get(it)?.name ?: it}" } ?: "")
            subTextPaint.draw(canvas, rewardTxt, 88f, y + 6f)
            y += 22f
        }
    }

    fun renderPauseModal(canvas: Canvas) {
        canvas.drawColor(Color.argb(165, 8, 10, 12))
        canvas.drawRect(140f, 36f, 340f, 234f, panelBg)
        canvas.drawRect(140f, 36f, 340f, 234f, panelBorder)
        textPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("GAME PAUSED", 240f, 56f, textPaint)
        textPaint.textAlign = Paint.Align.LEFT

        drawButton(canvas, 170f, 68f, 140f, 24f, "Resume", true)
        drawButton(canvas, 170f, 98f, 140f, 24f, "Save Game", false)
        drawButton(canvas, 170f, 128f, 140f, 24f, "Load Saved Game", false)
        drawButton(canvas, 170f, 158f, 140f, 24f, "Settings & Key Mapper", false)
        drawButton(canvas, 170f, 188f, 140f, 24f, "Quit to Title", false)
    }

    /**
     * Non-overlapping 4-tab Settings & Key Mapper screen inside 44..436, 18..252.
     */
    fun renderSettingsModal(canvas: Canvas, settings: GameSettings, keyMapper: KeyMapper) {
        canvas.drawColor(Color.argb(175, 8, 10, 12))
        canvas.drawRect(44f, 18f, 436f, 252f, panelBg)
        canvas.drawRect(44f, 18f, 436f, 252f, panelBorder)

        textPaint.draw(canvas, "SETTINGS", 58f, 36f)
        drawButton(canvas, 376f, 24f, 48f, 18f, "Back", true)

        // 4 clean non-overlapping tabs (y = 48..66)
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

                subTextPaint.draw(canvas, "8-bit procedural AudioTrack · < 8 KB RAM", 58f, 232f)
            }

            SettingsTab.GRAPHICS -> {
                subTextPaint.draw(canvas, "Target Frame Rate: ${settings.targetFps} FPS", 58f, 95f)
                drawButton(canvas, 310f, 82f, 100f, 20f, "Cycle 30/45/60", true)

                subTextPaint.draw(canvas, "Pixel Scaling: ${if (settings.pixelCrisp) "Crisp Nearest" else "Soft Smooth"}", 58f, 127f)
                drawButton(canvas, 310f, 114f, 100f, 20f, if (settings.pixelCrisp) "Crisp" else "Soft", settings.pixelCrisp)

                subTextPaint.draw(canvas, "Day / Night Tint: ${if (settings.dayNightTintEnabled) "On" else "Off"}", 58f, 159f)
                drawButton(canvas, 310f, 146f, 100f, 20f, if (settings.dayNightTintEnabled) "Enabled" else "Off", settings.dayNightTintEnabled)

                subTextPaint.draw(canvas, "Damage Popups: ${if (settings.showDamageNumbers) "On" else "Off"}", 58f, 191f)
                drawButton(canvas, 310f, 178f, 100f, 20f, if (settings.showDamageNumbers) "Enabled" else "Off", settings.showDamageNumbers)

                subTextPaint.draw(canvas, "Landscape 480x270 RGB_565 · Zero Heavy Shaders", 58f, 232f)
            }

            SettingsTab.CONTROLS -> {
                subTextPaint.draw(canvas, "Touch Button Size: ${(settings.controlScale * 100).toInt()}%", 58f, 95f)
                drawButton(canvas, 310f, 82f, 46f, 20f, "-", false)
                drawButton(canvas, 364f, 82f, 46f, 20f, "+", false)

                subTextPaint.draw(canvas, "Touch Opacity: ${(settings.controlOpacity * 100).toInt()}%", 58f, 127f)
                drawButton(canvas, 310f, 114f, 46f, 20f, "-", false)
                drawButton(canvas, 364f, 114f, 46f, 20f, "+", false)

                subTextPaint.draw(canvas, "Thumb Layout: ${if (settings.leftHandedLayout) "Left-Handed" else "Right-Handed"}", 58f, 159f)
                drawButton(canvas, 310f, 146f, 100f, 20f, "Swap Hands", settings.leftHandedLayout)

                subTextPaint.draw(canvas, "Landscape touch buttons spaced for zero overlap", 58f, 232f)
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
                    drawButton(canvas, rx + 96f, ry + 1f, 82f, 18f, keyMapper.getKeyLabel(action), isBinding)
                }

                drawButton(canvas, 56f, 218f, 96f, 20f, "Reset Defaults", false)
                val hint = if (keyMapper.awaitingRebind != null) {
                    "Press any key for ${keyMapper.awaitingRebind!!.label} (Back cancels)"
                } else {
                    "Tap any key slot, then press a keyboard/gamepad key"
                }
                subTextPaint.draw(canvas, hint, 162f, 231f)
            }
        }
    }

    fun renderGameOverModal(canvas: Canvas) {
        canvas.drawColor(Color.argb(175, 24, 10, 10))
        canvas.drawRect(130f, 74f, 350f, 196f, panelBg)
        canvas.drawRect(130f, 74f, 350f, 196f, panelBorder)
        textPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("YOU WERE DEFEATED", 240f, 104f, textPaint)
        subTextPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("Guard patrols carried you back to Oakhollow.", 240f, 124f, subTextPaint)
        textPaint.textAlign = Paint.Align.LEFT
        subTextPaint.textAlign = Paint.Align.LEFT
        drawButton(canvas, 170f, 146f, 140f, 26f, "Respawn in Village", true)
    }

    fun inRect(vx: Float, vy: Float, x: Float, y: Float, w: Float, h: Float): Boolean {
        return vx in x..(x + w) && vy in y..(y + h)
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
        canvas.drawText(label, x + w * 0.5f, y + h * 0.66f, textPaint)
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
