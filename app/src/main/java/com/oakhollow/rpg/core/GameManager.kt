package com.oakhollow.rpg.core

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import com.oakhollow.rpg.entities.AnimalPool
import com.oakhollow.rpg.entities.EnemyPool
import com.oakhollow.rpg.entities.EnemyType
import com.oakhollow.rpg.entities.LootDrop
import com.oakhollow.rpg.entities.LootPool
import com.oakhollow.rpg.entities.NPC
import com.oakhollow.rpg.entities.NpcManager
import com.oakhollow.rpg.entities.NpcRole
import com.oakhollow.rpg.entities.Player
import com.oakhollow.rpg.graphics.GlCubeRenderer
import com.oakhollow.rpg.graphics.Renderer3D
import com.oakhollow.rpg.graphics.SpriteAtlas
import com.oakhollow.rpg.systems.AudioManager
import com.oakhollow.rpg.systems.CollisionManager
import com.oakhollow.rpg.systems.CombatSystem
import com.oakhollow.rpg.systems.CraftStation
import com.oakhollow.rpg.systems.CraftingManager
import com.oakhollow.rpg.systems.DialogueChoice
import com.oakhollow.rpg.systems.DialogueSystem
import com.oakhollow.rpg.systems.EquipSlot
import com.oakhollow.rpg.systems.GameSettings
import com.oakhollow.rpg.systems.GraphicsQuality
import com.oakhollow.rpg.systems.InventoryManager
import com.oakhollow.rpg.systems.ItemManager
import com.oakhollow.rpg.systems.KeyMapper
import com.oakhollow.rpg.systems.MagicSystem
import com.oakhollow.rpg.systems.MapManager
import com.oakhollow.rpg.systems.MappedAction
import com.oakhollow.rpg.systems.QuestCategory
import com.oakhollow.rpg.systems.QuestManager
import com.oakhollow.rpg.systems.QuestStatus
import com.oakhollow.rpg.systems.SaveManager
import com.oakhollow.rpg.systems.SkillManager
import com.oakhollow.rpg.systems.SkillType
import com.oakhollow.rpg.systems.SpellId
import com.oakhollow.rpg.systems.TimeManager
import com.oakhollow.rpg.systems.WeatherManager
import com.oakhollow.rpg.ui.HudAction
import com.oakhollow.rpg.ui.ScreenState
import com.oakhollow.rpg.ui.SettingsTab
import com.oakhollow.rpg.ui.TouchControls
import com.oakhollow.rpg.ui.UIManager
import com.oakhollow.rpg.world.InteractableType
import com.oakhollow.rpg.world.WorldChunkManager
import com.oakhollow.rpg.world.WorldInteractable
import com.oakhollow.rpg.world.WorldManager
import com.oakhollow.rpg.world.WorldZoneId
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Central game state & system coordinator for Kingdom of Eldoria.
 * Ties together the 256x192 Overworld + 8 Enterable Interiors, 12 Enemy types + 2 Bosses,
 * 8 Animal species (including tameable Horses & Fish), Boats, 50+ Items, 4 Craft Stations,
 * 8 Skills, 5 Magic Spells, Dynamic Weather/Seasons, Fog-of-War Atlas & Fast Travel,
 * OpenGL ES 2.0 3D cube depth layer, and Android SurfaceView D-Pad/Gamepad inputs.
 */
class GameManager(context: Context) {

    private val spriteAtlas = SpriteAtlas()
    private val renderer3D = Renderer3D()
    private val world = WorldManager()
    private val chunkManager = WorldChunkManager()
    private val collisionManager = CollisionManager()
    private val player = Player()
    private val npcManager = NpcManager()
    private val enemyPool = EnemyPool()
    private val animalPool = AnimalPool()
    private val lootPool = LootPool()

    private val combatSystem = CombatSystem()
    private val dialogueSystem = DialogueSystem()
    private val questManager = QuestManager()
    private val inventoryManager = InventoryManager()
    private val skillManager = SkillManager()
    private val magicSystem = MagicSystem()
    private val weatherManager = WeatherManager()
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
    private var lastHudVisible: Boolean? = null

