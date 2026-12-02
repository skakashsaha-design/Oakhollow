package com.oakhollow.rpg.systems

import android.content.Context
import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.entities.Player
import com.oakhollow.rpg.world.WorldManager
import com.oakhollow.rpg.world.WorldZoneId
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class GameSettings(
    var musicVolume: Float = 0.50f,
    var sfxVolume: Float = 0.75f,
    var muted: Boolean = false,
    var controlScale: Float = 1.0f,
    var controlOpacity: Float = 0.78f,
    var leftHandedLayout: Boolean = false,
    var useDpadControls: Boolean = true,
    var targetFps: Int = 30,
    var graphicsQuality: GraphicsQuality = GraphicsQuality.VERY_LOW,
    var pixelCrisp: Boolean = true,
    var enable3DDepth: Boolean = true,
    var dayNightTintEnabled: Boolean = true,
    var showDamageNumbers: Boolean = true
)

/**
 * Atomic offline JSON save/load manager using internal Android filesDir.
 * Preserves Player Mana/Skills/Mount, 24 Inventory & 6 Gear slots, 12 Quests,
 * Fog-of-War explored chunks, Current Exterior/Interior Zone, Weather & Season Calendar.
 */
class SaveManager(private val context: Context) {

    private fun saveFile(): File = File(context.filesDir, GameConfig.SAVE_FILE_NAME)
    private fun legacySaveFile(): File = File(context.filesDir, GameConfig.LEGACY_SAVE_FILE_NAME)
    private fun settingsFile(): File = File(context.filesDir, GameConfig.SETTINGS_FILE_NAME)

    fun hasSaveFile(): Boolean {
        val f = saveFile()
        if (f.exists() && f.length() > 10L) return true
        val old = legacySaveFile()
        return old.exists() && old.length() > 10L
    }

    fun saveSettings(settings: GameSettings, keyMapper: KeyMapper? = null) {
        try {
            val json = JSONObject().apply {
                put("musicVolume", settings.musicVolume.toDouble())
                put("sfxVolume", settings.sfxVolume.toDouble())
                put("muted", settings.muted)
                put("controlScale", settings.controlScale.toDouble())
                put("controlOpacity", settings.controlOpacity.toDouble())
                put("leftHandedLayout", settings.leftHandedLayout)
                put("useDpadControls", settings.useDpadControls)
                put("targetFps", settings.targetFps)
                put("graphicsQuality", settings.graphicsQuality.name)
                put("pixelCrisp", settings.pixelCrisp)
                put("enable3DDepth", settings.enable3DDepth)
                put("dayNightTintEnabled", settings.dayNightTintEnabled)
                put("showDamageNumbers", settings.showDamageNumbers)
            }
            keyMapper?.writeToJson(json)
            writeAtomic(settingsFile(), json.toString())
        } catch (_: Exception) {
        }
    }

    fun loadSettings(keyMapper: KeyMapper? = null): GameSettings {
        val f = settingsFile()
        if (!f.exists()) return GameSettings()
        return try {
            val json = JSONObject(f.readText())
            keyMapper?.readFromJson(json)
            val fps = json.optInt("targetFps", 30)
            val validFps = if (fps == 45 || fps == 60) fps else 30
            val quality = try {
                GraphicsQuality.valueOf(json.optString("graphicsQuality", GraphicsQuality.VERY_LOW.name))
            } catch (_: Exception) {
                GraphicsQuality.VERY_LOW
            }
            GameSettings(
                musicVolume = json.optDouble("musicVolume", 0.50).toFloat().coerceIn(0f, 1f),
                sfxVolume = json.optDouble("sfxVolume", 0.75).toFloat().coerceIn(0f, 1f),
                muted = json.optBoolean("muted", false),
                controlScale = json.optDouble("controlScale", 1.0).toFloat().coerceIn(0.75f, 1.20f),
                controlOpacity = json.optDouble("controlOpacity", 0.78).toFloat().coerceIn(0.35f, 1.0f),
                leftHandedLayout = json.optBoolean("leftHandedLayout", false),
                useDpadControls = json.optBoolean("useDpadControls", true),
                targetFps = validFps,
                graphicsQuality = quality,
                pixelCrisp = json.optBoolean("pixelCrisp", true),
                enable3DDepth = json.optBoolean("enable3DDepth", true),
                dayNightTintEnabled = json.optBoolean("dayNightTintEnabled", true),
                showDamageNumbers = json.optBoolean("showDamageNumbers", true)
            )
        } catch (_: Exception) {
            GameSettings()
        }
    }

