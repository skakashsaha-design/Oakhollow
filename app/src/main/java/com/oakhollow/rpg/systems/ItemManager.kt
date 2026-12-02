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
 * Expanded item catalog covering Weapons, Armor, Helmets, Accessories,
 * Potions, Food, Loot & Relics, plus Merchant stock lists.
 */
object ItemManager {
    const val ID_WOOD_STICK = "wood_stick"
    const val ID_IRON_SWORD = "iron_sword"
    const val ID_BANDIT_CLEAVER = "bandit_cleaver"
    const val ID_RUNED_BLADE = "runed_blade"

    const val ID_LEATHER_ARMOR = "leather_armor"
    const val ID_STEEL_CHAINMAIL = "steel_chainmail"
    const val ID_IRON_HELM = "iron_helm"
    const val ID_OAK_CHARM = "oak_charm"
    const val ID_WOLF_FANG_RING = "wolf_fang_ring"
    const val ID_SUNSTONE_AMULET = "sunstone_amulet"

    const val ID_HEALING_POTION = "healing_potion"
    const val ID_GREATER_ELIXIR = "greater_elixir"
    const val ID_HERBAL_BREAD = "herbal_bread"
    const val ID_ROASTED_VENISON = "roasted_venison"

    const val ID_SLIME_GEL = "slime_gel"
    const val ID_WOLF_PELT = "wolf_pelt"
    const val ID_ANCIENT_RELIC = "ancient_relic"

    val OAKHOLLOW_SHOP_STOCK = listOf(
        ID_HEALING_POTION,
        ID_HERBAL_BREAD,
        ID_IRON_SWORD,
        ID_LEATHER_ARMOR,
        ID_IRON_HELM,
        ID_OAK_CHARM
    )

    val OUTPOST_SHOP_STOCK = listOf(
        ID_GREATER_ELIXIR,
        ID_ROASTED_VENISON,
        ID_BANDIT_CLEAVER,
        ID_STEEL_CHAINMAIL,
        ID_WOLF_FANG_RING,
        ID_SUNSTONE_AMULET
    )

