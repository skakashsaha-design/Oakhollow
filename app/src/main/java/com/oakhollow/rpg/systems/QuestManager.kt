package com.oakhollow.rpg.systems

import com.oakhollow.rpg.entities.Player

enum class QuestCategory {
    MAIN,
    SIDE
}

enum class QuestType {
    KILL,
    FETCH,
    EXPLORE,
    TALK,
    BOSS
}

enum class QuestStatus {
    AVAILABLE,
    ACTIVE,
    READY_TO_TURN_IN,
    COMPLETED
}

data class QuestState(
    val id: String,
    val giverNpcId: String,
    val giverName: String,
    val title: String,
    val description: String,
    val category: QuestCategory,
    val type: QuestType,
    val targetKey: String,
    val targetCount: Int,
    val rewardXp: Int,
    val rewardGold: Int,
    val rewardItemId: String?,
    val repeatable: Boolean = false,
    var progress: Int = 0,
    var status: QuestStatus = QuestStatus.AVAILABLE
)

/**
 * Kingdom of Eldoria Story Campaign + Side Quests (12 structured quests + repeatable bounties)
 * spanning Kill, Gather/Fetch, Explore, Boss Hunts, and Multi-Settlement delivery.
 */
class QuestManager {

    companion object {
        const val QUEST_TROUBLE_IN_FOREST = "trouble_in_forest"
        const val QUEST_SYLVAN_GUARDIAN = "sylvan_guardian"
        const val QUEST_WOLVES_ON_ROAD = "wolves_on_road"
        const val QUEST_LUMBER_DELIVERY = "lumber_delivery"
        const val QUEST_PORT_CATCH = "port_catch"
        const val QUEST_SAPPHIRE_ISLE = "sapphire_isle"
        const val QUEST_BANDIT_MENACE = "bandit_menace"
        const val QUEST_ECHOES_IN_RUINS = "echoes_in_ruins"
        const val QUEST_ALCHEMIST_SHROOMS = "alchemist_shrooms"
        const val QUEST_WARLORD_CAVE = "warlord_cave"
        const val QUEST_DRAGON_PASS_BOUNTY = "battlefield_knights"
        const val QUEST_ARCANE_CRYSTALS = "arcane_crystals"
    }

    val quests = ArrayList<QuestState>(14)
    var storyEndingShown: Boolean = false

    init {
        resetQuests()
    }

