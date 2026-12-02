package com.oakhollow.rpg.systems

import android.graphics.Color
import com.oakhollow.rpg.graphics.SpriteAtlas

enum class ItemType {
    WEAPON,
    ARMOR,
    HELMET,
    SHIELD,
    BOOTS,
    ACCESSORY,
    AMMO,
    POTION,
    FOOD,
    MATERIAL,
    TOOL,
    QUEST,
    MISC
}

enum class EquipSlot {
    WEAPON,
    SHIELD,
    ARMOR,
    HELMET,
    BOOTS,
    ACCESSORY
}

enum class ItemRarity(val label: String, val colorInt: Int) {
    COMMON("Common", Color.rgb(218, 222, 224)),
    UNCOMMON("Uncommon", Color.rgb(104, 212, 128)),
    RARE("Rare", Color.rgb(92, 168, 242)),
    EPIC("Epic", Color.rgb(186, 114, 244)),
    LEGENDARY("Legendary", Color.rgb(246, 194, 72))
}

enum class WeaponStyle {
    NONE,
    SWORD,
    DAGGER,
    AXE,
    HAMMER,
    SPEAR,
    BOW,
    MAGIC_FIRE,
    MAGIC_ICE,
    MAGIC_HEAL
}

data class ItemDef(
    val id: String,
    val name: String,
    val type: ItemType,
    val description: String,
    val value: Int,
    val iconSpriteId: Int,
    val stackable: Boolean,
    val rarity: ItemRarity = ItemRarity.COMMON,
    val equipSlot: EquipSlot? = null,
    val weaponStyle: WeaponStyle = WeaponStyle.NONE,
    val attackBonus: Int = 0,
    val defenseBonus: Int = 0,
    val healAmount: Int = 0,
    val manaRestore: Int = 0,
    val speedBonus: Float = 0f,
    val attackRange: Float = 26f,
    val manaCost: Int = 0,
    val ammoId: String? = null
)

/**
 * Full open-world RPG catalog: Melee/Ranged/Magic Weapons, Armor/Clothing/Shields/Boots,
 * Rarity tiers, Crafting Materials, Tools, Fish, Consumables, and Shop inventories.
 */
object ItemManager {
    // Weapons — Melee
    const val ID_WOOD_STICK = "wood_stick"
    const val ID_WOOD_SWORD = "wood_sword"
    const val ID_IRON_SWORD = "iron_sword"
    const val ID_STEEL_SWORD = "steel_sword"
    const val ID_LONG_SWORD = "long_sword"
    const val ID_GREAT_SWORD = "great_sword"
    const val ID_SHADOW_DAGGERS = "shadow_daggers"
    const val ID_WOODSMAN_AXE = "woodsman_axe"
    const val ID_BATTLE_AXE = "battle_axe"
    const val ID_WAR_HAMMER = "war_hammer"
    const val ID_IRON_MACE = "iron_mace"
    const val ID_IRON_SPEAR = "iron_spear"
    const val ID_HALBERD = "halberd"
    const val ID_BANDIT_CLEAVER = "bandit_cleaver"
    const val ID_RUNED_BLADE = "runed_blade"

    // Weapons — Ranged & Magic
    const val ID_HUNTING_BOW = "hunting_bow"
    const val ID_LONGBOW = "longbow"
    const val ID_CROSSBOW = "crossbow"
    const val ID_WOOD_ARROWS = "wood_arrows"
    const val ID_FIRE_ARROWS = "fire_arrows"
    const val ID_FIRE_STAFF = "fire_staff"
    const val ID_ICE_STAFF = "ice_staff"
    const val ID_HEALING_STAFF = "healing_staff"

    // Armor, Shields, Helmets, Boots & Accessories
    const val ID_CLOTH_TUNIC = "cloth_tunic"
    const val ID_LEATHER_ARMOR = "leather_armor"
    const val ID_IRON_ARMOR = "iron_armor"
    const val ID_STEEL_CHAINMAIL = "steel_chainmail"
    const val ID_HEAVY_KNIGHT_ARMOR = "heavy_knight_armor"
    const val ID_IRON_HELM = "iron_helm"
    const val ID_IRON_SHIELD = "iron_shield"
    const val ID_STEEL_SHIELD = "steel_shield"
    const val ID_RANGER_BOOTS = "ranger_boots"
    const val ID_IRON_GLOVES = "iron_gloves"
    const val ID_OAK_CHARM = "oak_charm"
    const val ID_WOLF_FANG_RING = "wolf_fang_ring"
    const val ID_SUNSTONE_AMULET = "sunstone_amulet"
    const val ID_TRAVELER_CAPE = "traveler_cape"
    const val ID_GUARDIAN_HEARTSTONE = "guardian_heartstone"