    fun saveGame(
        player: Player,
        inventory: InventoryManager,
        quests: QuestManager,
        skills: SkillManager,
        weather: WeatherManager,
        world: WorldManager,
        dayTimeSeconds: Float
    ): Boolean {
        return try {
            val root = JSONObject()

            val pObj = JSONObject().apply {
                put("name", player.name)
                put("x", player.x.toDouble())
                put("y", player.y.toDouble())
                put("level", player.level)
                put("xp", player.xp)
                put("xpToNext", player.xpToNextLevel)
                put("gold", player.gold)
                put("baseMaxHp", player.baseMaxHp)
                put("hp", player.hp)
                put("baseMaxMana", player.baseMaxMana)
                put("mana", player.mana)
                put("baseMaxStamina", player.baseMaxStamina.toDouble())
                put("stamina", player.stamina.toDouble())
                put("baseAttack", player.baseAttack)
                put("baseDefense", player.baseDefense)
                put("facing", player.facing)
                put("mountOwned", player.mountOwned)
                put("isSailing", player.isSailing)
            }
            root.put("player", pObj)

            inventory.writeToJson(root)
            skills.writeToJson(root)

            val qArr = JSONArray()
            for (q in quests.quests) {
                qArr.put(JSONObject().apply {
                    put("id", q.id)
                    put("progress", q.progress)
                    put("status", q.status.name)
                })
            }
            root.put("quests", qArr)
            root.put("storyEndingShown", quests.storyEndingShown)

            val areasArr = JSONArray()
            for (area in world.discoveredAreas) {
                areasArr.put(area)
            }
            root.put("discoveredAreas", areasArr)

            val chunkStr = buildString(world.exploredChunks.size) {
                for (b in world.exploredChunks) append(if (b) '1' else '0')
            }
            root.put("exploredChunks", chunkStr)
            root.put("activeZone", world.activeZone.name)
            root.put("returnExteriorX", world.returnExteriorX.toDouble())
            root.put("returnExteriorY", world.returnExteriorY.toDouble())

            val openedChests = JSONArray()
            for (obj in world.interactables) {
                if (obj.consumed && obj.cooldownTimer <= 0f) openedChests.put(obj.id)
            }
            root.put("openedChests", openedChests)

            root.put("dayTimeSeconds", dayTimeSeconds.toDouble())
            root.put("weather", weather.currentWeather.name)
            root.put("season", weather.currentSeason.name)
            root.put("dayOfSeason", weather.dayOfSeason)

            writeAtomic(saveFile(), root.toString())
            true
        } catch (_: Exception) {
            false
        }
    }

