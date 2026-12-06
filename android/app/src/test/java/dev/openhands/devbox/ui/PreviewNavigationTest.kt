package dev.openhands.devbox.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class PreviewNavigationTest {
    @Test
    fun onlyCurrentMainFrameErrorAffectsPreview() {
        val active = PreviewNavigation("https://example.test/next")
        assertEquals(active, active.failed("https://example.test/old", true, 404))
        assertEquals(active, active.failed("https://example.test/next", false, 503))
        assertEquals(PreviewState.HttpError(403), active.failed("https://example.test/next", true, 403).state)
    }

    @Test
    fun finishNeverOverwritesErrorAndRedirectGetsIndependentStatus() {
        val source = "https://example.test/"
        val failure = PreviewNavigation(source).failed(source, true)
        assertEquals(PreviewState.NetworkError, failure.finished(source).state)
        val redirected = failure.started("${source}next")
        assertEquals(PreviewState.Loading, redirected.finished(source).state)
        assertEquals(PreviewState.Ready, redirected.finished("${source}next").state)
    }
}
