package dev.openhands.devbox.ui

import android.net.Uri
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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

    LaunchedEffect(messages.size, showSuggestions) {
        if (!showSuggestions && messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    val palette = MaterialTheme.colorScheme
    Scaffold(
        containerColor = palette.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.background),
                navigationIcon = {
                    Box(Modifier.padding(start = 16.dp, end = 6.dp).size(40.dp), contentAlignment = Alignment.Center) {
                        OrbitSurface(Modifier.fillMaxSize(), busy, compact = true)
                    }
                },
                title = {
                    Column {
                        Text(
                            "Dot Studio",
                            fontFamily = FontFamily.Serif,
                            fontSize = 26.sp,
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
            if (!showSuggestions) Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .background(palette.surface, RoundedCornerShape(24.dp))
                    .border(1.dp, palette.primary.copy(alpha = 0.26f), RoundedCornerShape(24.dp))
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    var profilesOpen by remember { mutableStateOf(false) }
                    Box(Modifier.weight(1f)) {
                        TextButton(onClick = { profilesOpen = true }, enabled = !busy) {
                            Text("Profil · ${if (profile == "swarm") "Swarm" else profile} ▾")
                        }
                        DropdownMenu(expanded = profilesOpen, onDismissRequest = { profilesOpen = false }) {
                            profiles.forEach { entry ->
                                DropdownMenuItem(text = { Text(if (entry == "swarm") "Swarm" else entry) }, onClick = {
                                    profilesOpen = false
                                    onProfileChange(entry)
                                })
                            }
                        }
                    }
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        modifier = Modifier.size(48.dp).semantics { contentDescription = "Datei anhängen" },
                        contentPadding = PaddingValues(0.dp),
                        onClick = { dateiAuswahl.launch("*/*") },
                        enabled = !busy,
                    ) { Text("+", fontSize = 26.sp) }
                    Spacer(Modifier.size(8.dp))
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp, max = 160.dp),
                        shape = RoundedCornerShape(18.dp),
                        placeholder = { Text("Nachricht …") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submitDraft() }),
                        maxLines = 5,
                    )
                    Spacer(Modifier.size(8.dp))
                    if (busy) {
                        OutlinedButton(onClick = onStop) { Text("Stop") }
                    } else {
                        Button(onClick = ::submitDraft, enabled = canSend,
                            modifier = Modifier.size(48.dp).semantics { contentDescription = "Senden" },
                            contentPadding = PaddingValues(0.dp)) { Text("↑", fontSize = 24.sp) }
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            if (!showSuggestions) OrbitSurface(Modifier.matchParentSize(), busy)
            Column(modifier = Modifier.fillMaxSize()) {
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
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)
                    .background(palette.surface, RoundedCornerShape(22.dp)).padding(3.dp)) {
                    listOf("Chat", "Workspace").forEachIndexed { index, label ->
                        val selected = showSuggestions == (index == 1)
                        Tab(selected = selected, onClick = { showSuggestions = index == 1 },
                            modifier = Modifier.weight(1f).background(
                                if (selected) palette.primaryContainer else Color.Transparent, RoundedCornerShape(19.dp)),
                            selectedContentColor = palette.onPrimaryContainer,
                            unselectedContentColor = palette.onSurfaceVariant,
                            text = { Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) })
                    }
                }
            }
            HorizontalDivider()
            if (showSuggestions) {
                val analysisScroll = rememberScrollState()
                Column(
                    Modifier.fillMaxWidth().weight(1f).verticalScroll(analysisScroll)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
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
                    TextButton(onClick = onOpenSettings) { Text("GitHub-Zugang verwalten") }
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
            if (!showSuggestions && profile == "swarm") {
                Text(
                    "Swarm nutzt auf GitHub mehrere feste Rollen nacheinander. Der Lauf startet erst mit Senden.",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                .background(container, RoundedCornerShape(20.dp, 20.dp, if (isUser) 4.dp else 20.dp, if (isUser) 20.dp else 4.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(if (isUser) "Du" else "Dot", style = MaterialTheme.typography.labelMedium, color = contentColor, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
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

/** A projected, pleated sphere. Only an active run moves the contours. */
@Composable
private fun OrbitSurface(modifier: Modifier, active: Boolean, compact: Boolean = false) {
    val accent = MaterialTheme.colorScheme.primary
    val light = MaterialTheme.colorScheme.tertiary
    val phase = if (active) {
        val transition = rememberInfiniteTransition(label = "Agentenaktivität")
        transition.animateFloat(0f, 6.283185f,
            infiniteRepeatable(tween(10000, easing = LinearEasing)), label = "Orbit").value
    } else 0f
    Canvas(modifier) {
        val radius = if (compact) size.minDimension * 0.39f else minOf(size.width * 0.53f, size.height * 0.42f)
        if (radius <= 0f) return@Canvas
        val origin = if (compact) center else Offset(size.width * 0.80f, size.height * 0.80f)
        drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = if (compact) 0.45f else 0.16f),
            Color.Transparent), origin, radius * 1.65f), radius * 1.65f, origin)
        val rings = if (compact) 12 else 35
        for (ring in 1 until rings) {
            val latitude = Math.PI * ring / rings
            val path = Path()
            for (step in 0..96) {
                val angle = 2 * Math.PI * step / 96
                val ripple = 1 + 0.12 * sin(3 * angle + 2 * latitude + phase)
                val x = sin(latitude) * cos(angle) * ripple
                val y = cos(latitude) * 0.74 + sin(latitude) * sin(angle) * 0.32 * ripple
                val px = origin.x + radius * (x * 0.92 + y * 0.38).toFloat()
                val py = origin.y + radius * (y * 0.92 - x * 0.38).toFloat()
                if (step == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            drawPath(path, (if (ring < rings / 2) light else accent)
                .copy(alpha = if (compact) 0.9f else 0.29f), style = Stroke(if (compact) 0.7.dp.toPx() else 0.8.dp.toPx()))
        }
    }
}
