package com.oakhollow.rpg.systems

import android.view.KeyEvent
import org.json.JSONObject

enum class MappedAction(val label: String, val defaultKeyCode: Int) {
    MOVE_UP("Move Up", KeyEvent.KEYCODE_W),
    MOVE_DOWN("Move Down", KeyEvent.KEYCODE_S),
    MOVE_LEFT("Move Left", KeyEvent.KEYCODE_A),
    MOVE_RIGHT("Move Right", KeyEvent.KEYCODE_D),
    ATTACK("Attack", KeyEvent.KEYCODE_SPACE),
    INTERACT("Interact", KeyEvent.KEYCODE_E),
    RUN("Sprint / Run", KeyEvent.KEYCODE_SHIFT_LEFT),
    QUICK_POTION("Quick Potion", KeyEvent.KEYCODE_Q),
    INVENTORY("Inventory", KeyEvent.KEYCODE_I),
    QUESTS("Quest Log", KeyEvent.KEYCODE_L),
    MAP("World Map", KeyEvent.KEYCODE_M),
    PAUSE("Pause / Menu", KeyEvent.KEYCODE_ESCAPE)
}

/**
 * Lightweight hardware keyboard & gamepad KeyMapper.
 * Uses primitive fixed-size arrays (zero per-frame heap allocations) and supports live rebinding.
 */
class KeyMapper {

    private val bindings = IntArray(MappedAction.values().size) { index ->
        MappedAction.values()[index].defaultKeyCode
    }
    private val heldStates = BooleanArray(MappedAction.values().size)

    var awaitingRebind: MappedAction? = null

    fun resetDefaults() {
        val values = MappedAction.values()
        for (i in values.indices) {
            bindings[i] = values[i].defaultKeyCode
            heldStates[i] = false
        }
        awaitingRebind = null
    }

    fun clearHeld() {
        for (i in heldStates.indices) {
            heldStates[i] = false
        }
    }

    fun getKeyCode(action: MappedAction): Int = bindings[action.ordinal]

    fun getKeyLabel(action: MappedAction): String {
        if (awaitingRebind == action) return "[Press Key...]"
        val code = bindings[action.ordinal]
        val raw = KeyEvent.keyCodeToString(code)
            .removePrefix("KEYCODE_")
            .replace("SHIFT_LEFT", "L-SHIFT")
            .replace("SHIFT_RIGHT", "R-SHIFT")
            .replace("DPAD_", "")
            .replace("BUTTON_", "BTN_")
        return raw
    }

    fun assignKey(action: MappedAction, newKeyCode: Int) {
        if (newKeyCode == KeyEvent.KEYCODE_UNKNOWN || newKeyCode == KeyEvent.KEYCODE_POWER) return
        val oldKey = bindings[action.ordinal]
        // Swap if another action already uses newKeyCode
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

    fun getMoveX(): Float {
        var x = 0f
        if (heldStates[MappedAction.MOVE_LEFT.ordinal]) x -= 1f
        if (heldStates[MappedAction.MOVE_RIGHT.ordinal]) x += 1f
        return x
    }

    fun getMoveY(): Float {
        var y = 0f
        if (heldStates[MappedAction.MOVE_UP.ordinal]) y -= 1f
        if (heldStates[MappedAction.MOVE_DOWN.ordinal]) y += 1f
        return y
    }

    fun isRunHeld(): Boolean = heldStates[MappedAction.RUN.ordinal]

    private fun matchAction(keyCode: Int): MappedAction? {
        val values = MappedAction.values()
        for (i in values.indices) {
            if (bindings[i] == keyCode) return values[i]
        }
        // Built-in D-Pad / Gamepad secondary convenience aliases
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> MappedAction.MOVE_UP
            KeyEvent.KEYCODE_DPAD_DOWN -> MappedAction.MOVE_DOWN
            KeyEvent.KEYCODE_DPAD_LEFT -> MappedAction.MOVE_LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> MappedAction.MOVE_RIGHT
            KeyEvent.KEYCODE_BUTTON_A -> MappedAction.ATTACK
            KeyEvent.KEYCODE_BUTTON_X -> MappedAction.INTERACT
            KeyEvent.KEYCODE_BUTTON_Y -> MappedAction.QUICK_POTION
            KeyEvent.KEYCODE_BUTTON_L1 -> MappedAction.RUN
            KeyEvent.KEYCODE_BUTTON_START -> MappedAction.PAUSE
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
