package dev.openhands.devbox.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import dev.openhands.devbox.data.DevelopmentScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            OpenHandsTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    DevboxApp()
                }
            }
        }
    }
}

@Composable
private fun DevboxApp(viewModel: ChatViewModel = viewModel()) {
    var screen by remember { mutableStateOf(AppScreen.AgentSwarm) }
    var settingsBack by remember { mutableStateOf(AppScreen.Dashboard) }
    var previewBack by remember { mutableStateOf(AppScreen.Dashboard) }
    var dotTab by remember { mutableStateOf(0) }

    val savedScreens = rememberSaveableStateHolder()
    val mainTabs = listOf(
        Triple(AppScreen.AgentSwarm, "Swarm", "◎"),
        Triple(AppScreen.Chat, "Dot-Chat", "◇"),
        Triple(AppScreen.Workflow, "Workflow", "≋"),
        Triple(AppScreen.DotWorkspace, "Atlas", "✧"),
    )
    BackHandler(enabled = screen != AppScreen.AgentSwarm) {
        screen = when (screen) {
            AppScreen.ProjectLoader -> AppScreen.Chat
            AppScreen.Settings -> settingsBack
            AppScreen.LiveApp -> previewBack
            else -> AppScreen.AgentSwarm
        }
    }
    Scaffold(bottomBar = {
        if (mainTabs.any { it.first == screen }) {
            NavigationBar {
                mainTabs.forEach { (target, label, icon) ->
                    NavigationBarItem(
                        selected = screen == target,
                        label = { Text(label) },
                        icon = { Text(icon) },
                        onClick = {
                            if (target == AppScreen.DotWorkspace && screen != target) dotTab = 3
                            screen = target
                        },
                    )
                }
            }
        }
    }) { insets ->
        Surface(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets)) {
        when (screen) {
            AppScreen.Dashboard -> DashboardScreen(
                busy = viewModel.busy,
                statusText = viewModel.statusText,
                selectedProject = viewModel.settings.project,
                model = viewModel.settings.model,
                profile = viewModel.settings.profile,
                onOpenDotWorkspace = { dotTab = 0; screen = AppScreen.DotWorkspace },
                onOpenAtlas = { dotTab = 3; screen = AppScreen.DotWorkspace },
                onOpenChat = { screen = AppScreen.Chat },
                onOpenAgentSwarm = { screen = AppScreen.AgentSwarm },
                onOpenProjects = { screen = AppScreen.Projects },
                onOpenSettings = { settingsBack = AppScreen.Dashboard; screen = AppScreen.Settings },
                onOpenLiveApp = { previewBack = AppScreen.Dashboard; screen = AppScreen.LiveApp },
            )
            AppScreen.DotWorkspace -> DotWorkspaceScreen(
                settings = viewModel.settings,
                projectLabel = viewModel.currentTargetRepo,
                busy = viewModel.busy,
                statusText = viewModel.statusText,
                onBack = { screen = AppScreen.Dashboard },
                tab = dotTab,
                onTab = { dotTab = it },
                onSettings = { settingsBack = AppScreen.DotWorkspace; screen = AppScreen.Settings },
                onChat = { screen = AppScreen.Chat },
                onPreview = { previewBack = AppScreen.DotWorkspace; screen = AppScreen.LiveApp },
                onSwarm = { screen = AppScreen.AgentSwarm },
                report = viewModel.autopilotStatus,
                reportState = viewModel.routeStatus,
                reportLoading = viewModel.routeReportLoading,
                auditState = viewModel.capabilityAuditStatus,
                auditing = viewModel.capabilityAuditBusy,
                onRefreshReport = viewModel::loadRouteStatus,
                onAudit = viewModel::startCapabilityAudit,
            )
            AppScreen.Settings -> SettingsScreen(
                settings = viewModel.settings,
                connectionCheck = viewModel.connectionCheck,
                onSave = { updated ->
                    viewModel.updateSettings(updated)
                    screen = if (settingsBack == AppScreen.DotWorkspace) settingsBack else AppScreen.Chat
                },
                onTest = { updated -> viewModel.updateSettings(updated); viewModel.testConnection() },
                onBack = { screen = settingsBack },
            )
            AppScreen.AgentSwarm -> AgentSwarmScreen(
                profile = viewModel.settings.profile,
                busy = viewModel.busy,
                statusText = viewModel.statusText,
                routeStatus = viewModel.routeStatus,
                routeReportLoading = viewModel.routeReportLoading,
                autopilotStatus = viewModel.autopilotStatus,
                auditStatus = viewModel.capabilityAuditStatus,
                auditBusy = viewModel.capabilityAuditBusy,
                auditRepo = viewModel.settings.controlRepoFullName,
                auditAllowed = viewModel.settings.token.isNotBlank() &&
                    dev.openhands.devbox.data.WorkspaceLinks.repository(viewModel.settings.controlRepoFullName) != null,
                workflowRuns = viewModel.recentWorkflowRuns,
                workflowRunsStatus = viewModel.workflowRunsStatus,
                onRefresh = {
                    viewModel.loadRouteStatus()
                    viewModel.loadRecentWorkflowRuns()
                },
                onRefreshRoutes = viewModel::loadRouteStatus,
                onStartAudit = viewModel::startCapabilityAudit,
                onSelectProfile = { selected ->
                    viewModel.updateSettings(viewModel.settings.copy(profile = selected))
                    screen = AppScreen.Chat
                },
                onOpenChat = { screen = AppScreen.Chat },
                onBack = { screen = AppScreen.Dashboard },
            )
            AppScreen.Projects -> ProjectHubScreen(
                selectedProject = viewModel.settings.project,
                model = viewModel.settings.model,
                onSelectProject = { slug ->
                    dev.openhands.devbox.data.Projects.findBySlug(slug)?.let {
                        if (viewModel.loadProject(it.targetRepoFullName)) screen = AppScreen.Chat
                    }
                },
                onOpenLiveApp = { previewBack = AppScreen.Dashboard; screen = AppScreen.LiveApp },
                projectMemory = viewModel.projectMemory,
                projectMemoryStatus = viewModel.projectMemoryStatus,
                onRefreshMemory = viewModel::loadProjectMemory,
                routeStatus = viewModel.routeStatus,
                routeDetails = viewModel.routeDetails,
                onRefreshRoutes = viewModel::loadRouteStatus,
                workflowRuns = viewModel.recentWorkflowRuns,
                workflowRunsStatus = viewModel.workflowRunsStatus,
                workflowJobs = viewModel.recentWorkflowJobs,
                workflowJobsStatus = viewModel.workflowJobsStatus,
                onRefreshWorkflowRuns = viewModel::loadRecentWorkflowRuns,
                onBack = { screen = AppScreen.Dashboard },
            )
            AppScreen.LiveApp -> LivePreviewScreen(
                url = viewModel.settings.livePreviewUrl,
                projectLabel = viewModel.settings.project.ifBlank { "Projekt" },
                onBack = { screen = previewBack },
            )
            AppScreen.LocalProjects -> LocalProjectsScreen(onBack = { screen = AppScreen.ProjectLoader })
            AppScreen.ProjectLoader -> DotProjectLoader(
                onLocal = { screen = AppScreen.LocalProjects },
                current = viewModel.currentTargetRepo,
                busy = viewModel.busy,
                onLoad = { repo -> if (viewModel.loadProject(repo)) screen = AppScreen.Chat },
                onBack = { screen = AppScreen.Chat },
            )
            AppScreen.Workflow -> DotWorkflowScreen(
                snapshot = viewModel.liveWorkflow,
                currentProject = viewModel.currentTargetRepo,
                busy = viewModel.busy,
                onOpenChat = { screen = AppScreen.Chat },
                onOpenPreview = { previewBack = AppScreen.Workflow; screen = AppScreen.LiveApp },
                onBack = { screen = AppScreen.AgentSwarm },
            )
            AppScreen.Chat -> savedScreens.SaveableStateProvider("dot-chat") {
                ChatScreen(
                    messages = viewModel.messages,
                    busy = viewModel.busy,
                    statusText = viewModel.statusText,
                    runUrl = viewModel.runUrl,
                    profile = viewModel.settings.profile,
                    autoMerge = viewModel.settings.autoMerge,
                    onProfileChange = { viewModel.updateSettings(viewModel.settings.copy(profile = it)) },
                    onAutoMergeChange = { viewModel.updateSettings(viewModel.settings.copy(autoMerge = it)) },
                    attachments = viewModel.anhaengsel,
                    onAttach = viewModel::addAttachment,
                    onRemoveAttachment = viewModel::removeAttachment,
                    onSend = { text -> viewModel.sendTask(text) },
                    onSendWithPublicAttachments = { text -> viewModel.sendTask(text, publicAttachmentsConfirmed = true) },
                    projectRepo = viewModel.currentTargetRepo,
                    canDevelop = DevelopmentScope.developmentRepository(viewModel.currentTargetRepo) != null,
                    analysisStatus = viewModel.projectAnalysisStatus,
                    suggestions = viewModel.suggestions,
                    onAnalyzeProject = viewModel::analyzeProject,
                    onOpenWorkflow = { screen = AppScreen.Workflow },
                    onStop = viewModel::stop,
                    onOpenSettings = { settingsBack = AppScreen.Dashboard; screen = AppScreen.Settings },
                    onOpenProjects = { screen = AppScreen.ProjectLoader },
                    onOpenLiveApp = { previewBack = AppScreen.Chat; screen = AppScreen.LiveApp },
                    onOpenDashboard = { screen = AppScreen.Dashboard },
                    onMerge = viewModel::mergePr,
                )
            }
        }
        }
    }
}

private enum class AppScreen { Dashboard, DotWorkspace, AgentSwarm, Chat, Workflow, Projects, ProjectLoader, LocalProjects, LiveApp, Settings }
