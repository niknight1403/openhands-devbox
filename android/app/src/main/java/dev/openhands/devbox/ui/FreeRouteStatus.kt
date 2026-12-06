package dev.openhands.devbox.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.openhands.devbox.data.AutopilotStatus
import java.time.Instant
import kotlinx.coroutines.delay

/** Read-only evidence from the control repository. Never displays provider payloads. */
@Composable
internal fun FreeRouteStatus(report: AutopilotStatus?) {
    val owner = LocalLifecycleOwner.current
    var now by remember(report) { mutableStateOf(Instant.now()) }
    LaunchedEffect(owner, report) {
        if (report != null) owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = Instant.now()
                delay(30_000)
            }
        }
    }
    val facts = routeEvidence(report, now)
    val ageLabel = when (facts.age) {
        EvidenceAge.MISSING -> "Kein Bericht mit Prüfzeitpunkt vorhanden"
        EvidenceAge.INVALID -> "Prüfzeitpunkt fehlt als gültiger Nachweis"
        EvidenceAge.STALE -> "Bericht veraltet (älter als sechs Stunden)"
        EvidenceAge.RECENT -> "Letzter Bericht aus den vergangenen sechs Stunden"
    }
    Text(ageLabel, style = MaterialTheme.typography.bodyMedium)
    if (facts.generatedAt != null) {
        Text("Berichtszeit (UTC): ${facts.generatedAt}", style = MaterialTheme.typography.bodySmall)
    }
    if (report != null) {
        Text(
            "Chat-Erreichbarkeit im Bericht: ${facts.chatReachable} Routen",
            style = MaterialTheme.typography.bodySmall,
            color = if (facts.recentChatProof) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            facts.toolsConfirmed?.let { "Tool-Calls im Bericht bestätigt: $it Routen" }
                ?: "Kein Tool-Call-Test im Bericht bestätigt.",
            style = MaterialTheme.typography.bodySmall,
            color = if (facts.recentToolProof) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Text(
        "Der Bericht belegt nicht, welche Route der gewählte Lauf nutzt. " +
            "Eine zentrale Router-Anbindung ist davon getrennt und wird hier nicht als aktiv bestätigt. " +
            "Diese Ansicht schaltet keine kostenpflichtigen Routen frei.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