    // Consumables & Food
    const val ID_HEALING_POTION = "healing_potion"
    const val ID_GREATER_ELIXIR = "greater_elixir"
    const val ID_MANA_TONIC = "mana_tonic"
    const val ID_HERBAL_BREAD = "herbal_bread"
    const val ID_ROASTED_VENISON = "roasted_venison"
    const val ID_GRILLED_TROUT = "grilled_trout"
    const val ID_HEARTY_STEW = "hearty_stew"

    // Materials, Tools, Fish & Quest Relics
    const val ID_WOOD_LOG = "wood_log"
    const val ID_STONE_CHUNK = "stone_chunk"
    const val ID_COPPER_ORE = "copper_ore"
    const val ID_IRON_ORE = "iron_ore"
    const val ID_GOLD_ORE = "gold_ore"
    const val ID_RARE_CRYSTAL = "rare_crystal"
    const val ID_HEALING_HERB = "healing_herb"
    const val ID_SWAMP_MUSHROOM = "swamp_mushroom"
    const val ID_LEATHER_HIDE = "leather_hide"
    const val ID_SLIME_GEL = "slime_gel"
    const val ID_WOLF_PELT = "wolf_pelt"
    const val ID_ANCIENT_RELIC = "ancient_relic"
    const val ID_FISHING_ROD = "fishing_rod"
    const val ID_RAW_TROUT = "raw_trout"
    const val ID_GOLDEN_KOI = "golden_koi"
    const val ID_CAMPFIRE_KIT = "campfire_kit"

    val OAKHOLLOW_SHOP_STOCK = listOf(
        ID_HEALING_POTION,
        ID_HERBAL_BREAD,
        ID_HUNTING_BOW,
        ID_WOOD_ARROWS,
        ID_LEATHER_ARMOR,
        ID_RANGER_BOOTS
    )

    val BLACKSMITH_SHOP_STOCK = listOf(
        ID_IRON_SWORD,
        ID_STEEL_SWORD,
        ID_BATTLE_AXE,
        ID_IRON_SHIELD,
        ID_IRON_HELM,
        ID_IRON_ARMOR
    )

    val OUTPOST_SHOP_STOCK = listOf(
        ID_GREATER_ELIXIR,
        ID_MANA_TONIC,
        ID_LONGBOW,
        ID_FIRE_STAFF,
        ID_STEEL_CHAINMAIL,
        ID_SUNSTONE_AMULET
    )

    val PORT_FISHING_STOCK = listOf(
        ID_FISHING_ROD,
        ID_CAMPFIRE_KIT,
        ID_GRILLED_TROUT,
        ID_TRAVELER_CAPE,
        ID_ICE_STAFF,
        ID_CROSSBOW
    )

