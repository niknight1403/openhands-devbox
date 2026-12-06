package dev.openhands.devbox.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LivePreviewScreen(
    url: String,
    projectLabel: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val validUrl = remember(url) {
        runCatching {
            val uri = Uri.parse(url.trim())
            uri.scheme in setOf("http", "https") && !uri.host.isNullOrBlank()
        }.getOrDefault(false)
    }
    var revision by remember(url) { mutableIntStateOf(0) }
    val startUrl = remember(url) { url.trim() }
    val navigation = remember(url, revision) { mutableStateOf(PreviewNavigation(startUrl)) }
    val webView = remember(url, revision) {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.setSupportZoom(true)
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                    navigation.value = navigation.value.started(url)
                }

                override fun onPageFinished(view: WebView, url: String) {
                    navigation.value = navigation.value.finished(url)
                }

                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                    navigation.value = navigation.value.failed(request.url.toString(), request.isForMainFrame)
                }

                override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                    navigation.value = navigation.value.failed(request.url.toString(), request.isForMainFrame, response.statusCode)
                }

                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val target = request.url
                    return target.scheme !in setOf("http", "https")
                }
            }
            if (validUrl) loadUrl(startUrl)
        }
    }
    DisposableEffect(webView) {
        onDispose { webView.stopLoading(); webView.destroy() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Live App · $projectLabel") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Zurück") } },
                actions = {
                    TextButton(onClick = { if (validUrl) revision++ }, enabled = validUrl) { Text("Aktualisieren") }
                },
            )
        },
    ) { padding ->
        if (validUrl) {
            val state = navigation.value.state
            Column(Modifier.fillMaxSize().padding(padding)) {
                Text(
                    text = when (state) {
                        PreviewState.Loading -> "Vorschau wird geladen …"
                        PreviewState.Ready -> "Vorschau geladen"
                        PreviewState.NetworkError -> "Vorschau nicht erreichbar. Erneut laden."
                        is PreviewState.HttpError -> "Vorschau fehlgeschlagen (HTTP ${state.code}). Erneut laden."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (state == PreviewState.NetworkError || state is PreviewState.HttpError)
                        MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
                key(webView) {
                    AndroidView(factory = { webView }, modifier = Modifier.fillMaxWidth().weight(1f))
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Keine Live-App konfiguriert", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Hinterlege in den Einstellungen eine vollständige http://- oder https://-Adresse. Die Vorschau bleibt leer, solange keine gültige URL gesetzt ist.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Zu den Einstellungen") }
                if (url.isNotBlank()) Text("Die aktuelle Adresse ist ungültig oder nicht unterstützt.", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