    private val registry: Map<String, ItemDef> = listOf(
        ItemDef(
            id = ID_WOOD_STICK,
            name = "Traveler's Staff",
            type = ItemType.WEAPON,
            description = "Sturdy ash walking staff. +2 Attack.",
            value = 10,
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
            id = ID_BANDIT_CLEAVER,
            name = "Bandit Cleaver",
            type = ItemType.WEAPON,
            description = "Heavy jagged war blade. +8 Attack.",
            value = 95,
            iconSpriteId = SpriteAtlas.ICON_CLEAVER,
            stackable = false,
            equipSlot = EquipSlot.WEAPON,
            attackBonus = 8
        ),
        ItemDef(
            id = ID_RUNED_BLADE,
            name = "Runed Elven Blade",
            type = ItemType.WEAPON,
            description = "Glowing crystal edge. +12 Attack.",
            value = 180,
            iconSpriteId = SpriteAtlas.ICON_RUNED_BLADE,
            stackable = false,
            equipSlot = EquipSlot.WEAPON,
            attackBonus = 12
        ),
        ItemDef(
            id = ID_LEATHER_ARMOR,
            name = "Leather Armor",
            type = ItemType.ARMOR,
            description = "Tanned hide vest. +4 Defense.",
            value = 40,
            iconSpriteId = SpriteAtlas.ICON_LEATHER_ARMOR,
            stackable = false,
            equipSlot = EquipSlot.ARMOR,
            defenseBonus = 4
        ),
        ItemDef(
            id = ID_STEEL_CHAINMAIL,
            name = "Steel Chainmail",
            type = ItemType.ARMOR,
            description = "Riveted steel links. +7 Defense.",
            value = 120,
            iconSpriteId = SpriteAtlas.ICON_CHAINMAIL,
            stackable = false,
            equipSlot = EquipSlot.ARMOR,
            defenseBonus = 7
        ),
        ItemDef(
            id = ID_IRON_HELM,
            name = "Iron Helm",
            type = ItemType.HELMET,
            description = "Forged steel guard helm. +3 Defense.",
            value = 50,
            iconSpriteId = SpriteAtlas.ICON_IRON_HELM,
            stackable = false,
            equipSlot = EquipSlot.HELMET,
            defenseBonus = 3
        ),
        ItemDef(
            id = ID_OAK_CHARM,
            name = "Oakhollow Charm",
            type = ItemType.ACCESSORY,
            description = "Carved talisman. +2 Attack, +1 Defense.",
            value = 48,
            iconSpriteId = SpriteAtlas.ICON_CHARM_RING,
            stackable = false,
            equipSlot = EquipSlot.ACCESSORY,
            attackBonus = 2,
            defenseBonus = 1
        ),
        ItemDef(
            id = ID_WOLF_FANG_RING,
            name = "Wolf Fang Ring",
            type = ItemType.ACCESSORY,
            description = "Hunter's band. +4 Attack.",
            value = 85,
            iconSpriteId = SpriteAtlas.ICON_CHARM_RING,
            stackable = false,
            equipSlot = EquipSlot.ACCESSORY,
            attackBonus = 4
        ),
        ItemDef(
            id = ID_SUNSTONE_AMULET,
            name = "Sunstone Amulet",
            type = ItemType.ACCESSORY,
            description = "Warm radiant pendant. +4 Defense.",
            value = 95,
            iconSpriteId = SpriteAtlas.ICON_AMULET,
            stackable = false,
            equipSlot = EquipSlot.ACCESSORY,
            defenseBonus = 4
        ),
        ItemDef(
            id = ID_HEALING_POTION,
            name = "Healing Potion",
            type = ItemType.POTION,
            description = "Restores 38 HP immediately.",
            value = 18,
            iconSpriteId = SpriteAtlas.ICON_POTION,
            stackable = true,
            healAmount = 38
        ),
        ItemDef(
            id = ID_GREATER_ELIXIR,
            name = "Greater Elixir",
            type = ItemType.POTION,
            description = "Concentrated tonic. Restores 80 HP.",
            value = 42,
            iconSpriteId = SpriteAtlas.ICON_ELIXIR,
            stackable = true,
            healAmount = 80
        ),
        ItemDef(
            id = ID_HERBAL_BREAD,
            name = "Herbal Bread",
            type = ItemType.FOOD,
            description = "Warm village loaf. Restores 20 HP.",
            value = 10,
            iconSpriteId = SpriteAtlas.ICON_BREAD,
            stackable = true,
            healAmount = 20
        ),
        ItemDef(
            id = ID_ROASTED_VENISON,
            name = "Roasted Venison",
            type = ItemType.FOOD,
            description = "Hearty ranger ration. Restores 35 HP.",
            value = 22,
            iconSpriteId = SpriteAtlas.ICON_VENISON,
            stackable = true,
            healAmount = 35
        ),
        ItemDef(
            id = ID_SLIME_GEL,
            name = "Slime Gel",
            type = ItemType.MISC,
            description = "Alchemical resin dropped by slimes. Sell to merchants.",
            value = 8,
            iconSpriteId = SpriteAtlas.ICON_SLIME_GEL,
            stackable = true
        ),
        ItemDef(
            id = ID_WOLF_PELT,
            name = "Timber Wolf Pelt",
            type = ItemType.MISC,
            description = "Thick silver pelt prized by outfitters.",
            value = 16,
            iconSpriteId = SpriteAtlas.ICON_WOLF_PELT,
            stackable = true
        ),
        ItemDef(
            id = ID_ANCIENT_RELIC,
            name = "Ancient Relic Shard",
            type = ItemType.QUEST,
            description = "Glowing Elven crystal shard found in ruins.",
            value = 32,
            iconSpriteId = SpriteAtlas.ICON_RELIC,
            stackable = true
        )
    ).associateBy { it.id }

    fun get(id: String): ItemDef? = registry[id]
}
