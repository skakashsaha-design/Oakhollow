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
    TALK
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
    var progress: Int = 0,
    var status: QuestStatus = QuestStatus.AVAILABLE
)

/**
 * Multi-region Quest system with 4 quests across Oakhollow Village,
 * Sunlit Fields, Whispering Woods, Bandit Camp, Sunken Ruins, and Thornbrook Outpost.
 */
class QuestManager {

    companion object {
        const val QUEST_TROUBLE_IN_FOREST = "trouble_in_forest"
        const val QUEST_WOLVES_ON_ROAD = "wolves_on_road"
        const val QUEST_BANDIT_MENACE = "bandit_menace"
        const val QUEST_ECHOES_IN_RUINS = "echoes_in_ruins"
    }

    val quests = ArrayList<QuestState>(6)

    init {
        resetQuests()
    }

    fun resetQuests() {
        quests.clear()
        quests.add(
            QuestState(
                id = QUEST_TROUBLE_IN_FOREST,
                giverNpcId = "guard_alden",
                giverName = "Guard Alden",
                title = "Trouble in the Forest",
                description = "Defeat 5 Forest Slimes north of Oakhollow Gate, then return to Guard Alden.",
                category = QuestCategory.MAIN,
                type = QuestType.KILL,
                targetKey = "SLIME",
                targetCount = 5,
                rewardXp = 100,
                rewardGold = 50,
                rewardItemId = ItemManager.ID_LEATHER_ARMOR
            )
        )
        quests.add(
            QuestState(
                id = QUEST_WOLVES_ON_ROAD,
                giverNpcId = "farmer_owen",
                giverName = "Farmer Owen",
                title = "Wolves on the Road",
                description = "Drive off 4 Timber Wolves roaming north and east of the fields.",
                category = QuestCategory.SIDE,
                type = QuestType.KILL,
                targetKey = "WOLF",
                targetCount = 4,
                rewardXp = 140,
                rewardGold = 70,
                rewardItemId = ItemManager.ID_ROASTED_VENISON
            )
        )
        quests.add(
            QuestState(
                id = QUEST_BANDIT_MENACE,
                giverNpcId = "blacksmith_toren",
                giverName = "Blacksmith Toren",
                title = "Ironjaw Bandit Menace",
                description = "Defeat 4 Ironjaw Bandits in the southeastern camp across Silverstream Bridge.",
                category = QuestCategory.MAIN,
                type = QuestType.KILL,
                targetKey = "BANDIT",
                targetCount = 4,
                rewardXp = 210,
                rewardGold = 120,
                rewardItemId = ItemManager.ID_IRON_HELM
            )
        )
        quests.add(
            QuestState(
                id = QUEST_ECHOES_IN_RUINS,
                giverNpcId = "elder_mara",
                giverName = "Elder Mara",
                title = "Echoes in Sunken Ruins",
                description = "Purge 4 Ruin Skeletons haunting Sunken Ruins south of Thornbrook Outpost.",
                category = QuestCategory.MAIN,
                type = QuestType.KILL,
                targetKey = "SKELETON",
                targetCount = 4,
                rewardXp = 280,
                rewardGold = 180,
                rewardItemId = ItemManager.ID_RUNED_BLADE
            )
        )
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
            if (q.status == QuestStatus.AVAILABLE) return q
        }
        return quests.firstOrNull()
    }

    fun acceptQuest(id: String): Boolean {
        val q = getQuest(id) ?: return false
        if (q.status != QuestStatus.AVAILABLE) return false
        q.status = QuestStatus.ACTIVE
        q.progress = 0
        return true
    }

    fun onEnemyKilled(enemyKey: String) {
        for (q in quests) {
            if (q.status == QuestStatus.ACTIVE && q.type == QuestType.KILL && q.targetKey == enemyKey) {
                q.progress = (q.progress + 1).coerceAtMost(q.targetCount)
                if (q.progress >= q.targetCount) {
                    q.status = QuestStatus.READY_TO_TURN_IN
                }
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

        q.status = QuestStatus.COMPLETED
        player.gainXp(q.rewardXp)
        player.gold += q.rewardGold
        if (q.rewardItemId != null) {
            inventory.addItem(q.rewardItemId, 1)
        }
        return true
    }
}
