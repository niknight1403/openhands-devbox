package dev.openhands.devbox.ui

import dev.openhands.devbox.data.AutopilotRoute
import dev.openhands.devbox.data.AutopilotStatus
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class RouteEvidenceTest {
    private val now = Instant.parse("2026-02-01T10:00:00Z")
    private val tool = AutopilotRoute(chatOk = true, toolsOk = true)

    @Test
    fun only_verified_recent_tool_calls_are_positive() {
        val chat = AutopilotRoute(chatOk = true)
        val inconsistent = AutopilotRoute(toolsOk = true)
        val source = AutopilotStatus(
            generatedAt = "2026-02-01T05:00:00+01:00",
            routes = listOf(chat, tool, inconsistent),
            best = chat,
            toolProbe = true,
        )
        val actual = routeEvidence(source, now)
        assertEquals(EvidenceAge.RECENT, actual.age)
        assertEquals(2, actual.chatReachable)
        assertEquals(1, actual.toolsConfirmed ?: -1)
        assertTrue(actual.recentToolProof)
        assertNull(routeEvidence(source.copy(toolProbe = false), now).toolsConfirmed)
        assertFalse(routeEvidence(source.copy(routes = listOf(chat, inconsistent)), now).recentToolProof)
    }

    @Test
    fun stale_missing_and_future_timestamps_never_prove_readiness() {
        listOf(
            null to EvidenceAge.MISSING,
            "" to EvidenceAge.MISSING,
            "not a timestamp" to EvidenceAge.INVALID,
            "2026-02-01T10:00:01Z" to EvidenceAge.INVALID,
            "2026-02-01T03:59:59Z" to EvidenceAge.STALE,
        ).forEach { (time, expected) ->
            val summary = routeEvidence(AutopilotStatus(generatedAt = time, routes = listOf(tool), toolProbe = true), now)
            assertEquals(expected, summary.age)
            assertFalse(summary.recentChatProof)
            assertFalse(summary.recentToolProof)
        }
        assertEquals(EvidenceAge.MISSING, routeEvidence(null, now).age)
    }
}
