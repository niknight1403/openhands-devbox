package dev.openhands.devbox.ui

object RunText {
    fun statusLabel(status: String?, conclusion: String?): String {
        return when {
            status == "in_progress" -> "LÄUFT"
            status == "queued" -> "WARTET"
            conclusion == "success" -> "ERFOLGREICH"
            conclusion == "failure" -> "FEHLGESCHLAGEN"
            conclusion == "cancelled" -> "ABGEBROCHEN"
            else -> conclusion?.uppercase() ?: status?.uppercase() ?: "UNBEKANNT"
        }
    }

    fun zeitText(iso: String?): String {
        if (iso.isNullOrBlank()) return "Zeit: unbekannt"
        return "Zeit: " + iso.take(16).replace('T', ' ')
    }

    fun webLink(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val uri = runCatching { java.net.URI(url) }.getOrNull() ?: return null
        return url.takeIf {
            (uri.scheme.equals("https", ignoreCase = true) || uri.scheme.equals("http", ignoreCase = true)) &&
                uri.host != null && uri.userInfo == null
        }
    }
}
