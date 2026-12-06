package dev.openhands.devbox.data

import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicInteger

/**
 * Führt einen Auftrag vollständig durch: Workflow starten, Lauf verfolgen,
 * Draft-PR finden, optional als bereit markieren und mergen, dann optional
 * einen Folgeauftrag starten.
 *
 * Der Agent selbst läuft in GitHub Actions; die App ist die Steuer- und
 * Kontrollfläche und zeigt ausschließlich echte Pipeline-Zustände an.
 */
class AutonomyEngine(private val api: GitHubApi) {

    sealed class Event {
        data class Info(val text: String) : Event()
        data class Workflow(
            val id: Long,
            val status: String,
            val conclusion: String?,
            val jobs: List<Job>?,
        ) : Event()
        data class StepUpdate(val step: String, val state: String, val runUrl: String?) : Event()
        data class PullFound(val number: Int, val url: String, val changedFiles: Int?) : Event()
        data class Merged(val text: String) : Event()
        data class Failure(val text: String, val runUrl: String? = null) : Event()
        data object Finished : Event()
    }

    data class Request(
        val settings: Settings,
        val task: String,
        val iteration: Int,
        val iterations: Int,
        /** Rohadressen mitgegebener Dateien, Fotos und Videos. */
        val assets: List<String> = emptyList(),
    )

    private val pollMillis = 15_000L
    private val maxTicks = 320 // etwa 80 Minuten je Durchlauf

