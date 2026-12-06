package dev.openhands.devbox.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.openhands.devbox.data.RepositorySuggestion

private val profiles = listOf("superagent", "swarm", "implementer", "frontend", "security", "quality")

private data class PublicAttachmentDraft(val task: String, val names: List<String>)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    messages: List<ChatMessage>,
    busy: Boolean,
    statusText: String,
    runUrl: String?,
    profile: String,
    autoMerge: Boolean,
    onProfileChange: (String) -> Unit,
    onAutoMergeChange: (Boolean) -> Unit,
    onSend: (String) -> Unit,
    attachments: List<String>,
    onAttach: (Uri) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onStop: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenLiveApp: () -> Unit,
    onOpenDashboard: () -> Unit,
    onMerge: (Int) -> Unit,
    projectRepo: String = "",
    analysisStatus: String = "",
    suggestions: List<RepositorySuggestion> = emptyList(),
    onAnalyzeProject: () -> Unit = {},
    onOpenWorkflow: () -> Unit = {},
    onSendWithPublicAttachments: ((String) -> Unit)? = null,
    canDevelop: Boolean = true,
) {
    var draft by rememberSaveable(projectRepo) { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }
    var showSuggestions by rememberSaveable(projectRepo) { mutableStateOf(false) }
    var pendingPublicDraft by remember(projectRepo) { mutableStateOf<PublicAttachmentDraft?>(null) }
    val canSend = canDevelop && draft.isNotBlank() && (attachments.isEmpty() ||
        (projectRepo.isNotBlank() && onSendWithPublicAttachments != null))

    fun submitDraft() {
        if (busy || !canSend) return
        if (attachments.isNotEmpty()) {
            pendingPublicDraft = PublicAttachmentDraft(draft, attachments.toList())
            return
        }
        onSend(draft)
        draft = ""
    }
    // Dateien, Fotos und Videos direkt vom Gerät; die App laedt sie danach
    // ins Zielprojekt und gibt die Adressen an den Lauf weiter.
    val dateiAuswahl = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onAttach(uri)
    }
    val listState = rememberLazyListState()
    val uriHandler = LocalUriHandler.current

    LaunchedEffect(projectRepo, suggestions.isNotEmpty()) {
        if (suggestions.isNotEmpty()) showSuggestions = true
    }
    LaunchedEffect(messages.size, showSuggestions) {
        if (!showSuggestions && messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Dot Entwicklungs-Chat",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = statusText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    Box {
                        TextButton(onClick = { menuOpen = true }) { Text("Menü") }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(text = { Text("Zentrale") }, onClick = {
                                menuOpen = false
                                onOpenDashboard()
                            })
                            DropdownMenuItem(text = { Text("Live-App") }, onClick = {
                                menuOpen = false
                                onOpenLiveApp()
                            })
                            if (runUrl != null) DropdownMenuItem(text = { Text("GitHub-Lauf öffnen") }, onClick = {
                                menuOpen = false
                                uriHandler.openUri(runUrl)
                            })
                            DropdownMenuItem(text = { Text("Einstellungen") }, onClick = {
                                menuOpen = false
                                onOpenSettings()
                            })
                        }
                    }
                },
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (profile == "swarm") "Profil: Swarm · nacheinander" else "Profil: $profile",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(if (profile == "swarm") "Nur Draft-PR" else "Autonom",
                        style = MaterialTheme.typography.labelMedium)
                    Switch(
                        checked = autoMerge && profile != "swarm",
                        onCheckedChange = onAutoMergeChange,
                        enabled = !busy && profile != "swarm",
                    )
                }
                if (attachments.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        attachments.forEach { name ->
                            FilterChip(
                                selected = true,
                                onClick = { onRemoveAttachment(name) },
                                label = {
                                    Text(
                                        "$name ×",
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 180.dp),
                                    )
                                },
                                enabled = !busy,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    OutlinedButton(
                        onClick = { dateiAuswahl.launch("*/*") },
                        enabled = !busy,
                    ) { Text("Datei") }
                    Spacer(Modifier.size(8.dp))
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp, max = 160.dp),
                        placeholder = { Text("Was soll gebaut oder repariert werden?") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submitDraft() }),
                        maxLines = 5,
                    )
                    Spacer(Modifier.size(8.dp))
                    if (busy) {
                        OutlinedButton(onClick = onStop) { Text("Stop") }
                    } else {
                        Button(onClick = ::submitDraft, enabled = canSend) { Text("Senden") }
                    }
                }
            }
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = if (projectRepo.isBlank()) "Kein Projekt geladen" else projectRepo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (!canDevelop) Text("Nur Analyse: Entwicklung ist für dieses Repository nicht freigegeben.",
                    style = MaterialTheme.typography.bodySmall)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenProjects, enabled = !busy, modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 7.dp),
                    ) { Text("Projekt laden") }
                    OutlinedButton(
                        onClick = onOpenWorkflow, modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 7.dp),
                    ) { Text("Live-Workflow") }
                }
                TextButton(onClick = { showSuggestions = !showSuggestions }) {
                    Text(when {
                        showSuggestions -> "Vorschläge ausblenden"
                        suggestions.isNotEmpty() -> "Projektvorschläge ansehen (${suggestions.size})"
                        else -> "Projektvorschläge ansehen"
                    })
                }
            }
            HorizontalDivider()
            if (showSuggestions) {
                val analysisScroll = rememberScrollState()
                Column(
                    Modifier.fillMaxWidth().weight(1f).verticalScroll(analysisScroll)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    RepositoryAnalysisCard(
                        projectLoaded = projectRepo.isNotBlank(),
                        status = analysisStatus,
                        suggestions = suggestions,
                        busy = busy,
                        onAnalyze = onAnalyzeProject,
                        onUseDraft = { text ->
                            if (!busy && text.isNotBlank()) {
                                draft = if (draft.isBlank()) text else draft.trimEnd() + "\n\n" + text
                                showSuggestions = false
                            }
                        },
                    )
                }
            } else LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(messages, key = { it.id }) { message ->
                    MessageBubble(message, onOpen = { url -> uriHandler.openUri(url) }, onMerge = onMerge)
                }
            }
            HorizontalDivider()
            if (profile == "swarm") {
                Text(
                    "Swarm nutzt auf GitHub mehrere feste Rollen nacheinander. Der Lauf startet erst mit Senden.",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                profiles.forEach { entry ->
                    FilterChip(
                        selected = entry == profile,
                        onClick = { onProfileChange(entry) },
                        label = { Text(if (entry == "swarm") "Swarm" else entry, style = MaterialTheme.typography.labelSmall) },
                        enabled = !busy,
                    )
                }
            }
        }
    }

    val pending = pendingPublicDraft
    if (pending != null) {
        val unchanged = !busy && pending.names == attachments && pending.task == draft
        AlertDialog(
            onDismissRequest = { pendingPublicDraft = null },
            title = { Text("Dateien öffentlich senden?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ziel: $projectRepo", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Beim Senden werden ${pending.names.size} Dateien auf einem separaten, " +
                            "öffentlichen GitHub-Branch in diesem Projekt gespeichert. Der bestehende main-Branch bleibt unverändert.",
                    )
                    Text("Keine vertraulichen Dateien, Zugangsdaten oder privaten Inhalte hochladen.")
                    if (!unchanged) Text("Der Entwurf oder die Anhänge haben sich geändert. Bitte erneut prüfen.",
                        color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = unchanged && onSendWithPublicAttachments != null,
                    onClick = {
                        if (unchanged) onSendWithPublicAttachments?.invoke(pending.task)
                        pendingPublicDraft = null
                        // Keep the text until the asynchronous upload/dispatch has a result.
                    },
                ) { Text("Öffentlich senden") }
            },
            dismissButton = {
                TextButton(onClick = { pendingPublicDraft = null }) { Text("Abbrechen") }
            },
        )
    }
}

