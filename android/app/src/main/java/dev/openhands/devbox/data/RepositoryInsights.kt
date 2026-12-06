package dev.openhands.devbox.data

data class RepositorySuggestion(
    val category: String,
    val title: String,
    val detail: String,
    val draft: String,
)

data class RepositoryInsights(
    val repo: String,
    val defaultBranch: String,
    val suggestions: List<RepositorySuggestion>,
    val evidenceStatus: String,
)

/** Only recognized root entry names influence suggestions. No source text is collected or interpreted. */
internal object RepositoryInsightRules {
    private val regularFiles = setOf(
        "readme.md", "readme.rst", "readme.txt", "readme",
        "package.json", "pnpm-lock.yaml", "package-lock.json", "yarn.lock",
        "pyproject.toml", "requirements.txt", "gradlew", "build.gradle", "build.gradle.kts",
    )
    private val directories = setOf("test", "tests", "__tests__", "android", ".github", "dot-web", "web")

    fun analyze(
        repo: String,
        branch: String,
        files: Set<String>?,
        folders: Set<String>?,
        archived: Boolean = false,
    ): RepositoryInsights {
        if (archived) {
            return RepositoryInsights(repo, branch, emptyList(), "Repository archiviert. Kein Entwicklungsauftrag vorgeschlagen.")
        }
        if (files == null || folders == null) {
            return RepositoryInsights(
                repo, branch, emptyList(),
                "Projekt geladen. GitHub liefert keine Root-Liste (möglicherweise leer oder nicht lesbar). Keine belegte Analyse.",
            )
        }
        val safeFiles = files.mapTo(hashSetOf()) { it.lowercase(java.util.Locale.ROOT) }.intersect(regularFiles)
        val safeFolders = folders.mapTo(hashSetOf()) { it.lowercase(java.util.Locale.ROOT) }.intersect(directories)
        val readme = safeFiles.any { it == "readme" || it.startsWith("readme.") }
        val rootTests = safeFolders.any { it in setOf("test", "tests", "__tests__") }
        val android = "android" in safeFolders || safeFiles.any { it == "gradlew" || it.startsWith("build.gradle") }
        val web = "dot-web" in safeFolders || "web" in safeFolders || "package.json" in safeFiles
        val python = "pyproject.toml" in safeFiles || "requirements.txt" in safeFiles
        val evidence = "Nur GitHub-Metadaten und Root-Namen geprüft. Keine Datei geöffnet; keine Builds oder Tests ausgeführt."
        val improvement = when {
            !readme -> RepositorySuggestion(
                "Verbesserung", "Einstieg dokumentieren",
                "Im Root ist keine übliche README-Datei sichtbar. Dokumentation in Unterordnern wurde nicht geprüft.",
                "Prüfe zuerst vorhandene Dokumentation und erstelle oder ergänze danach eine knappe Einstiegshilfe mit echten Start- und Prüfkommandos.",
            )
            rootTests -> RepositorySuggestion(
                "Verbesserung", "Bestehende Tests gezielt absichern",
                "Eine README und ein möglicher Testordner sind im Root vorhanden. Testqualität und Abdeckung wurden nicht geprüft.",
                "Ermittle die kritische Kernfunktion und ihren ungedeckten Fehlerpfad. Ergänze einen Regressionstest und dokumentiere die tatsächlich ausgeführte Prüfung.",
            )
            else -> RepositorySuggestion(
                "Verbesserung", "Automatisierte Abnahme klären",
                "Eine README ist sichtbar, aber kein üblicher Testordner im Root. Tests können anderswo liegen.",
                "Suche zuerst nach vorhandenen Tests und ihren Einstiegspunkten. Schlage einen kleinen überprüfbaren Abnahmefall für die Kernfunktion vor.",
            )
        }
        val development = when {
            android -> RepositorySuggestion(
                "Entwicklung", "Android-Workflow in einem Szenario prüfen",
                "Der Root weist Android- oder Gradle-Struktur auf. Ein lauffähiger Android-Build wurde nicht bestätigt.",
                "Prüfe die vorhandene Android-Navigation, wähle einen zentralen Nutzerfluss und entwirf einen kleinen Build- und Regressionstest dafür.",
            )
            web -> RepositorySuggestion(
                "Entwicklung", "Web-Vorschau mit Abnahme",
                "Im Root ist ein Web-Verzeichnis oder ein JavaScript-Projektmanifest sichtbar. Framework und Buildstatus sind offen.",
                "Prüfe die vorhandenen Web-Einstiegspunkte und plane eine mobile Vorschau mit überprüfbarem Lade-, Leer- und Fehlerzustand.",
            )
            python -> RepositorySuggestion(
                "Entwicklung", "Einen reproduzierbaren Python-Lauf festlegen",
                "Ein Python-Projektmanifest ist im Root sichtbar. Die tatsächlichen Kommandos wurden nicht geprüft.",
                "Prüfe die vorhandenen Python-Einstiegspunkte und schlage einen reproduzierbaren lokalen Lauf mit einem überprüfbaren Ergebnis vor.",
            )
            else -> RepositorySuggestion(
                "Entwicklung", "Kleinen ersten Meilenstein wählen",
                "Die Root-Namen reichen nicht für eine sichere Technologie-Zuordnung.",
                "Ermittle die zentrale Nutzeraufgabe, vorhandene Einstiegspunkte und die kleinste überprüfbare Verbesserung. Stelle zuerst den Plan zur Prüfung vor.",
            )
        }
        val idea = when {
            android && web -> RepositorySuggestion(
                "Projektidee", "Vorschau-Labor für Android und Web",
                "Android- und Web-Hinweise sind vorhanden. Ein separates Musterprojekt könnte beiden Oberflächen einen vergleichbaren Testfall liefern.",
                "Skizziere ein separates lokales Vorschau-Labor mit einem gemeinsamen Beispielablauf für Android und Web. Kein neues Repository anlegen.",
            )
            android -> RepositorySuggestion(
                "Projektidee", "Mobiles Testlabor",
                "Ein eigenständiges Musterprojekt könnte Android-Navigation und Fehlermeldungen ohne Produktivzugriff prüfen.",
                "Skizziere ein separates mobiles Testlabor mit drei reproduzierbaren Nutzerabläufen und konkreten Abnahmekriterien. Kein neues Repository anlegen.",
            )
            else -> RepositorySuggestion(
                "Projektidee", "Kleines Onboarding-Labor",
                "Ein lokales Musterprojekt könnte Startschritte, Vorschau und erste Tests ohne Produktivzugriff verständlich machen.",
                "Skizziere ein separates lokales Onboarding-Labor mit überprüfbarem Start und erster Abnahme. Kein neues Repository anlegen.",
            )
        }
        return RepositoryInsights(repo, branch, listOf(improvement, development, idea), evidence)
    }
}
