package dev.openhands.devbox.ui

import dev.openhands.devbox.data.AutopilotStatus
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException

internal enum class EvidenceAge { MISSING, INVALID, STALE, RECENT }

internal data class RouteEvidence(
    val age: EvidenceAge,
    val generatedAt: Instant?,
    val chatReachable: Int,
    val toolsConfirmed: Int?,
) {
    val recentChatProof: Boolean get() = age == EvidenceAge.RECENT && chatReachable > 0
    val recentToolProof: Boolean get() = age == EvidenceAge.RECENT && (toolsConfirmed ?: 0) > 0
}

internal fun routeEvidence(report: AutopilotStatus?, now: Instant): RouteEvidence {
    if (report == null) return RouteEvidence(EvidenceAge.MISSING, null, 0, null)
    val rawTime = report.generatedAt
    val timestamp = try {
        rawTime?.takeIf { it.length <= 64 }?.let { OffsetDateTime.parse(it).toInstant() }
    } catch (_: DateTimeParseException) {
        null
    }
    val age = when {
        rawTime.isNullOrBlank() -> EvidenceAge.MISSING
        timestamp == null || timestamp > now -> EvidenceAge.INVALID
        Duration.between(timestamp, now) > Duration.ofHours(6) -> EvidenceAge.STALE
        else -> EvidenceAge.RECENT
    }
    return RouteEvidence(
        age = age,
        generatedAt = timestamp,
        chatReachable = report.routes.count { it.chatOk },
        toolsConfirmed = if (report.toolProbe == true) report.routes.count { it.chatOk && it.toolsOk } else null,
    )
}
