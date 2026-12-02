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
 * Manages active, available, and completed quests.
 * Milestone 1 includes "Trouble in the Forest" given by Guard Alden.
 */
class QuestManager {

    companion object {
        const val QUEST_TROUBLE_IN_FOREST = "trouble_in_the_forest"
    }

    val quests = ArrayList<QuestState>(4)

    init {
        resetQuests()
    }

    fun resetQuests() {
        quests.clear()
        quests.add(
            QuestState(
                id = QUEST_TROUBLE_IN_FOREST,
                title = "Trouble in the Forest",
                description = "Guard Alden needs help clearing Forest Slimes in Whispering Woods north of the village. Return to Alden once 5 are defeated.",
                category = QuestCategory.MAIN,
                type = QuestType.KILL,
                targetKey = "SLIME",
                targetCount = 5,
                rewardXp = 100,
                rewardGold = 50,
                rewardItemId = ItemManager.ID_LEATHER_ARMOR
            )
        )
    }

    fun getQuest(id: String): QuestState? {
        for (q in quests) {
            if (q.id == id) return q
        }
        return null
    }

    fun getPrimaryTrackedQuest(): QuestState? {
        for (q in quests) {
            if (q.status == QuestStatus.ACTIVE || q.status == QuestStatus.READY_TO_TURN_IN) {
                return q
            }
        }
        return getQuest(QUEST_TROUBLE_IN_FOREST)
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