    var hasNativeGameHud: Boolean = false
    var glCubeRenderer: GlCubeRenderer? = null
    var onRequestGlRender: (() -> Unit)? = null
    var onInventoryVisibilityChanged: ((Boolean) -> Unit)? = null
    var onDpadStateChanged: ((visible: Boolean, leftHanded: Boolean, opacity: Float, scale: Float, eightWay: Boolean) -> Unit)? = null
    var onHudVisibilityChanged: ((Boolean) -> Unit)? = null
    var onHudVitalsChanged: ((name: String, level: Int, gold: Int, hp: Int, maxHp: Int, stamina: Int, maxStamina: Int, mana: Int, maxMana: Int) -> Unit)? = null
    var onHudBoundsChanged: ((left: Int, top: Int, width: Int, height: Int) -> Unit)? = null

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
        timeManager.onDayRolledOver = { weatherManager.advanceDay() }
        inventoryManager.onInventoryChanged = {
            questManager.syncFetchProgress(inventoryManager)
        }
        world.onTilePropChanged = { zone, tx, ty, propId ->
            chunkManager.syncModifiedTileProp(zone, tx, ty, propId)
            if (zone == world.activeZone) {
                collisionManager.rebuildFromActiveChunks(chunkManager, world)
            }
        }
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
        if (screenState == ScreenState.PLAYING || screenState == ScreenState.PAUSE ||
            screenState == ScreenState.INVENTORY || screenState == ScreenState.CRAFTING ||
            screenState == ScreenState.SKILLS_MAGIC
        ) {
            saveCurrentGame()
        }
    }

    private fun saveCurrentGame(): Boolean {
        return saveManager.saveGame(
            player = player,
            inventory = inventoryManager,
            quests = questManager,
            skills = skillManager,
            weather = weatherManager,
            world = world,
            dayTimeSeconds = timeManager.elapsedSeconds
        )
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

    private fun syncActiveChunksAndColliders(force: Boolean = false) {
        if (force) {
            chunkManager.reset()
        }
        if (chunkManager.syncChunksAroundPlayer(player.x, player.y, world)) {
            collisionManager.rebuildFromActiveChunks(chunkManager, world)
        }
    }

    fun syncHudOverlay(force: Boolean = false) {
        val visible = hasNativeGameHud && screenState == ScreenState.PLAYING
        if (force || lastHudVisible != visible) {
            lastHudVisible = visible
            onHudVisibilityChanged?.invoke(visible)
        }
        if (visible || force) {
            onHudVitalsChanged?.invoke(
                player.name,
                player.level,
                player.gold,
                player.hp,
                player.maxHp,
                player.stamina.toInt(),
                player.maxStamina.toInt(),
                player.mana,
                player.maxMana
            )
        }
    }

    fun useOrEquipInventorySlot(index: Int) {
        val def = inventoryManager.getItemDefAt(index)
        val msg = inventoryManager.useOrEquipSlot(index, player)
        if (def?.id == ItemManager.ID_CAMPFIRE_KIT && msg.startsWith("Used")) {
            timeManager.advanceHours(4f)
            audioManager.playSfx(AudioManager.SFX_QUEST)
        }
        showToast(msg)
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
            syncHudOverlay()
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
        syncHudOverlay()
    }

    fun closeInventoryOverlay(saveNow: Boolean = true) {
        if (saveNow) {
            saveCurrentGame()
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
            ScreenState.SHOP, ScreenState.CRAFTING, ScreenState.SKILLS_MAGIC,
            ScreenState.QUESTS, ScreenState.MAP, ScreenState.CREDITS -> {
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
                if (dialogueSystem.showingChoices) {
                    dialogueSystem.selectChoice(0)
                } else {
                    dialogueSystem.advance()
                }
            }
            return true
        }

        when (action) {
            MappedAction.ATTACK -> performAttackAction()
            MappedAction.INTERACT -> triggerInteraction()
            MappedAction.CAST_SPELL -> performCastSpellAction()
            MappedAction.DODGE -> performDodgeAction()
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

    fun onViewportReady(w: Int, h: Int) {
        if (w <= 0 || h <= 0 || w < h) return
        val left = (w * 6f / GameConfig.VIRTUAL_WIDTH).toInt()
        val top = (h * 6f / GameConfig.VIRTUAL_HEIGHT).toInt()
        val hudW = (w * 152f / GameConfig.VIRTUAL_WIDTH).toInt().coerceAtLeast(1)
        val hudH = (h * 51f / GameConfig.VIRTUAL_HEIGHT).toInt().coerceAtLeast(1)
        onHudBoundsChanged?.invoke(left, top, hudW, hudH)
    }

    private fun clearActiveProjectiles() {
        for (p in magicSystem.projectiles) p.active = false
    }

    private fun startNewGame(stayOnTitle: Boolean = false) {
        world.exitToOverworld()
        world.resetInteractables()
        world.discoveredAreas.clear()
        world.exploredChunks.fill(false)
        player.resetNewGame(world.villageSpawnX, world.villageSpawnY)
        skillManager.reset()
        player.syncSkills(skillManager)
        inventoryManager.resetStarterLoadout(player)
        questManager.resetQuests()
        lootPool.clearAll()
        clearActiveProjectiles()
        enemyPool.spawnWorldEnemies()
        animalPool.spawnWildlife()
        weatherManager.reset()
        timeManager.reset()
        world.updateAreaDiscovery(player.x, player.y)
        dialogueSystem.close(false)
        dialogueSystem.rememberedFlags.clear()
        clearHeldInputs()
        syncActiveChunksAndColliders(force = true)
        snapCameraToPlayer()
        if (!stayOnTitle) {
            setScreenState(ScreenState.PLAYING)
            showToast("Welcome to the Kingdom of Eldoria!")
        } else {
            setScreenState(ScreenState.TITLE)
        }
    }

    private fun loadSavedGame() {
        world.resetInteractables()
        val loadedTime = saveManager.loadGame(
            player = player,
            inventory = inventoryManager,
            quests = questManager,
            skills = skillManager,
            weather = weatherManager,
            world = world
        )
        if (loadedTime != null) {
            timeManager.setTimeSeconds(loadedTime)
            lootPool.clearAll()
            clearActiveProjectiles()
            enemyPool.spawnWorldEnemies()
            animalPool.spawnWildlife()
            questManager.syncFetchProgress(inventoryManager)
            dialogueSystem.close(false)
            clearHeldInputs()
            syncActiveChunksAndColliders(force = true)
            snapCameraToPlayer()
            setScreenState(ScreenState.PLAYING)
            showToast("Adventure resumed in ${world.getAreaNameAt(player.x, player.y)}.")
        } else {
            showToast("No saved game found.")
        }
    }

    fun release() {
        audioManager.release()
        spriteAtlas.release()
    }

    private fun performAttackAction() {
        combatSystem.performPlayerAttack(
            player = player,
            activeZone = world.activeZone,
            inventory = inventoryManager,
            enemyPool = enemyPool,
            lootPool = lootPool,
            questManager = questManager,
            skills = skillManager,
            magicSystem = magicSystem,
            audioManager = audioManager,
            renderer3D = renderer3D,
            onBossDefeated = ::handleBossVictory
        )
    }

    private fun performCastSpellAction() {
        val err = magicSystem.castActiveSpell(player, skillManager, audioManager, renderer3D, combatSystem)
        player.syncSkills(skillManager)
        if (err != null) {
            showToast(err)
        } else {
            audioManager.playSfx(AudioManager.SFX_SPELL)
        }
    }

    private fun performDodgeAction() {
        if (player.triggerDodge()) {
            audioManager.playSfx(AudioManager.SFX_DODGE)
        }
    }

    private fun handleBossVictory(bossType: EnemyType) {
        showToast("Boss Defeated: ${bossType.displayName}!")
        if (bossType == EnemyType.BOSS_TROLL) {
            // Check both bosses slain or Warlord defeated at climax
            if (!questManager.storyEndingShown &&
                (questManager.isMainCampaignComplete() || questManager.getQuest(QuestManager.QUEST_WARLORD_CAVE)?.status == QuestStatus.READY_TO_TURN_IN)
            ) {
                questManager.storyEndingShown = true
                clearHeldInputs()
                setScreenState(ScreenState.CREDITS)
            }
        }
    }

    fun update(dt: Float) {
        glSpinAngle = (glSpinAngle + dt * 75f) % 360f
        renderer3D.updateParticles(dt)
        syncDpadOverlay()
        syncHudOverlay()

        if (toastTimer > 0f) {
            toastTimer -= dt
            if (toastTimer <= 0f) toastMessage = null
        }

        if (screenState != ScreenState.PLAYING) {
            return
        }

        world.update(dt)
        timeManager.update(dt)
        val currentArea = world.getAreaNameAt(player.x, player.y)
        weatherManager.update(dt, currentArea, world.isInterior) {
            audioManager.playSfx(AudioManager.SFX_THUNDER)
        }

        syncActiveChunksAndColliders(force = false)

        if (!dialogueSystem.isOpen) {
            val keyX = keyMapper.getMoveX()
            val keyY = keyMapper.getMoveY()
            val mx = if (keyX != 0f) keyX else dpadMoveX
            val my = if (keyY != 0f) keyY else dpadMoveY
            val wantsRun = touchControls.runToggled || keyMapper.isRunHeld()

            val wasSailing = player.isSailing
            player.update(
                dt = dt,
                moveX = mx,
                moveY = my,
                wantsRun = wantsRun,
                world = world,
                renderer3D = renderer3D,
                collisionManager = collisionManager
            )

            // Auto-disembark cleanly when steering boat onto dry beach or pier
            if (wasSailing && player.isSailing && !world.isWaterAtWorld(player.x, player.y)) {
                player.isSailing = false
                showToast("Stepped ashore at $currentArea.")
            }

            val newlyDiscovered = world.updateAreaDiscovery(player.x, player.y)
            if (newlyDiscovered != null) {
                questManager.onAreaDiscovered(newlyDiscovered)
                showToast("Discovered $newlyDiscovered!")
            }

            npcManager.updateAll(dt, timeManager.isDuskOrNight, world.activeZone)

            for (enemy in enemyPool.enemies) {
                val dmgToPlayer = enemy.update(dt, player, world, timeManager.globalBrightness, magicSystem, renderer3D)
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

            magicSystem.update(
                dt = dt,
                activeZone = world.activeZone,
                player = player,
                enemyPool = enemyPool,
                lootPool = lootPool,
                questManager = questManager,
                skills = skillManager,
                audioManager = audioManager,
                renderer3D = renderer3D,
                combatSystem = combatSystem,
                onBossDefeated = ::handleBossVictory
            ) { wx, wy ->
                world.isSolidAtWorld(wx, wy, allowShallowWater = true, allowDeepWater = true)
            }

            for (animal in animalPool.animals) {
                animal.update(dt, player, world)
            }

            for (drop in lootPool.drops) {
                if (!drop.active || drop.zoneId != world.activeZone) continue
                drop.update(dt)
                if (hypot(drop.x - player.x, drop.y - player.y) <= 15f) {
                    collectLootDrop(drop)
                }
            }

            // Ambient fireflies at dusk/night outdoors
            if (!world.isInterior && timeManager.isDuskOrNight && settings.graphicsQuality != GraphicsQuality.VERY_LOW) {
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
        syncHudOverlay()
    }

    private fun collectLootDrop(drop: LootDrop) {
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

    private fun computeCamTargetX(): Float {
        val worldPxW = world.mapWidth * GameConfig.TILE_SIZE
        return if (worldPxW <= GameConfig.VIRTUAL_WIDTH) {
            (worldPxW - GameConfig.VIRTUAL_WIDTH) * 0.5f
        } else {
            (player.x - GameConfig.VIRTUAL_WIDTH * 0.5f).coerceIn(0f, (worldPxW - GameConfig.VIRTUAL_WIDTH).toFloat())
        }
    }

    private fun computeCamTargetY(): Float {
        val worldPxH = world.mapHeight * GameConfig.TILE_SIZE
        return if (worldPxH <= GameConfig.VIRTUAL_HEIGHT) {
            (worldPxH - GameConfig.VIRTUAL_HEIGHT) * 0.5f
        } else {
            (player.y - GameConfig.VIRTUAL_HEIGHT * 0.5f).coerceIn(0f, (worldPxH - GameConfig.VIRTUAL_HEIGHT).toFloat())
        }
    }

    private fun snapCameraToPlayer() {
        camX = computeCamTargetX()
        camY = computeCamTargetY()
    }

    private fun updateCameraSmooth() {
        val targetX = computeCamTargetX()
        val targetY = computeCamTargetY()
        camX += (targetX - camX) * 0.26f
        camY += (targetY - camY) * 0.26f
    }

    private fun canInteractNow(): Boolean {
        if (npcManager.findNearby(player.x, player.y, world.activeZone) != null) return true
        if (world.findNearbyInteractable(player.x, player.y) != null) return true
        return !player.mountOwned && animalPool.findNearbyTameableHorse(player.x, player.y, world.activeZone) != null
    }

    private fun triggerInteraction() {
        if (dialogueSystem.isOpen) {
            audioManager.playSfx(AudioManager.SFX_UI)
            if (!dialogueSystem.showingChoices) {
                dialogueSystem.advance()
            }
            return
        }

        val npc = npcManager.findNearby(player.x, player.y, world.activeZone)
        if (npc != null) {
            audioManager.playSfx(AudioManager.SFX_UI)
            interactWithNpc(npc)
            return
        }

        if (!player.mountOwned) {
            val horse = animalPool.findNearbyTameableHorse(player.x, player.y, world.activeZone)
            if (horse != null) {
                audioManager.playSfx(AudioManager.SFX_QUEST)
                player.mountOwned = true
                player.isMounted = true
                horse.active = false
                showToast("Tamed Eldorian Steed! Tap RIDE anytime to mount or dismount.")
                return
            }
        }

        val obj = world.findNearbyInteractable(player.x, player.y) ?: return
        audioManager.playSfx(AudioManager.SFX_UI)
        handleWorldInteractable(obj)
    }

    private fun handleWorldInteractable(obj: WorldInteractable) {
        when (obj.type) {
            InteractableType.SIGN, InteractableType.BOSS_ALTAR -> {
                dialogueSystem.open(obj.title, listOf(obj.message))
            }
            InteractableType.HEAL_POINT -> {
                val healed = player.heal(player.maxHp)
                val manaAdded = player.restoreMana(player.maxMana)
                player.stamina = player.maxStamina
                val msg = if (healed > 0 || manaAdded > 0) {
                    "${obj.message} (+$healed HP, +$manaAdded MP)"
                } else {
                    obj.message
                }
                dialogueSystem.open(obj.title, listOf(msg))
            }
            InteractableType.SLEEP_BED -> {
                player.heal(player.maxHp)
                player.restoreMana(player.maxMana)
                player.stamina = player.maxStamina
                timeManager.advanceHours(8f)
                audioManager.playSfx(AudioManager.SFX_QUEST)
                dialogueSystem.open(obj.title, listOf("You slept soundly until morning. Full HP, Mana & Stamina restored!"))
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
            InteractableType.DOOR_ENTER -> {
                val target = obj.targetZone ?: return
                clearHeldInputs()
                clearActiveProjectiles()
                player.isMounted = false
                player.isSailing = false
                world.enterZone(target, obj.worldX, obj.worldY + 14f)
                player.x = obj.targetSpawnX
                player.y = obj.targetSpawnY
                player.facing = 1
                syncActiveChunksAndColliders(force = true)
                snapCameraToPlayer()
                showToast("Entered ${target.displayName}")
            }
            InteractableType.DOOR_EXIT -> {
                clearHeldInputs()
                clearActiveProjectiles()
                world.exitToOverworld()
                player.x = world.returnExteriorX
                player.y = world.returnExteriorY
                player.facing = 0
                syncActiveChunksAndColliders(force = true)
                snapCameraToPlayer()
                showToast("Returned to ${world.getAreaNameAt(player.x, player.y)}")
            }
            InteractableType.CRAFT_STATION -> {
                uiManager.activeCraftStation = when (obj.rewardItemId) {
                    "BLACKSMITH" -> CraftStation.BLACKSMITH
                    "ALCHEMY" -> CraftStation.ALCHEMY
                    "COOKING" -> CraftStation.COOKING
                    else -> CraftStation.FIELD
                }
                uiManager.selectedCraftIndex = 0
                clearHeldInputs()
                setScreenState(ScreenState.CRAFTING)
            }
            InteractableType.BOAT_DOCK -> {
                player.isMounted = false
                player.isSailing = true
                when (obj.id) {
                    "dock_port_brine" -> {
                        player.x = 104f * GameConfig.TILE_SIZE + 8f
                        player.y = 166.5f * GameConfig.TILE_SIZE
                        player.facing = 0
                    }
                    "dock_sapphire_isle" -> {
                        player.x = 162f * GameConfig.TILE_SIZE + 8f
                        player.y = 166.5f * GameConfig.TILE_SIZE
                        player.facing = 1
                    }
                    "dock_emerald_lake" -> {
                        player.x = 106f * GameConfig.TILE_SIZE + 8f
                        player.y = 84f * GameConfig.TILE_SIZE + 8f
                        player.facing = 2
                    }
                }
                audioManager.playSfx(AudioManager.SFX_PICKUP)
                showToast("Set sail! Steer onto any beach or pier to disembark.")
            }
            InteractableType.FISHING_SPOT -> {
                if (!inventoryManager.hasItem(ItemManager.ID_FISHING_ROD)) {
                    showToast("Carry an Angler's Rod (Bag/Shop) to fish here!")
                    return
                }
                val rareChance = skillManager.fishingRareChance()
                val caughtRare = Random.nextInt(100) < rareChance
                val fishId = if (caughtRare) ItemManager.ID_GOLDEN_KOI else ItemManager.ID_RAW_TROUT
                if (inventoryManager.addItem(fishId, 1)) {
                    val ranked = skillManager.gainSkillXp(SkillType.FISHING, 16)
                    player.syncSkills(skillManager)
                    audioManager.playSfx(AudioManager.SFX_PICKUP)
                    val fishName = ItemManager.get(fishId)?.name ?: fishId
                    showToast(if (ranked) "Caught $fishName! (Fishing Up!)" else "Caught $fishName!")
                } else {
                    showToast("Inventory is full!")
                }
            }
            InteractableType.GATHER_WOOD -> gatherResource(obj, ItemManager.ID_WOOD_LOG, "Oak Timber", SkillType.SURVIVAL)
            InteractableType.GATHER_STONE_COPPER -> {
                val id = if (Random.nextBoolean()) ItemManager.ID_COPPER_ORE else ItemManager.ID_STONE_CHUNK
                gatherResource(obj, id, ItemManager.get(id)?.name ?: "Ore", SkillType.CRAFTING)
            }
            InteractableType.GATHER_IRON -> gatherResource(obj, ItemManager.ID_IRON_ORE, "Iron Ore", SkillType.CRAFTING)
            InteractableType.GATHER_GOLD_CRYSTAL -> {
                val id = if (Random.nextInt(100) < 55) ItemManager.ID_RARE_CRYSTAL else ItemManager.ID_GOLD_ORE
                gatherResource(obj, id, ItemManager.get(id)?.name ?: "Crystal", SkillType.MAGIC)
            }
            InteractableType.GATHER_HERB -> gatherResource(obj, ItemManager.ID_HEALING_HERB, "Silverleaf Herb", SkillType.SURVIVAL)
            InteractableType.GATHER_MUSHROOM -> gatherResource(obj, ItemManager.ID_SWAMP_MUSHROOM, "Glowcap Mushroom", SkillType.SURVIVAL)
            InteractableType.FAST_TRAVEL_SHRINE -> showToast("Shrine attuned for Atlas Fast Travel!")
        }
    }

    private fun gatherResource(obj: WorldInteractable, itemId: String, label: String, skillType: SkillType) {
        val qty = if (skillManager.getRank(SkillType.CRAFTING) >= 3 && Random.nextInt(100) < 35) 2 else 1
        if (inventoryManager.addItem(itemId, qty)) {
            world.markInteractableConsumed(obj.id, respawnSeconds = 35f, swapToSprite = 0)
            skillManager.gainSkillXp(skillType, 12)
            player.syncSkills(skillManager)
            audioManager.playSfx(AudioManager.SFX_PICKUP)
            showToast("Gathered ${qty}x $label")
        } else {
            showToast("Inventory is full!")
        }
    }

    private fun openShopForNpc(npc: NPC) {
        uiManager.currentShopTitle = "${npc.name}'s Shop"
        uiManager.currentShopStock = when (npc.shopId) {
            "outpost_shop" -> ItemManager.OUTPOST_SHOP_STOCK
            "blacksmith_shop" -> ItemManager.BLACKSMITH_SHOP_STOCK
            "port_shop" -> ItemManager.PORT_FISHING_STOCK
            else -> ItemManager.OAKHOLLOW_SHOP_STOCK
        }
        uiManager.shopBuyMode = true
        uiManager.shopPage = 0
        uiManager.selectedShopIndex = 0
        clearHeldInputs()
        setScreenState(ScreenState.SHOP)
    }

    private fun openCraftForStationTag(tag: String) {
        uiManager.activeCraftStation = when (tag) {
            "BLACKSMITH" -> CraftStation.BLACKSMITH
            "ALCHEMY" -> CraftStation.ALCHEMY
            "COOKING" -> CraftStation.COOKING
            else -> CraftStation.FIELD
        }
        uiManager.selectedCraftIndex = 0
        clearHeldInputs()
        setScreenState(ScreenState.CRAFTING)
    }

    private fun interactWithNpc(npc: NPC) {
        questManager.syncFetchProgress(inventoryManager)
        val q = questManager.getQuestForNpc(npc.id)

        val choices = ArrayList<DialogueChoice>(4)

        // 1. Primary Quest / Turn-in option if NPC has one
        if (q != null) {
            when (q.status) {
                QuestStatus.AVAILABLE -> {
                    choices.add(DialogueChoice("Accept: ${q.title.take(16)}") {
                        questManager.acceptQuest(q.id, inventoryManager, world.discoveredAreas)
                        audioManager.playSfx(AudioManager.SFX_QUEST)
                        showToast("Quest Accepted: ${q.title}")
                    })
                }
                QuestStatus.READY_TO_TURN_IN -> {
                    choices.add(DialogueChoice("Claim Reward!") {
                        if (questManager.completeAndReward(q.id, player, inventoryManager)) {
                            audioManager.playSfx(AudioManager.SFX_QUEST)
                            val itemTxt = q.rewardItemId?.let { ", ${ItemManager.get(it)?.name ?: it}" } ?: ""
                            showToast("Quest Clear! +${q.rewardXp} XP, +${q.rewardGold}G$itemTxt")
                            if (questManager.isMainCampaignComplete() && !questManager.storyEndingShown) {
                                questManager.storyEndingShown = true
                                setScreenState(ScreenState.CREDITS)
                            }
                        } else {
                            showToast("Need required quest items in Bag.")
                        }
                    })
                }
                QuestStatus.ACTIVE -> {
                    choices.add(DialogueChoice("Quest Progress") {
                        dialogueSystem.open(npc.name, listOf("${q.title}: Progress ${q.progress}/${q.targetCount}. ${q.description}"))
                    })
                }
                QuestStatus.COMPLETED -> Unit
            }
        }

        // 2. Role services (Shop, Blacksmith/Alchemy/Cooking Crafting, Healer, Inn Rest)
        if (npc.shopId != null) {
            choices.add(DialogueChoice("Browse Shop") {
                openShopForNpc(npc)
            })
        }
        if (npc.stationTag != null) {
            choices.add(DialogueChoice("Open Workbench") {
                openCraftForStationTag(npc.stationTag)
            })
        }
        if (npc.role == NpcRole.HEALER) {
            choices.add(DialogueChoice("Heal Wounds (Free)") {
                val healed = player.heal(player.maxHp)
                val mp = player.restoreMana(player.maxMana)
                player.stamina = player.maxStamina
                audioManager.playSfx(AudioManager.SFX_QUEST)
                showToast(if (healed > 0 || mp > 0) "Restored +$healed HP & +$mp Mana!" else "Already at full vitality!")
            })
        }
        if (npc.role == NpcRole.INNKEEPER && choices.size < 3) {
            choices.add(DialogueChoice("Rest Until Morning") {
                player.heal(player.maxHp)
                player.restoreMana(player.maxMana)
                player.stamina = player.maxStamina
                timeManager.advanceHours(8f)
                audioManager.playSfx(AudioManager.SFX_QUEST)
                showToast("Rested 8 hours! Full HP, Mana & Stamina.")
            })
        }

        // 3. Lore / Rumor + Goodbye
        if (choices.size < 3) {
            choices.add(DialogueChoice("Ask Rumors") {
                dialogueSystem.rememberedFlags.add("spoke_${npc.id}")
                dialogueSystem.open(npc.name, listOf(npc.rumorLine))
            })
        }
        choices.add(DialogueChoice("Farewell") { })

        val greeting = when {
            q?.status == QuestStatus.READY_TO_TURN_IN -> "Magnificent work, ${player.name}! You completed '${q.title}'!"
            q?.status == QuestStatus.AVAILABLE -> q.description
            else -> npc.rumorLine
        }

        dialogueSystem.openWithChoices(npc.name, listOf(greeting), choices)
    }

    fun onTouchEvent(event: MotionEvent, vx: Float, vy: Float, screenW: Float, screenH: Float) {
        if (screenState == ScreenState.PLAYING) {
            if (dialogueSystem.isOpen) {
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    if (dialogueSystem.showingChoices) {
                        val idx = uiManager.getDialogueChoiceIndex(vx, vy, dialogueSystem.choices.size)
                        if (idx >= 0) {
                            audioManager.playSfx(AudioManager.SFX_UI)
                            dialogueSystem.selectChoice(idx)
                        }
                    } else {
                        audioManager.playSfx(AudioManager.SFX_UI)
                        dialogueSystem.advance()
                    }
                }
                return
            }

            val showMount = player.mountOwned || player.isSailing
            val action = touchControls.handleTouch(event, screenW, screenH, settings, showMount)
            when (action) {
                HudAction.ATTACK -> performAttackAction()
                HudAction.INTERACT -> triggerInteraction()
                HudAction.CAST_SPELL -> performCastSpellAction()
                HudAction.DODGE -> performDodgeAction()
                HudAction.TOGGLE_RUN -> audioManager.playSfx(AudioManager.SFX_UI)
                HudAction.TOGGLE_MOUNT -> {
                    audioManager.playSfx(AudioManager.SFX_UI)
                    if (player.isSailing) {
                        if (!world.isWaterAtWorld(player.x, player.y)) {
                            player.isSailing = false
                            showToast("Disembarked ashore.")
                        } else {
                            showToast("Steer onto any beach or dock to disembark.")
                        }
                    } else {
                        showToast(player.toggleMount(world.isInterior))
                    }
                }
                HudAction.QUICK_POTION -> {
                    audioManager.playSfx(AudioManager.SFX_UI)
                    showToast(inventoryManager.useFirstPotion(player))
                }
                HudAction.INVENTORY -> {
                    audioManager.playSfx(AudioManager.SFX_UI)
                    clearHeldInputs()
                    setScreenState(ScreenState.INVENTORY)
                }
                HudAction.CRAFTING -> {
                    audioManager.playSfx(AudioManager.SFX_UI)
                    uiManager.activeCraftStation = CraftStation.FIELD
                    uiManager.selectedCraftIndex = 0
                    clearHeldInputs()
                    setScreenState(ScreenState.CRAFTING)
                }
                HudAction.SKILLS_MAGIC -> {
                    audioManager.playSfx(AudioManager.SFX_UI)
                    clearHeldInputs()
                    setScreenState(ScreenState.SKILLS_MAGIC)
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
            ScreenState.CRAFTING -> handleCraftingTouch(vx, vy)
            ScreenState.SKILLS_MAGIC -> handleSkillsMagicTouch(vx, vy)
            ScreenState.QUESTS -> handleQuestsTouch(vx, vy)
            ScreenState.MAP -> handleMapTouch(vx, vy)
            ScreenState.PAUSE -> handlePauseTouch(vx, vy)
            ScreenState.SETTINGS -> handleSettingsTouch(vx, vy)
            ScreenState.CREDITS -> {
                if (uiManager.inRect(vx, vy, 150f, 178f, 180f, 26f)) {
                    audioManager.playSfx(AudioManager.SFX_UI)
                    setScreenState(ScreenState.PLAYING)
                }
            }
            ScreenState.GAME_OVER -> {
                if (uiManager.inRect(vx, vy, 170f, 146f, 140f, 26f)) {
                    audioManager.playSfx(AudioManager.SFX_UI)
                    if (world.isInterior) world.exitToOverworld()
                    clearActiveProjectiles()
                    player.respawn(world.villageSpawnX, world.villageSpawnY)
                    syncActiveChunksAndColliders(force = true)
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
        if (uiManager.inRect(vx, vy, 380f, 23f, 46f, 15f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            setScreenState(ScreenState.PLAYING)
            return
        }
        if (uiManager.inRect(vx, vy, 58f, 44f, 74f, 16f)) {
            uiManager.shopBuyMode = true
            uiManager.shopPage = 0
            uiManager.selectedShopIndex = 0
            audioManager.playSfx(AudioManager.SFX_UI)
            return
        }
        if (uiManager.inRect(vx, vy, 138f, 44f, 74f, 16f)) {
            uiManager.shopBuyMode = false
            uiManager.shopPage = 0
            uiManager.selectedShopIndex = 0
            audioManager.playSfx(AudioManager.SFX_UI)
            return
        }
        val totalItems = if (uiManager.shopBuyMode) uiManager.currentShopStock.size else inventoryManager.slots.size
        val maxPage = ((totalItems - 1).coerceAtLeast(0)) / 6
        if (maxPage > 0 && uiManager.inRect(vx, vy, 222f, 44f, 48f, 16f)) {
            uiManager.shopPage = (uiManager.shopPage + 1) % (maxPage + 1)
            uiManager.selectedShopIndex = 0
            audioManager.playSfx(AudioManager.SFX_UI)
            return
        }
        for (i in 0 until 6) {
            val ry = 66f + i * 24f
            if (uiManager.inRect(vx, vy, 58f, ry, 212f, 21f)) {
                uiManager.selectedShopIndex = i
                audioManager.playSfx(AudioManager.SFX_UI)
                return
            }
        }
        if (uiManager.inRect(vx, vy, 284f, 214f, 138f, 22f)) {
            val absIdx = uiManager.shopPage * 6 + uiManager.selectedShopIndex
            if (uiManager.shopBuyMode) {
                val stock = uiManager.currentShopStock
                if (absIdx in stock.indices) {
                    val msg = inventoryManager.buyItem(stock[absIdx], player)
                    audioManager.playSfx(AudioManager.SFX_PICKUP)
                    showToast(msg)
                }
            } else {
                val msg = inventoryManager.sellSlot(absIdx, player)
                audioManager.playSfx(AudioManager.SFX_PICKUP)
                showToast(msg)
            }
        }
    }

    private fun handleCraftingTouch(vx: Float, vy: Float) {
        if (uiManager.inRect(vx, vy, 380f, 23f, 46f, 15f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            setScreenState(ScreenState.PLAYING)
            return
        }
        val stations = CraftStation.values()
        for (i in stations.indices) {
            val sx = 56f + i * 94f
            if (uiManager.inRect(vx, vy, sx, 44f, 88f, 16f)) {
                uiManager.activeCraftStation = stations[i]
                uiManager.selectedCraftIndex = 0
                audioManager.playSfx(AudioManager.SFX_UI)
                return
            }
        }
        val list = CraftingManager.getRecipesForStation(uiManager.activeCraftStation)
        for (i in 0 until 6) {
            val ry = 66f + i * 24f
            if (uiManager.inRect(vx, vy, 56f, ry, 212f, 21f)) {
                if (i in list.indices) {
                    uiManager.selectedCraftIndex = i
                    audioManager.playSfx(AudioManager.SFX_UI)
                }
                return
            }
        }
        if (uiManager.inRect(vx, vy, 280f, 214f, 144f, 22f)) {
            if (uiManager.selectedCraftIndex in list.indices) {
                val recipe = list[uiManager.selectedCraftIndex]
                val msg = CraftingManager.craft(recipe, inventoryManager, skillManager)
                player.syncSkills(skillManager)
                if (msg.startsWith("Crafted")) {
                    audioManager.playSfx(AudioManager.SFX_CRAFT)
                } else {
                    audioManager.playSfx(AudioManager.SFX_UI)
                }
                showToast(msg)
            }
        }
    }

    private fun handleSkillsMagicTouch(vx: Float, vy: Float) {
        if (uiManager.inRect(vx, vy, 380f, 23f, 46f, 15f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            setScreenState(ScreenState.PLAYING)
            return
        }
        val skills = SkillType.values()
        for (i in skills.indices) {
            val ry = 46f + i * 24f
            if (uiManager.inRect(vx, vy, 234f, ry + 2f, 22f, 17f)) {
                val msg = skillManager.spendSkillPoint(skills[i])
                player.syncSkills(skillManager)
                audioManager.playSfx(if (msg.startsWith("Upgraded")) AudioManager.SFX_LEVEL_UP else AudioManager.SFX_UI)
                showToast(msg)
                return
            }
        }
        val spells = SpellId.values()
        for (i in spells.indices) {
            val ry = 64f + i * 27f
            if (uiManager.inRect(vx, vy, 274f, ry, 150f, 23f)) {
                magicSystem.selectSpell(i)
                audioManager.playSfx(AudioManager.SFX_UI)
                return
            }
        }
        if (uiManager.inRect(vx, vy, 274f, 214f, 150f, 22f)) {
            setScreenState(ScreenState.PLAYING)
            performCastSpellAction()
        }
    }

    private fun handleQuestsTouch(vx: Float, vy: Float) {
        if (uiManager.inRect(vx, vy, 378f, 19f, 48f, 15f) || vx < 44f || vx > 436f) {
            audioManager.playSfx(AudioManager.SFX_UI)
            setScreenState(ScreenState.PLAYING)
            return
        }
        if (uiManager.inRect(vx, vy, 56f, 40f, 82f, 16f)) {
            uiManager.questFilterCategory = QuestCategory.MAIN
            uiManager.questPage = 0
            audioManager.playSfx(AudioManager.SFX_UI)
            return
        }
        if (uiManager.inRect(vx, vy, 144f, 40f, 82f, 16f)) {
            uiManager.questFilterCategory = QuestCategory.SIDE
            uiManager.questPage = 0
            audioManager.playSfx(AudioManager.SFX_UI)
            return
        }
        val filtered = questManager.quests.filter { it.category == uiManager.questFilterCategory }
        val maxPage = ((filtered.size - 1).coerceAtLeast(0)) / 3
        if (uiManager.inRect(vx, vy, 316f, 40f, 48f, 16f) && maxPage > 0) {
            uiManager.questPage = if (uiManager.questPage > 0) uiManager.questPage - 1 else maxPage
            audioManager.playSfx(AudioManager.SFX_UI)
        } else if (uiManager.inRect(vx, vy, 370f, 40f, 48f, 16f) && maxPage > 0) {
            uiManager.questPage = (uiManager.questPage + 1) % (maxPage + 1)
            audioManager.playSfx(AudioManager.SFX_UI)
        }
    }

    private fun handleMapTouch(vx: Float, vy: Float) {
        val ft = mapManager.handleMapTouch(vx, vy, world)
        if (ft != null) {
            audioManager.playSfx(AudioManager.SFX_SPELL)
            clearHeldInputs()
            clearActiveProjectiles()
            if (world.isInterior) world.exitToOverworld()
            player.isSailing = false
            player.x = ft.tileX * GameConfig.TILE_SIZE + 8f
            player.y = ft.tileY * GameConfig.TILE_SIZE + 8f
            syncActiveChunksAndColliders(force = true)
            snapCameraToPlayer()
            setScreenState(ScreenState.PLAYING)
            showToast("Fast traveled to ${ft.name}!")
            return
        }
        if (mapManager.isCloseClicked(vx, vy)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            setScreenState(ScreenState.PLAYING)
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
        val cellSize = 30f
        val gap = 3f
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

        val rx = 200f
        if (uiManager.inRect(vx, vy, rx, 82f, 88f, 16f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            showToast(inventoryManager.unequipSlot(EquipSlot.WEAPON, player))
        } else if (uiManager.inRect(vx, vy, rx + 96f, 82f, 88f, 16f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            showToast(inventoryManager.unequipSlot(EquipSlot.ARMOR, player))
        } else if (uiManager.inRect(vx, vy, rx, 214f, 96f, 22f)) {
            audioManager.playSfx(AudioManager.SFX_UI)
            useOrEquipInventorySlot(uiManager.selectedInventoryIndex)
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
            val ok = saveCurrentGame()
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
                if (uiManager.inRect(vx, vy, 290f, 72f, 126f, 18f)) {
                    val vals = GraphicsQuality.values()
                    settings.graphicsQuality = vals[(settings.graphicsQuality.ordinal + 1) % vals.size]
                    changed = true
                } else if (uiManager.inRect(vx, vy, 290f, 96f, 126f, 18f)) {
                    settings.targetFps = when (settings.targetFps) {
                        30 -> 45
                        45 -> 60
                        else -> 30
                    }
                    changed = true
                } else if (uiManager.inRect(vx, vy, 290f, 120f, 126f, 18f)) {
                    settings.enable3DDepth = !settings.enable3DDepth
                    changed = true
                } else if (uiManager.inRect(vx, vy, 290f, 144f, 126f, 18f)) {
                    settings.pixelCrisp = !settings.pixelCrisp
                    changed = true
                } else if (uiManager.inRect(vx, vy, 290f, 168f, 126f, 18f)) {
                    settings.dayNightTintEnabled = !settings.dayNightTintEnabled
                    changed = true
                } else if (uiManager.inRect(vx, vy, 290f, 192f, 126f, 18f)) {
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
                    val col = i / 7
                    val row = i % 7
                    val rx = 56f + col * 188f
                    val ry = 71f + row * 20f
                    if (uiManager.inRect(vx, vy, rx + 94f, ry, 84f, 16f)) {
                        keyMapper.awaitingRebind = if (keyMapper.awaitingRebind == actions[i]) null else actions[i]
                        audioManager.playSfx(AudioManager.SFX_UI)
                        return
                    }
                }
                if (uiManager.inRect(vx, vy, 56f, 222f, 108f, 18f)) {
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
        if (msg.isEmpty()) return
        toastMessage = msg
        toastTimer = 2.6f
    }

    fun render(canvas: Canvas) {
        canvas.drawColor(Color.rgb(10, 12, 16))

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
            drop.pushToDepthQueue(renderer3D, world.activeZone, camX, camY)
        }

        for (npc in npcManager.npcs) {
            val q = questManager.getQuestForNpc(npc.id)
            val marker = when (q?.status) {
                QuestStatus.AVAILABLE -> "!"
                QuestStatus.READY_TO_TURN_IN -> "?"
                else -> null
            }
            npc.pushToDepthQueue(renderer3D, player, world.activeZone, camX, camY, marker)
        }

        for (animal in animalPool.animals) {
            animal.pushToDepthQueue(renderer3D, player, world.activeZone, camX, camY)
        }

        for (enemy in enemyPool.enemies) {
            enemy.pushToDepthQueue(renderer3D, player, world.activeZone, camX, camY)
        }

        magicSystem.pushToDepthQueue(renderer3D, camX, camY)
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

        magicSystem.renderPlayerShieldAura(canvas, player, camX, camY)
        player.renderAttackSlashOverlay(canvas, camX, camY)
        renderer3D.renderParticles(canvas, camX, camY, settings.enable3DDepth)
        combatSystem.renderFloatingTexts(canvas, camX, camY, settings.showDamageNumbers)

        weatherManager.render(canvas, settings.graphicsQuality, world.isInterior)
        if (settings.dayNightTintEnabled) {
            timeManager.renderBrightnessOverlay(canvas, nightOverlayPaint, world.isInterior)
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
                    snap.brightness = if (settings.dayNightTintEnabled && !world.isInterior) timeManager.globalBrightness else 1f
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
                val envText = "${weatherManager.currentSeason.label} D${weatherManager.dayOfSeason} · ${weatherManager.currentWeather.label} ${timeManager.formatClock()}"
                val activeBoss = enemyPool.getEngagedBoss(world.activeZone, player)
                uiManager.renderHud(
                    canvas = canvas,
                    player = player,
                    inventory = inventoryManager,
                    quests = questManager,
                    magic = magicSystem,
                    activeBoss = activeBoss,
                    areaName = area,
                    envText = envText,
                    toastMessage = toastMessage,
                    dialogue = dialogueSystem,
                    hasNativeGameHud = hasNativeGameHud
                )
                if (!dialogueSystem.isOpen) {
                    val healCount = inventoryManager.countHealingItems()
                    val showMountBtn = player.mountOwned || player.isSailing
                    touchControls.render(
                        canvas = canvas,
                        settings = settings,
                        canInteract = canInteractNow(),
                        healCount = healCount,
                        showMountBtn = showMountBtn,
                        isMountedOrSailing = player.isMounted || player.isSailing,
                        isSailing = player.isSailing
                    )
                }
            }
            ScreenState.INVENTORY -> {
                if (onInventoryVisibilityChanged == null) {
                    uiManager.renderInventoryModal(canvas, spriteAtlas, player, inventoryManager)
                }
            }
            ScreenState.SHOP -> uiManager.renderShopModal(canvas, spriteAtlas, player, inventoryManager)
            ScreenState.CRAFTING -> uiManager.renderCraftingModal(canvas, spriteAtlas, inventoryManager, skillManager)
            ScreenState.SKILLS_MAGIC -> uiManager.renderSkillsMagicModal(canvas, player, skillManager, magicSystem)
            ScreenState.QUESTS -> uiManager.renderQuestsModal(canvas, questManager)
            ScreenState.MAP -> mapManager.renderMapOverlay(canvas, world, player, npcManager, questManager)
            ScreenState.PAUSE -> uiManager.renderPauseModal(canvas)
            ScreenState.SETTINGS -> uiManager.renderSettingsModal(canvas, settings, keyMapper)
            ScreenState.CREDITS -> uiManager.renderCreditsModal(canvas, player, world.discoveredAreas.size)
            ScreenState.GAME_OVER -> uiManager.renderGameOverModal(canvas)
        }
    }
}
