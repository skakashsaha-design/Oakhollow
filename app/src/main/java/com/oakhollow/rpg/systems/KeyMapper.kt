package com.oakhollow.rpg.systems

import android.view.KeyEvent
import org.json.JSONObject

enum class MappedAction(val label: String, val defaultKeyCode: Int) {
    MOVE_UP("Move Up", KeyEvent.KEYCODE_DPAD_UP),
    MOVE_DOWN("Move Down", KeyEvent.KEYCODE_DPAD_DOWN),
    MOVE_LEFT("Move Left", KeyEvent.KEYCODE_DPAD_LEFT),
    MOVE_RIGHT("Move Right", KeyEvent.KEYCODE_DPAD_RIGHT),
    ATTACK("Attack", KeyEvent.KEYCODE_BUTTON_A),
    INTERACT("Interact", KeyEvent.KEYCODE_BUTTON_X),
    RUN("Sprint", KeyEvent.KEYCODE_BUTTON_L1),
    QUICK_POTION("Potion", KeyEvent.KEYCODE_BUTTON_Y),
    INVENTORY("Bag / Gear", KeyEvent.KEYCODE_BUTTON_B),
    QUESTS("Quests", KeyEvent.KEYCODE_BUTTON_R1),
    MAP("World Map", KeyEvent.KEYCODE_BUTTON_SELECT),
    PAUSE("Pause", KeyEvent.KEYCODE_BUTTON_START)
}

/**
 * Android-native hardware key & Bluetooth/USB Gamepad mapper.
 * Uses Android KeyEvent D-Pad / Controller bindings (no desktop PC defaults)
 * and supports analog gamepad thumbstick axes with zero heap allocations.
 */
class KeyMapper {

    private val bindings = IntArray(MappedAction.values().size) { index ->
        MappedAction.values()[index].defaultKeyCode
    }
    private val heldStates = BooleanArray(MappedAction.values().size)

    var analogMoveX: Float = 0f
    var analogMoveY: Float = 0f
    var awaitingRebind: MappedAction? = null

    fun resetDefaults() {
        val values = MappedAction.values()
        for (i in values.indices) {
            bindings[i] = values[i].defaultKeyCode
            heldStates[i] = false
        }
        analogMoveX = 0f
        analogMoveY = 0f
        awaitingRebind = null
    }

    fun clearHeld() {
        for (i in heldStates.indices) {
            heldStates[i] = false
        }
        analogMoveX = 0f
        analogMoveY = 0f
    }

    fun getKeyLabel(action: MappedAction): String {
        if (awaitingRebind == action) return "[Press Android Key]"
        val code = bindings[action.ordinal]
        return when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> "D-PAD UP"
            KeyEvent.KEYCODE_DPAD_DOWN -> "D-PAD DN"
            KeyEvent.KEYCODE_DPAD_LEFT -> "D-PAD LT"
            KeyEvent.KEYCODE_DPAD_RIGHT -> "D-PAD RT"
            KeyEvent.KEYCODE_DPAD_CENTER -> "D-PAD OK"
            KeyEvent.KEYCODE_BUTTON_A -> "PAD A"
            KeyEvent.KEYCODE_BUTTON_B -> "PAD B"
            KeyEvent.KEYCODE_BUTTON_X -> "PAD X"
            KeyEvent.KEYCODE_BUTTON_Y -> "PAD Y"
            KeyEvent.KEYCODE_BUTTON_L1 -> "PAD L1"
            KeyEvent.KEYCODE_BUTTON_R1 -> "PAD R1"
            KeyEvent.KEYCODE_BUTTON_L2 -> "PAD L2"
            KeyEvent.KEYCODE_BUTTON_R2 -> "PAD R2"
            KeyEvent.KEYCODE_BUTTON_START -> "START"
            KeyEvent.KEYCODE_BUTTON_SELECT -> "SELECT"
            KeyEvent.KEYCODE_VOLUME_UP -> "VOL +"
            KeyEvent.KEYCODE_VOLUME_DOWN -> "VOL -"
            else -> KeyEvent.keyCodeToString(code)
                .removePrefix("KEYCODE_")
                .replace("BUTTON_", "PAD ")
                .replace("DPAD_", "D-")
        }
    }

    fun assignKey(action: MappedAction, newKeyCode: Int) {
        if (newKeyCode == KeyEvent.KEYCODE_UNKNOWN || newKeyCode == KeyEvent.KEYCODE_POWER) return
        val oldKey = bindings[action.ordinal]
        val values = MappedAction.values()
        for (i in values.indices) {
            if (i != action.ordinal && bindings[i] == newKeyCode) {
                bindings[i] = oldKey
            }
        }
        bindings[action.ordinal] = newKeyCode
        awaitingRebind = null
        clearHeld()
    }

    fun onKeyDown(keyCode: Int): MappedAction? {
        val pending = awaitingRebind
        if (pending != null) {
            if (keyCode == KeyEvent.KEYCODE_BACK) {
                awaitingRebind = null
            } else {
                assignKey(pending, keyCode)
            }
            return null
        }

        val matched = matchAction(keyCode) ?: return null
        heldStates[matched.ordinal] = true
        return matched
    }

    fun onKeyUp(keyCode: Int): Boolean {
        val matched = matchAction(keyCode) ?: return false
        heldStates[matched.ordinal] = false
        return true
    }

    fun setAnalogAxis(ax: Float, ay: Float) {
        analogMoveX = if (kotlin.math.abs(ax) > 0.18f) ax.coerceIn(-1f, 1f) else 0f
        analogMoveY = if (kotlin.math.abs(ay) > 0.18f) ay.coerceIn(-1f, 1f) else 0f
    }

    fun getMoveX(): Float {
        var x = 0f
        if (heldStates[MappedAction.MOVE_LEFT.ordinal]) x -= 1f
        if (heldStates[MappedAction.MOVE_RIGHT.ordinal]) x += 1f
        return if (x != 0f) x else analogMoveX
    }

    fun getMoveY(): Float {
        var y = 0f
        if (heldStates[MappedAction.MOVE_UP.ordinal]) y -= 1f
        if (heldStates[MappedAction.MOVE_DOWN.ordinal]) y += 1f
        return if (y != 0f) y else analogMoveY
    }

    fun isRunHeld(): Boolean = heldStates[MappedAction.RUN.ordinal]

    private fun matchAction(keyCode: Int): MappedAction? {
        val values = MappedAction.values()
        for (i in values.indices) {
            if (bindings[i] == keyCode) return values[i]
        }
        // Secondary Android D-Pad Center convenience alias
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER -> MappedAction.INTERACT
            else -> null
        }
    }

    fun writeToJson(root: JSONObject) {
        val mapObj = JSONObject()
        for (action in MappedAction.values()) {
            mapObj.put(action.name, bindings[action.ordinal])
        }
        root.put("keyBindings", mapObj)
    }

    fun readFromJson(root: JSONObject) {
        val mapObj = root.optJSONObject("keyBindings") ?: return
        for (action in MappedAction.values()) {
            if (mapObj.has(action.name)) {
                bindings[action.ordinal] = mapObj.optInt(action.name, action.defaultKeyCode)
            }
        }
        clearHeld()
    }
}
