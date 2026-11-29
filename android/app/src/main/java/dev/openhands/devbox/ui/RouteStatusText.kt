package dev.openhands.devbox.ui

import dev.openhands.devbox.data.AutopilotRoute
import dev.openhands.devbox.data.AutopilotStatus

object RouteStatusText {
    fun besteRouteText(status: AutopilotStatus?): String {
        val best = status?.best ?: return "Noch nicht geprüft"
        val route = listOf(best.provider, best.model)
            .map { it?.trim().orEmpty() }
            .filter { it.isNotEmpty() }
            .joinToString("/")
        return if (route.isEmpty()) "Noch nicht geprüft" else route
    }

    fun routenzusammenfassung(status: AutopilotStatus): String {
        if (status.routes.isEmpty()) return "Noch nicht geprüft"
        val toolCount = status.routes.count { it.toolsOk }
        val chatCount = status.routes.count { it.chatOk }
        return "${status.routes.size} Routen geprüft, $toolCount Werkzeug, $chatCount Chat"
    }

    fun latenzText(route: AutopilotRoute?): String {
        val latencyMs = route?.latencyMs ?: return "Latenz: unbekannt"
        return "Latenz: $latencyMs ms"
    }

    fun warnText(status: AutopilotStatus): String {
        if (status.warnings.isEmpty()) return ""
        val visible = status.warnings.take(3).joinToString(" · ")
        val remaining = status.warnings.size - 3
        return if (remaining > 0) "$visible · +$remaining weitere" else visible
    }
}
