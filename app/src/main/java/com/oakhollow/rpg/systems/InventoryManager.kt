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
 * Manages the player's bounded 24-slot inventory grid, 6 equipment slots
 * (Weapon, Shield, Armor, Helmet, Boots, Accessory), Shop Buy/Sell, Crafting consumption,
 * and JSON save integration.
 */
class InventoryManager {

    val maxSlots: Int = GameConfig.MAX_INVENTORY_SLOTS
    val slots = ArrayList<InventorySlot>(maxSlots)

    var equippedWeaponId: String? = null
    var equippedShieldId: String? = null
    var equippedArmorId: String? = null
    var equippedHelmetId: String? = null
    var equippedBootsId: String? = null
    var equippedAccessoryId: String? = null

    var onInventoryChanged: (() -> Unit)? = null

    fun resetStarterLoadout(player: Player) {
        slots.clear()
        equippedWeaponId = null
        equippedShieldId = null
        equippedArmorId = null
        equippedHelmetId = null
        equippedBootsId = null
        equippedAccessoryId = null

        addItem(ItemManager.ID_IRON_SWORD, 1)
        addItem(ItemManager.ID_HUNTING_BOW, 1)
        addItem(ItemManager.ID_WOOD_ARROWS, 12)
        addItem(ItemManager.ID_HEALING_POTION, 3)
        addItem(ItemManager.ID_HERBAL_BREAD, 2)
        addItem(ItemManager.ID_FISHING_ROD, 1)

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

    fun consumeItemById(itemId: String, qty: Int): Boolean {
        if (qty <= 0) return true
        if (countItem(itemId) < qty) return false
        var remaining = qty
        var i = 0
        while (i < slots.size && remaining > 0) {
            val s = slots[i]
            if (s.itemId == itemId) {
                val take = minOf(s.quantity, remaining)
                s.quantity -= take
                remaining -= take
                if (s.quantity <= 0) {
                    slots.removeAt(i)
                    continue
                }
            }
            i++
        }
        onInventoryChanged?.invoke()
        return true
    }

    fun buyItem(itemId: String, player: Player): String {
        val def = ItemManager.get(itemId) ?: return "Item unavailable."
        if (player.gold < def.value) {
            return "Need ${def.value}G (have ${player.gold}G)."
        }
        val addQty = if (def.type == ItemType.AMMO) 6 else 1
        if (!addItem(itemId, addQty)) {
            return "Inventory is full!"
        }
        player.gold -= def.value
        onInventoryChanged?.invoke()
        val qtyTxt = if (addQty > 1) "${addQty}x " else ""
        return "Bought $qtyTxt${def.name} for ${def.value}G."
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

        if (def.equipSlot != null) {
            return equipFromInventory(index, player)
        }

        if (def.healAmount > 0 || def.manaRestore > 0) {
            val needsHp = def.healAmount > 0 && player.hp < player.maxHp
            val needsMana = def.manaRestore > 0 && player.mana < player.maxMana
            val isCampfire = def.id == ItemManager.ID_CAMPFIRE_KIT && player.stamina < player.maxStamina
            if (!needsHp && !needsMana && !isCampfire) {
                return if (def.manaRestore > 0 && def.healAmount == 0) {
                    "Mana is already full."
                } else {
                    "Health & Mana are already full."
                }
            }
            val healed = if (def.healAmount > 0) player.heal(def.healAmount) else 0
            val manaGained = if (def.manaRestore > 0) player.restoreMana(def.manaRestore) else 0
            if (def.id == ItemManager.ID_CAMPFIRE_KIT) {
                player.stamina = player.maxStamina
            }
            consumeAt(index, 1)
            onInventoryChanged?.invoke()
            val parts = ArrayList<String>(2)
            if (healed > 0) parts.add("+$healed HP")
            if (manaGained > 0) parts.add("+$manaGained Mana")
            val detail = if (parts.isEmpty()) "Restored" else parts.joinToString(", ")
            return "Used ${def.name} ($detail)."
        }

        return "${def.name}: ${def.description}"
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
            ItemManager.ID_HEARTY_STEW,
            ItemManager.ID_GOLDEN_KOI,
            ItemManager.ID_ROASTED_VENISON,
            ItemManager.ID_GRILLED_TROUT,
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

    fun hasItem(itemId: String): Boolean = countItem(itemId) > 0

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
        EquipSlot.SHIELD -> equippedShieldId
        EquipSlot.ARMOR -> equippedArmorId
        EquipSlot.HELMET -> equippedHelmetId
        EquipSlot.BOOTS -> equippedBootsId
        EquipSlot.ACCESSORY -> equippedAccessoryId
    }

    private fun setEquippedId(slot: EquipSlot, itemId: String?) {
        when (slot) {
            EquipSlot.WEAPON -> equippedWeaponId = itemId
            EquipSlot.SHIELD -> equippedShieldId = itemId
            EquipSlot.ARMOR -> equippedArmorId = itemId
            EquipSlot.HELMET -> equippedHelmetId = itemId
            EquipSlot.BOOTS -> equippedBootsId = itemId
            EquipSlot.ACCESSORY -> equippedAccessoryId = itemId
        }
    }

    fun recalculateBonuses(player: Player) {
        var atk = 0
        var def = 0
        var spd = 0f
        val equipped = arrayOf(
            equippedWeaponId,
            equippedShieldId,
            equippedArmorId,
            equippedHelmetId,
            equippedBootsId,
            equippedAccessoryId
        )
        for (id in equipped) {
            if (id != null) {
                val item = ItemManager.get(id)
                if (item != null) {
                    atk += item.attackBonus
                    def += item.defenseBonus
                    spd += item.speedBonus
                }
            }
        }
        player.bonusAttack = atk
        player.bonusDefense = def
        player.bonusSpeed = spd
    }

    fun writeToJson(root: JSONObject) {
        val eqObj = JSONObject().apply {
            put("weapon", equippedWeaponId ?: JSONObject.NULL)
            put("shield", equippedShieldId ?: JSONObject.NULL)
            put("armor", equippedArmorId ?: JSONObject.NULL)
            put("helmet", equippedHelmetId ?: JSONObject.NULL)
            put("boots", equippedBootsId ?: JSONObject.NULL)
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
        equippedShieldId = eqObj?.optString("shield")?.takeIf { it.isNotEmpty() && it != "null" }
        equippedArmorId = eqObj?.optString("armor")?.takeIf { it.isNotEmpty() && it != "null" }
        equippedHelmetId = eqObj?.optString("helmet")?.takeIf { it.isNotEmpty() && it != "null" }
        equippedBootsId = eqObj?.optString("boots")?.takeIf { it.isNotEmpty() && it != "null" }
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