    suspend fun execute(request: Request, emit: suspend (Event) -> Unit) {
        val settings = request.settings
        val slug = System.currentTimeMillis().toString()
        val branch = "agent/app-$slug"

        emit(Event.Info("Auftrag angenommen. Durchlauf ${request.iteration} von ${request.iterations}."))
        val gewaehltesProjekt = Projects.findBySlug(settings.project)
        val targetRepo = Projects.targetRepoFor(gewaehltesProjekt, settings.targetRepo)
        if (gewaehltesProjekt != null) {
            emit(
                Event.Info(
                    "Projekt: ${gewaehltesProjekt.label} (${gewaehltesProjekt.slug}). " +
                        "Ziel: ${gewaehltesProjekt.targetShort}. Profil: ${settings.profile}.",
                ),
            )
        } else {
            emit(Event.Info("Zielprojekt: ${settings.targetRepo}. Profil: ${settings.profile}."))
        }

        val inputs = buildMap {
            put("task", request.task)
            put("profile", settings.profile)
            put("model", settings.model)
            // Der Workflow akzeptiert nur freigegebene Kurznamen, die API braucht owner/repo.
            // Ein Projekt bestimmt sein Zielrepository selbst; der Kurzname kommt aus der Liste.
            put("target", gewaehltesProjekt?.targetShort ?: settings.targetRepo.substringAfterLast('/'))
            put("client_run", slug)
            if (gewaehltesProjekt != null) {
                put("project", gewaehltesProjekt.slug)
            }
            if (request.assets.isNotEmpty()) {
                put("assets", request.assets.joinToString("\n"))
            }
        }

        val runId = try {
            api.dispatchTracked(settings.controlRepoFullName, settings.workflowFile, "main", inputs)
        } catch (error: GitHubApi.ApiException) {
            emit(Event.Failure("Start fehlgeschlagen: ${error.message}"))
            return
        }

        if (runId == null || runId <= 0) {
            emit(Event.Failure("GitHub hat keine eindeutige Lauf-ID zurückgegeben. Der Auftrag könnte gestartet sein. Prüfe GitHub; nicht erneut senden."))
            return
        }
        val runUrl = WorkspaceLinks.run(settings.controlRepoFullName, runId)
        emit(Event.Workflow(runId, "Übermittelt; warte auf GitHub-Status", null, null))
        emit(Event.Info("GitHub-Lauf $runId zugeordnet. Branch: $branch."))
        val lastStep = AtomicInteger(0)
        var tick = 0
        var conclusion: String? = null

        while (tick < maxTicks) {
            delay(pollMillis)
            tick++
            val current = try {
                api.run(settings.controlRepoFullName, runId)
            } catch (error: GitHubApi.ApiException) {
                if (error.code == 404 && tick < 4) continue
                emit(Event.Failure("Statusabfrage fehlgeschlagen (HTTP ${error.code}).", runUrl))
                return
            }
            if (current.id != runId) {
                emit(Event.Failure("GitHub meldet eine abweichende Lauf-ID. Die App verfolgt diesen Lauf nicht weiter.", runUrl))
                return
            }
            val jobs = try {
                api.runJobs(settings.controlRepoFullName, runId)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            emit(Event.Workflow(runId, current.status ?: "unbekannt", current.conclusion, jobs))
            if (current.status != "completed") {
                if (jobs != null) reportStep(jobs, lastStep, runUrl, emit)
                continue
            }
            conclusion = current.conclusion
            break
        }

        if (conclusion == null) {
            emit(Event.Failure("Zeitlimit erreicht. Der Lauf läuft weiter, die App verfolgt ihn nicht mehr.", runUrl))
            return
        }

        if (conclusion != "success") {
            emit(
                Event.Failure(
                    "Lauf mit Ergebnis '$conclusion' beendet. Die Action-Logs nennen den Grund; sensible Rohlogs bleiben dort.",
                    runUrl,
                ),
            )
            return
        }

        emit(Event.Info("Lauf erfolgreich beendet. Ich suche den Draft-PR."))
        val pull = awaitPull(targetRepo, branch)
        if (pull == null) {
            emit(Event.Info("Kein offener Pull Request gefunden. Möglicherweise waren keine Änderungen nötig."))
            return
        }

        emit(Event.PullFound(pull.number, pull.htmlUrl.orEmpty(), pull.changedFiles))

        if (!settings.autoMerge) {
            emit(Event.Info("Autonomer Merge ist aus. PR ${pull.number} wartet auf Ihre Prüfung."))
            return
        }

        try {
            api.markReadyForReview(targetRepo, pull.number)
        } catch (error: GitHubApi.ApiException) {
            emit(Event.Failure("PR ${pull.number} konnte nicht zur Prüfung freigegeben werden: ${error.message}", pull.htmlUrl))
            return
        }
        emit(Event.Info("PR ${pull.number} als bereit markiert. Prüfe Mergebarkeit."))

        val mergeState = awaitMergeable(targetRepo, pull.number)
        if (
            mergeState?.state != "open" ||
            mergeState.draft ||
            mergeState.mergeable != true ||
            mergeState.mergeableState != "clean"
        ) {
            val details = mergeState?.let {
                "state=${it.state}, draft=${it.draft}, mergeable=${it.mergeable}, mergeable_state=${it.mergeableState ?: "unbekannt"}"
            } ?: "GitHub-Mergezustand nicht rechtzeitig verfügbar"
            emit(Event.Failure("PR ${pull.number} wird nicht automatisch gemergt: ${details}. Erforderlich ist ein offener, nicht-draft PR mit mergeable_state=clean.", pull.htmlUrl))
            return
        }

        val result = try {
            api.mergePullRequest(targetRepo, pull.number)
        } catch (error: GitHubApi.ApiException) {
            emit(Event.Failure("Merge abgelehnt: ${error.message}", pull.htmlUrl))
            return
        }
        emit(Event.Merged("PR ${pull.number}: $result"))
    }

    private suspend fun awaitPull(targetRepo: String, branch: String): PullRequest? {
        repeat(8) {
            val pull = runCatching { api.findPullRequest(targetRepo, branch) }.getOrNull()
            if (pull != null) return pull
            delay(7_500)
        }
        return null
    }

    private suspend fun awaitMergeable(targetRepo: String, number: Int): PullRequest? {
        repeat(8) {
            val pull = runCatching { api.pullRequest(targetRepo, number) }.getOrNull()
            if (pull?.mergeable != null && !pull.mergeableState.isNullOrBlank() && pull.mergeableState != "unknown") return pull
            delay(7_500)
        }
        return null
    }

    private suspend fun reportStep(
        jobs: List<Job>,
        lastIndex: AtomicInteger,
        runUrl: String?,
        emit: suspend (Event) -> Unit,
    ) {
        val activeJob = jobs.firstOrNull { job -> job.steps.any { it.status == "in_progress" } }
        val job = activeJob ?: jobs.lastOrNull { candidate -> candidate.steps.any { it.conclusion == "success" } } ?: return
        val step = job.steps.lastOrNull { it.status == "in_progress" }
            ?: job.steps.lastOrNull { it.conclusion == "success" } ?: return
        val state = step.conclusion ?: step.status ?: "unbekannt"
        val key = listOf(job.id, step.number, state).hashCode()
        if (key == lastIndex.getAndSet(key)) return
        emit(Event.StepUpdate(step.name.take(140), state, runUrl))
    }
}
