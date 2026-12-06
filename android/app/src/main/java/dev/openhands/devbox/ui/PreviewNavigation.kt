package dev.openhands.devbox.ui

/** Current top-document status. Never return the URL or WebView error body for display. */
internal data class PreviewNavigation(
    val document: String,
    val state: PreviewState = PreviewState.Loading,
) {
    fun started(url: String): PreviewNavigation = PreviewNavigation(url)

    fun finished(url: String): PreviewNavigation =
        if (url == document && state == PreviewState.Loading) copy(state = PreviewState.Ready) else this

    fun failed(url: String, mainFrame: Boolean, httpCode: Int? = null): PreviewNavigation =
        if (mainFrame && url == document) {
            copy(state = if (httpCode != null && httpCode in 400..599) PreviewState.HttpError(httpCode) else PreviewState.NetworkError)
        } else this
}

internal sealed interface PreviewState {
    data object Loading : PreviewState
    data object Ready : PreviewState
    data object NetworkError : PreviewState
    data class HttpError(val code: Int) : PreviewState
}
