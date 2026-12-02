package com.oakhollow.rpg.systems

enum class CraftStation(val label: String) {
    FIELD("Survival Craft"),
    BLACKSMITH("Blacksmith Forge"),
    ALCHEMY("Alchemy Table"),
    COOKING("Cooking Hearth")
}

data class CraftIngredient(
    val itemId: String,
    val count: Int
)

data class CraftRecipe(
    val id: String,
    val outputItemId: String,
    val outputQty: Int,
    val station: CraftStation,
    val ingredients: List<CraftIngredient>,
    val minCraftRank: Int = 1
)

/**
 * Station-based & field Crafting engine supporting Blacksmithing, Alchemy, Cooking, and Woodworking.
 */
object CraftingManager {

    val recipes: List<CraftRecipe> = listOf(
        // Survival / Field Woodcraft
        CraftRecipe("craft_arrows", ItemManager.ID_WOOD_ARROWS, 6, CraftStation.FIELD, listOf(CraftIngredient(ItemManager.ID_WOOD_LOG, 1), CraftIngredient(ItemManager.ID_STONE_CHUNK, 1))),
        CraftRecipe("craft_bow", ItemManager.ID_HUNTING_BOW, 1, CraftStation.FIELD, listOf(CraftIngredient(ItemManager.ID_WOOD_LOG, 3), CraftIngredient(ItemManager.ID_WOLF_PELT, 1))),
        CraftRecipe("craft_rod", ItemManager.ID_FISHING_ROD, 1, CraftStation.FIELD, listOf(CraftIngredient(ItemManager.ID_WOOD_LOG, 2), CraftIngredient(ItemManager.ID_COPPER_ORE, 1))),
        CraftRecipe("craft_campfire", ItemManager.ID_CAMPFIRE_KIT, 1, CraftStation.FIELD, listOf(CraftIngredient(ItemManager.ID_WOOD_LOG, 2), CraftIngredient(ItemManager.ID_STONE_CHUNK, 2))),
        CraftRecipe("craft_leather", ItemManager.ID_LEATHER_ARMOR, 1, CraftStation.FIELD, listOf(CraftIngredient(ItemManager.ID_WOLF_PELT, 2), CraftIngredient(ItemManager.ID_LEATHER_HIDE, 1))),

        // Cooking Hearth
        CraftRecipe("cook_trout", ItemManager.ID_GRILLED_TROUT, 1, CraftStation.COOKING, listOf(CraftIngredient(ItemManager.ID_RAW_TROUT, 1), CraftIngredient(ItemManager.ID_HEALING_HERB, 1))),
        CraftRecipe("cook_bread", ItemManager.ID_HERBAL_BREAD, 2, CraftStation.COOKING, listOf(CraftIngredient(ItemManager.ID_HEALING_HERB, 2))),
        CraftRecipe("cook_stew", ItemManager.ID_HEARTY_STEW, 1, CraftStation.COOKING, listOf(CraftIngredient(ItemManager.ID_RAW_TROUT, 1), CraftIngredient(ItemManager.ID_SWAMP_MUSHROOM, 1), CraftIngredient(ItemManager.ID_HEALING_HERB, 1))),

        // Alchemy Table
        CraftRecipe("alch_potion", ItemManager.ID_HEALING_POTION, 1, CraftStation.ALCHEMY, listOf(CraftIngredient(ItemManager.ID_HEALING_HERB, 2), CraftIngredient(ItemManager.ID_SLIME_GEL, 1))),
        CraftRecipe("alch_mana", ItemManager.ID_MANA_TONIC, 1, CraftStation.ALCHEMY, listOf(CraftIngredient(ItemManager.ID_SWAMP_MUSHROOM, 1), CraftIngredient(ItemManager.ID_SLIME_GEL, 1))),
        CraftRecipe("alch_elixir", ItemManager.ID_GREATER_ELIXIR, 1, CraftStation.ALCHEMY, listOf(CraftIngredient(ItemManager.ID_HEALING_HERB, 2), CraftIngredient(ItemManager.ID_RARE_CRYSTAL, 1)), minCraftRank = 2),
        CraftRecipe("alch_fire_staff", ItemManager.ID_FIRE_STAFF, 1, CraftStation.ALCHEMY, listOf(CraftIngredient(ItemManager.ID_WOOD_LOG, 2), CraftIngredient(ItemManager.ID_RARE_CRYSTAL, 2), CraftIngredient(ItemManager.ID_GOLD_ORE, 1)), minCraftRank = 2),

        // Blacksmith Forge
        CraftRecipe("smith_iron_sword", ItemManager.ID_IRON_SWORD, 1, CraftStation.BLACKSMITH, listOf(CraftIngredient(ItemManager.ID_IRON_ORE, 2), CraftIngredient(ItemManager.ID_WOOD_LOG, 1))),
        CraftRecipe("smith_steel_sword", ItemManager.ID_STEEL_SWORD, 1, CraftStation.BLACKSMITH, listOf(CraftIngredient(ItemManager.ID_IRON_ORE, 3), CraftIngredient(ItemManager.ID_GOLD_ORE, 1))),
        CraftRecipe("smith_shield", ItemManager.ID_IRON_SHIELD, 1, CraftStation.BLACKSMITH, listOf(CraftIngredient(ItemManager.ID_IRON_ORE, 2), CraftIngredient(ItemManager.ID_WOOD_LOG, 2))),
        CraftRecipe("smith_warhammer", ItemManager.ID_WAR_HAMMER, 1, CraftStation.BLACKSMITH, listOf(CraftIngredient(ItemManager.ID_IRON_ORE, 3), CraftIngredient(ItemManager.ID_STONE_CHUNK, 3), CraftIngredient(ItemManager.ID_WOOD_LOG, 1)), minCraftRank = 2),
        CraftRecipe("smith_knight_armor", ItemManager.ID_HEAVY_KNIGHT_ARMOR, 1, CraftStation.BLACKSMITH, listOf(CraftIngredient(ItemManager.ID_IRON_ORE, 4), CraftIngredient(ItemManager.ID_GOLD_ORE, 2), CraftIngredient(ItemManager.ID_RARE_CRYSTAL, 1)), minCraftRank = 3)
    )

