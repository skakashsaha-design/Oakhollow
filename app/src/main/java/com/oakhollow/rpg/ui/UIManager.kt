package com.oakhollow.rpg.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.entities.Enemy
import com.oakhollow.rpg.entities.Player
import com.oakhollow.rpg.graphics.Renderer3D
import com.oakhollow.rpg.graphics.SpriteAtlas
import com.oakhollow.rpg.systems.CraftStation
import com.oakhollow.rpg.systems.CraftingManager
import com.oakhollow.rpg.systems.DialogueSystem
import com.oakhollow.rpg.systems.GameSettings
import com.oakhollow.rpg.systems.GraphicsQuality
import com.oakhollow.rpg.systems.InventoryManager
import com.oakhollow.rpg.systems.ItemManager
import com.oakhollow.rpg.systems.KeyMapper
import com.oakhollow.rpg.systems.MagicSystem
import com.oakhollow.rpg.systems.MappedAction
import com.oakhollow.rpg.systems.QuestCategory
import com.oakhollow.rpg.systems.QuestManager
import com.oakhollow.rpg.systems.QuestStatus
import com.oakhollow.rpg.systems.SkillManager
import com.oakhollow.rpg.systems.SkillType
import com.oakhollow.rpg.systems.SpellId

enum class ScreenState {
    TITLE,
    PLAYING,
    INVENTORY,
    SHOP,
    CRAFTING,
    SKILLS_MAGIC,
    QUESTS,
    MAP,
    PAUSE,
    SETTINGS,
    CREDITS,
    GAME_OVER
}

enum class SettingsTab(val label: String) {
    AUDIO("Audio"),
    GRAPHICS("Graphics"),
    CONTROLS("Controls"),
    KEY_MAPPER("Android Keys")
}

