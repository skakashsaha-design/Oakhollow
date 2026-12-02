package com.oakhollow.rpg.core

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import com.oakhollow.rpg.entities.EnemyPool
import com.oakhollow.rpg.entities.LootPool
import com.oakhollow.rpg.entities.NPC
import com.oakhollow.rpg.entities.NpcRole
import com.oakhollow.rpg.entities.Player
import com.oakhollow.rpg.graphics.SpriteAtlas
import com.oakhollow.rpg.systems.AudioManager
import com.oakhollow.rpg.systems.CombatSystem
import com.oakhollow.rpg.systems.DialogueSystem
import com.oakhollow.rpg.systems.EquipSlot
import com.oakhollow.rpg.systems.GameSettings
import com.oakhollow.rpg.systems.InventoryManager
import com.oakhollow.rpg.systems.ItemManager
import com.oakhollow.rpg.systems.MapManager
import com.oakhollow.rpg.systems.QuestManager
import com.oakhollow.rpg.systems.QuestStatus
import com.oakhollow.rpg.systems.SaveManager
import com.oakhollow.rpg.systems.TimeManager
import com.oakhollow.rpg.ui.HudAction
import com.oakhollow.rpg.ui.ScreenState
import com.oakhollow.rpg.ui.TouchControls
import com.oakhollow.rpg.ui.UIManager
import com.oakhollow.rpg.world.InteractableType
import com.oakhollow.rpg.world.WorldManager
import kotlin.math.hypot

/**
 * Central game state & system coordinator.
 * Keeps simulation decoupled from Android View lifecycle while sharing pre-allocated pools.
 */
class GameManager(context: Context) {

    private val spriteAtlas = SpriteAtlas()
    private val world = WorldManager()
    private val player = Player()
    private val enemyPool = EnemyPool()
    private val lootPool = LootPool()

    private val guardAlden = NPC(
        id = "guard_alden",
        name = "Guard Alden",
        role = NpcRole.GUARD,
        anchorX = 24f * GameConfig.TILE_SIZE,
        anchorY = 20f * GameConfig.TILE_SIZE
    )

    private val combatSystem = CombatSystem()
    private val dialogueSystem = DialogueSystem()
    private val questManager = QuestManager()
    private val inventoryManager = InventoryManager()
    private val mapManager = MapManager()
    private val saveManager = SaveManager(context)
    private var settings: GameSettings = saveManager.loadSettings()
    private val audioManager = AudioManager(settings)

    private val touchControls = TouchControls()
    private val uiManager = UIManager()
    private val timeManager = TimeManager()

    private var screenState = ScreenState.TITLE
    private var returnFromSettingsState = ScreenState.TITLE

    private var camX = 0f
    private var camY = 0f
    private var viewWidth = 1280f
    private var viewHeight = 720f

    private var toastMessage: String? = null
    private var toastTimer: Float = 0f

    var onInventoryVisibilityChanged: ((Boolean) -> Unit)? = null

    private val drawPaint = Paint().apply { isFilterBitmap = false }
    private val nightOverlayPaint = Paint()

    init {
        startNewGame(stayOnTitle = true)
    }

    fun getPlayer(): Player = player
    fun getInventory(): InventoryManager = inventoryManager
    fun getSpriteAtlas(): SpriteAtlas = spriteAtlas
    fun isInventoryOpen(): Boolean = screenState == ScreenState.INVENTORY
    fun playUiClickSfx() = audioManager.playSfx(AudioManager.SFX_UI)

    fun useOrEquipInventorySlot(index: Int) {
        showToast(inventoryManager.useOrEquipSlot(index, player))
    }

    fun dropInventorySlot(index: Int) {
        showToast(inventoryManager.dropSlot(index))
    }

    fun unequipGearSlot(slot: EquipSlot) {
        showToast(inventoryManager.unequipSlot(slot, player))
    }

    fun closeInventoryOverlay(saveNow: Boolean = true) {
        if (saveNow) {
            saveManager.saveGame(player, inventoryManager, questManager, world, timeManager.elapsedSeconds)
        }
        onInventoryVisibilityChanged?.invoke(false)
        if (screenState == ScreenState.INVENTORY) {
            screenState = ScreenState.PLAYING
        }
    }

