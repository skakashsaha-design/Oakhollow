package com.oakhollow.rpg.core

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import com.oakhollow.rpg.entities.AnimalPool
import com.oakhollow.rpg.entities.EnemyPool
import com.oakhollow.rpg.entities.LootPool
import com.oakhollow.rpg.entities.NPC
import com.oakhollow.rpg.entities.NpcManager
import com.oakhollow.rpg.entities.NpcRole
import com.oakhollow.rpg.entities.Player
import com.oakhollow.rpg.graphics.GlCubeRenderer
import com.oakhollow.rpg.graphics.Renderer3D
import com.oakhollow.rpg.graphics.SpriteAtlas
import com.oakhollow.rpg.systems.AudioManager
import com.oakhollow.rpg.systems.CombatSystem
import com.oakhollow.rpg.systems.DialogueSystem
import com.oakhollow.rpg.systems.EquipSlot
import com.oakhollow.rpg.systems.GameSettings
import com.oakhollow.rpg.systems.InventoryManager
import com.oakhollow.rpg.systems.ItemManager
import com.oakhollow.rpg.systems.KeyMapper
import com.oakhollow.rpg.systems.MapManager
import com.oakhollow.rpg.systems.MappedAction
import com.oakhollow.rpg.systems.QuestManager
import com.oakhollow.rpg.systems.QuestStatus
import com.oakhollow.rpg.systems.SaveManager
import com.oakhollow.rpg.systems.TimeManager
import com.oakhollow.rpg.ui.HudAction
import com.oakhollow.rpg.ui.ScreenState
import com.oakhollow.rpg.ui.SettingsTab
import com.oakhollow.rpg.ui.TouchControls
import com.oakhollow.rpg.ui.UIManager
import com.oakhollow.rpg.world.InteractableType
import com.oakhollow.rpg.world.WorldManager
import kotlin.math.hypot

/**
 * Central game state & system coordinator.
 * Integrates 128x96 multi-region open world, 2.5D/3D depth rendering, 5 enemy species,
 * 4 wild animal species, 7 NPCs (including Shops, Blacksmith, Healer, Quest Givers),
 * Android-first TouchControls & KeyMapper, and strictly non-overlapping screens.
 */
class GameManager(context: Context) {

    private val spriteAtlas = SpriteAtlas()
    private val renderer3D = Renderer3D()
    private val world = WorldManager()
    private val player = Player()
    private val npcManager = NpcManager()
    private val enemyPool = EnemyPool()
    private val animalPool = AnimalPool()
    private val lootPool = LootPool()

    private val combatSystem = CombatSystem()
    private val dialogueSystem = DialogueSystem()
    private val questManager = QuestManager()
    private val inventoryManager = InventoryManager()
    private val mapManager = MapManager()
    private val saveManager = SaveManager(context)
    private val keyMapper = KeyMapper()
    private var settings: GameSettings = saveManager.loadSettings(keyMapper)
    private val audioManager = AudioManager(settings)

    private val touchControls = TouchControls()
    private val uiManager = UIManager()
    private val timeManager = TimeManager()

    private var screenState = ScreenState.TITLE
    private var returnFromSettingsState = ScreenState.TITLE

    private var camX = 0f
    private var camY = 0f
    private var toastMessage: String? = null
    private var toastTimer: Float = 0f
    private var ambientParticleTimer: Float = 0f
    private var glSpinAngle: Float = 0f
    private var glWasActiveLastFrame: Boolean = false

    @Volatile
    private var dpadMoveX: Float = 0f
    @Volatile
    private var dpadMoveY: Float = 0f

    private var lastDpadVisible: Boolean? = null
    private var lastDpadLeftHanded: Boolean = false
    private var lastDpadOpacity: Float = -1f
    private var lastDpadScale: Float = -1f
    private var lastDpadEightWay: Boolean = true

    var glCubeRenderer: GlCubeRenderer? = null
    var onRequestGlRender: (() -> Unit)? = null
    var onInventoryVisibilityChanged: ((Boolean) -> Unit)? = null
    var onDpadStateChanged: ((visible: Boolean, leftHanded: Boolean, opacity: Float, scale: Float, eightWay: Boolean) -> Unit)? = null

