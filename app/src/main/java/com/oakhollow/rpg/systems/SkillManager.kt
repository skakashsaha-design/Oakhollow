package com.oakhollow.rpg.systems

import org.json.JSONObject

enum class SkillType(val displayName: String, val bonusDesc: String) {
    SWORDSMANSHIP("Swordsmanship", "+2 Melee ATK per rank"),
    ARCHERY("Archery", "+2 Bow ATK per rank"),
    DEFENSE("Defense", "+1 DEF & +8 Max HP per rank"),
    MAGIC("Magic", "+3 Spell Power & +10 Mana per rank"),
    HUNTING("Hunting", "+8% Loot & Crit chance per rank"),
    CRAFTING("Crafting", "Unlocks masterworks & extra yields"),
    FISHING("Fishing", "Higher rare fish & catch speed"),
    SURVIVAL("Survival", "+6 Max Stamina & +4 Move Speed")
}

/**
 * 8-branch Skill Progression system with automatic action XP + spendable Skill Points.
 */
class SkillManager {

    val ranks = IntArray(SkillType.values().size) { 1 }
    val xp = IntArray(SkillType.values().size) { 0 }
    var skillPoints: Int = 1

    fun reset() {
        for (i in ranks.indices) {
            ranks[i] = 1
            xp[i] = 0
        }
        skillPoints = 1
    }

    fun getRank(type: SkillType): Int = ranks[type.ordinal]

    fun xpNeeded(type: SkillType): Int = 40 + (ranks[type.ordinal] - 1) * 35

    fun gainSkillXp(type: SkillType, amount: Int): Boolean {
        if (amount <= 0 || ranks[type.ordinal] >= 10) return false
        val idx = type.ordinal
        xp[idx] += amount
        var rankedUp = false
        while (ranks[idx] < 10 && xp[idx] >= xpNeeded(type)) {
            xp[idx] -= xpNeeded(type)
            ranks[idx]++
            skillPoints++
            rankedUp = true
        }
        return rankedUp
    }

    fun spendSkillPoint(type: SkillType): String {
        if (skillPoints <= 0) return "No Skill Points available."
        val idx = type.ordinal
        if (ranks[idx] >= 10) return "${type.displayName} is already mastered!"
        skillPoints--
        ranks[idx]++
        return "Upgraded ${type.displayName} to Rank ${ranks[idx]}!"
    }

    fun meleeBonus(): Int = (ranks[SkillType.SWORDSMANSHIP.ordinal] - 1) * 2
    fun archeryBonus(): Int = (ranks[SkillType.ARCHERY.ordinal] - 1) * 2
    fun defenseBonus(): Int = (ranks[SkillType.DEFENSE.ordinal] - 1)
    fun bonusHp(): Int = (ranks[SkillType.DEFENSE.ordinal] - 1) * 8
    fun magicPowerBonus(): Int = (ranks[SkillType.MAGIC.ordinal] - 1) * 3
    fun bonusMana(): Int = (ranks[SkillType.MAGIC.ordinal] - 1) * 10
    fun bonusStamina(): Float = (ranks[SkillType.SURVIVAL.ordinal] - 1) * 6f
    fun bonusMoveSpeed(): Float = (ranks[SkillType.SURVIVAL.ordinal] - 1) * 3.5f
    fun fishingRareChance(): Int = 12 + (ranks[SkillType.FISHING.ordinal] - 1) * 5

    fun writeToJson(root: JSONObject) {
        val obj = JSONObject()
        obj.put("skillPoints", skillPoints)
        for (s in SkillType.values()) {
            obj.put("${s.name}_rank", ranks[s.ordinal])
            obj.put("${s.name}_xp", xp[s.ordinal])
        }
        root.put("skills", obj)
    }

    fun readFromJson(root: JSONObject) {
        reset()
        val obj = root.optJSONObject("skills") ?: return
        skillPoints = obj.optInt("skillPoints", 1)
        for (s in SkillType.values()) {
            ranks[s.ordinal] = obj.optInt("${s.name}_rank", 1).coerceIn(1, 10)
            xp[s.ordinal] = obj.optInt("${s.name}_xp", 0).coerceAtLeast(0)
        }
    }
}