    private val registry: Map<String, ItemDef> = listOf(
        // Weapons
        ItemDef(ID_WOOD_STICK, "Oak Staff", ItemType.WEAPON, "Light ash quarterstaff. +2 ATK.", 10, SpriteAtlas.ICON_WOOD_STICK, false, ItemRarity.COMMON, EquipSlot.WEAPON, WeaponStyle.SWORD, 2),
        ItemDef(ID_WOOD_SWORD, "Training Sword", ItemType.WEAPON, "Carved hardwood blade. +3 ATK.", 16, SpriteAtlas.ICON_WOOD_STICK, false, ItemRarity.COMMON, EquipSlot.WEAPON, WeaponStyle.SWORD, 3),
        ItemDef(ID_IRON_SWORD, "Iron Sword", ItemType.WEAPON, "Forged Oakhollow steel. +5 ATK.", 45, SpriteAtlas.ICON_IRON_SWORD, false, ItemRarity.COMMON, EquipSlot.WEAPON, WeaponStyle.SWORD, 5),
        ItemDef(ID_STEEL_SWORD, "Steel Sword", ItemType.WEAPON, "Tempered knight blade. +8 ATK.", 105, SpriteAtlas.ICON_IRON_SWORD, false, ItemRarity.UNCOMMON, EquipSlot.WEAPON, WeaponStyle.SWORD, 8),
        ItemDef(ID_LONG_SWORD, "Silver Longsword", ItemType.WEAPON, "Extended reach duel blade. +10 ATK.", 145, SpriteAtlas.ICON_IRON_SWORD, false, ItemRarity.RARE, EquipSlot.WEAPON, WeaponStyle.SWORD, 10, attackRange = 30f),
        ItemDef(ID_GREAT_SWORD, "Titan Greatsword", ItemType.WEAPON, "Massive sweeping two-hander. +14 ATK.", 220, SpriteAtlas.ICON_CLEAVER, false, ItemRarity.EPIC, EquipSlot.WEAPON, WeaponStyle.HAMMER, 14, attackRange = 33f),
        ItemDef(ID_SHADOW_DAGGERS, "Shadow Daggers", ItemType.WEAPON, "Twin assassin blades. +7 ATK, +12 SPD.", 90, SpriteAtlas.ICON_DAGGER, false, ItemRarity.UNCOMMON, EquipSlot.WEAPON, WeaponStyle.DAGGER, 7, speedBonus = 12f),
        ItemDef(ID_WOODSMAN_AXE, "Woodsman Axe", ItemType.WEAPON, "Felling & combat axe. +6 ATK.", 55, SpriteAtlas.ICON_BATTLE_AXE, false, ItemRarity.COMMON, EquipSlot.WEAPON, WeaponStyle.AXE, 6),
        ItemDef(ID_BATTLE_AXE, "Dwarven Battle Axe", ItemType.WEAPON, "Cleaves shields cleanly. +11 ATK.", 150, SpriteAtlas.ICON_BATTLE_AXE, false, ItemRarity.RARE, EquipSlot.WEAPON, WeaponStyle.AXE, 11, attackRange = 29f),
        ItemDef(ID_WAR_HAMMER, "Crag War Hammer", ItemType.WEAPON, "Crushes stone armor. +12 ATK.", 170, SpriteAtlas.ICON_WAR_HAMMER, false, ItemRarity.RARE, EquipSlot.WEAPON, WeaponStyle.HAMMER, 12),
        ItemDef(ID_IRON_MACE, "Spiked Mace", ItemType.WEAPON, "Heavy iron flanged mace. +7 ATK.", 78, SpriteAtlas.ICON_WAR_HAMMER, false, ItemRarity.UNCOMMON, EquipSlot.WEAPON, WeaponStyle.HAMMER, 7),
        ItemDef(ID_IRON_SPEAR, "Guard Spear", ItemType.WEAPON, "Long piercing thrust. +8 ATK.", 95, SpriteAtlas.ICON_SPEAR, false, ItemRarity.UNCOMMON, EquipSlot.WEAPON, WeaponStyle.SPEAR, 8, attackRange = 36f),
        ItemDef(ID_HALBERD, "Royal Halberd", ItemType.WEAPON, "Polearm of Eldoria Knights. +13 ATK.", 195, SpriteAtlas.ICON_SPEAR, false, ItemRarity.EPIC, EquipSlot.WEAPON, WeaponStyle.SPEAR, 13, attackRange = 38f),
        ItemDef(ID_BANDIT_CLEAVER, "Bandit Cleaver", ItemType.WEAPON, "Jagged Ironjaw blade. +9 ATK.", 95, SpriteAtlas.ICON_CLEAVER, false, ItemRarity.UNCOMMON, EquipSlot.WEAPON, WeaponStyle.AXE, 9),
        ItemDef(ID_RUNED_BLADE, "Runed Elven Blade", ItemType.WEAPON, "Legendary crystal edge. +16 ATK.", 280, SpriteAtlas.ICON_RUNED_BLADE, false, ItemRarity.LEGENDARY, EquipSlot.WEAPON, WeaponStyle.SWORD, 16, speedBonus = 8f, attackRange = 32f),

        // Ranged & Magic
        ItemDef(ID_HUNTING_BOW, "Hunting Bow", ItemType.WEAPON, "Fires wooden arrows from afar. +6 ATK.", 65, SpriteAtlas.ICON_BOW, false, ItemRarity.COMMON, EquipSlot.WEAPON, WeaponStyle.BOW, 6, attackRange = 135f, ammoId = ID_WOOD_ARROWS),
        ItemDef(ID_LONGBOW, "Sylvan Longbow", ItemType.WEAPON, "High-velocity elven bow. +10 ATK.", 140, SpriteAtlas.ICON_BOW, false, ItemRarity.RARE, EquipSlot.WEAPON, WeaponStyle.BOW, 10, attackRange = 165f, ammoId = ID_WOOD_ARROWS),
        ItemDef(ID_CROSSBOW, "Heavy Crossbow", ItemType.WEAPON, "Armor-piercing bolts. +12 ATK.", 185, SpriteAtlas.ICON_BOW, false, ItemRarity.EPIC, EquipSlot.WEAPON, WeaponStyle.BOW, 12, attackRange = 155f, ammoId = ID_WOOD_ARROWS),
        ItemDef(ID_WOOD_ARROWS, "Wooden Arrows", ItemType.AMMO, "Quiver arrows for bows & crossbows.", 3, SpriteAtlas.ICON_ARROWS, true, ItemRarity.COMMON),
        ItemDef(ID_FIRE_ARROWS, "Flame Arrows", ItemType.AMMO, "Ember-tipped arrows. +4 bonus fire DMG.", 8, SpriteAtlas.ICON_ARROWS, true, ItemRarity.UNCOMMON, attackBonus = 4),
        ItemDef(ID_FIRE_STAFF, "Ember Fire Staff", ItemType.WEAPON, "Launches blazing fireballs (6 Mana). +11 ATK.", 160, SpriteAtlas.ICON_FIRE_STAFF, false, ItemRarity.RARE, EquipSlot.WEAPON, WeaponStyle.MAGIC_FIRE, 11, attackRange = 150f, manaCost = 6),
        ItemDef(ID_ICE_STAFF, "Frostpeak Staff", ItemType.WEAPON, "Fires chilling ice bolts (5 Mana). +10 ATK.", 155, SpriteAtlas.ICON_ICE_STAFF, false, ItemRarity.RARE, EquipSlot.WEAPON, WeaponStyle.MAGIC_ICE, 10, attackRange = 150f, manaCost = 5),
        ItemDef(ID_HEALING_STAFF, "Sanctuary Staff", ItemType.WEAPON, "Channel light to mend +22 HP & strike. +7 ATK.", 135, SpriteAtlas.ICON_RELIC, false, ItemRarity.RARE, EquipSlot.WEAPON, WeaponStyle.MAGIC_HEAL, 7, healAmount = 22, manaCost = 8),

        // Armor & Gear
        ItemDef(ID_CLOTH_TUNIC, "Traveler's Tunic", ItemType.ARMOR, "Light woven tunic. +2 DEF.", 18, SpriteAtlas.ICON_LEATHER_ARMOR, false, ItemRarity.COMMON, EquipSlot.ARMOR, defenseBonus = 2),
        ItemDef(ID_LEATHER_ARMOR, "Leather Armor", ItemType.ARMOR, "Tanned hide vest. +4 DEF.", 42, SpriteAtlas.ICON_LEATHER_ARMOR, false, ItemRarity.COMMON, EquipSlot.ARMOR, defenseBonus = 4),
        ItemDef(ID_IRON_ARMOR, "Iron Breastplate", ItemType.ARMOR, "Solid plate cuirass. +6 DEF.", 88, SpriteAtlas.ICON_CHAINMAIL, false, ItemRarity.UNCOMMON, EquipSlot.ARMOR, defenseBonus = 6),
        ItemDef(ID_STEEL_CHAINMAIL, "Steel Chainmail", ItemType.ARMOR, "Riveted steel links. +8 DEF.", 130, SpriteAtlas.ICON_CHAINMAIL, false, ItemRarity.RARE, EquipSlot.ARMOR, defenseBonus = 8),
        ItemDef(ID_HEAVY_KNIGHT_ARMOR, "Royal Knight Plate", ItemType.ARMOR, "Legendary Eldorian plate. +12 DEF.", 240, SpriteAtlas.ICON_CHAINMAIL, false, ItemRarity.LEGENDARY, EquipSlot.ARMOR, defenseBonus = 12),
        ItemDef(ID_IRON_HELM, "Iron Helm", ItemType.HELMET, "Forged guard helm. +3 DEF.", 50, SpriteAtlas.ICON_IRON_HELM, false, ItemRarity.UNCOMMON, EquipSlot.HELMET, defenseBonus = 3),
        ItemDef(ID_IRON_SHIELD, "Oak & Iron Shield", ItemType.SHIELD, "Sturdy off-hand shield. +4 DEF.", 58, SpriteAtlas.ICON_SHIELD, false, ItemRarity.COMMON, EquipSlot.SHIELD, defenseBonus = 4),
        ItemDef(ID_STEEL_SHIELD, "Aegis Tower Shield", ItemType.SHIELD, "Heavy knight shield. +7 DEF.", 140, SpriteAtlas.ICON_SHIELD, false, ItemRarity.RARE, EquipSlot.SHIELD, defenseBonus = 7),
        ItemDef(ID_RANGER_BOOTS, "Ranger Boots", ItemType.BOOTS, "Nimble trail boots. +2 DEF, +10 Speed.", 52, SpriteAtlas.ICON_BOOTS, false, ItemRarity.UNCOMMON, EquipSlot.BOOTS, defenseBonus = 2, speedBonus = 10f),
        ItemDef(ID_IRON_GLOVES, "Plate Gauntlets", ItemType.BOOTS, "Armored grip. +2 ATK, +2 DEF.", 64, SpriteAtlas.ICON_BOOTS, false, ItemRarity.UNCOMMON, EquipSlot.BOOTS, attackBonus = 2, defenseBonus = 2),
        ItemDef(ID_OAK_CHARM, "Oakhollow Charm", ItemType.ACCESSORY, "Carved talisman. +2 ATK, +1 DEF.", 48, SpriteAtlas.ICON_CHARM_RING, false, ItemRarity.UNCOMMON, EquipSlot.ACCESSORY, attackBonus = 2, defenseBonus = 1),
        ItemDef(ID_WOLF_FANG_RING, "Wolf Fang Ring", ItemType.ACCESSORY, "Hunter's band. +4 ATK.", 85, SpriteAtlas.ICON_CHARM_RING, false, ItemRarity.RARE, EquipSlot.ACCESSORY, attackBonus = 4),
        ItemDef(ID_SUNSTONE_AMULET, "Sunstone Amulet", ItemType.ACCESSORY, "Radiant pendant. +4 DEF.", 95, SpriteAtlas.ICON_AMULET, false, ItemRarity.RARE, EquipSlot.ACCESSORY, defenseBonus = 4),
        ItemDef(ID_TRAVELER_CAPE, "Stormcloak Cape", ItemType.ACCESSORY, "Wind-woven cape. +2 DEF, +8 Speed.", 75, SpriteAtlas.ICON_WOLF_PELT, false, ItemRarity.UNCOMMON, EquipSlot.ACCESSORY, defenseBonus = 2, speedBonus = 8f),
        ItemDef(ID_GUARDIAN_HEARTSTONE, "Sylvan Heartstone", ItemType.ACCESSORY, "Boss Trophy relic! +5 ATK, +5 DEF.", 260, SpriteAtlas.ICON_RELIC, false, ItemRarity.LEGENDARY, EquipSlot.ACCESSORY, attackBonus = 5, defenseBonus = 5),

        // Consumables & Food
        ItemDef(ID_HEALING_POTION, "Healing Potion", ItemType.POTION, "Restores 40 HP immediately.", 18, SpriteAtlas.ICON_POTION, true, ItemRarity.COMMON, healAmount = 40),
        ItemDef(ID_GREATER_ELIXIR, "Greater Elixir", ItemType.POTION, "Restores 85 HP & +25 Mana.", 44, SpriteAtlas.ICON_ELIXIR, true, ItemRarity.UNCOMMON, healAmount = 85, manaRestore = 25),
        ItemDef(ID_MANA_TONIC, "Arcane Mana Tonic", ItemType.POTION, "Restores 45 Mana for spells.", 26, SpriteAtlas.ICON_ELIXIR, true, ItemRarity.COMMON, manaRestore = 45),
        ItemDef(ID_HERBAL_BREAD, "Herbal Bread", ItemType.FOOD, "Fresh village loaf. Restores 22 HP.", 10, SpriteAtlas.ICON_BREAD, true, ItemRarity.COMMON, healAmount = 22),
        ItemDef(ID_ROASTED_VENISON, "Roasted Venison", ItemType.FOOD, "Hunter ration. Restores 42 HP.", 24, SpriteAtlas.ICON_VENISON, true, ItemRarity.UNCOMMON, healAmount = 42),
        ItemDef(ID_GRILLED_TROUT, "Grilled Trout", ItemType.FOOD, "Savory river fish. Restores 34 HP & +12 Mana.", 20, SpriteAtlas.ICON_FISH, true, ItemRarity.COMMON, healAmount = 34, manaRestore = 12),
        ItemDef(ID_HEARTY_STEW, "Eldorian Stew", ItemType.FOOD, "Rich tavern stew. Restores 70 HP & +20 Mana.", 38, SpriteAtlas.ICON_VENISON, true, ItemRarity.RARE, healAmount = 70, manaRestore = 20),

        // Gathering Materials, Tools & Fish
        ItemDef(ID_WOOD_LOG, "Oak Timber", ItemType.MATERIAL, "Cut wood for bows, arrows, and campfires.", 6, SpriteAtlas.ICON_WOOD_LOG, true),
        ItemDef(ID_STONE_CHUNK, "Granite Stone", ItemType.MATERIAL, "Quarried rock for crafting and hammers.", 6, SpriteAtlas.ICON_ORE, true),
        ItemDef(ID_COPPER_ORE, "Copper Ore", ItemType.MATERIAL, "Smelted into bronze tools and fittings.", 10, SpriteAtlas.ICON_ORE, true),
        ItemDef(ID_IRON_ORE, "Iron Ore", ItemType.MATERIAL, "Refined at forges into iron/steel weapons.", 15, SpriteAtlas.ICON_ORE, true, ItemRarity.UNCOMMON),
        ItemDef(ID_GOLD_ORE, "Gold Ore", ItemType.MATERIAL, "Precious highland gold ore.", 35, SpriteAtlas.ICON_ORE, true, ItemRarity.RARE),
        ItemDef(ID_RARE_CRYSTAL, "Arcane Crystal", ItemType.MATERIAL, "Cavern crystal powering staves & runes.", 48, SpriteAtlas.ICON_RELIC, true, ItemRarity.RARE),
        ItemDef(ID_HEALING_HERB, "Silverleaf Herb", ItemType.MATERIAL, "Used in Alchemy & Cooking.", 8, SpriteAtlas.ICON_HERB, true),
        ItemDef(ID_SWAMP_MUSHROOM, "Glowcap Mushroom", ItemType.MATERIAL, "Rare marsh fungus for Mana Tonics.", 12, SpriteAtlas.ICON_MUSHROOM, true, ItemRarity.UNCOMMON),
        ItemDef(ID_LEATHER_HIDE, "Cured Leather", ItemType.MATERIAL, "Used to stitch armor and boots.", 14, SpriteAtlas.ICON_WOLF_PELT, true),
        ItemDef(ID_SLIME_GEL, "Slime Gel", ItemType.MISC, "Alchemical resin dropped by slimes.", 8, SpriteAtlas.ICON_SLIME_GEL, true),
        ItemDef(ID_WOLF_PELT, "Timber Wolf Pelt", ItemType.MATERIAL, "Thick pelt for leathercraft or trade.", 16, SpriteAtlas.ICON_WOLF_PELT, true),
        ItemDef(ID_ANCIENT_RELIC, "Ancient Relic Shard", ItemType.QUEST, "Fragment of lost Eldoria magic.", 36, SpriteAtlas.ICON_RELIC, true, ItemRarity.RARE),
        ItemDef(ID_FISHING_ROD, "Angler's Rod", ItemType.TOOL, "Carry to cast lines at glowing river/lake spots.", 24, SpriteAtlas.ICON_FISHING_ROD, false, ItemRarity.COMMON),
        ItemDef(ID_RAW_TROUT, "Silverstream Trout", ItemType.MATERIAL, "Fresh catch. Cook at campfires or sell.", 12, SpriteAtlas.ICON_FISH, true),
        ItemDef(ID_GOLDEN_KOI, "Golden River Koi", ItemType.FOOD, "Rare shimmering fish! +55 HP or high gold.", 45, SpriteAtlas.ICON_FISH, true, ItemRarity.RARE, healAmount = 55),
        ItemDef(ID_CAMPFIRE_KIT, "Campfire Kit", ItemType.TOOL, "Rest & heal +35 HP anywhere in the wild.", 18, SpriteAtlas.ICON_WOOD_LOG, true, ItemRarity.COMMON, healAmount = 35)
    ).associateBy { it.id }

    fun get(id: String): ItemDef? = registry[id]
}
