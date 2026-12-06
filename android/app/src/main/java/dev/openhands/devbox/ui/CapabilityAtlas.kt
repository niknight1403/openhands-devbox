package dev.openhands.devbox.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.openhands.devbox.data.AutopilotStatus

/** Displays only the fetched report, never a predicted, simulated, or live installation. */
@Composable
internal fun CapabilityAtlas(
    repo: String,
    busy: Boolean,
    status: String,
    report: AutopilotStatus?,
    reportState: String,
    loading: Boolean,
    auditState: String,
    auditing: Boolean,
    canAudit: Boolean,
    computerConfigured: Boolean,
    previewConfigured: Boolean,
    onRefresh: () -> Unit,
    onAudit: () -> Unit,
    onComputer: () -> Unit,
    onWorkspace: () -> Unit,
    onPreview: () -> Unit,
    onSwarm: () -> Unit,
) {
    var confirmAudit by rememberSaveable(repo) { mutableStateOf(false) }
    DotOrbit(
        headline = "Fähigkeitsatlas",
        liveLabel = if (busy) status.ifBlank { "Auftrag läuft" } else "Kein Auftrag in dieser App aktiv",
        legend = "Symbolische 3D-Ansicht · Routen, Skills und Projekte. Keine Live-Positionen.",
    )
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("AUTOPILOT · FUNKTIONSNACHWEIS", style = MaterialTheme.typography.labelLarge)
            Text(reportState, style = MaterialTheme.typography.bodyMedium)
            if (report != null) {
                Text("Bericht: ${report.generatedAt?.take(64) ?: "Zeitpunkt unbekannt"}",
                    style = MaterialTheme.typography.bodySmall)
                Text("${report.routes.count { it.chatOk }} erreichbare Chat-Routen · " +
                    if (report.toolProbe == true) "${report.routes.count { it.chatOk && it.toolsOk }} bestätigte Werkzeugrouten"
                    else "kein Werkzeugtest in diesem Bericht", style = MaterialTheme.typography.bodyMedium)
            }
            FilledTonalButton(onClick = onRefresh, enabled = canAudit && !loading, modifier = Modifier.fillMaxWidth()) {
                Text(if (loading) "Bericht wird geladen …" else "Letzten Bericht laden")
            }
            OutlinedButton(onClick = { confirmAudit = true }, enabled = canAudit && !auditing,
                modifier = Modifier.fillMaxWidth()) {
                Text(if (auditing) "Prüfung startet …" else "Werkzeugprüfung starten")
            }
            if (!canAudit) Text("Für die Werkzeugprüfung fehlen gültige Repository- und GitHub-Einstellungen.",
                style = MaterialTheme.typography.bodySmall)
            if (auditState.isNotBlank()) Text(auditState, style = MaterialTheme.typography.bodySmall)
        }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("SKILL-PACKS", style = MaterialTheme.typography.labelLarge)
            Text("Nur im festgelegten Repository-Katalog geführte Packs. Ein Prüfergebnis ist keine Aktivierung.",
                style = MaterialTheme.typography.bodySmall)
            if (report?.packs.isNullOrEmpty()) Text("Keine Packs im geladenen Bericht nachgewiesen.")
            report?.packs?.take(20)?.forEach { pack ->
                HorizontalDivider()
                Text(pack.name.take(100).ifBlank { "Unbenanntes Pack" }, style = MaterialTheme.typography.titleSmall)
                val result = if (pack.ok) "Geprüft" else "Nicht bestätigt"
                Text("$result · ${pack.skills.count { it.ok }} bestätigte Skills · ${pack.installed} laut Bericht kopiert",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if ((report?.packs?.size ?: 0) > 20) Text("Die ersten 20 Packs werden angezeigt.", style = MaterialTheme.typography.labelSmall)
        }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("ENTWICKLUNGSWERKZEUGE", style = MaterialTheme.typography.labelLarge)
            Text("Die Zugangsdaten bleiben im bestehenden GitHub- und Codespace-Login. Dot installiert hier keine fremde Software.",
                style = MaterialTheme.typography.bodySmall)
            FilledTonalButton(onClick = onSwarm, modifier = Modifier.fillMaxWidth()) { Text("Swarm und Agentenrollen öffnen") }
            OutlinedButton(onClick = onWorkspace, modifier = Modifier.fillMaxWidth()) { Text("Echte GitHub-Läufe öffnen") }
            OutlinedButton(onClick = onComputer, modifier = Modifier.fillMaxWidth()) {
                Text(if (computerConfigured) "Zum privaten Computer" else "Computer einrichten")
            }
            OutlinedButton(onClick = onPreview, modifier = Modifier.fillMaxWidth()) {
                Text(if (previewConfigured) "Zur Live-Vorschau" else "Live-Vorschau einrichten")
            }
        }
    }

    if (confirmAudit && canAudit) AlertDialog(
        onDismissRequest = { confirmAudit = false },
        title = { Text("Werkzeuge in GitHub prüfen?") },
        text = { Text("Startet den vorhandenen Autopilot-Workflow in $repo. Das kann GitHub-Actions-Kontingent und Modellaufrufe verbrauchen. Das Ergebnis steht erst nach Abschluss im Bericht.") },
        confirmButton = {
            TextButton(onClick = { confirmAudit = false; onAudit() }) { Text("Prüfung starten") }
        },
        dismissButton = {
            TextButton(onClick = { confirmAudit = false }) { Text("Abbrechen") }
        },
    )
}
