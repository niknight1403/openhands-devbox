package dev.openhands.devbox.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Schmaler GitHub-REST-Client. Der Token wird nur im Authorization-Header verwendet
 * und taucht in keiner Meldung, keinem Log und keiner Ausnahme auf.
 */
class GitHubApi(private val tokenProvider: () -> String) {

    class ApiException(val code: Int, override val message: String) : Exception(message)

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .build()

    private val insightsClient = client.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .callTimeout(15, TimeUnit.SECONDS)
        .build()

    private val trackedMutationClient = client.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun request(path: String, method: String = "GET", body: JsonObject? = null): Request {
        val token = tokenProvider()
        if (token.isBlank()) throw ApiException(401, "Kein GitHub-Token hinterlegt.")
        val builder = Request.Builder()
            .url("https://api.github.com$path")
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
        val payload = body?.let { json.encodeToString(JsonObject.serializer(), it) }
        val requestBody = payload?.toRequestBody(jsonMedia)
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(requestBody ?: "".toRequestBody(jsonMedia))
            "PUT" -> builder.put(requestBody ?: "".toRequestBody(jsonMedia))
            "PATCH" -> builder.patch(requestBody ?: "".toRequestBody(jsonMedia))
            else -> throw ApiException(400, "Nicht unterstützte Methode $method")
        }
        return builder.build()
    }

    private suspend fun call(request: Request): String = withContext(Dispatchers.IO) {
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw ApiException(response.code, describeError(response.code, text))
            }
            text
        }
    }

    private fun describeError(code: Int, body: String): String {
        val message = runCatching {
            val element = json.parseToJsonElement(body)
            (element as? JsonObject)?.get("message")?.toString()?.trim('"').orEmpty()
        }.getOrDefault("")
        val hint = when (code) {
            401 -> "Token ungültig oder abgelaufen."
            403 -> "Keine Berechtigung. Benötigt wird ein Fine-grained Token mit Actions- und Pull-Request-Rechten."
            404 -> "Repository oder Workflow nicht gefunden. Prüfen Sie Owner, Repo und Workflow-Dateinamen."
            422 -> "GitHub hat die Anfrage abgelehnt (Eingaben oder Merge-Bedingungen)."
            else -> ""
        }
        return buildString {
            append("HTTP ").append(code)
            if (message.isNotBlank()) append(": ").append(message)
            if (hint.isNotBlank()) append(" – ").append(hint)
        }
    }

    /**
     * Read-only analysis: repository metadata and the default branch's root
     * directory names. No file body, workflow dispatch, or LLM call.
     */
    suspend fun repositoryInsights(fullName: String): RepositoryInsights {
        val requested = fullName.trim()
        val repoUrl = validatedRepoUrl(requested)
        val token = tokenProvider().trim()
        val metadata = insightObject(insightsGet(repoUrl, token))
        val canonical = metadata.stringValue("full_name")?.takeIf {
            it.equals(requested, ignoreCase = true) && WorkspaceLinks.repository(it) != null
        } ?: throw ApiException(502, "GitHub hat das ausgewählte Repository nicht eindeutig bestätigt.")
        val branch = metadata.stringValue("default_branch")?.takeIf { value ->
            isSafeRef(value)
        } ?: throw ApiException(502, "GitHub hat keinen gültigen Standardzweig gemeldet.")
        if ((metadata["archived"] as? JsonPrimitive)?.booleanOrNull == true) {
            return RepositoryInsightRules.analyze(canonical, branch, null, null, archived = true)
        }

        val rootUrl = repoUrl.newBuilder()
            .addPathSegment("contents")
            .addPathSegment("")
            .addQueryParameter("ref", branch)
            .build()
        val rawRoot = try {
            insightsGet(rootUrl, token)
        } catch (e: ApiException) {
            val probableEmpty = e.code == 409 || (e.code == 404 && (metadata["size"] as? JsonPrimitive)?.intOrNull == 0)
            if (probableEmpty) return RepositoryInsightRules.analyze(canonical, branch, null, null)
            throw e
        }
        val root = insightJson(rawRoot) as? JsonArray
            ?: throw ApiException(502, "GitHub hat keine gültige Root-Verzeichnisliste geliefert.")
        val files = mutableSetOf<String>()
        val folders = mutableSetOf<String>()
        root.forEach { element ->
            val entry = element as? JsonObject ?: return@forEach
            val name = entry.stringValue("name")?.takeIf { it.length in 1..255 && '/' !in it } ?: return@forEach
            when (entry.stringValue("type")) {
                "file" -> if (entry["submodule_git_url"] == null) files.add(name)
                "dir" -> folders.add(name)
            }
        }
        return RepositoryInsightRules.analyze(canonical, branch, files, folders)
    }

    private fun validatedRepoUrl(repo: String): HttpUrl {
        if (WorkspaceLinks.repository(repo) == null) throw ApiException(400, "Repository als owner/repo angeben.")
        return "https://api.github.com/".toHttpUrl().newBuilder()
            .addPathSegment("repos")
            .addPathSegments(repo)
            .build()
    }

    private fun isSafeRef(value: String): Boolean =
        value.isNotBlank() && value.length <= 255 &&
            value.split('/').none { it.isEmpty() || it == "." || it == ".." } &&
            value.none { it.isWhitespace() || it.isISOControl() || Character.getType(it) == Character.FORMAT.toInt() }

    private fun JsonObject.stringValue(key: String): String? =
        (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun insightJson(text: String) = runCatching { json.parseToJsonElement(text) }.getOrElse {
        throw ApiException(502, "GitHub-Metadaten konnten nicht gelesen werden.")
    }

    private fun insightObject(text: String): JsonObject = insightJson(text) as? JsonObject
        ?: throw ApiException(502, "GitHub hat keine gültigen Repository-Metadaten geliefert.")

    private suspend fun insightsGet(url: HttpUrl, token: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .apply { if (token.isNotEmpty()) header("Authorization", "Bearer $token") }
            .get()
            .build()
        insightsClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val hint = when (response.code) {
                    301, 302, 307, 308 -> "Repository verschoben. Bitte den aktuellen Namen eingeben."
                    401 -> "GitHub-Token ungültig oder abgelaufen."
                    403 -> "GitHub-Lesezugriff fehlt oder das API-Kontingent ist erreicht."
                    404 -> "Repository oder Root nicht gefunden. GitHub-Leserechte prüfen."
                    409 -> "GitHub meldet ein leeres oder nicht verfügbares Projekt."
                    429 -> "GitHub-API-Kontingent erreicht. Bitte später erneut versuchen."
                    else -> "Projektanalyse konnte nicht geladen werden."
                }
                throw ApiException(response.code, "HTTP ${response.code}: $hint")
            }
            val source = response.body?.source() ?: throw ApiException(502, "GitHub hat nicht geantwortet.")
            // A root listing is at most 1,000 entries. Bound decoding memory even for
            // an unexpected response; no fallback to file, archive, or recursive tree.
            if (source.request(2L * 1024 * 1024 + 1)) {
                throw ApiException(413, "GitHub-Verzeichnisliste zu groß für die begrenzte Analyse.")
            }
            source.readUtf8()
        }
    }

    suspend fun currentUser(): String =
        json.decodeFromString(GitHubUser.serializer(), call(request("/user"))).login

    /** Startet den OpenHands-Workflow. GitHub antwortet mit 204 ohne Run-ID. */
    suspend fun dispatch(
        controlRepo: String,
        workflowFile: String,
        ref: String,
        inputs: Map<String, String>,
    ) {
        val body = buildJsonObject {
            put("ref", ref)
            putJsonObject("inputs") { inputs.forEach { (key, value) -> put(key, value) } }
        }
        call(request("/repos/$controlRepo/actions/workflows/$workflowFile/dispatches", "POST", body))
    }

    /** Dispatch exactly once and use only the run ID returned by this response. */
    suspend fun dispatchTracked(
        controlRepo: String,
        workflowFile: String,
        ref: String,
        inputs: Map<String, String>,
    ): Long? {
        if (!WORKFLOW_FILENAME.matches(workflowFile) || !isSafeRef(ref)) {
            throw ApiException(400, "Ungültige Workflow-Datei oder Git-Referenz.")
        }
        val url = validatedRepoUrl(controlRepo).newBuilder()
            .addPathSegments("actions/workflows")
            .addPathSegment(workflowFile)
            .addPathSegment("dispatches")
            .build()
        val body = buildJsonObject {
            put("ref", ref)
            putJsonObject("inputs") { inputs.forEach { (key, value) -> put(key, value) } }
        }
        return dispatchRunId(trackedMutation(url, "POST", body, version = "2026-03-10"))
    }

    /**
     * Create one dedicated public branch for explicitly confirmed attachments.
     * The remote must prove both its identity and the default branch's commit.
     */
    suspend fun createPublicAttachmentBranch(repo: String, branch: String) {
        requireAttachmentBranch(branch)
        val token = tokenProvider().trim()
        if (token.isEmpty()) throw ApiException(401, "Kein GitHub-Token hinterlegt.")
        val repoUrl = validatedRepoUrl(repo)
        val metadata = insightObject(insightsGet(repoUrl, token))
        if (metadata.stringValue("full_name")?.equals(repo, ignoreCase = true) != true) {
            throw ApiException(502, "GitHub hat das ausgewählte Repository nicht eindeutig bestätigt.")
        }
        val privateFlag = metadata["private"] as? JsonPrimitive
        if (privateFlag == null || privateFlag.isString || privateFlag.booleanOrNull != false ||
            (metadata.containsKey("visibility") && metadata.stringValue("visibility") != "public")
        ) throw ApiException(403, "Dateianhänge nur in bestätigten öffentlichen Repositories verfügbar.")
        if ((metadata["archived"] as? JsonPrimitive)?.booleanOrNull == true) {
            throw ApiException(403, "Archiviertes Repository: kein Dateianhang möglich.")
        }
        val defaultRef = metadata.stringValue("default_branch")?.takeIf(::isSafeRef)
            ?: throw ApiException(502, "GitHub hat keinen gültigen Standardzweig gemeldet.")
        val refUrl = repoUrl.newBuilder().addPathSegments("git/ref/heads").addPathSegments(defaultRef).build()
        val ref = insightObject(insightsGet(refUrl, token))
        val commit = (ref["object"] as? JsonObject)?.stringValue("sha")?.takeIf(COMMIT_SHA::matches)
        if (ref.stringValue("ref") != "refs/heads/$defaultRef"
            || (ref["object"] as? JsonObject)?.stringValue("type") != "commit" || commit == null
        ) throw ApiException(502, "Der Kopf des Standardzweigs konnte nicht nachgewiesen werden.")
        val body = buildJsonObject {
            put("ref", "refs/heads/$branch")
            put("sha", commit)
        }
        val created = insightObject(trackedMutation(repoUrl.newBuilder().addPathSegments("git/refs").build(), "POST", body))
        if (created.stringValue("ref") != "refs/heads/$branch"
            || (created["object"] as? JsonObject)?.stringValue("sha") != commit
        ) throw ApiException(502, "GitHub hat den Anhang-Zweig nicht eindeutig bestätigt.")
    }

    /** Put only a single safe path on a dedicated branch and return a commit-pinned public link. */
    suspend fun uploadAsset(targetRepo: String, path: String, bytes: ByteArray, message: String, branch: String): String {
        requireAttachmentBranch(branch)
        if (!ATTACHMENT_PATH.matches(path) || bytes.size !in 1..MAX_ATTACHMENT_BYTES || message.length !in 1..200) {
            throw ApiException(400, "Ungültiger Anhang-Pfad, Größe oder Git-Meldung.")
        }
        val url = validatedRepoUrl(targetRepo).newBuilder().addPathSegment("contents").addPathSegments(path).build()
        val body = buildJsonObject {
            put("message", message)
            put("content", android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP))
            put("branch", branch)
        }
        val result = insightObject(trackedMutation(url, "PUT", body))
        val commit = (result["commit"] as? JsonObject)?.stringValue("sha")?.takeIf(COMMIT_SHA::matches)
            ?: throw ApiException(502, "GitHub hat keinen gültigen Anhang-Commit bestätigt.")
        return "https://raw.githubusercontent.com/$targetRepo/$commit/$path"
    }

    private fun requireAttachmentBranch(branch: String) {
        if (!ATTACHMENT_BRANCH.matches(branch)) throw ApiException(400, "Ungültiger Anhang-Zweig.")
    }

    private suspend fun trackedMutation(
        url: HttpUrl,
        method: String,
        body: JsonObject,
        version: String = "2022-11-28",
    ): String = withContext(Dispatchers.IO) {
        val token = tokenProvider().trim()
        if (token.isEmpty()) throw ApiException(401, "Kein GitHub-Token hinterlegt.")
        val request = Request.Builder()
            .url(url)
            .method(method, json.encodeToString(JsonObject.serializer(), body).toRequestBody(jsonMedia))
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", version)
            .header("Authorization", "Bearer $token")
            .build()
        trackedMutationClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw ApiException(response.code, "GitHub hat die Aktion nicht bestätigt (HTTP ${response.code}).")
            }
            val source = response.body?.source() ?: return@use ""
            if (source.request(64L * 1024 + 1)) {
                throw ApiException(502, "GitHub-Antwort zu groß für die Aktionsbestätigung.")
            }
            source.readUtf8()
        }
    }

    /** Liest eine Textdatei aus einem Repository-Zweig (z. B. Projektgedächtnis). */
    suspend fun readRepositoryFile(repository: String, path: String, ref: String = "main"): String {
        val safePath = path.split("/").joinToString("/") { java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
        val safeRef = java.net.URLEncoder.encode(ref, "UTF-8")
        val response = json.parseToJsonElement(
            call(request("/repos/$repository/contents/$safePath?ref=$safeRef"))
        ) as? JsonObject ?: throw ApiException(502, "GitHub hat keinen gültigen Dateiinhalt geliefert.")
        val encoded = response["content"]?.jsonPrimitive?.content
            ?: throw ApiException(502, "Die Datei enthält keinen lesbaren Inhalt.")
        return runCatching {
            android.util.Base64.decode(encoded.replace("\n", ""), android.util.Base64.DEFAULT)
                .toString(Charsets.UTF_8)
        }.getOrElse { throw ApiException(502, "Der Dateiinhalt konnte nicht dekodiert werden.") }
    }

    /** Sucht den Run, der nach dem Absenden entstanden ist. */
    suspend fun findRunAfter(controlRepo: String, workflowFile: String, dispatchedAtMillis: Long): WorkflowRun? {
        val runs = json.decodeFromString(
            WorkflowRunsResponse.serializer(),
            call(request("/repos/$controlRepo/actions/workflows/$workflowFile/runs?event=workflow_dispatch&per_page=10")),
        ).workflowRuns
        // Never attach the UI to an unrelated older run when the dispatch
        // has not appeared yet. If several runs start in the same window,
        // prefer the newest candidate instead of the earliest stale one.
        return runs
            .mapNotNull { run -> parseIso(run.createdAt)?.let { run to it } }
            .filter { (_, created) -> created >= dispatchedAtMillis - 15_000 }
            .maxByOrNull { (_, created) -> created }
            ?.first
    }

    /** Liefert die neuesten echten Actions-Läufe des Steuer-Repositories. */
    suspend fun recentRuns(controlRepo: String, limit: Int = 8): List<WorkflowRun> =
        json.decodeFromString(
            WorkflowRunsResponse.serializer(),
            call(request("/repos/$controlRepo/actions/runs?per_page=${limit.coerceIn(1, 20)}")),
        ).workflowRuns

    suspend fun run(controlRepo: String, runId: Long): WorkflowRun =
        json.decodeFromString(WorkflowRun.serializer(), call(request("/repos/$controlRepo/actions/runs/$runId")))

    suspend fun runJobs(controlRepo: String, runId: Long): List<Job> =
        json.decodeFromString(
            JobsResponse.serializer(),
            call(request("/repos/$controlRepo/actions/runs/$runId/jobs?per_page=5")),
        ).jobs

    suspend fun cancelRun(controlRepo: String, runId: Long) {
        runCatching { call(request("/repos/$controlRepo/actions/runs/$runId/force-cancel", "POST")) }
    }

    suspend fun findPullRequest(targetRepo: String, branch: String): PullRequest? {
        val pulls = json.decodeFromString(
            ListSerializerHolder.pulls,
            call(request("/repos/$targetRepo/pulls?state=all&sort=created&direction=desc&per_page=30")),
        )
        return pulls.firstOrNull { it.head?.ref == branch }
    }

    suspend fun pullRequest(targetRepo: String, number: Int): PullRequest =
        json.decodeFromString(PullRequest.serializer(), call(request("/repos/$targetRepo/pulls/$number")))

    suspend fun markReadyForReview(targetRepo: String, number: Int) {
        val body = buildJsonObject { put("draft", false) }
        call(request("/repos/$targetRepo/pulls/$number", "PATCH", body))
    }

    suspend fun mergePullRequest(targetRepo: String, number: Int, method: String = "squash"): String {
        val body = buildJsonObject { put("merge_method", method) }
        val response = call(request("/repos/$targetRepo/pulls/$number/merge", "PUT", body))
        val merged = runCatching {
            val element = json.parseToJsonElement(response) as JsonObject
            element["merged"]?.toString()?.toBoolean() ?: false
        }.getOrDefault(false)
        if (!merged) {
            throw ApiException(409, "GitHub hat den Merge nicht bestätigt.")
        }
        return "squash-Merge ausgeführt"
    }

    private fun parseIso(value: String?): Long? {
        if (value.isNullOrBlank()) return null
        return runCatching {
            val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            format.timeZone = TimeZone.getTimeZone("UTC")
            format.parse(value)?.time
        }.getOrNull()
    }

    companion object {
        private val WORKFLOW_FILENAME = Regex("(?:[A-Za-z0-9_-][A-Za-z0-9._-]{0,150}\\.ya?ml|[0-9]{1,20})")
        private val ATTACHMENT_BRANCH = Regex("dot-attachments-[a-f0-9]{32}")
        private val ATTACHMENT_PATH = Regex("docs/openhands/assets/[A-Za-z0-9_-][A-Za-z0-9._-]{0,159}")
        private val COMMIT_SHA = Regex("[0-9a-f]{40}")
        private const val MAX_ATTACHMENT_BYTES = 20 * 1024 * 1024

        fun currentIsoUtc(): String {
            val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            format.timeZone = TimeZone.getTimeZone("UTC")
            return format.format(Date())
        }
    }
}

/** Do not infer identity from timestamps, URLs, another field, or a string. */
internal fun dispatchRunId(response: String): Long? = runCatching {
    val body = Json.parseToJsonElement(response) as? JsonObject ?: return@runCatching null
    (body["workflow_run_id"] as? JsonPrimitive)?.takeUnless { it.isString }
        ?.longOrNull?.takeIf { it > 0 }
}.getOrNull()

private object ListSerializerHolder {
    val pulls = kotlinx.serialization.builtins.ListSerializer(PullRequest.serializer())
}
