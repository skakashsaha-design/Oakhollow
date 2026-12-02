package com.oakhollow.rpg.systems

import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.entities.Player
import org.json.JSONArray
import org.json.JSONObject

data class InventorySlot(
    val itemId: String,
    var quantity: Int
)

/**
 * Manages the player's bounded 16-slot (4x4) inventory grid, 4 equipment slots
 * (Weapon, Armor, Helmet, Accessory), Shop Buy/Sell, and JSON save integration.
 */
class InventoryManager {

    val maxSlots: Int = GameConfig.MAX_INVENTORY_SLOTS
    val slots = ArrayList<InventorySlot>(maxSlots)

    var equippedWeaponId: String? = null
    var equippedArmorId: String? = null
    var equippedHelmetId: String? = null
    var equippedAccessoryId: String? = null

    var onInventoryChanged: (() -> Unit)? = null

    fun resetStarterLoadout(player: Player) {
        slots.clear()
        equippedWeaponId = null
        equippedArmorId = null
        equippedHelmetId = null
        equippedAccessoryId = null

        addItem(ItemManager.ID_IRON_SWORD, 1)
        addItem(ItemManager.ID_HEALING_POTION, 2)
        addItem(ItemManager.ID_HERBAL_BREAD, 2)

        equipFromInventory(0, player)
        recalculateBonuses(player)
        onInventoryChanged?.invoke()
    }

    fun getSlot(index: Int): InventorySlot? {
        return if (index in slots.indices) slots[index] else null
    }

    fun getItemDefAt(index: Int): ItemDef? {
        val slot = getSlot(index) ?: return null
        return ItemManager.get(slot.itemId)
    }

    fun addItem(itemId: String, qty: Int): Boolean {
        val def = ItemManager.get(itemId) ?: return false
        if (qty <= 0) return false

        if (def.stackable) {
            for (slot in slots) {
                if (slot.itemId == itemId) {
                    slot.quantity += qty
                    onInventoryChanged?.invoke()
                    return true
                }
            }
        }

        if (slots.size >= maxSlots) {
            return false
        }
        if (def.stackable) {
            slots.add(InventorySlot(itemId, qty))
        } else {
            var remaining = qty
            while (remaining > 0 && slots.size < maxSlots) {
                slots.add(InventorySlot(itemId, 1))
                remaining--
            }
        }
        onInventoryChanged?.invoke()
        return true
    }

    fun buyItem(itemId: String, player: Player): String {
        val def = ItemManager.get(itemId) ?: return "Item unavailable."
        if (player.gold < def.value) {
            return "Need ${def.value}G (have ${player.gold}G)."
        }
        if (!addItem(itemId, 1)) {
            return "Inventory is full!"
        }
        player.gold -= def.value
        onInventoryChanged?.invoke()
        return "Bought ${def.name} for ${def.value}G."
    }

    fun sellSlot(index: Int, player: Player): String {
        if (index !in slots.indices) return "Select an item to sell."
        val slot = slots[index]
        val def = ItemManager.get(slot.itemId) ?: return ""
        val sellPrice = (def.value / 2).coerceAtLeast(2)
        consumeAt(index, 1)
        player.gold += sellPrice
        onInventoryChanged?.invoke()
        return "Sold ${def.name} (+${sellPrice}G)."
    }

    fun useOrEquipSlot(index: Int, player: Player): String {
        if (index !in slots.indices) return ""
        val slot = slots[index]
        val def = ItemManager.get(slot.itemId) ?: return ""

        return when {
            def.equipSlot != null -> equipFromInventory(index, player)
            def.healAmount > 0 -> {
                if (player.hp >= player.maxHp) {
                    "Health is already full."
                } else {
                    val healed = player.heal(def.healAmount)
                    consumeAt(index, 1)
                    onInventoryChanged?.invoke()
                    "Used ${def.name} (+$healed HP)."
                }
            }
            else -> "${def.name}: ${def.description}"
        }
    }

    fun equipFromInventory(index: Int, player: Player): String {
        if (index !in slots.indices) return ""
        val slot = slots[index]
        val def = ItemManager.get(slot.itemId) ?: return ""
        val targetSlot = def.equipSlot ?: return ""

        val previouslyEquipped = getEquippedId(targetSlot)
        setEquippedId(targetSlot, def.id)
        consumeAt(index, 1)

        if (previouslyEquipped != null) {
            addItemInternal(previouslyEquipped, 1)
        }
        recalculateBonuses(player)
        onInventoryChanged?.invoke()
        return "Equipped ${def.name}."
    }

    fun unequipSlot(targetSlot: EquipSlot, player: Player): String {
        val equippedId = getEquippedId(targetSlot) ?: return "Nothing equipped."
        if (slots.size >= maxSlots) {
            return "Inventory is full."
        }
        setEquippedId(targetSlot, null)
        addItemInternal(equippedId, 1)
        recalculateBonuses(player)
        onInventoryChanged?.invoke()
        val name = ItemManager.get(equippedId)?.name ?: equippedId
        return "Unequipped $name."
    }

