package dev.openhands.devbox.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import dev.openhands.devbox.data.Job
import dev.openhands.devbox.data.WorkspaceLinks

data class DotLiveWorkflow(
    val controlRepo: String,
    val projectRepo: String,
    val runId: Long? = null,
    val state: String = "Noch nicht an GitHub übermittelt",
    val conclusion: String? = null,
    val jobs: List<Job> = emptyList(),
    val stepsAvailable: Boolean = false,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DotWorkflowScreen(
    snapshot: DotLiveWorkflow?,
    currentProject: String,
    busy: Boolean,
    onOpenChat: () -> Unit,
    onOpenPreview: () -> Unit,
    onBack: () -> Unit,
) {
    val handler = LocalUriHandler.current
    val current = snapshot?.takeIf { it.projectRepo.equals(currentProject, ignoreCase = true) }
    val runLink = current?.let { row -> row.runId?.let { WorkspaceLinks.run(row.controlRepo, it) } }
    Scaffold(topBar = {
        TopAppBar(title = { Text("Live-Workflow") }, navigationIcon = {
            TextButton(onClick = onBack) { Text("Swarm") }
        })
    }) { insets ->
        LazyColumn(
            Modifier.fillMaxSize().padding(insets).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                DotOrbit(
                    headline = "Entwicklungsmission",
                    liveLabel = current?.let { readableState(it.conclusion ?: it.state) }
                        ?: "Noch kein verfolgter Lauf für dieses Projekt",
                    legend = if (busy && current?.runId != null) "GitHub-Schritte werden etwa alle 15 Sekunden geladen."
                        else "Nur echte GitHub-Statusdaten; die Umlaufbahn ist eine Illustration.",
                )
                Text(currentProject, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
                if (current?.runId == null) Text("Sobald GitHub eine eindeutige Lauf-ID liefert, erscheint der Lauf hier.")
                if (current?.runId != null && !current.stepsAvailable) Text("Für diesen Lauf wurden noch keine Job-Schritte bestätigt.")
                if (runLink != null) OutlinedButton(onClick = { runCatching { handler.openUri(runLink) } },
                    modifier = Modifier.fillMaxWidth()) { Text("Run, Logs und Artefakte in GitHub öffnen") }
            }
            itemsIndexed(current?.jobs.orEmpty()) { _, job ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(job.name?.take(100) ?: "GitHub-Job", style = MaterialTheme.typography.titleMedium)
                        Text(readableState(job.conclusion ?: job.status ?: "unbekannt"))
                        job.steps.take(80).forEach { step ->
                            HorizontalDivider()
                            Text(step.name.take(140), style = MaterialTheme.typography.bodyMedium)
                            Text(readableState(step.conclusion ?: step.status ?: "unbekannt"),
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            item {
                Button(onClick = onOpenChat, modifier = Modifier.fillMaxWidth()) { Text("Zum Entwicklungs-Chat") }
                OutlinedButton(onClick = onOpenPreview, modifier = Modifier.fillMaxWidth()) { Text("Projektvorschau") }
            }
        }
    }
}

private fun readableState(raw: String): String = when (raw) {
    "queued", "waiting", "pending", "requested" -> "Wartet"
    "in_progress" -> "Läuft"
    "completed" -> "Beendet; Ergebnis nicht verfügbar"
    "success" -> "Erfolgreich"
    "failure", "startup_failure" -> "Fehlgeschlagen"
    "timed_out" -> "Zeitlimit erreicht"
    "cancelled" -> "Abgebrochen"
    "skipped" -> "Übersprungen"
    else -> raw.take(120)
}