    fun resetQuests() {
        quests.clear()
        storyEndingShown = false

        // MAIN STORY ARC (Chapters I -> V)
        quests.add(QuestState(
            id = QUEST_TROUBLE_IN_FOREST,
            giverNpcId = "guard_alden",
            giverName = "Guard Alden",
            title = "Ch.I: Trouble in the Forest",
            description = "Defeat 5 Forest Slimes north of Oakhollow Gate, then report back to Guard Alden.",
            category = QuestCategory.MAIN,
            type = QuestType.KILL,
            targetKey = "SLIME",
            targetCount = 5,
            rewardXp = 110,
            rewardGold = 55,
            rewardItemId = ItemManager.ID_LEATHER_ARMOR
        ))
        quests.add(QuestState(
            id = QUEST_SYLVAN_GUARDIAN,
            giverNpcId = "hunter_sybil",
            giverName = "Hunter Sybil",
            title = "Ch.II: Root-Guardian Boss",
            description = "Slay the corrupted Sylvan Root-Guardian in Whispering Boss Glade (west woods).",
            category = QuestCategory.MAIN,
            type = QuestType.BOSS,
            targetKey = "BOSS_GUARDIAN",
            targetCount = 1,
            rewardXp = 320,
            rewardGold = 160,
            rewardItemId = ItemManager.ID_FIRE_STAFF
        ))
        quests.add(QuestState(
            id = QUEST_ECHOES_IN_RUINS,
            giverNpcId = "elder_mara",
            giverName = "Elder Mara",
            title = "Ch.III: Echoes in Sunken Ruins",
            description = "Purge 4 Ruin Skeletons haunting Sunken Ruins south of Thornbrook Town.",
            category = QuestCategory.MAIN,
            type = QuestType.KILL,
            targetKey = "SKELETON",
            targetCount = 4,
            rewardXp = 260,
            rewardGold = 150,
            rewardItemId = ItemManager.ID_IRON_SHIELD
        ))
        quests.add(QuestState(
            id = QUEST_BANDIT_MENACE,
            giverNpcId = "captain_thorne",
            giverName = "Captain Thorne",
            title = "Ch.IV: Ironjaw Bandit Camp",
            description = "Defeat 4 Ironjaw Bandits in the southeastern fortress across the river.",
            category = QuestCategory.MAIN,
            type = QuestType.KILL,
            targetKey = "BANDIT",
            targetCount = 4,
            rewardXp = 280,
            rewardGold = 180,
            rewardItemId = ItemManager.ID_STEEL_CHAINMAIL
        ))
        quests.add(QuestState(
            id = QUEST_WARLORD_CAVE,
            giverNpcId = "blacksmith_toren",
            giverName = "Blacksmith Toren",
            title = "Ch.V: Cave Troll Warlord",
            description = "Enter Mossrock Deep Cavern (NW) and defeat the Cave Troll Warlord to save Eldoria!",
            category = QuestCategory.MAIN,
            type = QuestType.BOSS,
            targetKey = "BOSS_TROLL",
            targetCount = 1,
            rewardXp = 520,
            rewardGold = 320,
            rewardItemId = ItemManager.ID_RUNED_BLADE
        ))

        // SIDE, EXPLORATION, FISHING & GATHERING QUESTS
        quests.add(QuestState(
            id = QUEST_WOLVES_ON_ROAD,
            giverNpcId = "farmer_owen",
            giverName = "Farmer Owen",
            title = "Wolves on the Farm Road",
            description = "Drive off 4 Timber Wolves threatening Sunlit Farms & Whispering Woods.",
            category = QuestCategory.SIDE,
            type = QuestType.KILL,
            targetKey = "WOLF",
            targetCount = 4,
            rewardXp = 140,
            rewardGold = 75,
            rewardItemId = ItemManager.ID_ROASTED_VENISON
        ))
        quests.add(QuestState(
            id = QUEST_LUMBER_DELIVERY,
            giverNpcId = "woodcutter_garrick",
            giverName = "Garrick the Woodsman",
            title = "Timber for Oakhollow",
            description = "Chop 4 Oak Timber logs from woodland trees and return to Garrick.",
            category = QuestCategory.SIDE,
            type = QuestType.FETCH,
            targetKey = ItemManager.ID_WOOD_LOG,
            targetCount = 4,
            rewardXp = 95,
            rewardGold = 60,
            rewardItemId = ItemManager.ID_WOODSMAN_AXE,
            repeatable = true
        ))
        quests.add(QuestState(
            id = QUEST_PORT_CATCH,
            giverNpcId = "fisherman_corin",
            giverName = "Fisherman Corin",
            title = "Silverstream Angler",
            description = "Catch 3 Silverstream Trout at glowing fishing spots and bring them to Corin.",
            category = QuestCategory.SIDE,
            type = QuestType.FETCH,
            targetKey = ItemManager.ID_RAW_TROUT,
            targetCount = 3,
            rewardXp = 130,
            rewardGold = 85,
            rewardItemId = ItemManager.ID_HEARTY_STEW,
            repeatable = true
        ))
        quests.add(QuestState(
            id = QUEST_SAPPHIRE_ISLE,
            giverNpcId = "noble_cedric",
            giverName = "Noble Cedric",
            title = "Voyage to Sapphire Isle",
            description = "Board the Port Brine boat south across deep water to discover Sapphire Isle.",
            category = QuestCategory.SIDE,
            type = QuestType.EXPLORE,
            targetKey = "Sapphire Isle",
            targetCount = 1,
            rewardXp = 220,
            rewardGold = 140,
            rewardItemId = ItemManager.ID_TRAVELER_CAPE
        ))
        quests.add(QuestState(
            id = QUEST_ALCHEMIST_SHROOMS,
            giverNpcId = "mage_alaric",
            giverName = "Mage Alaric",
            title = "Glowcaps of Mirewood",
            description = "Gather 3 Glowcap Mushrooms in Mirewood Swamp (SE) for Arcane Research.",
            category = QuestCategory.SIDE,
            type = QuestType.FETCH,
            targetKey = ItemManager.ID_SWAMP_MUSHROOM,
            targetCount = 3,
            rewardXp = 175,
            rewardGold = 110,
            rewardItemId = ItemManager.ID_ICE_STAFF
        ))
        quests.add(QuestState(
            id = QUEST_ARCANE_CRYSTALS,
            giverNpcId = "merchant_bram",
            giverName = "Merchant Bram",
            title = "Desert Gold & Crystals",
            description = "Bring 2 Arcane Crystals from Solis Desert or Mossrock Cavern.",
            category = QuestCategory.SIDE,
            type = QuestType.FETCH,
            targetKey = ItemManager.ID_RARE_CRYSTAL,
            targetCount = 2,
            rewardXp = 190,
            rewardGold = 150,
            rewardItemId = ItemManager.ID_MANA_TONIC,
            repeatable = true
        ))
        quests.add(QuestState(
            id = QUEST_DRAGON_PASS_BOUNTY,
            giverNpcId = "innkeeper_bryn",
            giverName = "Innkeeper Bryn",
            title = "Bounty: Shadow Knights",
            description = "Defeat 2 Shadow Dark Knights on the Ancient Battlefield or Shadow Crypt.",
            category = QuestCategory.SIDE,
            type = QuestType.KILL,
            targetKey = "DARK_KNIGHT",
            targetCount = 2,
            rewardXp = 310,
            rewardGold = 210,
            rewardItemId = ItemManager.ID_GREATER_ELIXIR,
            repeatable = true
        ))
    }

