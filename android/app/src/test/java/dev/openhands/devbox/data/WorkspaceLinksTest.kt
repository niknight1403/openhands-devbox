package dev.openhands.devbox.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkspaceLinksTest {
    @Test
    fun canvasAcceptsOnlyTheExpectedCodespaceOrigin() {
        assertEquals("https://devbox-8000.app.github.dev/", WorkspaceLinks.canvas(" https://Devbox-8000.app.github.dev "))
        listOf(
            "http://devbox-8000.app.github.dev", "https://devbox-8001.app.github.dev",
            "https://devbox-8000.app.github.dev:443", "https://devbox-8000.app.github.dev/preview",
            "https://devbox-8000.app.github.dev/?x=1", "https://devbox-8000.app.github.dev/#x",
            "https://user@devbox-8000.app.github.dev", "https://devbox-8000.app.github.dev.evil.test",
        ).forEach { assertNull(it, WorkspaceLinks.canvas(it)) }
    }

    @Test
    fun runAlwaysTargetsTheValidatedControlRepo() {
        assertEquals("https://github.com/owner/repo/actions/runs/42", WorkspaceLinks.run("owner/repo", 42))
        assertNull(WorkspaceLinks.run("owner/../repo", 42))
        assertNull(WorkspaceLinks.run("owner/%2f", 42))
        assertNull(WorkspaceLinks.run("owner/repo", 0))
    }
}
