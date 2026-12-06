package dev.openhands.devbox.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
    var screen by remember { mutableStateOf(AppScreen.Dashboard) }
    var settingsBack by remember { mutableStateOf(AppScreen.Dashboard) }
    var previewBack by remember { mutableStateOf(AppScreen.Dashboard) }
    var swarmBack by remember { mutableStateOf(AppScreen.Dashboard) }
    var dotTab by remember { mutableStateOf(0) }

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
            onOpenAgentSwarm = { swarmBack = AppScreen.Dashboard; screen = AppScreen.AgentSwarm },
            onOpenProjects = { screen = AppScreen.Projects },
            onOpenSettings = { settingsBack = AppScreen.Dashboard; screen = AppScreen.Settings },
            onOpenLiveApp = { previewBack = AppScreen.Dashboard; screen = AppScreen.LiveApp },
        )
        AppScreen.DotWorkspace -> DotWorkspaceScreen(
            settings = viewModel.settings,
            projectLabel = viewModel.settings.project.ifBlank { viewModel.settings.targetRepo },
            busy = viewModel.busy,
            statusText = viewModel.statusText,
            onBack = { screen = AppScreen.Dashboard },
            tab = dotTab,
            onTab = { dotTab = it },
            onSettings = { settingsBack = AppScreen.DotWorkspace; screen = AppScreen.Settings },
            onChat = { screen = AppScreen.Chat },
            onPreview = { previewBack = AppScreen.DotWorkspace; screen = AppScreen.LiveApp },
            onSwarm = { swarmBack = AppScreen.DotWorkspace; screen = AppScreen.AgentSwarm },
        )
        AppScreen.Settings -> SettingsScreen(
            settings = viewModel.settings,
            connectionCheck = viewModel.connectionCheck,
            onSave = { updated ->
                viewModel.updateSettings(updated)
                screen = if (settingsBack == AppScreen.DotWorkspace) settingsBack else AppScreen.Chat
            },
            onTest = viewModel::testConnection,
            onBack = { screen = settingsBack },
        )
        AppScreen.AgentSwarm -> AgentSwarmScreen(
            profile = viewModel.settings.profile,
            busy = viewModel.busy,
            statusText = viewModel.statusText,
            routeStatus = viewModel.routeStatus,
            routeDetails = viewModel.routeDetails,
            autopilotStatus = viewModel.autopilotStatus,
            auditStatus = viewModel.capabilityAuditStatus,
            auditBusy = viewModel.capabilityAuditBusy,
            workflowRuns = viewModel.recentWorkflowRuns,
            workflowRunsStatus = viewModel.workflowRunsStatus,
            onRefresh = {
                viewModel.loadRouteStatus()
                viewModel.loadRecentWorkflowRuns()
            },
            onStartAudit = viewModel::startCapabilityAudit,
            onSelectProfile = { selected ->
                viewModel.updateSettings(viewModel.settings.copy(profile = selected))
                screen = AppScreen.Chat
            },
            onOpenChat = { screen = AppScreen.Chat },
            onBack = { screen = swarmBack },
        )
        AppScreen.Projects -> ProjectHubScreen(
            selectedProject = viewModel.settings.project,
            model = viewModel.settings.model,
            onSelectProject = { slug ->
                viewModel.updateSettings(viewModel.settings.copy(project = slug))
                screen = AppScreen.Chat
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
        AppScreen.Chat -> ChatScreen(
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
            onStop = viewModel::stop,
            onOpenSettings = { settingsBack = AppScreen.Dashboard; screen = AppScreen.Settings },
            onOpenProjects = { screen = AppScreen.Projects },
            onOpenLiveApp = { previewBack = AppScreen.Dashboard; screen = AppScreen.LiveApp },
            onOpenDashboard = { screen = AppScreen.Dashboard },
            onMerge = viewModel::mergePr,
        )
    }
}

private enum class AppScreen { Dashboard, DotWorkspace, AgentSwarm, Chat, Projects, LiveApp, Settings }
