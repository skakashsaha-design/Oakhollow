package com.oakhollow.rpg.systems

import android.content.Context
import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.entities.Player
import com.oakhollow.rpg.world.WorldManager
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class GameSettings(
    var musicVolume: Float = 0.50f,
    var sfxVolume: Float = 0.75f,
    var muted: Boolean = false,
    var controlScale: Float = 1.0f,
    var controlOpacity: Float = 0.72f,
    var leftHandedLayout: Boolean = false,
    var targetFps: Int = 30,
    var pixelCrisp: Boolean = true,
    var dayNightTintEnabled: Boolean = true,
    var showDamageNumbers: Boolean = true
)

/**
 * Atomic offline JSON save/load manager using internal Android filesDir.
 * Zero network permissions or cloud dependencies.
 */
class SaveManager(private val context: Context) {

    private fun saveFile(): File = File(context.filesDir, GameConfig.SAVE_FILE_NAME)
    private fun settingsFile(): File = File(context.filesDir, GameConfig.SETTINGS_FILE_NAME)

    fun hasSaveFile(): Boolean = saveFile().exists() && saveFile().length() > 10L

    fun saveSettings(settings: GameSettings, keyMapper: KeyMapper? = null) {
        try {
            val json = JSONObject().apply {
                put("musicVolume", settings.musicVolume.toDouble())
                put("sfxVolume", settings.sfxVolume.toDouble())
                put("muted", settings.muted)
                put("controlScale", settings.controlScale.toDouble())
                put("controlOpacity", settings.controlOpacity.toDouble())
                put("leftHandedLayout", settings.leftHandedLayout)
                put("targetFps", settings.targetFps)
                put("pixelCrisp", settings.pixelCrisp)
                put("dayNightTintEnabled", settings.dayNightTintEnabled)
                put("showDamageNumbers", settings.showDamageNumbers)
            }
            keyMapper?.writeToJson(json)
            writeAtomic(settingsFile(), json.toString())
        } catch (_: Exception) {
            // Keep game stable if storage is temporarily full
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
            GameSettings(
                musicVolume = json.optDouble("musicVolume", 0.50).toFloat().coerceIn(0f, 1f),
                sfxVolume = json.optDouble("sfxVolume", 0.75).toFloat().coerceIn(0f, 1f),
                muted = json.optBoolean("muted", false),
                controlScale = json.optDouble("controlScale", 1.0).toFloat().coerceIn(0.75f, 1.20f),
                controlOpacity = json.optDouble("controlOpacity", 0.72).toFloat().coerceIn(0.35f, 1.0f),
                leftHandedLayout = json.optBoolean("leftHandedLayout", false),
                targetFps = validFps,
                pixelCrisp = json.optBoolean("pixelCrisp", true),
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
        world: WorldManager,
        dayTimeSeconds: Float
    ): Boolean {
        return try {
            val root = JSONObject()

            // Player state
            val pObj = JSONObject().apply {
                put("name", player.name)
                put("x", player.x.toDouble())
                put("y", player.y.toDouble())
                put("level", player.level)
                put("xp", player.xp)
                put("xpToNext", player.xpToNextLevel)
                put("gold", player.gold)
                put("maxHp", player.maxHp)
                put("hp", player.hp)
                put("maxStamina", player.maxStamina.toDouble())
                put("stamina", player.stamina.toDouble())
                put("baseAttack", player.baseAttack)
                put("baseDefense", player.baseDefense)
                put("facing", player.facing)
            }
            root.put("player", pObj)

            // Equipment & inventory (delegated to InventoryManager)
            inventory.writeToJson(root)

            // Quests
            val qArr = JSONArray()
            for (q in quests.quests) {
                qArr.put(JSONObject().apply {
                    put("id", q.id)
                    put("progress", q.progress)
                    put("status", q.status.name)
                })
            }
            root.put("quests", qArr)

            // World progress
            val areasArr = JSONArray()
            for (area in world.discoveredAreas) {
                areasArr.put(area)
            }
            root.put("discoveredAreas", areasArr)

            val openedChests = JSONArray()
            for (obj in world.interactables) {
                if (obj.consumed) openedChests.put(obj.id)
            }
            root.put("openedChests", openedChests)
            root.put("dayTimeSeconds", dayTimeSeconds.toDouble())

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
        world: WorldManager
    ): Float? {
        val f = saveFile()
        if (!f.exists()) return null

        return try {
            val root = JSONObject(f.readText())
            val pObj = root.getJSONObject("player")
            player.name = pObj.optString("name", "Rowan")
            player.x = pObj.optDouble("x", world.villageSpawnX.toDouble()).toFloat()
            player.y = pObj.optDouble("y", world.villageSpawnY.toDouble()).toFloat()
            player.level = pObj.optInt("level", 1)
            player.xp = pObj.optInt("xp", 0)
            player.xpToNextLevel = pObj.optInt("xpToNext", 100)
            player.gold = pObj.optInt("gold", 15)
            player.maxHp = pObj.optInt("maxHp", 100)
            player.hp = pObj.optInt("hp", player.maxHp).coerceIn(1, player.maxHp)
            player.maxStamina = pObj.optDouble("maxStamina", 100.0).toFloat()
            player.stamina = pObj.optDouble("stamina", 100.0).toFloat()
            player.baseAttack = pObj.optInt("baseAttack", 6)
            player.baseDefense = pObj.optInt("baseDefense", 2)
            player.facing = pObj.optInt("facing", 0)
            player.isDead = false

            // Equipment & inventory (delegated to InventoryManager)
            inventory.readFromJson(root, player)

            // Quests
            quests.resetQuests()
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

            // World discovery & chests
            world.discoveredAreas.clear()
            world.discoveredAreas.add("Oakhollow Village")
            val areasArr = root.optJSONArray("discoveredAreas")
            if (areasArr != null) {
                for (i in 0 until areasArr.length()) {
                    world.discoveredAreas.add(areasArr.getString(i))
                }
            }
            val chestsArr = root.optJSONArray("openedChests")
            if (chestsArr != null) {
                for (i in 0 until chestsArr.length()) {
                    world.markChestOpened(chestsArr.getString(i))
                }
            }

            root.optDouble("dayTimeSeconds", 40.0).toFloat()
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