/**
 * High-contrast, non-overlapping landscape RPG UI & HUD system for Kingdom of Eldoria.
 * Uses pre-allocated Paint/Rect primitives (zero per-frame GC churn on 1 GB RAM devices).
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
    private val manaFill = Paint().apply { color = Color.rgb(62, 146, 226) }
    private val xpFill = Paint().apply { color = Color.rgb(212, 174, 62) }
    private val bossBarFill = Paint().apply { color = Color.rgb(214, 58, 72) }

    private val btnFill = Paint().apply { color = Color.rgb(34, 44, 54) }
    private val btnAccent = Paint().apply { color = Color.rgb(64, 114, 72) }
    private val choiceBg = Paint().apply { color = Color.rgb(30, 44, 56) }

    private val textPaint = Paint().apply {
        color = Color.rgb(240, 236, 224)
        textSize = 8.6f
        isAntiAlias = false
    }
    private val subTextPaint = Paint().apply {
        color = Color.rgb(174, 186, 194)
        textSize = 7.6f
        isAntiAlias = false
    }
    private val goldTextPaint = Paint().apply {
        color = Color.rgb(242, 206, 92)
        textSize = 8.2f
        isAntiAlias = false
    }
    private val titlePaint = Paint().apply {
        color = Color.rgb(242, 218, 148)
        textSize = 19f
        textAlign = Paint.Align.CENTER
        isAntiAlias = false
    }
    private val iconDst = Rect()
    private val bitmapPaint = Paint().apply { isFilterBitmap = false }

    var selectedInventoryIndex: Int = 0
    var activeSettingsTab: SettingsTab = SettingsTab.AUDIO
    var shopBuyMode: Boolean = true
    var selectedShopIndex: Int = 0
    var shopPage: Int = 0
    var currentShopTitle: String = "Merchant Bram's Goods"
    var currentShopStock: List<String> = ItemManager.OAKHOLLOW_SHOP_STOCK

    var activeCraftStation: CraftStation = CraftStation.FIELD
    var selectedCraftIndex: Int = 0

    var questFilterCategory: QuestCategory = QuestCategory.MAIN
    var questPage: Int = 0

    fun renderHud(
        canvas: Canvas,
        player: Player,
        inventory: InventoryManager,
        quests: QuestManager,
        magic: MagicSystem,
        activeBoss: Enemy?,
        areaName: String,
        envText: String,
        toastMessage: String?,
        dialogue: DialogueSystem,
        hasNativeGameHud: Boolean = false
    ) {
        val weaponName = inventory.equippedWeaponId?.let { ItemManager.get(it)?.name } ?: "Unarmed"

        if (!hasNativeGameHud) {
            // Fallback Canvas hero plaque (6..158, 6..62)
            drawFramedPanel(canvas, 6f, 6f, 158f, 62f)
            canvas.drawRect(7f, 7f, 157f, 19f, panelHeaderBg)

            textPaint.textAlign = Paint.Align.LEFT
            canvas.drawText("${player.name} Lv.${player.level}", 11f, 15.5f, textPaint)
            goldTextPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText("${player.gold}G", 153f, 15.5f, goldTextPaint)
            goldTextPaint.textAlign = Paint.Align.LEFT

            drawBar(canvas, 11f, 22f, 88f, 5f, player.hp.toFloat() / player.maxHp.coerceAtLeast(1), hpFill)
            subTextPaint.draw(canvas, "HP ${player.hp}/${player.maxHp}", 103f, 27f)

            drawBar(canvas, 11f, 29f, 88f, 4.5f, player.mana.toFloat() / player.maxMana.coerceAtLeast(1), manaFill)
            subTextPaint.draw(canvas, "MP ${player.mana}/${player.maxMana}", 103f, 34f)

            drawBar(canvas, 11f, 36f, 88f, 4f, player.stamina / player.maxStamina.coerceAtLeast(1f), stamFill)
            subTextPaint.draw(canvas, "A:${player.totalAttack} D:${player.totalDefense}", 103f, 41f)

            drawBar(canvas, 11f, 43f, 88f, 3.5f, player.xp.toFloat() / player.xpToNextLevel.coerceAtLeast(1), xpFill)

            subTextPaint.draw(canvas, "Wpn: ${weaponName.take(15)}", 11f, 52.5f)
            subTextPaint.color = Color.rgb(122, 206, 248)
            canvas.drawText("Spl: ${magic.activeSpell.displayName} (${magic.activeSpell.manaCost}MP)", 11f, 60f, subTextPaint)
            subTextPaint.color = Color.rgb(174, 186, 194)
        } else {
            // Compact sub-chip below native GameHUD View (y=60..89), zero overlap!
            drawFramedPanel(canvas, 6f, 60f, 158f, 89f)
            drawBar(canvas, 11f, 64f, 82f, 3f, player.xp.toFloat() / player.xpToNextLevel.coerceAtLeast(1), xpFill)
            subTextPaint.draw(canvas, "A:${player.totalAttack} D:${player.totalDefense}", 97f, 69f)
            subTextPaint.draw(canvas, "Wpn: ${weaponName.take(16)}", 11f, 78f)
            subTextPaint.color = Color.rgb(122, 206, 248)
            canvas.drawText("Spl: ${magic.activeSpell.displayName} (${magic.activeSpell.manaCost}MP)", 11f, 86f, subTextPaint)
            subTextPaint.color = Color.rgb(174, 186, 194)
        }

        // Top-center area + weather + quest tracker (162..278, cleanly left of top nav at 282!)
        drawFramedPanel(canvas, 162f, 6f, 278f, 25f)
        subTextPaint.draw(canvas, areaName.take(21), 167f, 14.5f)
        subTextPaint.draw(canvas, envText.take(22), 167f, 23f)

        val q = quests.getPrimaryTrackedQuest()
        if (q != null) {
            val statusTxt = when (q.status) {
                QuestStatus.AVAILABLE -> "Quest: ${q.giverName.take(14)}"
                QuestStatus.ACTIVE -> "${q.title.take(14)} ${q.progress}/${q.targetCount}"
                QuestStatus.READY_TO_TURN_IN -> "Done: ${q.giverName.take(14)}!"
                QuestStatus.COMPLETED -> "Eldoria Quests Clear!"
            }
            canvas.drawRect(162f, 27f, 278f, 43f, panelBg)
            canvas.drawRect(162f, 27f, 278f, 43f, innerBorder)
            goldTextPaint.draw(canvas, statusTxt, 167f, 38f)
        }

        // Boss Health Bar cleanly positioned right of the left HUD (x=164..414)
        if (activeBoss != null) {
            drawFramedPanel(canvas, 164f, 46f, 414f, 65f)
            val phaseTxt = if (activeBoss.bossPhase > 1) " · PHASE II" else ""
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.color = Color.rgb(252, 134, 118)
            canvas.drawText("${activeBoss.type.displayName}$phaseTxt (${activeBoss.hp}/${activeBoss.type.maxHp})", 289f, 55f, textPaint)
            textPaint.color = Color.rgb(240, 236, 224)
            textPaint.textAlign = Paint.Align.LEFT
            drawBar(canvas, 174f, 58f, 230f, 5f, activeBoss.hp.toFloat() / activeBoss.type.maxHp.coerceAtLeast(1), bossBarFill)
        }

        // Toast banner cleanly clear of left HUD and top nav
        if (!toastMessage.isNullOrEmpty()) {
            val ty = if (activeBoss != null) 69f else 48f
            drawFramedPanel(canvas, 164f, ty, 414f, ty + 16f)
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(toastMessage, 289f, ty + 11f, textPaint)
            textPaint.textAlign = Paint.Align.LEFT
        }

        // Dialogue + Branching Selectable Choice Box
        if (dialogue.isOpen) {
            drawFramedPanel(canvas, 28f, 162f, 452f, 258f)
            canvas.drawRect(29f, 163f, 451f, 181f, panelHeaderBg)
            goldTextPaint.draw(canvas, dialogue.speaker, 40f, 175f)
            drawWrappedText(canvas, dialogue.currentLine, 40f, 193f, 400f, 11f, textPaint)

            if (dialogue.showingChoices) {
                for (i in 0 until dialogue.choices.size.coerceAtMost(4)) {
                    val col = i % 2
                    val row = i / 2
                    val bx = 40f + col * 204f
                    val by = 216f + row * 19f
                    canvas.drawRect(bx, by, bx + 196f, by + 16f, choiceBg)
                    canvas.drawRect(bx, by, bx + 196f, by + 16f, panelBorder)
                    textPaint.textAlign = Paint.Align.CENTER
                    canvas.drawText(dialogue.choices[i].label, bx + 98f, by + 11f, textPaint)
                }
                textPaint.textAlign = Paint.Align.LEFT
            } else {
                subTextPaint.textAlign = Paint.Align.RIGHT
                val prompt = if (dialogue.hasMoreLines) "Tap to continue >" else "Tap anywhere to close"
                canvas.drawText(prompt, 442f, 250f, subTextPaint)
                subTextPaint.textAlign = Paint.Align.LEFT
            }
        }
    }

    fun getDialogueChoiceIndex(vx: Float, vy: Float, count: Int): Int {
        for (i in 0 until count.coerceAtMost(4)) {
            val col = i % 2
            val row = i / 2
            val bx = 40f + col * 204f
            val by = 216f + row * 19f
            if (inRect(vx, vy, bx, by, 196f, 16f)) return i
        }
        return -1
    }

    fun renderTitleScreen(canvas: Canvas, hasSave: Boolean, renderer3D: Renderer3D, enable3D: Boolean) {
        canvas.drawColor(Color.argb(185, 8, 12, 16))
        drawFramedPanel(canvas, 86f, 20f, 394f, 250f)
        canvas.drawRect(87f, 21f, 393f, 92f, panelHeaderBg)

        if (enable3D) {
            renderer3D.drawRotating3DCrystal(canvas, 122f, 56f, 16f, Color.rgb(66, 216, 178))
            renderer3D.drawRotating3DCrystal(canvas, 358f, 56f, 16f, Color.rgb(66, 216, 178))
        }

        canvas.drawText("ELDORIA: OAKHOLLOW", 240f, 56f, titlePaint)
        subTextPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("Open-World 2.5D/3D Android RPG · 256x192 World & Dungeons", 240f, 75f, subTextPaint)
        subTextPaint.textAlign = Paint.Align.LEFT

        if (hasSave) {
            drawButton(canvas, 165f, 108f, 150f, 24f, "Continue Adventure", true)
        }
        drawButton(canvas, 165f, 138f, 150f, 24f, "New Adventure", !hasSave)
        drawButton(canvas, 165f, 168f, 150f, 24f, "Settings & Android Keys", false)

        subTextPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("Android 8.1+ (API 27) · Landscape · 1 GB RAM Optimized", 240f, 214f, subTextPaint)
        goldTextPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("14+ Regions · 8 Buildings · 2 Bosses · Boats, Mounts & Crafting", 240f, 230f, goldTextPaint)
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
        drawButton(canvas, 380f, 23f, 46f, 15f, "Close", false)

        drawButton(canvas, 58f, 44f, 74f, 16f, "Buy Goods", shopBuyMode)
        drawButton(canvas, 138f, 44f, 74f, 16f, "Sell Bag", !shopBuyMode)

        val totalItems = if (shopBuyMode) currentShopStock.size else inventory.slots.size
        val maxPage = ((totalItems - 1).coerceAtLeast(0)) / 6
        if (shopPage > maxPage) shopPage = 0
        val start = shopPage * 6
        val pageCount = (totalItems - start).coerceIn(0, 6)
        if (selectedShopIndex >= pageCount) selectedShopIndex = (pageCount - 1).coerceAtLeast(0)

        if (maxPage > 0) {
            drawButton(canvas, 222f, 44f, 48f, 16f, "Pg ${shopPage + 1}/${maxPage + 1}", false)
        }

        for (i in 0 until 6) {
            val ry = 66f + i * 24f
            canvas.drawRect(58f, ry, 270f, ry + 21f, slotBg)
            if (i == selectedShopIndex && i < pageCount) {
                canvas.drawRect(58f, ry, 270f, ry + 21f, slotSelected)
            }
            if (i < pageCount) {
                val absIdx = start + i
                val itemId = if (shopBuyMode) currentShopStock[absIdx] else inventory.slots[absIdx].itemId
                val def = ItemManager.get(itemId)
                if (def != null) {
                    iconDst.set(62, (ry + 3).toInt(), 78, (ry + 19).toInt())
                    canvas.drawBitmap(atlas.bitmap, atlas.getSourceRect(def.iconSpriteId), iconDst, bitmapPaint)
                    val qtyPrefix = if (!shopBuyMode && inventory.slots[absIdx].quantity > 1) {
                        "x${inventory.slots[absIdx].quantity} "
                    } else ""
                    textPaint.color = def.rarity.colorInt
                    canvas.drawText("$qtyPrefix${def.name}", 82f, ry + 14f, textPaint)
                    textPaint.color = Color.rgb(240, 236, 224)
                    val price = if (shopBuyMode) def.value else (def.value / 2).coerceAtLeast(2)
                    goldTextPaint.textAlign = Paint.Align.RIGHT
                    canvas.drawText("${price}G", 264f, ry + 14f, goldTextPaint)
                    goldTextPaint.textAlign = Paint.Align.LEFT
                }
            }
        }

        canvas.drawRect(284f, 66f, 422f, 204f, slotBg)
        canvas.drawRect(284f, 66f, 422f, 204f, innerBorder)
        if (pageCount > 0 && selectedShopIndex in 0 until pageCount) {
            val absIdx = start + selectedShopIndex
            val itemId = if (shopBuyMode) currentShopStock[absIdx] else inventory.slots[absIdx].itemId
            val def = ItemManager.get(itemId)
            if (def != null) {
                textPaint.color = def.rarity.colorInt
                canvas.drawText(def.name, 292f, 84f, textPaint)
                textPaint.color = Color.rgb(240, 236, 224)
                subTextPaint.draw(canvas, "${def.rarity.label} · ${def.type.name}", 292f, 98f)
                drawWrappedText(canvas, def.description, 292f, 114f, 122f, 11.5f, subTextPaint)
                val price = if (shopBuyMode) def.value else (def.value / 2).coerceAtLeast(2)
                val label = if (shopBuyMode) "Cost: ${price}G" else "Sell for: ${price}G"
                goldTextPaint.draw(canvas, label, 292f, 192f)
            }
        } else {
            subTextPaint.draw(canvas, "No items available.", 292f, 92f)
        }

        drawButton(canvas, 284f, 214f, 138f, 22f, if (shopBuyMode) "Buy Selected" else "Sell Selected", true)
    }

    fun renderCraftingModal(
        canvas: Canvas,
        atlas: SpriteAtlas,
        inventory: InventoryManager,
        skills: SkillManager
    ) {
        canvas.drawColor(Color.argb(175, 8, 10, 14))
        drawFramedPanel(canvas, 44f, 18f, 436f, 252f)
        canvas.drawRect(45f, 19f, 435f, 40f, panelHeaderBg)

        textPaint.draw(canvas, "CRAFTING & WORKBENCH (Rank ${skills.getRank(SkillType.CRAFTING)})", 56f, 33f)
        drawButton(canvas, 380f, 23f, 46f, 15f, "Close", false)

        val stations = CraftStation.values()
        for (i in stations.indices) {
            val sx = 56f + i * 94f
            drawButton(canvas, sx, 44f, 88f, 16f, stations[i].label.take(14), activeCraftStation == stations[i])
        }

        val list = CraftingManager.getRecipesForStation(activeCraftStation)
        if (selectedCraftIndex >= list.size) selectedCraftIndex = 0

        for (i in 0 until 6) {
            val ry = 66f + i * 24f
            canvas.drawRect(56f, ry, 268f, ry + 21f, slotBg)
            if (i == selectedCraftIndex && i < list.size) {
                canvas.drawRect(56f, ry, 268f, ry + 21f, slotSelected)
            }
            if (i < list.size) {
                val r = list[i]
                val outDef = ItemManager.get(r.outputItemId)
                if (outDef != null) {
                    iconDst.set(60, (ry + 3).toInt(), 76, (ry + 19).toInt())
                    canvas.drawBitmap(atlas.bitmap, atlas.getSourceRect(outDef.iconSpriteId), iconDst, bitmapPaint)
                    val ready = CraftingManager.canCraft(r, inventory, skills)
                    textPaint.color = if (ready) Color.rgb(122, 236, 154) else Color.rgb(212, 212, 206)
                    val qStr = if (r.outputQty > 1) "${r.outputQty}x " else ""
                    canvas.drawText("$qStr${outDef.name}", 80f, ry + 14f, textPaint)
                    textPaint.color = Color.rgb(240, 236, 224)
                }
            }
        }

        // Right recipe details
        canvas.drawRect(280f, 66f, 424f, 204f, slotBg)
        canvas.drawRect(280f, 66f, 424f, 204f, innerBorder)
        if (selectedCraftIndex in list.indices) {
            val r = list[selectedCraftIndex]
            val outDef = ItemManager.get(r.outputItemId)
            if (outDef != null) {
                textPaint.color = outDef.rarity.colorInt
                canvas.drawText(outDef.name, 288f, 84f, textPaint)
                textPaint.color = Color.rgb(240, 236, 224)
                var iy = 102f
                subTextPaint.draw(canvas, "Required (Craft Rank ${r.minCraftRank}):", 288f, iy)
                iy += 14f
                for (ing in r.ingredients) {
                    val have = inventory.countItem(ing.itemId)
                    val ingName = ItemManager.get(ing.itemId)?.name ?: ing.itemId
                    subTextPaint.color = if (have >= ing.count) Color.rgb(122, 236, 154) else Color.rgb(235, 114, 108)
                    canvas.drawText("- $ingName ($have/${ing.count})", 288f, iy, subTextPaint)
                    iy += 13f
                }
                subTextPaint.color = Color.rgb(174, 186, 194)
                drawWrappedText(canvas, outDef.description, 288f, 158f, 128f, 11f, subTextPaint)
            }
            val craftable = CraftingManager.canCraft(r, inventory, skills)
            drawButton(canvas, 280f, 214f, 144f, 22f, if (craftable) "Craft Item" else "Need Materials", craftable)
        }
    }

    fun renderSkillsMagicModal(canvas: Canvas, player: Player, skills: SkillManager, magic: MagicSystem) {
        canvas.drawColor(Color.argb(175, 8, 10, 14))
        drawFramedPanel(canvas, 44f, 18f, 436f, 252f)
        canvas.drawRect(45f, 19f, 435f, 40f, panelHeaderBg)

        textPaint.draw(canvas, "SKILLS & ARCANE SPELLS", 56f, 33f)
        goldTextPaint.draw(canvas, "Skill Pts: ${skills.skillPoints} | MP ${player.mana}/${player.maxMana}", 216f, 33f)
        drawButton(canvas, 380f, 23f, 46f, 15f, "Close", false)

        // Left: 8 Skills
        val skillTypes = SkillType.values()
        for (i in skillTypes.indices) {
            val s = skillTypes[i]
            val ry = 46f + i * 24f
            canvas.drawRect(56f, ry, 260f, ry + 21f, slotBg)
            canvas.drawRect(56f, ry, 260f, ry + 21f, innerBorder)
            textPaint.draw(canvas, "${s.displayName} Lv.${skills.getRank(s)}", 62f, ry + 10f)
            subTextPaint.draw(canvas, s.bonusDesc, 62f, ry + 19f)
            drawButton(canvas, 234f, ry + 2f, 22f, 17f, "+", skills.skillPoints > 0 && skills.getRank(s) < 10)
        }

        // Right: 5 Magic Spells
        goldTextPaint.draw(canvas, "SELECT ACTIVE SPELL (SPL)", 274f, 55f)
        val spells = SpellId.values()
        for (i in spells.indices) {
            val sp = spells[i]
            val ry = 64f + i * 27f
            val isSel = magic.activeSpellIndex == i
            canvas.drawRect(274f, ry, 424f, ry + 23f, slotBg)
            canvas.drawRect(274f, ry, 424f, ry + 23f, if (isSel) slotSelected else innerBorder)
            textPaint.color = sp.colorInt
            canvas.drawText(sp.displayName, 282f, ry + 11f, textPaint)
            textPaint.color = Color.rgb(240, 236, 224)
            subTextPaint.draw(canvas, "${sp.manaCost} MP · Power ${sp.basePower + skills.magicPowerBonus()}", 282f, ry + 20f)
        }

        drawButton(canvas, 274f, 214f, 150f, 22f, "Cast ${magic.activeSpell.displayName}", true)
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
        val cellSize = 30f
        val gap = 3f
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
                    iconDst.set((cx + 3).toInt(), (cy + 3).toInt(), (cx + 27).toInt(), (cy + 27).toInt())
                    canvas.drawBitmap(atlas.bitmap, atlas.getSourceRect(def.iconSpriteId), iconDst, bitmapPaint)
                    if (slot.quantity > 1) {
                        subTextPaint.draw(canvas, "x${slot.quantity}", cx + 14f, cy + 28f)
                    }
                }
            }
        }

        val rx = 200f
        textPaint.draw(canvas, "${player.name} Lv.${player.level} · ATK ${player.totalAttack} DEF ${player.totalDefense}", rx, 54f)
        val wpn = inventory.equippedWeaponId?.let { ItemManager.get(it)?.name } ?: "None"
        val arm = inventory.equippedArmorId?.let { ItemManager.get(it)?.name } ?: "None"
        subTextPaint.draw(canvas, "Wpn: $wpn | Arm: $arm", rx, 72f)
        drawButton(canvas, rx, 82f, 88f, 16f, "Unequip Wpn", false)
        drawButton(canvas, rx + 96f, 82f, 88f, 16f, "Unequip Arm", false)

        canvas.drawRect(rx, 108f, 424f, 204f, slotBg)
        if (selectedInventoryIndex in inventory.slots.indices) {
            val def = ItemManager.get(inventory.slots[selectedInventoryIndex].itemId)
            if (def != null) {
                textPaint.draw(canvas, def.name, rx + 8f, 124f)
                drawWrappedText(canvas, def.description, rx + 8f, 140f, 206f, 11f, subTextPaint)
                goldTextPaint.draw(canvas, "Value: ${def.value}G", rx + 8f, 194f)
            }
        }
        drawButton(canvas, rx, 214f, 96f, 22f, "Use / Equip", true)
        drawButton(canvas, rx + 106f, 214f, 96f, 22f, "Drop Item", false)
    }

    fun renderQuestsModal(canvas: Canvas, quests: QuestManager) {
        canvas.drawColor(Color.argb(175, 8, 10, 14))
        drawFramedPanel(canvas, 44f, 14f, 436f, 256f)
        canvas.drawRect(45f, 15f, 435f, 36f, panelHeaderBg)
        textPaint.draw(canvas, "ELDORIA QUEST JOURNAL", 56f, 29f)
        drawButton(canvas, 378f, 19f, 48f, 15f, "Close", false)

        drawButton(canvas, 56f, 40f, 82f, 16f, "Main Story", questFilterCategory == QuestCategory.MAIN)
        drawButton(canvas, 144f, 40f, 82f, 16f, "Side Quests", questFilterCategory == QuestCategory.SIDE)

        val filtered = quests.quests.filter { it.category == questFilterCategory }
        val maxPage = ((filtered.size - 1).coerceAtLeast(0)) / 3
        if (questPage > maxPage) questPage = 0

        drawButton(canvas, 316f, 40f, 48f, 16f, "< Prev", false)
        drawButton(canvas, 370f, 40f, 48f, 16f, "Next >", false)
        subTextPaint.draw(canvas, "Pg ${questPage + 1}/${maxPage + 1}", 256f, 51f)

        val start = questPage * 3
        var y = 72f
        for (i in start until (start + 3).coerceAtMost(filtered.size)) {
            val q = filtered[i]
            val badge = when (q.status) {
                QuestStatus.AVAILABLE -> "[Talk: ${q.giverName}]"
                QuestStatus.ACTIVE -> "[${q.progress}/${q.targetCount}]"
                QuestStatus.READY_TO_TURN_IN -> "[Return to ${q.giverName}!]"
                QuestStatus.COMPLETED -> "[Completed]"
            }
            textPaint.color = when (q.status) {
                QuestStatus.READY_TO_TURN_IN -> Color.rgb(112, 232, 146)
                QuestStatus.COMPLETED -> Color.rgb(138, 146, 152)
                else -> Color.rgb(242, 218, 148)
            }
            canvas.drawText("${q.title}  $badge", 56f, y, textPaint)
            textPaint.color = Color.rgb(240, 236, 224)

            y += 11f
            y = drawWrappedText(canvas, q.description, 56f, y, 368f, 10f, subTextPaint)
            val rewardTxt = "Reward: ${q.rewardXp} XP, ${q.rewardGold}G" +
                (q.rewardItemId?.let { ", ${ItemManager.get(it)?.name ?: it}" } ?: "")
            goldTextPaint.draw(canvas, rewardTxt, 56f, y + 1f)
            y += 17f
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

                subTextPaint.draw(canvas, "Procedural 8-Bit AudioTrack Music & SFX · < 12 KB RAM", 58f, 232f)
            }

            SettingsTab.GRAPHICS -> {
                subTextPaint.draw(canvas, "Graphics Quality Preset", 58f, 84f)
                drawButton(canvas, 290f, 72f, 126f, 18f, settings.graphicsQuality.label, true)

                subTextPaint.draw(canvas, "Target Frame Rate: ${settings.targetFps} FPS", 58f, 108f)
                drawButton(canvas, 290f, 96f, 126f, 18f, "Cycle 30/45/60", false)

                subTextPaint.draw(canvas, "3D Engine: ${if (settings.enable3DDepth) "OpenGL ES 2.0 + 3D" else "Flat 2D"}", 58f, 132f)
                drawButton(canvas, 290f, 120f, 126f, 18f, if (settings.enable3DDepth) "GLES 2.0" else "Flat 2D", settings.enable3DDepth)

                subTextPaint.draw(canvas, "Pixel Scaling: ${if (settings.pixelCrisp) "Crisp Nearest" else "Soft Smooth"}", 58f, 156f)
                drawButton(canvas, 290f, 144f, 126f, 18f, if (settings.pixelCrisp) "Crisp" else "Soft", settings.pixelCrisp)

                subTextPaint.draw(canvas, "Day / Night Tint: ${if (settings.dayNightTintEnabled) "On" else "Off"}", 58f, 180f)
                drawButton(canvas, 290f, 168f, 126f, 18f, if (settings.dayNightTintEnabled) "Enabled" else "Off", settings.dayNightTintEnabled)

                subTextPaint.draw(canvas, "Damage Popups: ${if (settings.showDamageNumbers) "On" else "Off"}", 58f, 204f)
                drawButton(canvas, 290f, 192f, 126f, 18f, if (settings.showDamageNumbers) "Enabled" else "Off", settings.showDamageNumbers)

                subTextPaint.draw(canvas, "480x270 RGB_565 · Very Low Preset Recommended for 1 GB RAM", 58f, 234f)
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
                    val col = i / 7
                    val row = i % 7
                    val rx = 56f + col * 188f
                    val ry = 71f + row * 20f
                    val isBinding = keyMapper.awaitingRebind == action

                    subTextPaint.draw(canvas, action.label, rx, ry + 11f)
                    drawButton(canvas, rx + 94f, ry, 84f, 16f, keyMapper.getKeyLabel(action), isBinding)
                }

                drawButton(canvas, 56f, 222f, 108f, 18f, "Android Defaults", false)
                val hint = if (keyMapper.awaitingRebind != null) {
                    "Press Android Gamepad/D-Pad button (Back cancels)"
                } else {
                    "Tap a slot, then press Android D-Pad/Gamepad key"
                }
                subTextPaint.draw(canvas, hint, 172f, 234f)
            }
        }
    }

    fun renderCreditsModal(canvas: Canvas, player: Player, regionsFound: Int) {
        canvas.drawColor(Color.argb(195, 10, 14, 22))
        drawFramedPanel(canvas, 76f, 36f, 404f, 234f)
        canvas.drawRect(77f, 37f, 403f, 68f, panelHeaderBg)
        canvas.drawText("HERO OF ELDORIA", 240f, 59f, titlePaint)

        textPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("You defeated both Ancient Bosses and restored peace to Eldoria!", 240f, 94f, textPaint)
        goldTextPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("${player.name} · Level ${player.level} · ${player.gold} Gold · $regionsFound Regions Explored", 240f, 120f, goldTextPaint)
        subTextPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("The world remains open for free exploration, crafting, fishing & bounties.", 240f, 146f, subTextPaint)
        textPaint.textAlign = Paint.Align.LEFT
        goldTextPaint.textAlign = Paint.Align.LEFT
        subTextPaint.textAlign = Paint.Align.LEFT

        drawButton(canvas, 150f, 178f, 180f, 26f, "Continue Free Play", true)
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
