package dev.openhands.devbox.data

/** Project hub presentation derived only from the local approved project catalog. */
internal data class ProjectHubState(
    val selectedProject: ProjectChoice?,
    val model: String,
) {
    val usesAutomaticRoute: Boolean get() = model.isEmpty()
    val routeDescription: String
        get() = if (usesAutomaticRoute) {
            "Automatische Routenwahl ist für neue Agentenläufe konfiguriert."
        } else {
            "Manuelles Modell vorgegeben: $model"
        }
    val routeChipLabel: String
        get() = if (usesAutomaticRoute) "Automatische Route" else "Modell fest vorgegeben"
    val liveOpenLabel: String? get() = selectedProject?.let { "${it.label} live öffnen" }
    val memoryPath: String? get() = selectedProject?.let { "projects/${it.slug}/GEDAEHNTNIS.md" }
}

internal fun resolveProjectHubState(project: String, model: String): ProjectHubState =
    ProjectHubState(Projects.findBySlug(project), model.trim())