    fun onViewportReady(w: Int, h: Int) {
        viewWidth = w.toFloat().coerceAtLeast(1f)
        viewHeight = h.toFloat().coerceAtLeast(1f)
    }

    private fun startNewGame(stayOnTitle: Boolean = false) {
        player.resetNewGame(world.villageSpawnX, world.villageSpawnY)
        inventoryManager.resetStarterLoadout(player)
        questManager.resetQuests()
        lootPool.clearAll()
        enemyPool.spawnMilestoneSlimes()
        world.resetInteractables()
        world.discoveredAreas.clear()
        world.discoveredAreas.add("Oakhollow Village")
        timeManager.reset()
        dialogueSystem.close(false)
        touchControls.resetStick()
        snapCameraToPlayer()
        if (!stayOnTitle) {
            screenState = ScreenState.PLAYING
            showToast("Welcome to Oakhollow Village!")
        }
    }

    private fun loadSavedGame() {
        world.resetInteractables()
        val loadedTime = saveManager.loadGame(player, inventoryManager, questManager, world)
        if (loadedTime != null) {
            timeManager.setTimeSeconds(loadedTime)
            lootPool.clearAll()
            enemyPool.spawnMilestoneSlimes()
            dialogueSystem.close(false)
            touchControls.resetStick()
            snapCameraToPlayer()
            screenState = ScreenState.PLAYING
            showToast("Game loaded.")
        } else {
            showToast("No valid save found.")
        }
    }

    fun autoSaveOnPause() {
        if (screenState == ScreenState.PLAYING || screenState == ScreenState.PAUSE) {
            saveManager.saveGame(player, inventoryManager, questManager, world, timeManager.elapsedSeconds)
        }
    }

    fun release() {
        audioManager.release()
        spriteAtlas.release()
    }

    fun update(dt: Float) {
        if (toastTimer > 0f) {
            toastTimer -= dt
            if (toastTimer <= 0f) toastMessage = null
        }

        if (screenState != ScreenState.PLAYING) {
            return
        }

        // Advance shader-free TimeManager (updates globalBrightness & overlay tint)
        timeManager.update(dt)

        if (!dialogueSystem.isOpen) {
            player.update(
                dt = dt,
                moveX = touchControls.moveX,
                moveY = touchControls.moveY,
                wantsRun = touchControls.runToggled,
                world = world
            )

            // Discover areas on entry
            val newlyDiscovered = world.updateAreaDiscovery(player.x, player.y)
            if (newlyDiscovered != null) {
                showToast("Entered $newlyDiscovered")
            }

            // Update Guard Alden
            guardAlden.update(dt, timeManager.isDuskOrNight)

            // Update pooled enemies with TimeManager globalBrightness awareness
            for (enemy in enemyPool.enemies) {
                val dmgToPlayer = enemy.update(dt, player, world, timeManager.globalBrightness)
                if (dmgToPlayer > 0) {
                    audioManager.playSfx(AudioManager.SFX_HIT)
                    combatSystem.spawnFloatingText(
                        player.x,
                        player.y - 14f,
                        "-$dmgToPlayer",
                        Color.rgb(235, 92, 88)
                    )
                }
            }
            enemyPool.applySeparation(world)

            // Update pooled loot drops & auto-pickup when walking close
            for (drop in lootPool.drops) {
                if (!drop.active) continue
                drop.update(dt)
                if (hypot(drop.x - player.x, drop.y - player.y) <= 14f) {
                    collectLootDrop(drop)
                }
            }

            if (player.isDead) {
                touchControls.resetStick()
                screenState = ScreenState.GAME_OVER
            }
        }

        combatSystem.updateFloatingTexts(dt)
        updateCameraSmooth()
    }

