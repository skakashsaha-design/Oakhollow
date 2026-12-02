package com.oakhollow.rpg.systems

data class DialogueChoice(
    val label: String,
    val action: () -> Unit
)

/**
 * Dialogue controller supporting sequential text lines AND selectable branching response choices
 * with NPC memory flags.
 */
class DialogueSystem {
    var isOpen: Boolean = false
        private set
    var speaker: String = ""
        private set
    private val lines = ArrayList<String>(6)
    private var lineIndex: Int = 0
    val choices = ArrayList<DialogueChoice>(4)
    val rememberedFlags = HashSet<String>()
    var onFinishedAction: (() -> Unit)? = null
        private set

    val currentLine: String
        get() = if (lineIndex in lines.indices) lines[lineIndex] else ""

    val hasMoreLines: Boolean
        get() = lineIndex < lines.size - 1

    val showingChoices: Boolean
        get() = isOpen && !hasMoreLines && choices.isNotEmpty()

    fun open(speakerName: String, dialogueLines: List<String>, onFinished: (() -> Unit)? = null) {
        speaker = speakerName
        lines.clear()
        lines.addAll(dialogueLines)
        choices.clear()
        lineIndex = 0
        onFinishedAction = onFinished
        isOpen = lines.isNotEmpty()
    }

    fun openWithChoices(
        speakerName: String,
        dialogueLines: List<String>,
        responseChoices: List<DialogueChoice>
    ) {
        speaker = speakerName
        lines.clear()
        lines.addAll(dialogueLines)
        choices.clear()
        choices.addAll(responseChoices.take(4))
        lineIndex = 0
        onFinishedAction = null
        isOpen = lines.isNotEmpty()
    }

    fun advance(): Boolean {
        if (!isOpen) return false
        if (lineIndex < lines.size - 1) {
            lineIndex++
            return true
        }
        if (choices.isNotEmpty()) {
            // Wait for user to tap a choice button
            return true
        }
        close(invokeCallback = true)
        return false
    }

    fun selectChoice(index: Int): Boolean {
        if (!showingChoices || index !in choices.indices) return false
        val chosen = choices[index]
        close(invokeCallback = false)
        chosen.action.invoke()
        return true
    }

    fun close(invokeCallback: Boolean = false) {
        val cb = onFinishedAction
        isOpen = false
        lines.clear()
        choices.clear()
        lineIndex = 0
        onFinishedAction = null
        if (invokeCallback) {
            cb?.invoke()
        }
    }
}
