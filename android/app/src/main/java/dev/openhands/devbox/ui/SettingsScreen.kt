package dev.openhands.devbox.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import dev.openhands.devbox.data.Projects
import dev.openhands.devbox.data.Settings
import dev.openhands.devbox.data.WorkspaceLinks

private val profileOptions = listOf("superagent", "swarm", "implementer", "frontend", "security", "quality")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: Settings,
    connectionCheck: String?,
    onSave: (Settings) -> Unit,
    onTest: (Settings) -> Unit,
    onBack: () -> Unit,
) {
    var token by remember(settings.token) { mutableStateOf(settings.token) }
    var controlOwner by remember(settings.controlOwner) { mutableStateOf(settings.controlOwner) }
    var controlRepo by remember(settings.controlRepo) { mutableStateOf(settings.controlRepo) }
    var workflowFile by remember(settings.workflowFile) { mutableStateOf(settings.workflowFile) }
    var project by remember(settings.project) { mutableStateOf(settings.project) }
    var targetRepo by remember(settings.targetRepo) { mutableStateOf(settings.targetRepo) }
    var profile by remember(settings.profile) { mutableStateOf(settings.profile) }
    var model by remember(settings.model) { mutableStateOf(settings.model) }
    var livePreviewUrl by remember(settings.livePreviewUrl) { mutableStateOf(settings.livePreviewUrl) }
    var dotCanvasUrl by remember(settings.dotCanvasUrl) { mutableStateOf(settings.dotCanvasUrl) }
    val validCanvas = dotCanvasUrl.isBlank() || WorkspaceLinks.canvas(dotCanvasUrl) != null
    var autoMerge by remember(settings.autoMerge) { mutableStateOf(settings.autoMerge) }
    var autoIterate by remember(settings.autoIterate) { mutableStateOf(settings.autoIterate) }
    var maxIterations by remember(settings.maxIterations) { mutableStateOf(settings.maxIterations) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Einstellungen") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Zurück") } },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Ohne GitHub starten", style = MaterialTheme.typography.titleMedium)
            Text("Dot-Chat → Workspace → Projekt laden → Lokale Projekte öffnen. Für lokale Webseiten mit Editor und Vorschau brauchst du kein Konto. Öffentliche GitHub-Projekte kannst du ohne Token analysieren.")
            Text("GitHub für Entwicklungsaufträge", style = MaterialTheme.typography.titleMedium)
            Text(
                "Fine-grained Token mit Zugriff auf Steuer- und Zielrepository. Benötigte Rechte: Actions (read/write), Contents (read/write), Pull requests (read/write). Der Token wird verschlüsselt auf dem Gerät gespeichert.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
            TextButton(onClick = { uriHandler.openUri("https://github.com/settings/personal-access-tokens/new") }) {
                Text("Token bei GitHub erstellen")
            }
            Text("Wähle die benötigten Repositories und ein Ablaufdatum. Trage den Token hier ein und tippe auf „Token prüfen“. Bei HTTP 401 erneuere den Token. Das Steuer-Repository enthält den Workflow, das Ziel-Repository dein Projekt.")
            OutlinedTextField(
                value = token,
                onValueChange = { token = it },
                label = { Text("GitHub-Token") },
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    enabled = validCanvas,
                    onClick = {
                        onTest(
                            settings.copy(
                                token = token.trim(),
                                controlOwner = controlOwner.trim(),
                                controlRepo = controlRepo.trim(),
                                workflowFile = workflowFile.trim(),
                                project = project,
                                targetRepo = targetRepo.trim(),
                                profile = profile,
                                model = model.trim(),
                                livePreviewUrl = livePreviewUrl.trim(),
                                dotCanvasUrl = WorkspaceLinks.canvas(dotCanvasUrl).orEmpty(),
                                autoMerge = autoMerge,
                                autoIterate = autoIterate,
                                maxIterations = maxIterations,
                            ),
                        )
                    },
                ) { Text("Token prüfen") }
                if (connectionCheck != null) {
                    Text(connectionCheck, style = MaterialTheme.typography.bodySmall)
                }
            }

            Spacer(Modifier.height(4.dp))
            Text("Steuerung", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = controlOwner,
                onValueChange = { controlOwner = it },
                label = { Text("Owner des Steuer-Repos") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            OutlinedTextField(
                value = controlRepo,
                onValueChange = { controlRepo = it },
                label = { Text("Steuer-Repo") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            OutlinedTextField(
                value = workflowFile,
                onValueChange = { workflowFile = it },
                label = { Text("Workflow-Datei") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            OutlinedTextField(
                value = targetRepo,
                onValueChange = { targetRepo = it },
                label = { Text("Zielprojekt (owner/repo)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            Spacer(Modifier.height(4.dp))
            Text("Projekt", style = MaterialTheme.typography.titleMedium)
            Text(
                "Ein Projekt bringt seinen Auftrag und sein Zielrepository aus der Devbox mit. Ist eines gewählt, gilt es statt des Zielfeldes oben.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = project.isBlank(),
                    onClick = { project = "" },
                    label = { Text("kein Projekt", style = MaterialTheme.typography.labelSmall) },
                )
                Projects.alle.forEach { eintrag ->
                    FilterChip(
                        selected = project == eintrag.slug,
                        onClick = { project = eintrag.slug },
                        label = { Text(eintrag.label, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Text("Agentenprofil", style = MaterialTheme.typography.titleMedium)
            Text(
                "Superagent bleibt Standard. Swarm ist optional und benötigt einen Workflow mit Unterstützung für das Profil swarm.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                profileOptions.forEach { option ->
                    FilterChip(
                        selected = profile == option,
                        onClick = { profile = option },
                        label = { Text(if (option == "swarm") "Swarm" else option, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
            OutlinedTextField(
                value = model,
                onValueChange = { model = it },
                label = { Text("Modell (leer = automatische Gratis-Route)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            OutlinedTextField(
                value = livePreviewUrl,
                onValueChange = { livePreviewUrl = it },
                label = { Text("Live-App-URL (http/https, optional)" ) },
                supportingText = { Text("Die URL wird im Bereich Live App in einer geschützten Vorschau geöffnet.") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            Spacer(Modifier.height(4.dp))
            OutlinedTextField(
                value = dotCanvasUrl,
                onValueChange = { dotCanvasUrl = it },
                label = { Text("Privater Codespace-Computer (optional)") },
                supportingText = { Text("Nur die HTTPS-Portadresse von GitHub Codespaces für Port 8000, ohne Schlüssel oder Parameter.") },
                isError = !validCanvas,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text("Autonomie", style = MaterialTheme.typography.titleMedium)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Draft-PR automatisch mergen", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Nur wenn GitHub den PR als mergebar meldet. Ohne diesen Schalter bleibt der PR als Draft zur Prüfung liegen.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = autoMerge, onCheckedChange = { autoMerge = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Folgedurchläufe", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Nach dem Merge prüft ein weiterer Lauf das Ergebnis und schließt Lücken.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = autoIterate, onCheckedChange = { autoIterate = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Maximale Durchläufe: $maxIterations", modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = { if (maxIterations > 1) maxIterations -= 1 }) { Text("-") }
                        Spacer(Modifier.height(2.dp))
                        OutlinedButton(onClick = { if (maxIterations < 3) maxIterations += 1 }) { Text("+") }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Button(
                enabled = validCanvas,
                onClick = {
                    onSave(
                        settings.copy(
                            token = token.trim(),
                            controlOwner = controlOwner.trim(),
                            controlRepo = controlRepo.trim(),
                            workflowFile = workflowFile.trim(),
                            project = project,
                            targetRepo = targetRepo.trim(),
                            profile = profile,
                            model = model.trim(),
                            livePreviewUrl = livePreviewUrl.trim(),
                            dotCanvasUrl = WorkspaceLinks.canvas(dotCanvasUrl).orEmpty(),
                            autoMerge = autoMerge,
                            autoIterate = autoIterate,
                            maxIterations = maxIterations,
                        ),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Speichern") }
            Spacer(Modifier.height(24.dp))
        }
    }
}
