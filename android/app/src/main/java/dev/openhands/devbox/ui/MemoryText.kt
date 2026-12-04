package dev.openhands.devbox.ui

object MemoryText {
    fun kuerzen(text: String, max: Int = 4000): String {
        val trimmed = text.trim()
        return if (trimmed.length > max) {
            trimmed.take(max) + "\n… (gekürzt, vollständiger Text im Repository)"
        } else {
            trimmed
        }
    }

    fun hatInhalt(text: String): Boolean = text.isNotBlank()
}