    fun dropSlot(index: Int): String {
        if (index !in slots.indices) return ""
        val removed = slots.removeAt(index)
        val name = ItemManager.get(removed.itemId)?.name ?: removed.itemId
        onInventoryChanged?.invoke()
        return "Dropped $name."
    }

    fun useFirstPotion(player: Player): String {
        val priority = arrayOf(
            ItemManager.ID_HEALING_POTION,
            ItemManager.ID_GREATER_ELIXIR,
            ItemManager.ID_ROASTED_VENISON,
            ItemManager.ID_HERBAL_BREAD
        )
        for (itemId in priority) {
            for (i in slots.indices) {
                if (slots[i].itemId == itemId) {
                    return useOrEquipSlot(i, player)
                }
            }
        }
        return "No healing items left."
    }

    fun countHealingItems(): Int {
        var total = 0
        for (slot in slots) {
            val def = ItemManager.get(slot.itemId)
            if (def != null && def.healAmount > 0) total += slot.quantity
        }
        return total
    }

    fun countItem(itemId: String): Int {
        var total = 0
        for (slot in slots) {
            if (slot.itemId == itemId) total += slot.quantity
        }
        return total
    }

    private fun addItemInternal(itemId: String, qty: Int): Boolean {
        val def = ItemManager.get(itemId) ?: return false
        if (qty <= 0) return false
        if (def.stackable) {
            for (slot in slots) {
                if (slot.itemId == itemId) {
                    slot.quantity += qty
                    return true
                }
            }
        }
        if (slots.size >= maxSlots) return false
        if (def.stackable) {
            slots.add(InventorySlot(itemId, qty))
        } else {
            var remaining = qty
            while (remaining > 0 && slots.size < maxSlots) {
                slots.add(InventorySlot(itemId, 1))
                remaining--
            }
        }
        return true
    }

    private fun consumeAt(index: Int, amount: Int) {
        if (index !in slots.indices) return
        val slot = slots[index]
        slot.quantity -= amount
        if (slot.quantity <= 0) {
            slots.removeAt(index)
        }
    }

    fun getEquippedId(slot: EquipSlot): String? = when (slot) {
        EquipSlot.WEAPON -> equippedWeaponId
        EquipSlot.ARMOR -> equippedArmorId
        EquipSlot.HELMET -> equippedHelmetId
        EquipSlot.ACCESSORY -> equippedAccessoryId
    }

    private fun setEquippedId(slot: EquipSlot, itemId: String?) {
        when (slot) {
            EquipSlot.WEAPON -> equippedWeaponId = itemId
            EquipSlot.ARMOR -> equippedArmorId = itemId
            EquipSlot.HELMET -> equippedHelmetId = itemId
            EquipSlot.ACCESSORY -> equippedAccessoryId = itemId
        }
    }

    fun recalculateBonuses(player: Player) {
        var atk = 0
        var def = 0
        val equipped = arrayOf(equippedWeaponId, equippedArmorId, equippedHelmetId, equippedAccessoryId)
        for (id in equipped) {
            if (id != null) {
                val item = ItemManager.get(id)
                if (item != null) {
                    atk += item.attackBonus
                    def += item.defenseBonus
                }
            }
        }
        player.bonusAttack = atk
        player.bonusDefense = def
    }

    fun writeToJson(root: JSONObject) {
        val eqObj = JSONObject().apply {
            put("weapon", equippedWeaponId ?: JSONObject.NULL)
            put("armor", equippedArmorId ?: JSONObject.NULL)
            put("helmet", equippedHelmetId ?: JSONObject.NULL)
            put("accessory", equippedAccessoryId ?: JSONObject.NULL)
        }
        root.put("equipment", eqObj)

        val invArr = JSONArray()
        for (slot in slots) {
            invArr.put(JSONObject().apply {
                put("id", slot.itemId)
                put("qty", slot.quantity)
            })
        }
        root.put("inventory", invArr)
    }

    fun readFromJson(root: JSONObject, player: Player) {
        slots.clear()
        val eqObj = root.optJSONObject("equipment")
        equippedWeaponId = eqObj?.optString("weapon")?.takeIf { it.isNotEmpty() && it != "null" }
        equippedArmorId = eqObj?.optString("armor")?.takeIf { it.isNotEmpty() && it != "null" }
        equippedHelmetId = eqObj?.optString("helmet")?.takeIf { it.isNotEmpty() && it != "null" }
        equippedAccessoryId = eqObj?.optString("accessory")?.takeIf { it.isNotEmpty() && it != "null" }

        val invArr = root.optJSONArray("inventory")
        if (invArr != null) {
            for (i in 0 until invArr.length()) {
                val obj = invArr.getJSONObject(i)
                addItemInternal(obj.getString("id"), obj.optInt("qty", 1))
            }
        }
        recalculateBonuses(player)
        onInventoryChanged?.invoke()
    }
}
