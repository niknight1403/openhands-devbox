package dev.openhands.devbox.data

import java.net.URI
import java.util.Locale

/** Mirrors config/targets.txt and the allowlist of the deployed OpenHands workflow. */
internal object DevelopmentScope {
    private const val owner = "niknight1403"
    private val targets = listOf(
        "Agenten-Villa", "openhands-devbox", "LaunchpadControl", "CyberSarah-Control-Center",
        "Agentforge2", "AGI-Agenten", "Vision",
    )

    fun inputRepository(raw: String): String? {
        val text = raw.trim()
        val name = if (text.startsWith("https://", ignoreCase = true)) {
            val uri = runCatching { URI(text) }.getOrNull() ?: return null
            if (!uri.rawAuthority.equals("github.com", ignoreCase = true) ||
                uri.rawQuery != null || uri.rawFragment != null
            ) return null
            uri.rawPath.removePrefix("/").removeSuffix("/").removeSuffix(".git")
        } else {
            text
        }
        return name.takeIf { WorkspaceLinks.repository(it) != null }
    }

    fun developmentRepository(repo: String): String? {
        if (!repo.substringBefore('/').equals(owner, ignoreCase = true)) return null
        return targets.firstOrNull { it.equals(repo.substringAfter('/'), ignoreCase = true) }
            ?.let { "$owner/$it" }
    }
}

internal object DevelopmentAttachment {
    private val formats = setOf(
        "png", "jpg", "jpeg", "gif", "webp", "heic", "avif", "bmp",
        "mp4", "webm", "mov", "m4v", "avi", "mkv",
        "pdf", "txt", "md", "csv", "json", "yaml", "yml", "log",
        "mp3", "wav", "m4a", "ogg",
    )
    private val sensitive = Regex("(^|[._ -])(secret[s]?|credential[s]?|token[s]?|password[s]?|private[._ -]?key|env)([._ -]|$)")

    fun safeName(raw: String): String? {
        val leaf = raw.substringAfterLast('/').substringAfterLast('\\').trim()
        val folded = leaf.lowercase(Locale.ROOT)
        if (leaf.startsWith(".") || sensitive.containsMatchIn(folded) ||
            folded.startsWith("id_rsa") || folded.startsWith("id_ed25519")
        ) return null
        val extension = folded.substringAfterLast('.', "")
        if (extension !in formats) return null
        val body = leaf.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9._-]+"), "-").trim('.', '-')
        return "${body.take(54).ifBlank { "datei" }}.$extension"
    }
}