    fun getRecipesForStation(station: CraftStation): List<CraftRecipe> {
        return recipes.filter { it.station == station }
    }

    fun canCraft(recipe: CraftRecipe, inventory: InventoryManager, skills: SkillManager): Boolean {
        if (skills.getRank(SkillType.CRAFTING) < recipe.minCraftRank) return false
        for (ing in recipe.ingredients) {
            if (inventory.countItem(ing.itemId) < ing.count) return false
        }
        return true
    }

    fun craft(recipe: CraftRecipe, inventory: InventoryManager, skills: SkillManager): String {
        if (skills.getRank(SkillType.CRAFTING) < recipe.minCraftRank) {
            return "Requires Crafting Rank ${recipe.minCraftRank}."
        }
        for (ing in recipe.ingredients) {
            if (inventory.countItem(ing.itemId) < ing.count) {
                val name = ItemManager.get(ing.itemId)?.name ?: ing.itemId
                return "Missing $name (need ${ing.count})."
            }
        }
        for (ing in recipe.ingredients) {
            if (!inventory.consumeItemById(ing.itemId, ing.count)) {
                return "Insufficient materials."
            }
        }
        val outDef = ItemManager.get(recipe.outputItemId)
        if (!inventory.addItem(recipe.outputItemId, recipe.outputQty)) {
            return "Inventory is full!"
        }
        val ranked = skills.gainSkillXp(SkillType.CRAFTING, 18)
        val extra = if (ranked) " (Crafting Up!)" else ""
        return "Crafted ${recipe.outputQty}x ${outDef?.name ?: recipe.outputItemId}$extra"
    }
}
