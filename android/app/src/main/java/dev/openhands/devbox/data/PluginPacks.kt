package dev.openhands.devbox.data

data class PluginPack(
    val name: String,
    val repo: String,
    val ref: String,
    val path: String,
    val mode: String,
    val select: List<String>,
)

object PluginPacks {
    val katalog = listOf(
        PluginPack(
            "anthropic-skills",
            "anthropics/skills",
            "main",
            "skills",
            "validate",
            listOf("frontend-design", "docx"),
        ),
    )

    fun modusText(pack: PluginPack): String =
        if (pack.mode == "install") "Installieren erlaubt" else "Nur Prüfung (validate)"

    fun zusammenfassung(): String = "${katalog.size} Pack(s) im Katalog"
}