    fun getQuest(id: String): QuestState? {
        for (q in quests) {
            if (q.id == id) return q
        }
        return null
    }

    fun getQuestForNpc(npcId: String): QuestState? {
        for (q in quests) {
            if (q.giverNpcId == npcId) return q
        }
        return null
    }

    fun getPrimaryTrackedQuest(): QuestState? {
        for (q in quests) {
            if (q.status == QuestStatus.READY_TO_TURN_IN || q.status == QuestStatus.ACTIVE) {
                return q
            }
        }
        for (q in quests) {
            if (q.status == QuestStatus.AVAILABLE && q.category == QuestCategory.MAIN) return q
        }
        for (q in quests) {
            if (q.status == QuestStatus.AVAILABLE) return q
        }
        return quests.firstOrNull()
    }

    fun acceptQuest(id: String, inventory: InventoryManager? = null, discoveredAreas: Set<String>? = null): Boolean {
        val q = getQuest(id) ?: return false
        if (q.status != QuestStatus.AVAILABLE) return false
        q.status = QuestStatus.ACTIVE
        q.progress = 0
        if (q.type == QuestType.FETCH && inventory != null) {
            syncFetchProgress(inventory)
        }
        if (q.type == QuestType.EXPLORE && discoveredAreas != null && discoveredAreas.contains(q.targetKey)) {
            q.progress = q.targetCount
            q.status = QuestStatus.READY_TO_TURN_IN
        }
        return true
    }

    fun onEnemyKilled(enemyKey: String) {
        for (q in quests) {
            if (q.status == QuestStatus.ACTIVE && (q.type == QuestType.KILL || q.type == QuestType.BOSS) && q.targetKey == enemyKey) {
                q.progress = (q.progress + 1).coerceAtMost(q.targetCount)
                if (q.progress >= q.targetCount) {
                    q.status = QuestStatus.READY_TO_TURN_IN
                }
            }
        }
    }

    fun onAreaDiscovered(areaName: String) {
        for (q in quests) {
            if (q.status == QuestStatus.ACTIVE && q.type == QuestType.EXPLORE && q.targetKey == areaName) {
                q.progress = q.targetCount
                q.status = QuestStatus.READY_TO_TURN_IN
            }
        }
    }

    fun syncFetchProgress(inventory: InventoryManager) {
        for (q in quests) {
            if (q.type == QuestType.FETCH && (q.status == QuestStatus.ACTIVE || q.status == QuestStatus.READY_TO_TURN_IN)) {
                val owned = inventory.countItem(q.targetKey).coerceAtMost(q.targetCount)
                q.progress = owned
                q.status = if (owned >= q.targetCount) QuestStatus.READY_TO_TURN_IN else QuestStatus.ACTIVE
            }
        }
    }

    fun completeAndReward(
        id: String,
        player: Player,
        inventory: InventoryManager
    ): Boolean {
        val q = getQuest(id) ?: return false
        if (q.status != QuestStatus.READY_TO_TURN_IN) return false

        if (q.type == QuestType.FETCH) {
            if (!inventory.consumeItemById(q.targetKey, q.targetCount)) {
                return false
            }
        }

        q.status = if (q.repeatable) QuestStatus.AVAILABLE else QuestStatus.COMPLETED
        q.progress = 0
        player.gainXp(q.rewardXp)
        player.gold += q.rewardGold
        if (q.rewardItemId != null) {
            inventory.addItem(q.rewardItemId, 1)
        }
        return true
    }

    fun isMainCampaignComplete(): Boolean {
        val t1 = getQuest(QUEST_SYLVAN_GUARDIAN)?.status == QuestStatus.COMPLETED
        val t2 = getQuest(QUEST_WARLORD_CAVE)?.status == QuestStatus.COMPLETED
        return t1 && t2
    }
}
