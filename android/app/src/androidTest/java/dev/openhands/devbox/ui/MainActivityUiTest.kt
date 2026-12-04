package dev.openhands.devbox.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun open(module: String) {
        compose.onNodeWithContentDescription(module).performScrollTo().performClick()
        compose.waitForIdle()
    }

    @Test
    fun dashboardAndChat() {
        compose.onNodeWithText("Deine Entwicklungszentrale").assertIsDisplayed()
        open("01  SUPERAGENT CHAT")
        compose.onNodeWithText("Senden").assertExists()
        compose.onNodeWithText("Zentrale").performClick()
        compose.onNodeWithText("Deine Entwicklungszentrale").assertIsDisplayed()
    }

    @Test
    fun swarmAndRouteReadiness() {
        open("02  AGENTEN-SWARM & KOMPETENZEN")
        compose.onNodeWithText("Agenten-Swarm").assertExists()
        compose.onNodeWithText("Modell- & Tool-Readiness").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Zurück").performClick()
        compose.onNodeWithText("Deine Entwicklungszentrale").assertIsDisplayed()
    }

    @Test
    fun projectsAndFreeRouteHunter() {
        open("03  PROJEKTZENTRALE")
        compose.onNodeWithText("Projektzentrale").assertExists()
        compose.onNodeWithText("Free Route Hunter").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun previewViewportAndUnconfiguredState() {
        open("05  LIVE VORSCHAU")
        compose.onNodeWithText("Keine Live-App konfiguriert").assertExists()
        compose.onNodeWithText("Kompakt").performClick()
        compose.onNodeWithText("Mobil").assertExists()
        compose.onNodeWithText("Zurück").performClick()
        compose.onNodeWithText("Senden").assertExists()
    }

    @Test
    fun settingsExposeAllFiveDesigns() {
        open("SYSTEM & INTEGRATIONEN")
        compose.onNodeWithText("Einstellungen").assertExists()
        compose.onNodeWithText("Design · 5 zur Auswahl").performScrollTo().assertIsDisplayed()
        for (design in DesignThemes.alle) {
            compose.onNodeWithText(design.label).performScrollTo().performClick()
            compose.onNodeWithText("Aktiv").assertExists()
        }
        compose.onNodeWithText("Speichern").performScrollTo().assertIsDisplayed()
    }
}
