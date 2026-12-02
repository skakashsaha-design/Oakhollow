package com.oakhollow.rpg.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.TextView
import com.oakhollow.rpg.R
import com.oakhollow.rpg.core.GameConfig
import com.oakhollow.rpg.core.GameManager
import com.oakhollow.rpg.graphics.SpriteAtlas
import com.oakhollow.rpg.systems.EquipSlot
import com.oakhollow.rpg.systems.ItemManager

/**
 * Binds [R.layout.layout_inventory_grid] to InventoryManager (24-slot bag + 6 gear slots).
 * Pre-allocates all cell views once at startup to eliminate GC allocations on 1 GB RAM devices.
 */
class InventoryOverlayController(
    context: Context,
    private val rootView: View,
    private val gameManager: GameManager
) {

    private val gridContainer: GridLayout = rootView.findViewById(R.id.inventory_grid_container)
    private val statsText: TextView = rootView.findViewById(R.id.txt_inventory_stats)
    private val equippedWeaponText: TextView = rootView.findViewById(R.id.txt_equipped_weapon)
    private val equippedShieldText: TextView = rootView.findViewById(R.id.txt_equipped_shield)
    private val equippedArmorText: TextView = rootView.findViewById(R.id.txt_equipped_armor)
    private val equippedHelmetText: TextView = rootView.findViewById(R.id.txt_equipped_helmet)
    private val equippedBootsText: TextView = rootView.findViewById(R.id.txt_equipped_boots)
    private val equippedAccessoryText: TextView = rootView.findViewById(R.id.txt_equipped_accessory)
    private val selectedNameText: TextView = rootView.findViewById(R.id.txt_selected_item_name)
    private val selectedDescText: TextView = rootView.findViewById(R.id.txt_selected_item_desc)
    private val selectedValueText: TextView = rootView.findViewById(R.id.txt_selected_item_value)

    private val btnUnequipWeapon: Button = rootView.findViewById(R.id.btn_unequip_weapon)
    private val btnUnequipShield: Button = rootView.findViewById(R.id.btn_unequip_shield)
    private val btnUnequipArmor: Button = rootView.findViewById(R.id.btn_unequip_armor)
    private val btnUnequipHelmet: Button = rootView.findViewById(R.id.btn_unequip_helmet)
    private val btnUnequipBoots: Button = rootView.findViewById(R.id.btn_unequip_boots)
    private val btnUnequipAccessory: Button = rootView.findViewById(R.id.btn_unequip_accessory)
    private val btnUse: Button = rootView.findViewById(R.id.btn_inventory_use)
    private val btnDrop: Button = rootView.findViewById(R.id.btn_inventory_drop)
    private val btnClose: Button = rootView.findViewById(R.id.btn_inventory_close)

    private val cellFrames = ArrayList<FrameLayout>(GameConfig.MAX_INVENTORY_SLOTS)
    private val cellIcons = ArrayList<ImageView>(GameConfig.MAX_INVENTORY_SLOTS)
    private val cellCounts = ArrayList<TextView>(GameConfig.MAX_INVENTORY_SLOTS)

    private val iconCache = HashMap<Int, Bitmap>(48)
    private var selectedSlotIndex: Int = 0

    init {
        buildPreAllocatedGrid(context)
        wireActions()
    }

    private fun buildPreAllocatedGrid(context: Context) {
        val density = context.resources.displayMetrics.density
        val cellPx = (38 * density).toInt()
        val marginPx = (2 * density).toInt()
        val iconPx = (24 * density).toInt()

        for (i in 0 until GameConfig.MAX_INVENTORY_SLOTS) {
            val frame = FrameLayout(context).apply {
                val params = GridLayout.LayoutParams().apply {
                    width = cellPx
                    height = cellPx
                    setMargins(marginPx, marginPx, marginPx, marginPx)
                }
                layoutParams = params
                setBackgroundColor(Color.parseColor("#1C242C"))
                setOnClickListener {
                    selectedSlotIndex = i
                    gameManager.playUiClickSfx()
                    refresh()
                }
            }

            val icon = ImageView(context).apply {
                layoutParams = FrameLayout.LayoutParams(iconPx, iconPx, Gravity.CENTER)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }

            val countBadge = TextView(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM or Gravity.END
                ).apply {
                    rightMargin = (2 * density).toInt()
                    bottomMargin = (1 * density).toInt()
                }
                setTextColor(Color.parseColor("#ECE8DC"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            }

            frame.addView(icon)
            frame.addView(countBadge)
            gridContainer.addView(frame)

            cellFrames.add(frame)
            cellIcons.add(icon)
            cellCounts.add(countBadge)
        }
    }

    private fun wireActions() {
        btnClose.setOnClickListener {
            gameManager.playUiClickSfx()
            gameManager.closeInventoryOverlay(saveNow = true)
        }
        btnUse.setOnClickListener {
            gameManager.playUiClickSfx()
            gameManager.useOrEquipInventorySlot(selectedSlotIndex)
            refresh()
        }
        btnDrop.setOnClickListener {
            gameManager.playUiClickSfx()
            gameManager.dropInventorySlot(selectedSlotIndex)
            refresh()
        }
        btnUnequipWeapon.setOnClickListener { gameManager.playUiClickSfx(); gameManager.unequipGearSlot(EquipSlot.WEAPON); refresh() }
        btnUnequipShield.setOnClickListener { gameManager.playUiClickSfx(); gameManager.unequipGearSlot(EquipSlot.SHIELD); refresh() }
        btnUnequipArmor.setOnClickListener { gameManager.playUiClickSfx(); gameManager.unequipGearSlot(EquipSlot.ARMOR); refresh() }
        btnUnequipHelmet.setOnClickListener { gameManager.playUiClickSfx(); gameManager.unequipGearSlot(EquipSlot.HELMET); refresh() }
        btnUnequipBoots.setOnClickListener { gameManager.playUiClickSfx(); gameManager.unequipGearSlot(EquipSlot.BOOTS); refresh() }
        btnUnequipAccessory.setOnClickListener { gameManager.playUiClickSfx(); gameManager.unequipGearSlot(EquipSlot.ACCESSORY); refresh() }
    }

    fun setVisible(visible: Boolean) {
        if (visible) {
            refresh()
            rootView.visibility = View.VISIBLE
        } else {
            rootView.visibility = View.GONE
        }
    }

    fun refresh() {
        val player = gameManager.getPlayer()
        val inventory = gameManager.getInventory()
        val atlas = gameManager.getSpriteAtlas()

        statsText.text =
            "${player.name} Lv.${player.level} | HP ${player.hp}/${player.maxHp} | MP ${player.mana}/${player.maxMana} | ATK ${player.totalAttack} | DEF ${player.totalDefense} | ${player.gold}G"

        equippedWeaponText.text = "Wpn: ${inventory.equippedWeaponId?.let { ItemManager.get(it)?.name } ?: "None"}"
        equippedShieldText.text = "Shield: ${inventory.equippedShieldId?.let { ItemManager.get(it)?.name } ?: "None"}"
        equippedArmorText.text = "Arm: ${inventory.equippedArmorId?.let { ItemManager.get(it)?.name } ?: "None"}"
        equippedHelmetText.text = "Helm: ${inventory.equippedHelmetId?.let { ItemManager.get(it)?.name } ?: "None"}"
        equippedBootsText.text = "Boots: ${inventory.equippedBootsId?.let { ItemManager.get(it)?.name } ?: "None"}"
        equippedAccessoryText.text = "Acc: ${inventory.equippedAccessoryId?.let { ItemManager.get(it)?.name } ?: "None"}"

        for (i in 0 until GameConfig.MAX_INVENTORY_SLOTS) {
            val frame = cellFrames[i]
            val icon = cellIcons[i]
            val count = cellCounts[i]

            frame.setBackgroundColor(
                if (i == selectedSlotIndex) Color.parseColor("#4D4226") else Color.parseColor("#1C242C")
            )

            val slot = inventory.getSlot(i)
            val def = if (slot != null) ItemManager.get(slot.itemId) else null
            if (slot != null && def != null) {
                icon.visibility = View.VISIBLE
                icon.setImageBitmap(getOrSliceIcon(atlas, def.iconSpriteId))
                if (slot.quantity > 1) {
                    count.visibility = View.VISIBLE
                    count.text = "x${slot.quantity}"
                } else {
                    count.visibility = View.GONE
                }
            } else {
                icon.visibility = View.INVISIBLE
                icon.setImageBitmap(null)
                count.visibility = View.GONE
            }
        }

        val selectedDef = inventory.getItemDefAt(selectedSlotIndex)
        if (selectedDef != null) {
            selectedNameText.text = "${selectedDef.name} [${selectedDef.rarity.label}]"
            selectedNameText.setTextColor(selectedDef.rarity.colorInt)
            selectedDescText.text = selectedDef.description
            selectedValueText.text = "Value: ${selectedDef.value}G · ${selectedDef.type.name}"
            btnUse.isEnabled = true
            btnDrop.isEnabled = true
        } else {
            selectedNameText.text = "Empty Slot"
            selectedNameText.setTextColor(Color.parseColor("#F0DEAA"))
            selectedDescText.text = "Tap an item in the grid to inspect, equip, use, or drop."
            selectedValueText.text = ""
            btnUse.isEnabled = false
            btnDrop.isEnabled = false
        }
    }

    private fun getOrSliceIcon(atlas: SpriteAtlas, spriteId: Int): Bitmap {
        return iconCache.getOrPut(spriteId) {
            val r = atlas.getSourceRect(spriteId)
            Bitmap.createBitmap(atlas.bitmap, r.left, r.top, r.width(), r.height())
        }
    }

    fun release() {
        for (bmp in iconCache.values) {
            if (!bmp.isRecycled) bmp.recycle()
        }
        iconCache.clear()
    }
}