    private fun collectLootDrop(drop: com.oakhollow.rpg.entities.LootDrop) {
        var picked = false
        if (drop.goldAmount > 0) {
            player.gold += drop.goldAmount
            combatSystem.spawnFloatingText(drop.x, drop.y - 8f, "+${drop.goldAmount}G", Color.rgb(244, 206, 92))
            picked = true
        }
        val itemId = drop.itemId
        if (itemId != null && drop.itemQuantity > 0) {
            if (inventoryManager.addItem(itemId, drop.itemQuantity)) {
                val name = ItemManager.get(itemId)?.name ?: itemId
                showToast("Picked up $name")
                picked = true
            } else {
                showToast("Inventory full!")
            }
        }
        if (picked) {
            audioManager.playSfx(AudioManager.SFX_PICKUP)
            drop.active = false
        }
    }

    private fun snapCameraToPlayer() {
        val maxCamX = (world.mapWidth * GameConfig.TILE_SIZE - GameConfig.VIRTUAL_WIDTH).toFloat()
        val maxCamY = (world.mapHeight * GameConfig.TILE_SIZE - GameConfig.VIRTUAL_HEIGHT).toFloat()
        camX = (player.x - GameConfig.VIRTUAL_WIDTH * 0.5f).coerceIn(0f, maxCamX)
        camY = (player.y - GameConfig.VIRTUAL_HEIGHT * 0.5f).coerceIn(0f, maxCamY)
    }

    private fun updateCameraSmooth() {
        val maxCamX = (world.mapWidth * GameConfig.TILE_SIZE - GameConfig.VIRTUAL_WIDTH).toFloat()
        val maxCamY = (world.mapHeight * GameConfig.TILE_SIZE - GameConfig.VIRTUAL_HEIGHT).toFloat()
        val targetX = (player.x - GameConfig.VIRTUAL_WIDTH * 0.5f).coerceIn(0f, maxCamX)
        val targetY = (player.y - GameConfig.VIRTUAL_HEIGHT * 0.5f).coerceIn(0f, maxCamY)
        camX += (targetX - camX) * 0.22f
        camY += (targetY - camY) * 0.22f
    }

    private fun canInteractNow(): Boolean {
        if (hypot(guardAlden.x - player.x, guardAlden.y - player.y) <= 28f) return true
        return world.findNearbyInteractable(player.x, player.y) != null
    }

    private fun triggerInteraction() {
        if (dialogueSystem.isOpen) {
            audioManager.playSfx(AudioManager.SFX_UI)
            dialogueSystem.advance()
            return
        }

        // 1. Guard Alden nearby?
        if (hypot(guardAlden.x - player.x, guardAlden.y - player.y) <= 28f) {
            audioManager.playSfx(AudioManager.SFX_UI)
            interactWithGuardAlden()
            return
        }

        // 2. World object nearby?
        val obj = world.findNearbyInteractable(player.x, player.y) ?: return
        audioManager.playSfx(AudioManager.SFX_UI)
        when (obj.type) {
            InteractableType.SIGN -> {
                dialogueSystem.open(obj.title, listOf(obj.message))
            }
            InteractableType.HEAL_POINT -> {
                val healed = player.heal(player.maxHp)
                player.stamina = player.maxStamina
                val msg = if (healed > 0) "${obj.message} (+$healed HP)" else obj.message
                dialogueSystem.open(obj.title, listOf(msg))
            }
            InteractableType.CHEST -> {
                if (obj.consumed) {
                    dialogueSystem.open(obj.title, listOf("The chest is empty."))
                } else {
                    world.markChestOpened(obj.id)
                    player.gold += 25
                    inventoryManager.addItem(ItemManager.ID_HEALING_POTION, 1)
                    audioManager.playSfx(AudioManager.SFX_PICKUP)
                    dialogueSystem.open(obj.title, listOf("Found a Healing Potion and 25 Gold!"))
                }
            }
        }
    }

