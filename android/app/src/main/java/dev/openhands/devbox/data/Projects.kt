package dev.openhands.devbox.data

/**
 * Projekte aus `projects/` der Devbox. Ein Projekt bringt Zielrepository,
 * Auftrag und optional eine laufende Vorschau mit.
 */
data class ProjectChoice(
    val slug: String,
    val targetOwner: String,
    val targetShort: String,
    val label: String,
    val description: String,
    val previewUrl: String = "",
) {
    val targetRepoFullName: String get() = "$targetOwner/$targetShort"
}

object Projects {
    /**
     * Die Liste ist bewusst lokal versioniert: Nur Projekte, die in
     * config/targets.txt freigegeben sind, dürfen aus der App gestartet werden.
     */
    val alle: List<ProjectChoice> = listOf(
        ProjectChoice(
            slug = "launchpad-control",
            targetOwner = "niknight1403",
            targetShort = "LaunchpadControl",
            label = "AuraGrid · Live Launchpad",
            description = "Echter Entwicklungs-Testauftrag: Android-APK, Live-Audio, Pads, DJ-Mixer und USB-MIDI.",
        ),
        ProjectChoice(
            slug = "vision",
            targetOwner = "niknight1403",
            targetShort = "Vision",
            label = "Vision",
            description = "Vision-Analyse, Spezialisten und mobile App gezielt weiterentwickeln.",
        ),
        ProjectChoice(
            slug = "cybersarah-control-center",
            targetOwner = "niknight1403",
            targetShort = "CyberSarah-Control-Center",
            label = "CyberSarah Control Center",
            description = "Analyse, Optimierung und Qualitätssicherung des Control Centers.",
        ),
    )

    fun findBySlug(slug: String): ProjectChoice? = alle.firstOrNull { it.slug == slug }

    fun targetRepoFor(project: ProjectChoice?, fallbackTargetRepo: String): String =
        project?.targetRepoFullName ?: fallbackTargetRepo
}