    private val drawPaint = Paint().apply { isFilterBitmap = false }
    private val nightOverlayPaint = Paint()
    private val markerPaint = Paint().apply {
        color = Color.rgb(245, 206, 84)
        textSize = 8.5f
        textAlign = Paint.Align.CENTER
        isAntiAlias = false
    }
    private val hpBgPaint = Paint().apply { color = Color.rgb(28, 22, 24) }
    private val hpFillPaint = Paint().apply { color = Color.rgb(206, 62, 58) }
    private val telegraphPaint = Paint().apply {
        color = Color.argb(195, 246, 188, 72)
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
    }

    init {
        startNewGame(stayOnTitle = true)
    }

    fun getPlayer(): Player = player
    fun getInventory(): InventoryManager = inventoryManager
    fun getSpriteAtlas(): SpriteAtlas = spriteAtlas
    fun getTargetFps(): Int = settings.targetFps
    fun isPixelCrispEnabled(): Boolean = settings.pixelCrisp
    fun playUiClickSfx() = audioManager.playSfx(AudioManager.SFX_UI)

    fun onAppResume() {
        audioManager.setMusicActive(true)
    }

    fun onAppPause() {
        clearHeldInputs()
        audioManager.setMusicActive(false)
        if (screenState == ScreenState.PLAYING || screenState == ScreenState.PAUSE || screenState == ScreenState.INVENTORY) {
            saveManager.saveGame(player, inventoryManager, questManager, world, timeManager.elapsedSeconds)
        }
    }

    fun clearHeldInputs() {
        dpadMoveX = 0f
        dpadMoveY = 0f
        keyMapper.clearHeld()
    }

    fun setDpadInput(dx: Float, dy: Float) {
        dpadMoveX = dx.coerceIn(-1f, 1f)
        dpadMoveY = dy.coerceIn(-1f, 1f)
    }

    fun syncDpadOverlay(force: Boolean = false) {
        val visible = screenState == ScreenState.PLAYING && !dialogueSystem.isOpen
        if (force ||
            lastDpadVisible != visible ||
            lastDpadLeftHanded != settings.leftHandedLayout ||
            lastDpadOpacity != settings.controlOpacity ||
            lastDpadScale != settings.controlScale ||
            lastDpadEightWay != settings.useDpadControls
        ) {
            lastDpadVisible = visible
            lastDpadLeftHanded = settings.leftHandedLayout
            lastDpadOpacity = settings.controlOpacity
            lastDpadScale = settings.controlScale
            lastDpadEightWay = settings.useDpadControls
            onDpadStateChanged?.invoke(
                visible,
                settings.leftHandedLayout,
                settings.controlOpacity,
                settings.controlScale,
                settings.useDpadControls
            )
        }
    }

    fun useOrEquipInventorySlot(index: Int) {
        showToast(inventoryManager.useOrEquipSlot(index, player))
    }

    fun dropInventorySlot(index: Int) {
        showToast(inventoryManager.dropSlot(index))
    }

    fun unequipGearSlot(slot: EquipSlot) {
        showToast(inventoryManager.unequipSlot(slot, player))
    }

    private fun setScreenState(next: ScreenState) {
        if (screenState == next) {
            syncDpadOverlay()
            return
        }
        val wasInv = screenState == ScreenState.INVENTORY
        val willBeInv = next == ScreenState.INVENTORY
        screenState = next
        if (wasInv && !willBeInv) {
            onInventoryVisibilityChanged?.invoke(false)
        } else if (!wasInv && willBeInv) {
            onInventoryVisibilityChanged?.invoke(true)
        }
        syncDpadOverlay()
    }

    fun closeInventoryOverlay(saveNow: Boolean = true) {
        if (saveNow) {
            saveManager.saveGame(player, inventoryManager, questManager, world, timeManager.elapsedSeconds)
        }
        setScreenState(ScreenState.PLAYING)
    }

    fun handleBackPressed(): Boolean {
        if (screenState == ScreenState.SETTINGS && keyMapper.awaitingRebind != null) {
            keyMapper.awaitingRebind = null
            return true
        }
        return when (screenState) {
            ScreenState.INVENTORY -> {
                closeInventoryOverlay(saveNow = true)
                true
            }
            ScreenState.SHOP, ScreenState.QUESTS, ScreenState.MAP -> {
                setScreenState(ScreenState.PLAYING)
                true
            }
            ScreenState.SETTINGS -> {
                saveManager.saveSettings(settings, keyMapper)
                setScreenState(returnFromSettingsState)
                true
            }
            ScreenState.PAUSE -> {
                setScreenState(ScreenState.PLAYING)
                true
            }
            ScreenState.PLAYING -> {
                if (dialogueSystem.isOpen) {
                    dialogueSystem.close(false)
                } else {
                    clearHeldInputs()
                    setScreenState(ScreenState.PAUSE)
                }
                true
            }
            else -> false
        }
    }

