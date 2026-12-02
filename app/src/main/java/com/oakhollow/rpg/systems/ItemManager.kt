package com.oakhollow.rpg.systems

import com.oakhollow.rpg.graphics.SpriteAtlas

enum class ItemType {
    WEAPON,
    ARMOR,
    HELMET,
    ACCESSORY,
    POTION,
    FOOD,
    QUEST,
    MISC
}

enum class EquipSlot {
    WEAPON,
    ARMOR,
    HELMET,
    ACCESSORY
}

data class ItemDef(
    val id: String,
    val name: String,
    val type: ItemType,
    val description: String,
    val value: Int,
    val iconSpriteId: Int,
    val stackable: Boolean,
    val equipSlot: EquipSlot? = null,
    val attackBonus: Int = 0,
    val defenseBonus: Int = 0,
    val healAmount: Int = 0
)

/**
 * Immutable catalog of game items. Keeps item data cleanly separated from inventory logic.
 */
object ItemManager {
    const val ID_WOOD_STICK = "wood_stick"
    const val ID_IRON_SWORD = "iron_sword"
    const val ID_HEALING_POTION = "healing_potion"
    const val ID_HERBAL_BREAD = "herbal_bread"
    const val ID_SLIME_GEL = "slime_gel"
    const val ID_LEATHER_ARMOR = "leather_armor"

    private val registry: Map<String, ItemDef> = listOf(
        ItemDef(
            id = ID_WOOD_STICK,
            name = "Traveler's Staff",
            type = ItemType.WEAPON,
            description = "A sturdy ash walking staff. +2 Attack.",
            value = 8,
            iconSpriteId = SpriteAtlas.ICON_WOOD_STICK,
            stackable = false,
            equipSlot = EquipSlot.WEAPON,
            attackBonus = 2
        ),
        ItemDef(
            id = ID_IRON_SWORD,
            name = "Iron Sword",
            type = ItemType.WEAPON,
            description = "Forged Oakhollow steel. +5 Attack.",
            value = 45,
            iconSpriteId = SpriteAtlas.ICON_IRON_SWORD,
            stackable = false,
            equipSlot = EquipSlot.WEAPON,
            attackBonus = 5
        ),
        ItemDef(
            id = ID_HEALING_POTION,
            name = "Healing Potion",
            type = ItemType.POTION,
            description = "Restores 35 HP immediately.",
            value = 18,
            iconSpriteId = SpriteAtlas.ICON_POTION,
            stackable = true,
            healAmount = 35
        ),
        ItemDef(
            id = ID_HERBAL_BREAD,
            name = "Herbal Bread",
            type = ItemType.FOOD,
            description = "Warm village loaf. Restores 18 HP.",
            value = 8,
            iconSpriteId = SpriteAtlas.ICON_BREAD,
            stackable = true,
            healAmount = 18
        ),
        ItemDef(
            id = ID_SLIME_GEL,
            name = "Slime Gel",
            type = ItemType.MISC,
            description = "Alchemical resin dropped by forest slimes.",
            value = 6,
            iconSpriteId = SpriteAtlas.ICON_SLIME_GEL,
            stackable = true
        ),
        ItemDef(
            id = ID_LEATHER_ARMOR,
            name = "Leather Armor",
            type = ItemType.ARMOR,
            description = "Tanned hide vest. +3 Defense.",
            value = 36,
            iconSpriteId = SpriteAtlas.ICON_LEATHER_ARMOR,
            stackable = false,
            equipSlot = EquipSlot.ARMOR,
            defenseBonus = 3
        )
    ).associateBy { it.id }

    fun get(id: String): ItemDef? = registry[id]
}
