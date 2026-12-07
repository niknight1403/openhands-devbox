package dev.openhands.devbox.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.openhands.devbox.data.DevelopmentScope
import dev.openhands.devbox.data.Projects

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DotProjectLoader(current: String, busy: Boolean, onLocal: () -> Unit, onLoad: (String) -> Unit, onBack: () -> Unit) {
    var value by rememberSaveable(current) { mutableStateOf(current) }
    val valid = DevelopmentScope.inputRepository(value)
    Scaffold(topBar = {
        TopAppBar(title = { Text("Projekte") }, navigationIcon = {
            TextButton(onClick = onBack) { Text("Chat") }
        })
    }) { insets ->
        Column(
            Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(onClick = onLocal, modifier = Modifier.fillMaxWidth()) { Text("Lokale Projekte öffnen") }
            Text("GitHub-Projekt öffnen", style = MaterialTheme.typography.headlineSmall)
            Text("Dot liest GitHub-Metadaten und Dateinamen der obersten Ebene. Dabei wird nichts ausgeführt oder geändert.")
            OutlinedTextField(
                value = value, onValueChange = { value = it.take(240) },
                label = { Text("owner/repo oder GitHub-URL") },
                singleLine = true, isError = value.isNotBlank() && valid == null, modifier = Modifier.fillMaxWidth(),
            )
            if (valid != null) Text(
                if (DevelopmentScope.developmentRepository(valid) == null)
                    "Nur Analyse. Entwicklungsläufe sind für dieses Repo nicht freigegeben."
                else "Analyse startet beim Laden. Entwicklungen startest du ausdrücklich im Chat.",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (busy) Text("Warte, bis dein aktiver Auftrag abgeschlossen ist.")
            Button(onClick = { valid?.let(onLoad) }, enabled = valid != null && !busy, modifier = Modifier.fillMaxWidth()) {
                Text("Laden und analysieren")
            }
            Text("Bekannte Projekte", style = MaterialTheme.typography.titleMedium)
            Projects.alle.forEach { project ->
                OutlinedButton(onClick = { onLoad(project.targetRepoFullName) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text(project.label)
                }
            }
        }
    }
}
