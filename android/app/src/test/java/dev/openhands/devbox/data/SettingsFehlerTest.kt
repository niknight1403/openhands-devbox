package dev.openhands.devbox.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsFehlerTest {
    @Test fun gueltigGibtNullZurueck() {
        assertNull(Settings.fehlermeldung(Settings(token = "test-token")))
    }
    @Test fun leeresTokenErzeugtFehlermeldung() {
        assertEquals(
            "Bitte GitHub-Token eintragen.",
            Settings.fehlermeldung(Settings(token = "")),
        )
    }
    @Test fun unbekanntesThemeErzeugtFehlermeldung() {
        assertEquals(
            "Unbekanntes Design gewählt.",
            Settings.fehlermeldung(Settings(token = "test-token", theme = "unbekannt")),
        )
    }
    @Test fun iterationsNullErzeugtFehlermeldung() {
        assertEquals(
            "Durchläufe müssen 1 bis 3 sein.",
            Settings.fehlermeldung(Settings(token = "test-token", maxIterations = 0)),
        )
    }
    @Test fun tokenMitRandLeerzeichenWirdGemeldet() {
        val meldung = Settings.fehlermeldung(Settings(token = " test-token"))
        assertEquals("Token ohne Leerzeichen am Anfang/Ende eintragen.", meldung)
    }
    @Test fun ungueltigerOwnerWirdGemeldet() {
        val meldung = Settings.fehlermeldung(Settings(token = "test-token", controlOwner = "owner?query=1"))
        assertEquals("Steuer-Repository-Owner ist ungültig.", meldung)
    }
    @Test fun iterationsZuGrossWirdGemeldet() {
        val meldung = Settings.fehlermeldung(Settings(token = "test-token", maxIterations = 99))
        assertEquals("Durchläufe müssen 1 bis 3 sein.", meldung)
    }
    @Test fun ungueltigesZielFaelltAufFallbackZurueck() {
        val meldung = Settings.fehlermeldung(Settings(token = "test-token", targetRepo = "owner/repo/extra"))
        assertEquals("Prüfe Zugang, Zielrepository und Workflow-Datei.", meldung)
    }
}
