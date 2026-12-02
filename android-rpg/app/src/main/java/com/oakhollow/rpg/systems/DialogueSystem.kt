package com.oakhollow.rpg.systems

/**
 * Lightweight dialogue controller for NPC conversations and world sign/chest messages.
 */
class DialogueSystem {
    var isOpen: Boolean = false
        private set
    var speaker: String = ""
        private set
    private val lines = ArrayList<String>(4)
    private var lineIndex: Int = 0
    var onFinishedAction: (() -> Unit)? = null
        private set

    val currentLine: String
        get() = if (lineIndex in lines.indices) lines[lineIndex] else ""

    val hasMoreLines: Boolean
        get() = lineIndex < lines.size - 1

    fun open(speakerName: String, dialogueLines: List<String>, onFinished: (() -> Unit)? = null) {
        speaker = speakerName
        lines.clear()
        lines.addAll(dialogueLines)
        lineIndex = 0
        onFinishedAction = onFinished
        isOpen = lines.isNotEmpty()
    }

    fun advance(): Boolean {
        if (!isOpen) return false
        if (lineIndex < lines.size - 1) {
            lineIndex++
            return true
        }
        close(invokeCallback = true)
        return false
    }

    fun close(invokeCallback: Boolean = false) {
        val cb = onFinishedAction
        isOpen = false
        lines.clear()
        lineIndex = 0
        onFinishedAction = null
        if (invokeCallback) {
            cb?.invoke()
        }
    }
}
