package dev.openhands.devbox.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.openhands.devbox.data.AutonomyEngine
import dev.openhands.devbox.data.AutopilotStatus
import dev.openhands.devbox.data.GitHubApi
import dev.openhands.devbox.data.Projects
import dev.openhands.devbox.data.DevelopmentAttachment
import dev.openhands.devbox.data.DevelopmentScope
import dev.openhands.devbox.data.RepositorySuggestion
import dev.openhands.devbox.data.WorkspaceLinks
import dev.openhands.devbox.data.Settings
import dev.openhands.devbox.data.SettingsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ChatMessage(
    val id: Long,
    val fromUser: Boolean,
    val text: String,
    val time: String,
    val url: String? = null,
    val isError: Boolean = false,
)

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val store = SettingsStore(application)

    var settings by mutableStateOf(store.load())
        private set

    val messages = mutableStateListOf<ChatMessage>()

    /** Anzeigenamen der mitgegebenen Dateien, Fotos und Videos. */
    val anhaengsel = mutableStateListOf<String>()
    private val anhaengselDaten = linkedMapOf<String, ByteArray>()

    var busy by mutableStateOf(false)
        private set

    var statusText by mutableStateOf("Bereit")
        private set

    var runUrl by mutableStateOf<String?>(null)
        private set

    var connectionCheck by mutableStateOf<String?>(null)
        private set

    var projectMemory by mutableStateOf("")
        private set

    var projectMemoryStatus by mutableStateOf("Noch nicht geladen")
        private set

    var routeStatus by mutableStateOf("Noch kein Bericht geladen.")
        private set

    var routeDetails by mutableStateOf("")
        private set

    var routeReportLoading by mutableStateOf(false)
        private set

    var autopilotStatus by mutableStateOf<AutopilotStatus?>(null)
        private set

    var capabilityAuditStatus by mutableStateOf("")
        private set

    var capabilityAuditBusy by mutableStateOf(false)
        private set

    var recentWorkflowRuns by mutableStateOf<List<dev.openhands.devbox.data.WorkflowRun>>(emptyList())
        private set

    var workflowRunsStatus by mutableStateOf("Noch nicht geladen")
        private set

    var recentWorkflowJobs by mutableStateOf<List<dev.openhands.devbox.data.Job>>(emptyList())
        private set

    var workflowJobsStatus by mutableStateOf("")
        private set


    private val maxAnhangBytes = 20 * 1024 * 1024
    private val maxAnhaengsel = 5

    private class AttachmentTooLargeException : Exception()

    private var activeJob: Job? = null
    private var insightJob: Job? = null
    private var memoryJob: Job? = null
    private var routeReportJob: Job? = null
    private var routeGeneration = 0L
    private var memoryGeneration = 0L
    private var attachmentReads = 0
    private var targetEpoch = 0L
    private val prScopes = mutableMapOf<Int, String>()
    var projectAnalysisStatus by mutableStateOf("Repository laden, um Vorschläge zu erhalten.")
        private set
    var suggestions by mutableStateOf<List<RepositorySuggestion>>(emptyList())
        private set
    var liveWorkflow by mutableStateOf<DotLiveWorkflow?>(null)
        private set
    val currentTargetRepo: String
        get() = Projects.targetRepoFor(Projects.findBySlug(settings.project), settings.targetRepo)
    private var counter = 0L
    private var lastFailed = false

    init {
        if (!settings.isValid()) {
            push(
                fromUser = false,
                text = "Öffne den Workspace, um ein lokales Projekt anzulegen oder ein GitHub-Projekt zu laden. Für Entwicklungsaufträge verbindest du GitHub in den Einstellungen.",
            )
        } else {
            push(false, "Bereit. Beschreiben Sie im Chat, was gebaut oder repariert werden soll.")
        }
    }

    fun loadProject(raw: String): Boolean {
        val repo = DevelopmentScope.inputRepository(raw) ?: return false
        if (busy) return false
        val matched = Projects.alle.firstOrNull { it.targetRepoFullName.equals(repo, ignoreCase = true) }
        val target = DevelopmentScope.developmentRepository(repo) ?: repo
        val previous = currentTargetRepo
        updateSettings(settings.copy(
            project = matched?.slug.orEmpty(),
            targetRepo = target,
            livePreviewUrl = if (previous.equals(target, ignoreCase = true)) settings.livePreviewUrl else matched?.previewUrl.orEmpty(),
        ))
        if (previous.equals(target, ignoreCase = true)) analyzeProject()
        return true
    }

    fun analyzeProject() {
        val repo = DevelopmentScope.inputRepository(currentTargetRepo) ?: return
        val token = settings.token
        insightJob?.cancel()
        suggestions = emptyList()
        projectAnalysisStatus = "Lese Repository-Metadaten und Dateinamen von $repo …"
        insightJob = viewModelScope.launch {
            try {
                var publicRead = false
                val result = try {
                    GitHubApi { token }.repositoryInsights(repo)
                } catch (error: GitHubApi.ApiException) {
                    if (error.code != 401 || token.isBlank()) throw error
                    publicRead = true
                    try {
                        GitHubApi { "" }.repositoryInsights(repo)
                    } catch (fallback: GitHubApi.ApiException) {
                        if (fallback.code == 404) throw error
                        throw fallback
                    }
                }
                if (currentTargetRepo != repo || settings.token != token) return@launch
                suggestions = result.suggestions
                projectAnalysisStatus = "$repo · ${result.defaultBranch} · ${result.evidenceStatus}" +
                    if (publicRead) " · Öffentlich gelesen. Für Aufträge den GitHub-Token in den Einstellungen erneuern." else ""
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: GitHubApi.ApiException) {
                if (currentTargetRepo == repo && settings.token == token) {
                    projectAnalysisStatus = if (error.code == 401)
                        "GitHub hat den Token abgelehnt (HTTP 401). In den Einstellungen einen gültigen Token für dieses Projekt hinterlegen."
                    else error.message
                }
            } catch (_: Exception) {
                if (currentTargetRepo == repo && settings.token == token) projectAnalysisStatus = "Analyse nicht verfügbar. Verbindung prüfen und erneut versuchen."
            }
        }
    }

    fun updateSettings(next: Settings) {
        val prev = currentTargetRepo
        val target = Projects.targetRepoFor(Projects.findBySlug(next.project), next.targetRepo)
        if (busy && (prev != target || settings.controlRepoFullName != next.controlRepoFullName || settings.token != next.token)) {
            push(false, "Projekt und Zugang bleiben während des laufenden Auftrags gebunden.", isError = true)
            return
        }
        val tokenChanged = settings.token != next.token
        val controlChanged = settings.controlRepoFullName != next.controlRepoFullName
        val scoped = if (prev != target && next.livePreviewUrl == settings.livePreviewUrl)
            next.copy(livePreviewUrl = "") else next
        store.save(scoped)
        settings = scoped
        if (tokenChanged || controlChanged) {
            ++routeGeneration
            routeReportJob?.cancel()
            routeReportLoading = false
            autopilotStatus = null
            routeStatus = "Noch kein Bericht geladen."
            routeDetails = ""
            capabilityAuditStatus = ""
        }
        if (prev != target || tokenChanged || controlChanged) {
            ++targetEpoch
            ++memoryGeneration
            memoryJob?.cancel()
            projectMemory = ""
            projectMemoryStatus = "Noch nicht geladen"
            anhaengsel.clear()
            anhaengselDaten.clear()
            if (prev != target || controlChanged) {
                messages.clear()
                prScopes.clear()
                runUrl = null
                liveWorkflow = null
            }
            analyzeProject()
        }
    }

    /** Lädt echte Actions-Läufe; fehlende Berechtigungen werden als Fehler angezeigt. */
    fun loadRecentWorkflowRuns() {
        if (settings.token.isBlank()) {
            workflowRunsStatus = "GitHub-Token fehlt."
            recentWorkflowRuns = emptyList()
            return
        }
        workflowRunsStatus = "GitHub-Actions-Läufe werden geladen ..."
        viewModelScope.launch {
            try {
                val api = GitHubApi { settings.token }
                recentWorkflowRuns = api.recentRuns(settings.controlRepoFullName, 8)
                recentWorkflowJobs = recentWorkflowRuns.take(3).flatMap { run ->
                    runCatching { api.runJobs(settings.controlRepoFullName, run.id) }.getOrDefault(emptyList())
                }
                workflowRunsStatus = if (recentWorkflowRuns.isEmpty()) {
                    "GitHub meldet keine Actions-Läufe."
                } else {
                    "${recentWorkflowRuns.size} aktuelle Läufe aus ${settings.controlRepoFullName}"
                }
                workflowJobsStatus = if (recentWorkflowJobs.isEmpty()) {
                    "Für die letzten Läufe sind keine Jobdetails verfügbar."
                } else {
                    "${recentWorkflowJobs.size} Jobdetails aus den drei neuesten Läufen"
                }
            } catch (error: Exception) {
                recentWorkflowRuns = emptyList()
                recentWorkflowJobs = emptyList()
                workflowJobsStatus = ""
                workflowRunsStatus = "Actions nicht verfügbar: ${error.message ?: "unbekannter Fehler"}"
            }
        }
    }

    /** A single in-flight read shared by Swarm, Atlas, and Project Hub. */
    fun loadRouteStatus() {
        if (routeReportLoading) return
        val token = settings.token
        val repo = settings.controlRepoFullName
        autopilotStatus = null
        routeDetails = ""
        if (WorkspaceLinks.repository(repo) == null || token.isBlank()) {
            routeStatus = "GitHub-Zugang und Steuer-Repository in den Einstellungen prüfen."
            return
        }

        val generation = ++routeGeneration
        routeReportLoading = true
        routeStatus = "Autopilot-Bericht wird geladen …"
        routeReportJob = viewModelScope.launch {
            try {
                val raw = GitHubApi { token }.readRepositoryFile(repo, "status.json", ref = "autopilot/status")
                val report = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
                    .decodeFromString(AutopilotStatus.serializer(), raw)
                if (generation == routeGeneration) {
                    autopilotStatus = report
                    routeStatus = "Letzter veröffentlichter Bericht aus $repo"
                    routeDetails = "Kein Nachweis für die Route des gewählten Laufs."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: GitHubApi.ApiException) {
                if (generation == routeGeneration) {
                    routeStatus = if (error.code == 404) "Kein veröffentlichter Bericht verfügbar."
                        else "Bericht nicht verfügbar. GitHub-Verbindung und Zugriff prüfen."
                }
            } catch (_: Exception) {
                if (generation == routeGeneration) routeStatus = "Bericht nicht verfügbar oder ungültig."
            } finally {
                if (generation == routeGeneration) routeReportLoading = false
            }
        }
    }

    /** Dispatch only on explicit request; the acknowledgment is not test evidence. */
    fun startCapabilityAudit() {
        if (capabilityAuditBusy) return
        val token = settings.token
        val repo = settings.controlRepoFullName
        if (WorkspaceLinks.repository(repo) == null || token.isBlank()) {
            capabilityAuditStatus = "GitHub-Zugang und Steuer-Repository in den Einstellungen prüfen."
            return
        }
        capabilityAuditBusy = true
        capabilityAuditStatus = "Autopilot-Prüfung wird gestartet …"
        viewModelScope.launch {
            try {
                GitHubApi { token }.dispatch(repo, "llm-autopilot.yml", "main", mapOf("tool_probe" to "true"))
                if (settings.controlRepoFullName == repo && settings.token == token) {
                    capabilityAuditStatus = "An GitHub übermittelt. Den Lauf im Workspace verfolgen und danach den Bericht laden."
                    loadRecentWorkflowRuns()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (settings.controlRepoFullName == repo && settings.token == token) {
                    capabilityAuditStatus = "Start nicht bestätigt. Vor erneutem Start die GitHub-Läufe kontrollieren."
                }
            } finally {
                capabilityAuditBusy = false
            }
        }
    }

    /** Lädt das Projektgedächtnis aus dem Steuer-Repository, in dem der Workflow es fortschreibt. */
    fun loadProjectMemory() {
        val generation = ++memoryGeneration
        memoryJob?.cancel()
        projectMemory = ""
        val project = Projects.findBySlug(settings.project)
        val token = settings.token
        val repository = settings.controlRepoFullName
        if (project == null) {
            projectMemoryStatus = "Bitte zuerst ein bekanntes Katalogprojekt auswählen."
            return
        }
        if (token.isBlank() || WorkspaceLinks.repository(repository) == null) {
            projectMemoryStatus = "GitHub-Zugang und Steuer-Repository in den Einstellungen prüfen."
            return
        }
        projectMemoryStatus = "Projektgedächtnis wird geladen …"
        memoryJob = viewModelScope.launch {
            try {
                val path = "projects/${project.slug}/GEDAECHTNIS.md"
                val contents = GitHubApi { token }.readRepositoryFile(repository, path)
                if (memoryGeneration != generation) return@launch
                projectMemory = contents
                projectMemoryStatus = "Aus $repository geladen · main"
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: GitHubApi.ApiException) {
                if (memoryGeneration != generation) return@launch
                projectMemoryStatus = if (error.code == 404) "Für dieses Projekt ist noch kein Gedächtnis gespeichert."
                    else "Laden fehlgeschlagen (HTTP ${error.code})."
            } catch (_: Exception) {
                if (memoryGeneration == generation) projectMemoryStatus = "Projektgedächtnis nicht verfügbar."
            }
        }
    }

    fun testConnection() {
        connectionCheck = "Prüfe Token ..."
        viewModelScope.launch {
            connectionCheck = try {
                val login = GitHubApi { settings.token }.currentUser()
                "Token gültig, angemeldet als $login."
            } catch (error: GitHubApi.ApiException) {
                "Prüfung fehlgeschlagen: ${error.message}"
            } catch (error: Exception) {
                "Prüfung fehlgeschlagen: ${error.message ?: "unbekannter Fehler"}"
            }
        }
    }

    fun sendTask(text: String, publicAttachmentsConfirmed: Boolean = false) {
        val task = text.trim()
        if (task.isEmpty() || busy) return
        if (task.equals("status", ignoreCase = true) && anhaengselDaten.isEmpty()) {
            push(true, task)
            val repo = settings.controlRepoFullName
            val token = settings.token
            viewModelScope.launch {
                try {
                    val runs = GitHubApi { token }.recentRuns(repo, 5)
                    val summary = runs.joinToString("\n") { run ->
                        "#${run.id}: ${run.conclusion ?: run.status ?: "unbekannt"}"
                    }
                    push(false, if (summary.isBlank()) "GitHub meldet keine Actions-Läufe." else "Aktuelle GitHub-Läufe ($repo):\n$summary")
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: GitHubApi.ApiException) {
                    push(false, "Statusabfrage fehlgeschlagen (HTTP ${error.code}).", isError = true)
                } catch (_: Exception) {
                    push(false, "Statusabfrage nicht verfügbar.", isError = true)
                }
            }
            return
        }
        if (attachmentReads > 0) {
            push(false, "Warte, bis die ausgewählten Anhänge eingelesen sind.", isError = true)
            return
        }
        val targetRepo = DevelopmentScope.developmentRepository(currentTargetRepo)
        if (targetRepo == null) {
            push(false, "Für dieses Repository ist nur die Analyse freigegeben.", isError = true)
            return
        }
        if (!settings.isValid()) {
            push(false, "Bitte zuerst die Einstellungen prüfen: GitHub-Token und Zielprojekt.", isError = true)
            return
        }
        val attachments = anhaengselDaten.toMap()
        if (attachments.isNotEmpty() && !publicAttachmentsConfirmed) {
            push(false, "Dateien werden erst nach ausdrücklicher Bestätigung öffentlich bereitgestellt.", isError = true)
            return
        }
        val draftOnly = attachments.isNotEmpty() || settings.profile == "swarm"
        val requestSettings = settings.copy(
            targetRepo = targetRepo,
            autoMerge = settings.autoMerge && !draftOnly,
            autoIterate = settings.autoIterate && !draftOnly,
        )
        val api = GitHubApi { requestSettings.token }
        val engine = AutonomyEngine(api)
        val iterations = if (requestSettings.autoIterate) requestSettings.maxIterations.coerceIn(1, 3) else 1
        push(true, task)
        if (draftOnly) push(false, "Dieser Auftrag bleibt beim Draft-PR; kein automatischer Merge oder Folgelauf.")
        busy = true
        lastFailed = false
        runUrl = null
        liveWorkflow = DotLiveWorkflow(requestSettings.controlRepoFullName, targetRepo)
        statusText = "Auftrag wird übergeben"

        activeJob = viewModelScope.launch {
            try {
                val links = uploadAttachments(api, targetRepo, attachments)
                for (iteration in 1..iterations) {
                    if (iteration > 1) {
                        runUrl = null
                        liveWorkflow = DotLiveWorkflow(requestSettings.controlRepoFullName, targetRepo)
                    }
                    val prompt = if (iteration == 1) task else
                        "Folgedurchlauf $iteration für $targetRepo: Prüfe das Ergebnis des vorherigen Laufs gegen den ursprünglichen Auftrag. Halte Änderungen klein und prüfbar.\n$task"
                    engine.execute(AutonomyEngine.Request(requestSettings, prompt, iteration, iterations, assets = links)) { event ->
                        handle(event, targetRepo)
                    }
                    if (lastFailed) break
                    if (iteration == 1) attachments.keys.forEach(::removeAttachment)
                }
                if (!lastFailed) push(false, "Durchlauf abgeschlossen.")
            } catch (cancelled: CancellationException) {
                liveWorkflow = liveWorkflow?.copy(state = "Verfolgung lokal gestoppt")
                push(false, "Verfolgung gestoppt. Ein bereits gestarteter GitHub-Lauf läuft weiter.")
            } catch (error: GitHubApi.ApiException) {
                liveWorkflow = liveWorkflow?.copy(state = "Anfrage fehlgeschlagen")
                push(false, "GitHub-Anfrage fehlgeschlagen (HTTP ${error.code}).", isError = true)
            } catch (_: Exception) {
                liveWorkflow = liveWorkflow?.copy(state = "Anfrage fehlgeschlagen")
                push(false, "Auftrag nicht bestätigt. Prüfe Verbindung und GitHub vor einem erneuten Senden.", isError = true)
            } finally {
                busy = false
                statusText = "Bereit"
                activeJob = null
            }
        }
    }

    fun addAttachment(uri: Uri) {
        if (busy) return
        if (anhaengsel.size + attachmentReads >= maxAnhaengsel) {
            push(false, "Höchstens $maxAnhaengsel Dateien je Auftrag.", isError = true)
            return
        }
        val selectedEpoch = targetEpoch
        ++attachmentReads
        viewModelScope.launch {
            val kontext = getApplication<Application>()
            try {
                val name = withContext(Dispatchers.IO) {
                    kontext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val spalte = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (spalte >= 0) cursor.getString(spalte) else null
                        } else {
                            null
                        }
                    }
                } ?: uri.lastPathSegment ?: "datei"
                val safeName = DevelopmentAttachment.safeName(name)
                if (safeName == null) {
                    if (targetEpoch == selectedEpoch) push(false, "Dateiformat nicht erlaubt oder Name deutet auf geheime Daten hin.", isError = true)
                    return@launch
                }
                val bytes = withContext(Dispatchers.IO) {
                    kontext.contentResolver.openInputStream(uri)?.use { input ->
                        val output = ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        var total = 0
                        while (true) {
                            val gelesen = input.read(buffer)
                            if (gelesen < 0) break
                            total += gelesen
                            if (total > maxAnhangBytes) throw AttachmentTooLargeException()
                            output.write(buffer, 0, gelesen)
                        }
                        output.toByteArray()
                    }
                }
                if (targetEpoch != selectedEpoch || busy) return@launch
                when {
                    bytes == null || bytes.isEmpty() ->
                        push(false, "Die Datei konnte nicht gelesen werden.", isError = true)
                    else -> {
                        val total = anhaengselDaten.values.sumOf { it.size }
                        if (total + bytes.size > 40 * 1024 * 1024) {
                            push(false, "Höchstens 40 MB Anhänge insgesamt je Auftrag.", isError = true)
                            return@launch
                        }
                        val basis: String = safeName
                        val punkt = basis.lastIndexOf('.')
                        val stamm = if (punkt > 0) basis.substring(0, punkt) else basis
                        val endung = if (punkt > 0) basis.substring(punkt) else ""
                        var anzeige: String = basis
                        var index = 2
                        while (anhaengselDaten.containsKey(anzeige)) {
                            anzeige = "$stamm ($index)$endung"
                            index++
                        }
                        anhaengselDaten[anzeige] = bytes
                        anhaengsel.add(anzeige)
                        push(false, "Angehängt: $anzeige (${bytes.size / 1024} KB). Bleibt lokal bis zur ausdrücklichen Upload-Bestätigung.")
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: AttachmentTooLargeException) {
                if (targetEpoch == selectedEpoch) push(false, "Datei zu groß. Erlaubt sind 20 MB je Datei.", isError = true)
            } catch (_: Exception) {
                if (targetEpoch == selectedEpoch) push(false, "Datei konnte nicht übernommen werden.", isError = true)
            } finally {
                --attachmentReads
            }
        }
    }

    fun removeAttachment(name: String) {
        anhaengselDaten.remove(name)
        anhaengsel.remove(name)
    }

    private suspend fun uploadAttachments(api: GitHubApi, repo: String, attachments: Map<String, ByteArray>): List<String> {
        if (attachments.isEmpty()) return emptyList()
        val branch = "dot-attachments-" + java.util.UUID.randomUUID().toString().replace("-", "")
        statusText = "Öffentlicher Ablagezweig wird geprüft"
        api.createPublicAttachmentBranch(repo, branch)
        push(false, "Bestätigte Dateien werden auf $repo im separaten Ablagezweig $branch bereitgestellt.")
        return attachments.entries.mapIndexed { index, (name, bytes) ->
            val safe = DevelopmentAttachment.safeName(name)
                ?: throw IllegalArgumentException("Dateiname nicht erlaubt")
            statusText = "Anhang ${index + 1} von ${attachments.size} wird hochgeladen"
            api.uploadAsset(repo, "docs/openhands/assets/${index + 1}-$safe", bytes, "dot: Auftragsanhang", branch)
        }
    }

    fun stop() {
        activeJob?.let {
            runUrl?.let { url -> push(false, "Abbruch angefordert. Lauf: $url") }
            it.cancel()
        }
    }

    fun mergePr(number: Int) {
        val repo = prScopes[number]?.takeIf { it == currentTargetRepo } ?: return
        if (busy) return
        val token = settings.token
        viewModelScope.launch {
            try {
                statusText = "Merge PR #$number"
                val result = GitHubApi { token }.mergePullRequest(repo, number)
                push(false, "PR #$number: $result")
            } catch (error: GitHubApi.ApiException) {
                push(false, "Merge fehlgeschlagen: ${error.message}", isError = true)
            } finally {
                statusText = "Bereit"
            }
        }
    }

    private fun handle(event: AutonomyEngine.Event, targetRepo: String) {
        when (event) {
            is AutonomyEngine.Event.Info -> push(false, event.text)
            is AutonomyEngine.Event.Workflow -> {
                val scope = liveWorkflow?.takeIf { it.projectRepo == targetRepo } ?: return
                liveWorkflow = scope.copy(
                    runId = event.id, state = event.status, conclusion = event.conclusion,
                    jobs = event.jobs.orEmpty(), stepsAvailable = !event.jobs.isNullOrEmpty(),
                )
                runUrl = WorkspaceLinks.run(scope.controlRepo, event.id)
            }
            is AutonomyEngine.Event.StepUpdate -> {
                statusText = event.step
                event.runUrl?.let { runUrl = it }
                push(false, "Schritt: ${event.step} (${translateState(event.state)})")
            }
            is AutonomyEngine.Event.PullFound -> {
                statusText = "PR #${event.number} gefunden"
                prScopes[event.number] = targetRepo
                push(
                    false,
                    "Draft-PR #${event.number} erstellt${event.changedFiles?.let { " mit $it geänderten Dateien" }.orEmpty()}.",
                    url = event.url,
                )
            }
            is AutonomyEngine.Event.Merged -> push(false, event.text)
            is AutonomyEngine.Event.Failure -> {
                lastFailed = true
                statusText = "Abgebrochen"
                liveWorkflow = liveWorkflow?.let { row ->
                    if (row.conclusion == null) row.copy(state = "Auftrag nicht bestätigt oder Verfolgung beendet") else row
                }
                event.runUrl?.let { runUrl = it }
                push(false, event.text, url = event.runUrl, isError = true)
            }
            AutonomyEngine.Event.Finished -> statusText = "Bereit"
        }
    }

    private fun translateState(state: String): String = when (state) {
        "success" -> "erfolgreich"
        "in_progress" -> "läuft"
        "queued" -> "wartet"
        "failure" -> "fehlgeschlagen"
        "skipped" -> "übersprungen"
        else -> state
    }

    private fun push(fromUser: Boolean, text: String, url: String? = null, isError: Boolean = false) {
        val time = SimpleDateFormat("HH:mm", Locale.GERMANY).format(Date())
        messages.add(ChatMessage(id = counter++, fromUser = fromUser, text = text, time = time, url = url, isError = isError))
    }
}
