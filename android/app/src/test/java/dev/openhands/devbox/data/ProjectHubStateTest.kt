package dev.openhands.devbox.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectHubStateTest {
    @Test
    fun blankModelPreservesAutomaticRoute() {
        val state = resolveProjectHubState("", " \t\n")

        assertTrue(state.usesAutomaticRoute)
        assertEquals("Automatische Route", state.routeChipLabel)
        assertEquals("Automatische Routenwahl ist für neue Agentenläufe konfiguriert.", state.routeDescription)
    }

    @Test
    fun manualModelIsTrimmedConsistently() {
        val state = resolveProjectHubState("vision", " openrouter/example ")

        assertFalse(state.usesAutomaticRoute)
        assertEquals("Modell fest vorgegeben", state.routeChipLabel)
        assertEquals("Manuelles Modell vorgegeben: openrouter/example", state.routeDescription)
    }

    @Test
    fun approvedProjectResolvesItsPreviewActionAndMemory() {
        val state = resolveProjectHubState("cybersarah-control-center", "")

        assertEquals("CyberSarah-Control-Center", state.selectedProject?.targetShort)
        assertEquals("CyberSarah Control Center live öffnen", state.liveOpenLabel)
        assertEquals("projects/cybersarah-control-center/GEDAEHNTNIS.md", state.memoryPath)
    }

    @Test
    fun unknownProjectHasNoProjectSpecificActionOrMemory() {
        for (slug in listOf("", "nicht-freigegeben", "../vision", "Vision")) {
            val state = resolveProjectHubState(slug, "")

            assertNull(state.selectedProject)
            assertNull(state.liveOpenLabel)
            assertNull(state.memoryPath)
        }
    }
}