    fun onAndroidKeyDown(keyCode: Int): Boolean {
        if (screenState == ScreenState.SETTINGS && uiManager.activeSettingsTab == SettingsTab.KEY_MAPPER) {
            if (keyMapper.awaitingRebind != null) {
                keyMapper.onKeyDown(keyCode)
                audioManager.playSfx(AudioManager.SFX_UI)
                saveManager.saveSettings(settings, keyMapper)
                return true
            }
        }

        val action = keyMapper.onKeyDown(keyCode) ?: return false

        if (screenState != ScreenState.PLAYING) {
            if (action == MappedAction.PAUSE || (action == MappedAction.INVENTORY && screenState == ScreenState.INVENTORY)) {
                return handleBackPressed()
            }
            return true
        }

        if (dialogueSystem.isOpen) {
            if (action == MappedAction.INTERACT || action == MappedAction.ATTACK) {
                audioManager.playSfx(AudioManager.SFX_UI)
                dialogueSystem.advance()
            }
            return true
        }

        when (action) {
            MappedAction.ATTACK -> combatSystem.performPlayerAttack(player, enemyPool, lootPool, questManager, audioManager, renderer3D)
            MappedAction.INTERACT -> triggerInteraction()
            MappedAction.QUICK_POTION -> {
                audioManager.playSfx(AudioManager.SFX_UI)
                showToast(inventoryManager.useFirstPotion(player))
            }
            MappedAction.INVENTORY -> {
                audioManager.playSfx(AudioManager.SFX_UI)
                clearHeldInputs()
                setScreenState(ScreenState.INVENTORY)
            }
            MappedAction.QUESTS -> {
                audioManager.playSfx(AudioManager.SFX_UI)
                clearHeldInputs()
                setScreenState(ScreenState.QUESTS)
            }
            MappedAction.MAP -> {
                audioManager.playSfx(AudioManager.SFX_UI)
                clearHeldInputs()
                setScreenState(ScreenState.MAP)
            }
            MappedAction.PAUSE -> {
                audioManager.playSfx(AudioManager.SFX_UI)
                clearHeldInputs()
                setScreenState(ScreenState.PAUSE)
            }
            else -> Unit
        }
        return true
    }

    fun onAndroidKeyUp(keyCode: Int): Boolean {
        return keyMapper.onKeyUp(keyCode)
    }

    fun onGamepadStickMove(ax: Float, ay: Float) {
        keyMapper.setAnalogAxis(ax, ay)
    }

    fun onViewportReady(@Suppress("UNUSED_PARAMETER") w: Int, @Suppress("UNUSED_PARAMETER") h: Int) {
        // Virtual 480x270 viewport handles scaling cleanly in GameView
    }

    private fun startNewGame(stayOnTitle: Boolean = false) {
        player.resetNewGame(world.villageSpawnX, world.villageSpawnY)
        inventoryManager.resetStarterLoadout(player)
        questManager.resetQuests()
        lootPool.clearAll()
        enemyPool.spawnWorldEnemies()
        animalPool.spawnWildlife()
        world.resetInteractables()
        world.discoveredAreas.clear()
        world.discoveredAreas.add("Oakhollow Village")
        timeManager.reset()
        dialogueSystem.close(false)
        clearHeldInputs()
        snapCameraToPlayer()
        if (!stayOnTitle) {
            setScreenState(ScreenState.PLAYING)
            showToast("Welcome to Oakhollow Village!")
        } else {
            setScreenState(ScreenState.TITLE)
        }
    }

    private fun loadSavedGame() {
        world.resetInteractables()
        val loadedTime = saveManager.loadGame(player, inventoryManager, questManager, world)
        if (loadedTime != null) {
            timeManager.setTimeSeconds(loadedTime)
            lootPool.clearAll()
            enemyPool.spawnWorldEnemies()
            animalPool.spawnWildlife()
            dialogueSystem.close(false)
            clearHeldInputs()
            snapCameraToPlayer()
            setScreenState(ScreenState.PLAYING)
            showToast("Adventure resumed.")
        } else {
            showToast("No saved game found.")
        }
    }

    fun release() {
        audioManager.release()
        spriteAtlas.release()
    }

