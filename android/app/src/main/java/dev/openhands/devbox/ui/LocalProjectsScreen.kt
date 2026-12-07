package dev.openhands.devbox.ui

import android.content.Context
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.io.ByteArrayInputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LocalProjectsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { context.getSharedPreferences("local_html_projects", Context.MODE_PRIVATE) }
    var names by remember { mutableStateOf(store.all.keys.sorted()) }
    var name by rememberSaveable { mutableStateOf("") }
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    var source by remember(opened) { mutableStateOf(opened?.let { store.getString(it, "") }.orEmpty()) }
    var preview by rememberSaveable(opened) { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    fun back() {
        when {
            preview -> preview = false
            opened != null -> { opened = null; error = "" }
            else -> onBack()
        }
    }
    BackHandler { back() }
    Scaffold(topBar = {
        TopAppBar(title = { Text(opened ?: "Lokale Projekte") },
            navigationIcon = { TextButton(onClick = ::back) { Text("Zurück") } })
    }) { insets ->
        Column(Modifier.fillMaxSize().padding(insets).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (opened == null) {
                val title = name.trim()
                Text("Erstelle eine Webseite auf diesem Gerät. HTML und CSS lassen sich offline bearbeiten und ansehen.")
                OutlinedTextField(value = name, onValueChange = { name = it.take(80) }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), label = { Text("Projektname") },
                    isError = title in names)
                if (title in names) Text("Dieses Projekt findest du unten in der Liste.")
                Button(enabled = title.isNotEmpty() && title !in names, onClick = {
                    val html = "<!doctype html><meta charset=utf-8><meta name=viewport content='width=device-width, initial-scale=1'><title>" +
                        android.text.TextUtils.htmlEncode(title) + "</title><h1>" + android.text.TextUtils.htmlEncode(title) + "</h1>"
                    if (store.edit().putString(title, html).commit()) {
                        names = store.all.keys.sorted()
                        opened = title
                        name = ""
                        error = ""
                    } else error = "Das Projekt konnte nicht gespeichert werden."
                }) { Text("Projekt erstellen") }
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    names.forEach { project ->
                        TextButton(onClick = { opened = project; error = "" }) { Text(project) }
                    }
                }
            } else {
                val projectKey = requireNotNull(opened)
                TextButton(onClick = { preview = !preview }) { Text(if (preview) "Quelltext bearbeiten" else "Vorschau öffnen") }
                if (preview) {
                    AndroidView(factory = { ctx ->
                        WebView(ctx).apply {
                            settings.blockNetworkLoads = true
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
                                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest) =
                                    WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                            }
                            loadDataWithBaseURL(null, source, "text/html", "UTF-8", null)
                        }
                    }, modifier = Modifier.fillMaxSize(), onRelease = { it.destroy() })
                } else {
                    OutlinedTextField(value = source, onValueChange = {
                        if (it.length <= 120000) {
                            source = it
                            store.edit().putString(projectKey, it).apply()
                            error = ""
                        } else error = "Maximal 120.000 Zeichen pro Projekt."
                    }, label = { Text("index.html") }, modifier = Modifier.fillMaxWidth().weight(1f))
                }
            }
            if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
        }
    }
}