    private fun interactWithGuardAlden() {
        val q = questManager.getQuest(QuestManager.QUEST_TROUBLE_IN_FOREST) ?: return
        when (q.status) {
            QuestStatus.AVAILABLE -> {
                dialogueSystem.open(
                    guardAlden.name,
                    listOf(
                        "Hold there, traveler. Slimes have spilled out of Whispering Woods to the north.",
                        "Defeat 5 Forest Slimes so the road stays safe, and I'll reward you with 100 XP, 50 Gold, and Leather Armor."
                    )
                ) {
                    questManager.acceptQuest(QuestManager.QUEST_TROUBLE_IN_FOREST)
                    showToast("Quest Accepted: Trouble in the Forest")
                }
            }
            QuestStatus.ACTIVE -> {
                dialogueSystem.open(
                    guardAlden.name,
                    listOf("Keep pressing north into Whispering Woods. Progress: ${q.progress}/${q.targetCount} Forest Slimes defeated.")
                )
            }
            QuestStatus.READY_TO_TURN_IN -> {
                dialogueSystem.open(
                    guardAlden.name,
                    listOf("Fine bladework! The woods are calmer already. Take your reward as promised.")
                ) {
                    if (questManager.completeAndReward(QuestManager.QUEST_TROUBLE_IN_FOREST, player, inventoryManager)) {
                        audioManager.playSfx(AudioManager.SFX_QUEST)
                        showToast("Quest Complete! +100 XP, +50G, Leather Armor")
                    }
                }
            }
            QuestStatus.COMPLETED -> {
                dialogueSystem.open(
                    guardAlden.name,
                    listOf("Oakhollow owes you a debt, ${player.name}. Stay sharp out on the trails.")
                )
            }
        }
    }

    fun onTouchEvent(event: MotionEvent, vx: Float, vy: Float, screenW: Float, screenH: Float) {
        if (screenState == ScreenState.PLAYING) {
            if (dialogueSystem.isOpen) {
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    audioManager.playSfx(AudioManager.SFX_UI)
                    dialogueSystem.advance()
                }
                return
            }

            val action = touchControls.handleTouch(event, screenW, screenH, settings)
            when (action) {
                HudAction.ATTACK -> {
                    combatSystem.performPlayerAttack(player, enemyPool, lootPool, questManager, audioManager)
                }
                HudAction.INTERACT -> triggerInteraction()
                HudAction.TOGGLE_RUN -> audioManager.playSfx(AudioManager.SFX_UI)
                HudAction.QUICK_POTION -> {
                    audioManager.playSfx(AudioManager.SFX_UI)
                    showToast(inventoryManager.useFirstPotion(player))
                }
                HudAction.INVENTORY -> {
                    audioManager.playSfx(AudioManager.SFX_UI)
                    touchControls.resetStick()
                    screenState = ScreenState.INVENTORY
                    onInventoryVisibilityChanged?.invoke(true)
                }
                HudAction.QUESTS -> {
                    audioManager.playSfx(AudioManager.SFX_UI)
                    touchControls.resetStick()
                    screenState = ScreenState.QUESTS
                }
                HudAction.MAP -> {
                    audioManager.playSfx(AudioManager.SFX_UI)
                    touchControls.resetStick()
                    screenState = ScreenState.MAP
                }
                HudAction.PAUSE -> {
                    audioManager.playSfx(AudioManager.SFX_UI)
                    touchControls.resetStick()
                    screenState = ScreenState.PAUSE
                }
                HudAction.NONE -> Unit
            }
            return
        }

        // Modal screens respond to ACTION_DOWN taps
        if (event.actionMasked != MotionEvent.ACTION_DOWN) return