    fun update(dt: Float) {
        glSpinAngle = (glSpinAngle + dt * 75f) % 360f
        renderer3D.updateParticles(dt)
        syncDpadOverlay()

        if (toastTimer > 0f) {
            toastTimer -= dt
            if (toastTimer <= 0f) toastMessage = null
        }

        if (screenState != ScreenState.PLAYING) {
            return
        }

        world.update(dt)
        timeManager.update(dt)

        if (!dialogueSystem.isOpen) {
            val keyX = keyMapper.getMoveX()
            val keyY = keyMapper.getMoveY()
            val mx = if (keyX != 0f) keyX else dpadMoveX
            val my = if (keyY != 0f) keyY else dpadMoveY
            val wantsRun = touchControls.runToggled || keyMapper.isRunHeld()

            player.update(
                dt = dt,
                moveX = mx,
                moveY = my,
                wantsRun = wantsRun,
                world = world,
                renderer3D = renderer3D
            )

            val newlyDiscovered = world.updateAreaDiscovery(player.x, player.y)
            if (newlyDiscovered != null) {
                showToast("Discovered $newlyDiscovered!")
            }

            npcManager.updateAll(dt, timeManager.isDuskOrNight)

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
            enemyPool.applySeparation(world, player)

            for (animal in animalPool.animals) {
                animal.update(dt, player, world)
            }

            for (drop in lootPool.drops) {
                if (!drop.active) continue
                drop.update(dt)
                if (hypot(drop.x - player.x, drop.y - player.y) <= 15f) {
                    collectLootDrop(drop)
                }
            }

            // Ambient fireflies at dusk/night
            if (timeManager.isDuskOrNight) {
                ambientParticleTimer -= dt
                if (ambientParticleTimer <= 0f) {
                    ambientParticleTimer = 0.45f
                    val ox = ((System.nanoTime() and 0xFF) - 128).toFloat()
                    val oy = (((System.nanoTime() shr 8) and 0x7F) - 64).toFloat()
                    renderer3D.spawnParticle(
                        wx = player.x + ox,
                        wy = player.y + oy,
                        vz = 10f,
                        vx = 6f,
                        vy = -4f,
                        life = 1.6f,
                        color = Color.rgb(198, 244, 134),
                        size = 2f
                    )
                }
            }

            if (player.isDead) {
                clearHeldInputs()
                setScreenState(ScreenState.GAME_OVER)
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
        camX += (targetX - camX) * 0.24f
        camY += (targetY - camY) * 0.24f
    }

    private fun canInteractNow(): Boolean {
        if (npcManager.findNearby(player.x, player.y) != null) return true
        return world.findNearbyInteractable(player.x, player.y) != null
    }

    private fun triggerInteraction() {
        if (dialogueSystem.isOpen) {
            audioManager.playSfx(AudioManager.SFX_UI)
            dialogueSystem.advance()
            return
        }

        val npc = npcManager.findNearby(player.x, player.y)
        if (npc != null) {
            audioManager.playSfx(AudioManager.SFX_UI)
            interactWithNpc(npc)
            return
        }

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
                    player.gold += obj.rewardGold
                    inventoryManager.addItem(obj.rewardItemId, 1)
                    audioManager.playSfx(AudioManager.SFX_PICKUP)
                    dialogueSystem.open(obj.title, listOf(obj.message))
                }
            }
        }
    }

    private fun interactWithNpc(npc: NPC) {
        if (npc.role == NpcRole.MERCHANT) {
            uiManager.currentShopTitle = "${npc.name}'s Shop"
            uiManager.currentShopStock = if (npc.shopId == "outpost_shop") {
                ItemManager.OUTPOST_SHOP_STOCK
            } else {
                ItemManager.OAKHOLLOW_SHOP_STOCK
            }
            uiManager.shopBuyMode = true
            uiManager.selectedShopIndex = 0
            clearHeldInputs()
            setScreenState(ScreenState.SHOP)
            return
        }

        if (npc.role == NpcRole.HEALER) {
            val healed = player.heal(player.maxHp)
            player.stamina = player.maxStamina
            val msg = if (healed > 0) {
                "Let me tend those wounds, ${player.name}. Restored +$healed HP and full stamina."
            } else {
                "You look hale and strong, ${player.name}! Visit anytime if the wilds wear you down."
            }
            dialogueSystem.open(npc.name, listOf(msg))
            return
        }

        val q = questManager.getQuestForNpc(npc.id)
        if (q != null) {
            when (q.status) {
                QuestStatus.AVAILABLE -> {
                    dialogueSystem.open(
                        npc.name,
                        listOf(
                            q.description,
                            "Reward upon completion: ${q.rewardXp} XP and ${q.rewardGold} Gold."
                        )
                    ) {
                        questManager.acceptQuest(q.id)
                        showToast("Quest Accepted: ${q.title}")
                    }
                    return
                }
                QuestStatus.ACTIVE -> {
                    dialogueSystem.open(
                        npc.name,
                        listOf("${q.title}: Progress ${q.progress}/${q.targetCount}. Keep pressing on!")
                    )
                    return
                }
                QuestStatus.READY_TO_TURN_IN -> {
                    dialogueSystem.open(
                        npc.name,
                        listOf("Well fought, ${player.name}! Here is the reward I promised.")
                    ) {
                        if (questManager.completeAndReward(q.id, player, inventoryManager)) {
                            audioManager.playSfx(AudioManager.SFX_QUEST)
                            val itemTxt = q.rewardItemId?.let { ", ${ItemManager.get(it)?.name ?: it}" } ?: ""
                            showToast("Quest Clear! +${q.rewardXp} XP, +${q.rewardGold}G$itemTxt")
                        }
                    }
                    return
                }
                QuestStatus.COMPLETED -> {
                    dialogueSystem.open(
                        npc.name,
                        listOf("Safe travels across Oakhollow and Thornbrook, ${player.name}.")
                    )
                    return
                }
            }
        }

        dialogueSystem.open(npc.name, listOf("Stay sharp on the forest trails, traveler."))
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
                    combatSystem.performPlayerAttack(player, enemyPool, lootPool, questManager, audioManager, renderer3D)
                }
                HudAction.INTERACT -> triggerInteraction()
                HudAction.TOGGLE_RUN -> audioManager.playSfx(AudioManager.SFX_UI)
                HudAction.QUICK_POTION -> {
                    audioManager.playSfx(AudioManager.SFX_UI)
                    showToast(inventoryManager.useFirstPotion(player))
                }
                HudAction.INVENTORY -> {
                    audioManager.playSfx(AudioManager.SFX_UI)
                    clearHeldInputs()
                    setScreenState(ScreenState.INVENTORY)
                }
                HudAction.QUESTS -> {
                    audioManager.playSfx(AudioManager.SFX_UI)
                    clearHeldInputs()
                    setScreenState(ScreenState.QUESTS)
                }
                HudAction.MAP -> {
                    audioManager.playSfx(AudioManager.SFX_UI)
                    clearHeldInputs()
                    setScreenState(ScreenState.MAP)
                }
                HudAction.PAUSE -> {
                    audioManager.playSfx(AudioManager.SFX_UI)
                    clearHeldInputs()
                    setScreenState(ScreenState.PAUSE)
                }
                HudAction.NONE -> Unit
            }
            return
        }

        if (event.actionMasked != MotionEvent.ACTION_DOWN) return

        when (screenState) {
            ScreenState.TITLE -> handleTitleTouch(vx, vy)
            ScreenState.INVENTORY -> handleInventoryTouch(vx, vy)
            ScreenState.SHOP -> handleShopTouch(vx, vy)
            ScreenState.QUESTS -> {
                if (uiManager.inRect(vx, vy, 368f, 19f, 46f, 15f) || vx < 54f || vx > 426f) {
                    audioManager.playSfx(AudioManager.SFX_UI)
                    setScreenState(ScreenState.PLAYING)
                }
            }
            ScreenState.MAP -> {
                audioManager.playSfx(AudioManager.SFX_UI)
                setScreenState(ScreenState.PLAYING)
            }
            ScreenState.PAUSE -> handlePauseTouch(vx, vy)
            ScreenState.SETTINGS -> handleSettingsTouch(vx, vy)
            ScreenState.GAME_OVER -> {
                if (uiManager.inRect(vx, vy, 170f, 146f, 140f, 26f)) {
                    audioManager.playSfx(AudioManager.SFX_UI)
                    player.respawn(world.villageSpawnX, world.villageSpawnY)
                    snapCameraToPlayer()
                    setScreenState(ScreenState.PLAYING)
                    showToast("Recovered at Oakhollow Village")
                }
            }
            ScreenState.PLAYING -> Unit
        }
    }

    private fun handleTitleTouch(vx: Float, vy: Float) {
        val hasSave = saveManager.hasSaveFile()
        if (hasSave && uiManager.inRect(vx, vy, 165f, 108f, 150f, 24f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            loadSavedGame()
        } else if (uiManager.inRect(vx, vy, 165f, 138f, 150f, 24f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            startNewGame(stayOnTitle = false)
        } else if (uiManager.inRect(vx, vy, 165f, 168f, 150f, 24f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            returnFromSettingsState = ScreenState.TITLE
            setScreenState(ScreenState.SETTINGS)
        }
    }

    private fun handleShopTouch(vx: Float, vy: Float) {
        if (uiManager.inRect(vx, vy, 380f, 24f, 46f, 16f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            setScreenState(ScreenState.PLAYING)
            return
        }
        if (uiManager.inRect(vx, vy, 58f, 44f, 82f, 16f)) {
            uiManager.shopBuyMode = true
            uiManager.selectedShopIndex = 0
            audioManager.playSfx(AudioManager.SFX_UI)
            return
        }
        if (uiManager.inRect(vx, vy, 146f, 44f, 82f, 16f)) {
            uiManager.shopBuyMode = false
            uiManager.selectedShopIndex = 0
            audioManager.playSfx(AudioManager.SFX_UI)
            return
        }
        for (i in 0 until 6) {
            val ry = 68f + i * 24f
            if (uiManager.inRect(vx, vy, 58f, ry, 212f, 21f)) {
                uiManager.selectedShopIndex = i
                audioManager.playSfx(AudioManager.SFX_UI)
                return
            }
        }
        if (uiManager.inRect(vx, vy, 284f, 214f, 138f, 22f)) {
            if (uiManager.shopBuyMode) {
                val stock = uiManager.currentShopStock
                if (uiManager.selectedShopIndex in stock.indices) {
                    val msg = inventoryManager.buyItem(stock[uiManager.selectedShopIndex], player)
                    audioManager.playSfx(AudioManager.SFX_PICKUP)
                    showToast(msg)
                }
            } else {
                val msg = inventoryManager.sellSlot(uiManager.selectedShopIndex, player)
                audioManager.playSfx(AudioManager.SFX_PICKUP)
                showToast(msg)
            }
        }
    }

    private fun handleInventoryTouch(vx: Float, vy: Float) {
        if (onInventoryVisibilityChanged != null) return

        if (uiManager.inRect(vx, vy, 380f, 26f, 46f, 16f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            setScreenState(ScreenState.PLAYING)
            return
        }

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
        if (uiManager.inRect(vx, vy, rx, 82f, 88f, 16f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            showToast(inventoryManager.unequipSlot(EquipSlot.WEAPON, player))
        } else if (uiManager.inRect(vx, vy, rx + 96f, 82f, 88f, 16f)) {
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
        if (uiManager.inRect(vx, vy, 170f, 66f, 140f, 24f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            setScreenState(ScreenState.PLAYING)
        } else if (uiManager.inRect(vx, vy, 170f, 96f, 140f, 24f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            val ok = saveManager.saveGame(player, inventoryManager, questManager, world, timeManager.elapsedSeconds)
            showToast(if (ok) "Game saved offline!" else "Save failed.")
            setScreenState(ScreenState.PLAYING)
        } else if (uiManager.inRect(vx, vy, 170f, 126f, 140f, 24f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            loadSavedGame()
        } else if (uiManager.inRect(vx, vy, 170f, 156f, 140f, 24f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            returnFromSettingsState = ScreenState.PAUSE
            setScreenState(ScreenState.SETTINGS)
        } else if (uiManager.inRect(vx, vy, 170f, 186f, 140f, 24f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            setScreenState(ScreenState.TITLE)
        }
    }

    private fun handleSettingsTouch(vx: Float, vy: Float) {
        if (uiManager.inRect(vx, vy, 376f, 24f, 48f, 18f)) {
            keyMapper.awaitingRebind = null
            audioManager.playSfx(AudioManager.SFX_UI)
            saveManager.saveSettings(settings, keyMapper)
            setScreenState(returnFromSettingsState)
            return
        }

        val tabWidth = 86f
        val tabGap = 6f
        val tabs = SettingsTab.values()
        for (i in tabs.indices) {
            val tx = 56f + i * (tabWidth + tabGap)
            if (uiManager.inRect(vx, vy, tx, 48f, tabWidth, 18f)) {
                keyMapper.awaitingRebind = null
                uiManager.activeSettingsTab = tabs[i]
                audioManager.playSfx(AudioManager.SFX_UI)
                return
            }
        }

        var changed = false
        when (uiManager.activeSettingsTab) {
            SettingsTab.AUDIO -> {
                if (uiManager.inRect(vx, vy, 310f, 82f, 46f, 20f)) {
                    settings.musicVolume = (settings.musicVolume - 0.1f).coerceIn(0f, 1f)
                    changed = true
                } else if (uiManager.inRect(vx, vy, 364f, 82f, 46f, 20f)) {
                    settings.musicVolume = (settings.musicVolume + 0.1f).coerceIn(0f, 1f)
                    changed = true
                } else if (uiManager.inRect(vx, vy, 310f, 114f, 46f, 20f)) {
                    settings.sfxVolume = (settings.sfxVolume - 0.1f).coerceIn(0f, 1f)
                    changed = true
                } else if (uiManager.inRect(vx, vy, 364f, 114f, 46f, 20f)) {
                    settings.sfxVolume = (settings.sfxVolume + 0.1f).coerceIn(0f, 1f)
                    changed = true
                } else if (uiManager.inRect(vx, vy, 310f, 146f, 100f, 20f)) {
                    settings.muted = !settings.muted
                    changed = true
                }
            }

            SettingsTab.GRAPHICS -> {
                if (uiManager.inRect(vx, vy, 310f, 76f, 100f, 19f)) {
                    settings.targetFps = when (settings.targetFps) {
                        30 -> 45
                        45 -> 60
                        else -> 30
                    }
                    changed = true
                } else if (uiManager.inRect(vx, vy, 310f, 104f, 100f, 19f)) {
                    settings.enable3DDepth = !settings.enable3DDepth
                    changed = true
                } else if (uiManager.inRect(vx, vy, 310f, 132f, 100f, 19f)) {
                    settings.pixelCrisp = !settings.pixelCrisp
                    changed = true
                } else if (uiManager.inRect(vx, vy, 310f, 160f, 100f, 19f)) {
                    settings.dayNightTintEnabled = !settings.dayNightTintEnabled
                    changed = true
                } else if (uiManager.inRect(vx, vy, 310f, 188f, 100f, 19f)) {
                    settings.showDamageNumbers = !settings.showDamageNumbers
                    changed = true
                }
            }

            SettingsTab.CONTROLS -> {
                if (uiManager.inRect(vx, vy, 310f, 78f, 46f, 20f)) {
                    settings.controlScale = (settings.controlScale - 0.05f).coerceIn(0.75f, 1.20f)
                    changed = true
                } else if (uiManager.inRect(vx, vy, 364f, 78f, 46f, 20f)) {
                    settings.controlScale = (settings.controlScale + 0.05f).coerceIn(0.75f, 1.20f)
                    changed = true
                } else if (uiManager.inRect(vx, vy, 310f, 108f, 46f, 20f)) {
                    settings.controlOpacity = (settings.controlOpacity - 0.1f).coerceIn(0.35f, 1.0f)
                    changed = true
                } else if (uiManager.inRect(vx, vy, 364f, 108f, 46f, 20f)) {
                    settings.controlOpacity = (settings.controlOpacity + 0.1f).coerceIn(0.35f, 1.0f)
                    changed = true
                } else if (uiManager.inRect(vx, vy, 310f, 138f, 100f, 20f)) {
                    settings.useDpadControls = !settings.useDpadControls
                    changed = true
                } else if (uiManager.inRect(vx, vy, 310f, 168f, 100f, 20f)) {
                    settings.leftHandedLayout = !settings.leftHandedLayout
                    changed = true
                }
            }

            SettingsTab.KEY_MAPPER -> {
                val actions = MappedAction.values()
                for (i in actions.indices) {
                    val col = i / 6
                    val row = i % 6
                    val rx = 56f + col * 188f
                    val ry = 76f + row * 22f
                    if (uiManager.inRect(vx, vy, rx + 94f, ry + 1f, 84f, 18f)) {
                        keyMapper.awaitingRebind = if (keyMapper.awaitingRebind == actions[i]) null else actions[i]
                        audioManager.playSfx(AudioManager.SFX_UI)
                        return
                    }
                }
                if (uiManager.inRect(vx, vy, 56f, 218f, 108f, 20f)) {
                    keyMapper.resetDefaults()
                    changed = true
                }
            }
        }

        if (changed) {
            audioManager.updateSettings(settings)
            audioManager.playSfx(AudioManager.SFX_UI)
            saveManager.saveSettings(settings, keyMapper)
        }
    }

    private fun showToast(msg: String) {
        toastMessage = msg
        toastTimer = 2.4f
    }

    fun render(canvas: Canvas) {
        canvas.drawColor(Color.BLACK)

        renderer3D.clearDepthQueue()
        world.renderGroundAndPushProps(
            canvas = canvas,
            atlas = spriteAtlas,
            renderer3D = renderer3D,
            camX = camX,
            camY = camY,
            paint = drawPaint,
            enable3D = settings.enable3DDepth
        )

        for (drop in lootPool.drops) {
            drop.pushToDepthQueue(renderer3D, camX, camY)
        }

        for (npc in npcManager.npcs) {
            val q = questManager.getQuestForNpc(npc.id)
            val marker = when (q?.status) {
                QuestStatus.AVAILABLE -> "!"
                QuestStatus.READY_TO_TURN_IN -> "?"
                else -> null
            }
            npc.pushToDepthQueue(renderer3D, player, camX, camY, marker)
        }

        for (animal in animalPool.animals) {
            animal.pushToDepthQueue(renderer3D, player, camX, camY)
        }

        for (enemy in enemyPool.enemies) {
            enemy.pushToDepthQueue(renderer3D, player, camX, camY)
        }

        player.pushToDepthQueue(renderer3D, camX, camY)

        renderer3D.flushDepthQueue(
            canvas = canvas,
            atlas = spriteAtlas,
            paint = drawPaint,
            enable3D = settings.enable3DDepth,
            markerPaint = markerPaint,
            hpBgPaint = hpBgPaint,
            hpFillPaint = hpFillPaint,
            telegraphPaint = telegraphPaint
        )

        player.renderAttackSlashOverlay(canvas, camX, camY)
        renderer3D.renderParticles(canvas, camX, camY, settings.enable3DDepth)
        combatSystem.renderFloatingTexts(canvas, camX, camY, settings.showDamageNumbers)

        if (settings.dayNightTintEnabled) {
            timeManager.renderBrightnessOverlay(canvas, nightOverlayPaint)
        }

        // Sync OpenGL ES 2.0 3D cube environmental layer when playing in 3D mode
        val glRenderer = glCubeRenderer
        if (glRenderer != null) {
            val glActiveNow = screenState == ScreenState.PLAYING && !dialogueSystem.isOpen && settings.enable3DDepth
            if (glActiveNow) {
                glRenderer.submitStaging { snap ->
                    snap.active = true
                    snap.camX = camX
                    snap.camY = camY
                    snap.brightness = if (settings.dayNightTintEnabled) timeManager.globalBrightness else 1f
                    world.pushEnvironmentalGlCubes(camX, camY, glSpinAngle, snap)
                }
                glWasActiveLastFrame = true
                onRequestGlRender?.invoke()
            } else if (glWasActiveLastFrame) {
                glRenderer.submitStaging { snap -> snap.active = false }
                glWasActiveLastFrame = false
                onRequestGlRender?.invoke()
            }
        }

        // Strictly ONE active screen/overlay at a time (zero overlapping screens)
        when (screenState) {
            ScreenState.TITLE -> uiManager.renderTitleScreen(canvas, saveManager.hasSaveFile(), renderer3D, settings.enable3DDepth)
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
                    val healCount = inventoryManager.countHealingItems()
                    touchControls.render(canvas, settings, canInteractNow(), healCount)
                }
            }
            ScreenState.INVENTORY -> {
                if (onInventoryVisibilityChanged == null) {
                    uiManager.renderInventoryModal(canvas, spriteAtlas, player, inventoryManager)
                }
            }
            ScreenState.SHOP -> uiManager.renderShopModal(canvas, spriteAtlas, player, inventoryManager)
            ScreenState.QUESTS -> uiManager.renderQuestsModal(canvas, questManager)
            ScreenState.MAP -> mapManager.renderMapOverlay(canvas, world, player, npcManager, questManager)
            ScreenState.PAUSE -> uiManager.renderPauseModal(canvas)
            ScreenState.SETTINGS -> uiManager.renderSettingsModal(canvas, settings, keyMapper)
            ScreenState.GAME_OVER -> uiManager.renderGameOverModal(canvas)
        }
    }
}