    fun loadGame(
        player: Player,
        inventory: InventoryManager,
        quests: QuestManager,
        skills: SkillManager,
        weather: WeatherManager,
        world: WorldManager
    ): Float? {
        val f = if (saveFile().exists()) saveFile() else legacySaveFile()
        if (!f.exists()) return null

        return try {
            val root = JSONObject(f.readText())
            val isLegacy = !root.has("activeZone")

            val zone = try {
                WorldZoneId.valueOf(root.optString("activeZone", WorldZoneId.OVERWORLD.name))
            } catch (_: Exception) {
                WorldZoneId.OVERWORLD
            }
            val retX = root.optDouble("returnExteriorX", world.villageSpawnX.toDouble()).toFloat()
            val retY = root.optDouble("returnExteriorY", world.villageSpawnY.toDouble()).toFloat()
            world.loadSavedZoneState(zone, retX, retY)

            val pObj = root.getJSONObject("player")
            player.name = pObj.optString("name", "Rowan")
            if (isLegacy) {
                player.x = world.villageSpawnX
                player.y = world.villageSpawnY
            } else {
                player.x = pObj.optDouble("x", world.villageSpawnX.toDouble()).toFloat()
                player.y = pObj.optDouble("y", world.villageSpawnY.toDouble()).toFloat()
            }
            player.level = pObj.optInt("level", 1)
            player.xp = pObj.optInt("xp", 0)
            player.xpToNextLevel = pObj.optInt("xpToNext", 100)
            player.gold = pObj.optInt("gold", 45)
            player.baseMaxHp = pObj.optInt("baseMaxHp", pObj.optInt("maxHp", 115))
            player.baseMaxMana = pObj.optInt("baseMaxMana", 60)
            player.baseMaxStamina = pObj.optDouble("baseMaxStamina", pObj.optDouble("maxStamina", 100.0)).toFloat()
            player.baseAttack = pObj.optInt("baseAttack", 7)
            player.baseDefense = pObj.optInt("baseDefense", 2)
            player.facing = pObj.optInt("facing", 0)
            player.mountOwned = pObj.optBoolean("mountOwned", false)
            player.isSailing = pObj.optBoolean("isSailing", false)
            player.isMounted = false
            player.isDead = false

            skills.readFromJson(root)
            inventory.readFromJson(root, player)
            player.syncSkills(skills)

            player.hp = pObj.optInt("hp", player.maxHp).coerceIn(1, player.maxHp)
            player.mana = pObj.optInt("mana", player.maxMana).coerceIn(0, player.maxMana)
            player.stamina = pObj.optDouble("stamina", player.maxStamina.toDouble()).toFloat().coerceIn(0f, player.maxStamina)

            quests.resetQuests()
            quests.storyEndingShown = root.optBoolean("storyEndingShown", false)
            val qArr = root.optJSONArray("quests")
            if (qArr != null) {
                for (i in 0 until qArr.length()) {
                    val obj = qArr.getJSONObject(i)
                    val q = quests.getQuest(obj.getString("id"))
                    if (q != null) {
                        q.progress = obj.optInt("progress", 0)
                        q.status = try {
                            QuestStatus.valueOf(obj.optString("status", QuestStatus.AVAILABLE.name))
                        } catch (_: Exception) {
                            QuestStatus.AVAILABLE
                        }
                    }
                }
            }

            world.discoveredAreas.clear()
            world.discoveredAreas.add("Oakhollow Village")
            val areasArr = root.optJSONArray("discoveredAreas")
            if (areasArr != null) {
                for (i in 0 until areasArr.length()) {
                    world.discoveredAreas.add(areasArr.getString(i))
                }
            }
            val chunkStr = root.optString("exploredChunks", "")
            for (i in world.exploredChunks.indices) {
                world.exploredChunks[i] = i < chunkStr.length && chunkStr[i] == '1'
            }
            world.updateAreaDiscovery(player.x, player.y)

            val chestsArr = root.optJSONArray("openedChests")
            if (chestsArr != null) {
                for (i in 0 until chestsArr.length()) {
                    world.markChestOpened(chestsArr.getString(i))
                }
            }

            weather.currentWeather = try {
                WeatherType.valueOf(root.optString("weather", WeatherType.SUNNY.name))
            } catch (_: Exception) {
                WeatherType.SUNNY
            }
            weather.currentSeason = try {
                Season.valueOf(root.optString("season", Season.SPRING.name))
            } catch (_: Exception) {
                Season.SPRING
            }
            weather.dayOfSeason = root.optInt("dayOfSeason", 1).coerceIn(1, 10)

            root.optDouble("dayTimeSeconds", 45.0).toFloat()
        } catch (_: Exception) {
            null
        }
    }

    private fun writeAtomic(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content)
        if (target.exists()) {
            target.delete()
        }
        tmp.renameTo(target)
    }
}
