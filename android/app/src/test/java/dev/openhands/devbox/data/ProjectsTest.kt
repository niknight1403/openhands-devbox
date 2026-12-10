package dev.openhands.devbox.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ProjectsTest {
    @Test fun selectedProjectUsesConfiguredOwner() {
        for (slug in listOf("vision", "cybersarah-control-center", "launchpad-control")) {
            val project = Projects.findBySlug(slug)
            assertEquals("niknight1403/${project?.targetShort}", Projects.targetRepoFor(project, "other/control"))
        }
    }

    @Test fun launchpadTestTaskTargetsExistingAudioProject() {
        val project = requireNotNull(Projects.findBySlug("launchpad-control"))
        assertEquals("niknight1403/LaunchpadControl", project.targetRepoFullName)
        assertEquals("niknight1403/LaunchpadControl", Projects.targetRepoFor(project, "other/control"))
    }

    @Test fun unselectedProjectKeepsConfiguredFallback() {
        assertEquals("other/custom", Projects.targetRepoFor(null, "other/custom"))
    }
}
