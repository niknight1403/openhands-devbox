package dev.openhands.devbox.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Fuenf moderne Designs zur Auswahl (Einstellungen -> Design).
// Nebula Command ist das bisherige Standard-Design; unbekannte IDs fallen
// auf Nebula zurueck, damit ein alter Speicherstand nie abstuerzt.
object DesignThemes {
    data class Design(
        val id: String,
        val label: String,
        val beschreibung: String,
        val scheme: ColorScheme,
        val vorschau: Color,
    )

    val standardId = "nebula"

    private val nebula = darkColorScheme(
        primary = Color(0xFF55E6FF), onPrimary = Color(0xFF03131B),
        secondary = Color(0xFF9B8CFF), onSecondary = Color(0xFF100D27),
        tertiary = Color(0xFF55D6A4),
        background = Color(0xFF080D1A), onBackground = Color(0xFFEAF4FF),
        surface = Color(0xFF101A2D), onSurface = Color(0xFFEAF4FF),
        surfaceVariant = Color(0xFF172541), onSurfaceVariant = Color(0xFF9BAEC8),
        error = Color(0xFFFF7185), onError = Color(0xFF2A0710),
    )
    private val aurora = darkColorScheme(
        primary = Color(0xFF7CFFB2), onPrimary = Color(0xFF03210F),
        secondary = Color(0xFF6EE7F9), onSecondary = Color(0xFF03202B),
        tertiary = Color(0xFFC4B5FD),
        background = Color(0xFF07120E), onBackground = Color(0xFFE8FFF2),
        surface = Color(0xFF0D1F17), onSurface = Color(0xFFE8FFF2),
        surfaceVariant = Color(0xFF163326), onSurfaceVariant = Color(0xFFA7C9B8),
        error = Color(0xFFFF8A80), onError = Color(0xFF2A0B08),
    )
    private val solar = lightColorScheme(
        primary = Color(0xFF0B6E4F), onPrimary = Color(0xFFFFFFFF),
        secondary = Color(0xFF7A5C00), onSecondary = Color(0xFFFFFFFF),
        tertiary = Color(0xFF2563EB),
        background = Color(0xFFFFFBF2), onBackground = Color(0xFF1C1A15),
        surface = Color(0xFFFFFFFF), onSurface = Color(0xFF1C1A15),
        surfaceVariant = Color(0xFFF3EBD8), onSurfaceVariant = Color(0xFF5C5546),
        error = Color(0xFFBA1A1A), onError = Color(0xFFFFFFFF),
    )
    private val grafit = darkColorScheme(
        primary = Color(0xFFE8E8EA), onPrimary = Color(0xFF141416),
        secondary = Color(0xFFB8B8BE), onSecondary = Color(0xFF141416),
        tertiary = Color(0xFF9BAEC8),
        background = Color(0xFF121214), onBackground = Color(0xFFF2F2F4),
        surface = Color(0xFF1C1C1F), onSurface = Color(0xFFF2F2F4),
        surfaceVariant = Color(0xFF2A2A2E), onSurfaceVariant = Color(0xFFB9B9BF),
        error = Color(0xFFFF7185), onError = Color(0xFF2A0710),
    )
    private val sunset = darkColorScheme(
        primary = Color(0xFFFFB86B), onPrimary = Color(0xFF2A1503),
        secondary = Color(0xFFFF7A93), onSecondary = Color(0xFF2A0710),
        tertiary = Color(0xFF8CE8FF),
        background = Color(0xFF1A0E14), onBackground = Color(0xFFFFF1E6),
        surface = Color(0xFF26161F), onSurface = Color(0xFFFFF1E6),
        surfaceVariant = Color(0xFF3A2230), onSurfaceVariant = Color(0xFFD9B8A6),
        error = Color(0xFFFF7185), onError = Color(0xFF2A0710),
    )

    val alle: List<Design> = listOf(
        Design("nebula", "Nebula Command", "Tiefblau, Cyan/Violett - Control Center", nebula, nebula.primary),
        Design("aurora", "Aurora Night", "Tiefgruen, Mint/Cyan - ruhig & modern", aurora, aurora.primary),
        Design("solar", "Solar Light", "Helles Warmweiss, Waldgruen - tagsueber lesbar", solar, solar.primary),
        Design("grafit", "Grafit Pro", "Neutral dunkelgrau - dezent, fokussiert", grafit, grafit.primary),
        Design("sunset", "Sunset Pulse", "Dunkles Pflaume, Orange/Pink - warm & mutig", sunset, sunset.primary),
    )

    fun gueltigeIds(): Set<String> = alle.map { it.id }.toSet()

    fun finde(id: String?): Design = alle.firstOrNull { it.id == id } ?: alle.first()

    fun schemeFuer(id: String?): ColorScheme = finde(id).scheme
}

@Composable
fun OpenHandsTheme(themeId: String = DesignThemes.standardId, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DesignThemes.schemeFuer(themeId), content = content)
}