        when (screenState) {
            ScreenState.TITLE -> handleTitleTouch(vx, vy)
            ScreenState.INVENTORY -> handleInventoryTouch(vx, vy)
            ScreenState.QUESTS -> {
                if (uiManager.inRect(vx, vy, 348f, 40f, 46f, 16f) || vx < 74f || vx > 406f) {
                    audioManager.playSfx(AudioManager.SFX_UI)
                    screenState = ScreenState.PLAYING
                }
            }
            ScreenState.MAP -> {
                audioManager.playSfx(AudioManager.SFX_UI)
                screenState = ScreenState.PLAYING
            }
            ScreenState.PAUSE -> handlePauseTouch(vx, vy)
            ScreenState.SETTINGS -> handleSettingsTouch(vx, vy)
            ScreenState.GAME_OVER -> {
                if (uiManager.inRect(vx, vy, 170f, 146f, 140f, 26f)) {
                    audioManager.playSfx(AudioManager.SFX_UI)
                    player.respawn(world.villageSpawnX, world.villageSpawnY)
                    snapCameraToPlayer()
                    screenState = ScreenState.PLAYING
                    showToast("Recovered at Oakhollow Village")
                }
            }
            ScreenState.PLAYING -> Unit
        }
    }

    private fun handleTitleTouch(vx: Float, vy: Float) {
        val hasSave = saveManager.hasSaveFile()
        if (hasSave && uiManager.inRect(vx, vy, 165f, 108f, 150f, 26f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            loadSavedGame()
        } else if (uiManager.inRect(vx, vy, 165f, 142f, 150f, 26f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            startNewGame(stayOnTitle = false)
        } else if (uiManager.inRect(vx, vy, 165f, 176f, 150f, 26f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            returnFromSettingsState = ScreenState.TITLE
            screenState = ScreenState.SETTINGS
        }
    }

    private fun handleInventoryTouch(vx: Float, vy: Float) {
        if (uiManager.inRect(vx, vy, 380f, 26f, 46f, 16f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            screenState = ScreenState.PLAYING
            return
        }

        // Check 4x4 grid taps
        val startX = 56f
        val startY = 46f
        val cellSize = 32f
        val gap = 4f
        for (i in 0 until GameConfig.MAX_INVENTORY_SLOTS) {
            val col = i % 4
            val row = i / 4
            val cx = startX + col * (cellSize + gap)
            val cy = startY + row * (cellSize + gap)
            if (uiManager.inRect(vx, vy, cx, cy, cellSize, cellSize)) {
                audioManager.playSfx(AudioManager.SFX_UI)
                uiManager.selectedInventoryIndex = i
                return
            }
        }

        val rx = 216f
        if (uiManager.inRect(vx, vy, rx, 114f, 88f, 16f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            showToast(inventoryManager.unequipSlot(EquipSlot.WEAPON, player))
        } else if (uiManager.inRect(vx, vy, rx + 96f, 114f, 88f, 16f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            showToast(inventoryManager.unequipSlot(EquipSlot.ARMOR, player))
        } else if (uiManager.inRect(vx, vy, rx, 214f, 96f, 22f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            showToast(inventoryManager.useOrEquipSlot(uiManager.selectedInventoryIndex, player))
        } else if (uiManager.inRect(vx, vy, rx + 106f, 214f, 96f, 22f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            showToast(inventoryManager.dropSlot(uiManager.selectedInventoryIndex))
        }
    }

    private fun handlePauseTouch(vx: Float, vy: Float) {
        if (uiManager.inRect(vx, vy, 170f, 68f, 140f, 24f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            screenState = ScreenState.PLAYING
        } else if (uiManager.inRect(vx, vy, 170f, 98f, 140f, 24f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            val ok = saveManager.saveGame(player, inventoryManager, questManager, world, timeManager.elapsedSeconds)
            showToast(if (ok) "Game saved offline!" else "Save failed.")
            screenState = ScreenState.PLAYING
        } else if (uiManager.inRect(vx, vy, 170f, 128f, 140f, 24f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            loadSavedGame()
        } else if (uiManager.inRect(vx, vy, 170f, 158f, 140f, 24f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            returnFromSettingsState = ScreenState.PAUSE
            screenState = ScreenState.SETTINGS
        } else if (uiManager.inRect(vx, vy, 170f, 188f, 140f, 24f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            screenState = ScreenState.TITLE
        }
    }

    private fun handleSettingsTouch(vx: Float, vy: Float) {
        if (uiManager.inRect(vx, vy, 318f, 36f, 48f, 16f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            saveManager.saveSettings(settings)
            screenState = returnFromSettingsState
            return
        }
        if (uiManager.inRect(vx, vy, 286f, 64f, 34f, 18f)) {
            settings.controlScale = (settings.controlScale - 0.1f).coerceIn(0.75f, 1.35f)
        } else if (uiManager.inRect(vx, vy, 326f, 64f, 34f, 18f)) {
            settings.controlScale = (settings.controlScale + 0.1f).coerceIn(0.75f, 1.35f)
        } else if (uiManager.inRect(vx, vy, 286f, 96f, 34f, 18f)) {
            settings.controlOpacity = (settings.controlOpacity - 0.1f).coerceIn(0.35f, 1.0f)
        } else if (uiManager.inRect(vx, vy, 326f, 96f, 34f, 18f)) {
            settings.controlOpacity = (settings.controlOpacity + 0.1f).coerceIn(0.35f, 1.0f)
        } else if (uiManager.inRect(vx, vy, 286f, 128f, 34f, 18f)) {
            settings.sfxVolume = (settings.sfxVolume - 0.15f).coerceIn(0f, 1.0f)
        } else if (uiManager.inRect(vx, vy, 326f, 128f, 34f, 18f)) {
            settings.sfxVolume = (settings.sfxVolume + 0.15f).coerceIn(0f, 1.0f)
        } else if (uiManager.inRect(vx, vy, 286f, 160f, 74f, 18f)) {
            settings.muted = !settings.muted
        } else {
            return
        }
        audioManager.updateSettings(settings)
        audioManager.playSfx(AudioManager.SFX_UI)
        saveManager.saveSettings(settings)
    }

    private fun showToast(msg: String) {
        toastMessage = msg
        toastTimer = 2.4f
    }

    fun render(canvas: Canvas) {
        canvas.drawColor(Color.BLACK)

        // 1. World terrain & props (chunk-culled)
        world.render(canvas, spriteAtlas, camX, camY, drawPaint)

        // 2. Loot pouches
        for (drop in lootPool.drops) {
            drop.render(canvas, spriteAtlas, camX, camY, drawPaint)
        }

        // 3. NPC Guard Alden with quest indicator
        val q = questManager.getQuest(QuestManager.QUEST_TROUBLE_IN_FOREST)
        val guardMarker = when (q?.status) {
            QuestStatus.AVAILABLE -> "!"
            QuestStatus.READY_TO_TURN_IN -> "?"
            else -> null
        }
        guardAlden.render(canvas, spriteAtlas, camX, camY, drawPaint, guardMarker)

        // 4. Enemies
        for (enemy in enemyPool.enemies) {
            enemy.render(canvas, spriteAtlas, camX, camY, drawPaint)
        }

        // 5. Player
        player.render(canvas, spriteAtlas, camX, camY, drawPaint)

        // 6. Floating combat/XP text
        combatSystem.renderFloatingTexts(canvas, camX, camY)

        // 7. Shader-free TimeManager global brightness tint
        timeManager.renderBrightnessOverlay(canvas, nightOverlayPaint)

        // 8. UI & Touch Overlay
        when (screenState) {
            ScreenState.TITLE -> uiManager.renderTitleScreen(canvas, saveManager.hasSaveFile())
            ScreenState.PLAYING -> {
                val area = world.getAreaNameAt(player.x, player.y)
                uiManager.renderHud(
                    canvas = canvas,
                    player = player,
                    inventory = inventoryManager,
                    quests = questManager,
                    areaName = area,
                    timeText = "${timeManager.phase.label} ${timeManager.formatClock()}",
                    toastMessage = toastMessage,
                    dialogue = dialogueSystem
                )
                if (!dialogueSystem.isOpen) {
                    val potCount = inventoryManager.countItem(ItemManager.ID_HEALING_POTION) +
                        inventoryManager.countItem(ItemManager.ID_HERBAL_BREAD)
                    touchControls.render(canvas, settings, canInteractNow(), potCount)
                }
            }
            ScreenState.INVENTORY -> {
                if (onInventoryVisibilityChanged == null) {
                    uiManager.renderInventoryModal(canvas, spriteAtlas, player, inventoryManager)
                }
            }
            ScreenState.QUESTS -> uiManager.renderQuestsModal(canvas, questManager)
            ScreenState.MAP -> mapManager.renderMapOverlay(canvas, world, player, guardAlden, questManager)
            ScreenState.PAUSE -> uiManager.renderPauseModal(canvas)
            ScreenState.SETTINGS -> uiManager.renderSettingsModal(canvas, settings)
            ScreenState.GAME_OVER -> uiManager.renderGameOverModal(canvas)
        }
    }
}
