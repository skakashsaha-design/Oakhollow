package com.oakhollow.rpg.systems

import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.entities.Player

data class InventorySlot(
    val itemId: String,
    var quantity: Int
)

/**
 * Manages a bounded 16-slot inventory and 4 equipment slots (Weapon, Armor, Helmet, Accessory).
 */
class InventoryManager {
    val slots = ArrayList<InventorySlot>(GameConfig.MAX_INVENTORY_SLOTS)

    var equippedWeaponId: String? = null
    var equippedArmorId: String? = null
    var equippedHelmetId: String? = null
    var equippedAccessoryId: String? = null

    fun resetStarterLoadout(player: Player) {
        slots.clear()
        equippedWeaponId = null
        equippedArmorId = null
        equippedHelmetId = null
        equippedAccessoryId = null

        addItem(ItemManager.ID_IRON_SWORD, 1)
        addItem(ItemManager.ID_HEALING_POTION, 2)
        addItem(ItemManager.ID_HERBAL_BREAD, 1)

        // Equip starter Iron Sword so Milestone 1 combat feels crisp right away
        equipFromInventory(0, player)
        recalculateBonuses(player)
    }

    fun addItem(itemId: String, qty: Int): Boolean {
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

        if (slots.size >= GameConfig.MAX_INVENTORY_SLOTS) {
            return false
        }
        if (def.stackable) {
            slots.add(InventorySlot(itemId, qty))
        } else {
            var remaining = qty
            while (remaining > 0 && slots.size < GameConfig.MAX_INVENTORY_SLOTS) {
                slots.add(InventorySlot(itemId, 1))
                remaining--
            }
        }
        return true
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
            addItem(previouslyEquipped, 1)
        }
        recalculateBonuses(player)
        return "Equipped ${def.name}."
    }

    fun unequipSlot(targetSlot: EquipSlot, player: Player): String {
        val equippedId = getEquippedId(targetSlot) ?: return "Nothing equipped."
        if (slots.size >= GameConfig.MAX_INVENTORY_SLOTS) {
            return "Inventory is full."
        }
        setEquippedId(targetSlot, null)
        addItem(equippedId, 1)
        recalculateBonuses(player)
        val name = ItemManager.get(equippedId)?.name ?: equippedId
        return "Unequipped $name."
    }

    fun dropSlot(index: Int): String {
        if (index !in slots.indices) return ""
        val removed = slots.removeAt(index)
        val name = ItemManager.get(removed.itemId)?.name ?: removed.itemId
        return "Dropped $name."
    }

    fun useFirstPotion(player: Player): String {
        for (i in slots.indices) {
            if (slots[i].itemId == ItemManager.ID_HEALING_POTION) {
                return useOrEquipSlot(i, player)
            }
        }
        for (i in slots.indices) {
            if (slots[i].itemId == ItemManager.ID_HERBAL_BREAD) {
                return useOrEquipSlot(i, player)
            }
        }
        return "No healing items left."
    }

    fun countItem(itemId: String): Int {
        var total = 0
        for (slot in slots) {
            if (slot.itemId == itemId) total += slot.quantity
        }
        return total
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
}
