package dev.openhands.devbox.data

import java.net.URI

/** Links are navigation only. No token, query or mutable runtime permission is added. */
object WorkspaceLinks {
    private val canvasHost = Regex("[a-z0-9](?:[a-z0-9-]{0,60}[a-z0-9])?-8000\\.app\\.github\\.dev", RegexOption.IGNORE_CASE)
    private val ownerPattern = Regex("[A-Za-z0-9](?:[A-Za-z0-9-]{0,37}[A-Za-z0-9])?")
    private val repoPattern = Regex("[A-Za-z0-9_.][A-Za-z0-9_.-]{0,99}")

    fun canvas(raw: String): String? {
        val uri = runCatching { URI(raw.trim()) }.getOrNull() ?: return null
        val host = uri.host ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true) || !canvasHost.matches(host) ||
            uri.rawAuthority?.equals(host, ignoreCase = true) != true ||
            uri.rawQuery != null || uri.rawFragment != null ||
            uri.rawPath !in setOf("", "/")
        ) return null
        return "https://${host.lowercase(java.util.Locale.ROOT)}/"
    }

    fun repository(fullName: String): String? {
        val segments = fullName.split('/')
        if (segments.size != 2 || !ownerPattern.matches(segments[0]) ||
            !repoPattern.matches(segments[1]) || segments[1] in setOf(".", "..")
        ) return null
        return "https://github.com/$fullName"
    }

    fun run(fullName: String, runId: Long): String? =
        repository(fullName)?.takeIf { runId > 0 }?.let { "$it/actions/runs/$runId" }
}