@Composable
private fun RepositoryAnalysisCard(
    projectLoaded: Boolean,
    status: String,
    suggestions: List<RepositorySuggestion>,
    busy: Boolean,
    onAnalyze: () -> Unit,
    onUseDraft: (String) -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Repository-Analyse", style = MaterialTheme.typography.titleMedium)
            Text(
                if (projectLoaded) status.ifBlank { "Noch keine Analyse für dieses Projekt." }
                else "Lade zuerst ein Repository.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "Die Analyse liest das Projekt. Ein Vorschlag füllt nur deinen Entwurf; nichts wird automatisch gesendet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = onAnalyze,
                enabled = projectLoaded && !busy,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Repository analysieren") }
            if (projectLoaded) suggestions.groupBy { it.category }.forEach { (category, entries) ->
                HorizontalDivider()
                Text(category, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                entries.forEach { suggestion ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(suggestion.title, style = MaterialTheme.typography.titleSmall)
                        Text(suggestion.detail, style = MaterialTheme.typography.bodySmall)
                        TextButton(
                            onClick = { onUseDraft(suggestion.draft) },
                            enabled = !busy && suggestion.draft.isNotBlank(),
                        ) { Text("In Entwurf übernehmen") }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessage, onOpen: (String) -> Unit, onMerge: (Int) -> Unit) {
    val isUser = message.fromUser
    val container = when {
        isUser -> MaterialTheme.colorScheme.primary
        message.isError -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val contentColor = when {
        isUser -> MaterialTheme.colorScheme.onPrimary
        message.isError -> MaterialTheme.colorScheme.onError
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .background(container, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(text = message.text, color = contentColor, style = MaterialTheme.typography.bodyMedium)
            if (message.url != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Öffnen",
                    color = contentColor,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.clickable { onOpen(message.url) },
                )
            }
            val prNumber = Regex("#(\\d+)").find(message.text)?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (!isUser && prNumber != null && message.text.contains("Draft-PR")) {
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = { onMerge(prNumber) }) { Text("Jetzt mergen", style = MaterialTheme.typography.labelSmall) }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = message.time,
                color = contentColor.copy(alpha = 0.6f),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}
