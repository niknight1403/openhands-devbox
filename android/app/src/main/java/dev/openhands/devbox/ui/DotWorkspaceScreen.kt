package dev.openhands.devbox.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import dev.openhands.devbox.data.AutopilotStatus
import dev.openhands.devbox.data.GitHubApi
import dev.openhands.devbox.data.Settings
import dev.openhands.devbox.data.WorkflowRun
import dev.openhands.devbox.data.WorkspaceLinks
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun DotWorkspaceScreen(
    settings: Settings,
    projectLabel: String,
    busy: Boolean,
    statusText: String,
    onBack: () -> Unit,
    tab: Int,
    onTab: (Int) -> Unit,
    onSettings: () -> Unit,
    onChat: () -> Unit,
    onPreview: () -> Unit,
    onSwarm: () -> Unit,
) {
    var revision by remember { mutableIntStateOf(0) }
    val repo = settings.controlRepoFullName
    val repoUrl = WorkspaceLinks.repository(repo)
    val canvasUrl = WorkspaceLinks.canvas(settings.dotCanvasUrl)
    val tabScrollState = key(tab) { rememberScrollState() }
    val opener = LocalUriHandler.current
    var launchError by remember { mutableStateOf(false) }
    fun open(url: String) {
        launchError = runCatching { opener.openUri(url) }.isFailure
    }
    var runs by remember(repo, settings.token) { mutableStateOf(emptyList<WorkflowRun>()) }
    var runsState by remember(repo, settings.token) { mutableStateOf("Noch nicht geladen.") }
    var loading by remember(repo, settings.token) { mutableStateOf(false) }
    var report by remember(repo, settings.token) { mutableStateOf<AutopilotStatus?>(null) }
    var reportState by remember(repo, settings.token) { mutableStateOf("Noch kein Bericht geladen.") }
    var reportLoading by remember(repo, settings.token) { mutableStateOf(false) }
    var reportRevision by remember { mutableIntStateOf(0) }
    var auditRequested by remember(repo, settings.token) { mutableIntStateOf(0) }
    var auditing by remember(repo, settings.token) { mutableStateOf(false) }
    var auditState by remember(repo, settings.token) { mutableStateOf("") }

    LaunchedEffect(repo, settings.token, tab, reportRevision) {
        if (tab != 3 || repoUrl == null || settings.token.isBlank()) return@LaunchedEffect
        reportLoading = true
        report = null
        reportState = "Autopilot-Bericht wird geladen …"
        try {
            report = withContext(Dispatchers.IO) {
                val value = GitHubApi { settings.token }.readRepositoryFile(repo, "status.json", ref = "autopilot/status")
                Json { ignoreUnknownKeys = true }.decodeFromString(AutopilotStatus.serializer(), value)
            }
            reportState = "Letzter veröffentlichter Bericht aus $repo"
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: GitHubApi.ApiException) {
            reportState = if (error.code == 404) "Kein veröffentlichter Bericht verfügbar."
                else "Bericht nicht verfügbar. GitHub-Verbindung und Zugriff prüfen."
        } catch (_: Exception) {
            reportState = "Bericht nicht verfügbar oder ungültig."
        } finally {
            reportLoading = false
        }
    }
    LaunchedEffect(repo, settings.token, auditRequested) {
        if (auditRequested == 0 || repoUrl == null || settings.token.isBlank()) return@LaunchedEffect
        auditing = true
        try {
            withContext(Dispatchers.IO) {
                GitHubApi { settings.token }.dispatch(repo, "llm-autopilot.yml", "main", mapOf("tool_probe" to "true"))
            }
            auditState = "An GitHub übermittelt. Den Lauf im Workspace verfolgen und danach den Bericht laden."
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            auditState = "Start nicht bestätigt. Vor erneutem Start die GitHub-Läufe kontrollieren."
        } finally {
            auditing = false
        }
    }
    LaunchedEffect(repo, settings.token, tab, revision) {
        if (tab != 1) {
            loading = false
            return@LaunchedEffect
        }
        if (repoUrl == null || settings.token.isBlank()) {
            runs = emptyList()
            runsState = "GitHub-Zugang und Steuer-Repository in den Einstellungen prüfen."
            return@LaunchedEffect
        }
        loading = true
        runsState = "GitHub-Läufe werden geladen …"
        try {
            runs = withContext(Dispatchers.IO) { GitHubApi { settings.token }.recentRuns(repo, 8) }
            runsState = if (runs.isEmpty()) "GitHub meldet keine Läufe." else "${runs.size} aktuelle Läufe."
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            runs = emptyList()
            runsState = "Läufe nicht verfügbar. Verbindung und GitHub-Berechtigung prüfen."
        } finally {
            loading = false
        }
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text("Dot Entwicklungsbereich") }, navigationIcon = {
            TextButton(onClick = onBack) { Text("Zurück") }
        })
    }) { insets ->
        Column(Modifier.fillMaxSize().padding(insets)) {
            TabRow(selectedTabIndex = tab) {
                listOf("Computer", "Workspace", "Web", "Atlas").forEachIndexed { index, label ->
                    Tab(selected = tab == index, onClick = { onTab(index); launchError = false }, text = { Text(label) })
                }
            }
            Column(
                Modifier.fillMaxWidth().verticalScroll(tabScrollState).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(projectLabel, style = MaterialTheme.typography.headlineSmall)
                when (tab) {
                    0 -> {
                        Text("OpenHands Agent Canvas", style = MaterialTheme.typography.titleLarge)
                        Text("Dateien, Terminal und Entwicklung bleiben in deinem Codespace. Der Computer öffnet sich im Browser und nutzt dessen GitHub-Anmeldung.")
                        if (canvasUrl != null) {
                            Button(onClick = { open(canvasUrl) }, modifier = Modifier.fillMaxWidth()) { Text("Privaten Computer öffnen") }
                            Text("Port 8000 muss privat sein. Die App prüft die Port-Sichtbarkeit nicht.")
                        } else {
                            Text("Noch kein gültiger Codespace-Link für Port 8000 hinterlegt.")
                        }
                        OutlinedButton(onClick = { open("https://github.com/codespaces") }, modifier = Modifier.fillMaxWidth()) { Text("Codespaces, Dateien und Terminal öffnen") }
                        TextButton(onClick = onSettings) { Text("Computer konfigurieren") }
                    }
                    1 -> {
                        Text(if (busy) statusText.ifBlank { "Auftrag läuft" } else "Kein Auftrag in dieser App aktiv.")
                        Button(onClick = onChat, modifier = Modifier.fillMaxWidth()) { Text("Zum Auftragschat") }
                        Text("GitHub Actions · $repo", style = MaterialTheme.typography.titleMedium)
                        Text("Diese Liste zeigt Läufe des Steuer-Repos, nicht nur des gewählten Zielprojekts.")
                        Text(runsState)
                        OutlinedButton(onClick = { revision++ }, enabled = !loading, modifier = Modifier.fillMaxWidth()) { Text("Läufe aktualisieren") }
                        if (!loading) runs.forEach { run ->
                            val link = WorkspaceLinks.run(repo, run.id)
                            HorizontalDivider()
                            Text(run.name ?: "GitHub-Lauf", style = MaterialTheme.typography.titleSmall)
                            Text(run.conclusion?.takeIf { it.isNotBlank() } ?: run.status ?: "Status unbekannt")
                            if (link != null) TextButton(onClick = { open(link) }) { Text("Lauf und Artefakte öffnen") }
                        }
                    }
                    2 -> {
                        Text("Web-Vorschau und Build-Artefakte", style = MaterialTheme.typography.titleLarge)
                        Text("Die Vorschau zeigt nur die konfigurierte Projekt-URL. Ein Build ist erst durch einen GitHub-Lauf mit Artefakt nachgewiesen.")
                        if (settings.livePreviewUrl.isNotBlank()) {
                            Button(onClick = onPreview, modifier = Modifier.fillMaxWidth()) { Text("Live-App öffnen") }
                        } else {
                            Button(onClick = onSettings, modifier = Modifier.fillMaxWidth()) { Text("Vorschau konfigurieren") }
                        }
                        if (repoUrl != null) OutlinedButton(
                            onClick = { open("$repoUrl/actions") },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("GitHub-Builds öffnen") }
                    }
                    3 -> CapabilityAtlas(
                        repo = repo,
                        busy = busy,
                        status = statusText,
                        report = report,
                        reportState = when {
                            repoUrl == null -> "Steuer-Repository in den Einstellungen prüfen."
                            settings.token.isBlank() -> "GitHub-Token fehlt."
                            else -> reportState
                        },
                        loading = reportLoading,
                        auditState = auditState,
                        auditing = auditing,
                        canAudit = repoUrl != null && settings.token.isNotBlank(),
                        computerConfigured = canvasUrl != null,
                        previewConfigured = settings.livePreviewUrl.isNotBlank(),
                        onRefresh = { reportRevision++ },
                        onAudit = { if (!auditing) { auditing = true; auditRequested++ } },
                        onComputer = { onTab(0) },
                        onWorkspace = { onTab(1) },
                        onPreview = { onTab(2) },
                        onSwarm = onSwarm,
                    )
                }
                if (launchError) Text("Kein Browser konnte geöffnet werden.", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
