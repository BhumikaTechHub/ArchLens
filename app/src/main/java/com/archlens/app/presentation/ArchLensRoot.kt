package com.archlens.app.presentation

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.archlens.app.domain.model.ThemeMode
import com.archlens.app.presentation.screens.AssistantScreen
import com.archlens.app.presentation.screens.DashboardScreen
import com.archlens.app.presentation.screens.ExplorerScreen
import com.archlens.app.presentation.screens.FindingsScreen
import com.archlens.app.presentation.screens.ImpactAnalysisScreen
import com.archlens.app.presentation.screens.RepositoriesScreen
import com.archlens.app.presentation.screens.SettingsScreen
import com.archlens.app.presentation.screens.GuardrailsScreen
import com.archlens.app.presentation.screens.NotificationCenterScreen
import com.archlens.app.presentation.screens.NotificationDetailScreen
import com.archlens.app.presentation.ui.theme.ArchLensTheme

import androidx.compose.material.icons.outlined.History
import com.archlens.app.presentation.screens.EvolutionScreen
private data class Destination(
    val route: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

private val destinations = listOf(
    Destination("dashboard", "Home", Icons.Outlined.Analytics),
    Destination("repositories", "Repos", Icons.Outlined.FolderOpen),
    Destination("explorer", "Graph", Icons.Outlined.AccountTree),
    Destination("findings", "Findings", Icons.Outlined.WarningAmber),
    Destination("assistant", "Ask", Icons.Outlined.ChatBubbleOutline),
    Destination("impact", "Impact", Icons.Outlined.Search),
    Destination("guardrails", "Rules", Icons.Outlined.Policy),
    Destination("notifications", "Alerts", Icons.Outlined.Notifications)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchLensRoot(
    viewModel: ArchLensViewModel = hiltViewModel(),
    initialDestination: String? = null,
    initialNotificationId: String? = null
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val backendStatus by viewModel.backendStatus.collectAsStateWithLifecycle()
    val apiState by viewModel.apiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.initialize() }
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val darkTheme = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    ArchLensTheme(darkTheme = darkTheme) {
        val view = LocalView.current
        SideEffect {
            val activity = view.context as? Activity
            activity?.window?.let { window ->
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }

        val navController = rememberNavController()
        val backStack by navController.currentBackStackEntryAsState()
        LaunchedEffect(initialDestination, initialNotificationId) {
            if (initialNotificationId != null) {
                navController.navigate("notification/$initialNotificationId")
            } else if (initialDestination != null) {
                navController.navigate(initialDestination)
            }
        }
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = { BrandHeader() },
                    actions = {
                        val unreadCount = apiState.notifications.count { !it.isRead }
                        IconButton(onClick = { navController.navigate("notifications") }) {
                            androidx.compose.foundation.layout.Box(
                                contentAlignment = Alignment.TopEnd
                            ) {
                                Icon(
                                    Icons.Outlined.Notifications,
                                    contentDescription = "Notifications, $unreadCount unread"
                                )
                                if (unreadCount > 0) {
                                    androidx.compose.material3.Badge(
                                        modifier = Modifier
                                            .padding(end = 1.dp)
                                    ) {
                                        Text(
                                            unreadCount.toString(),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        }
                        IconButton(onClick = { navController.navigate("evolution") }) {
                            Icon(Icons.Outlined.History, contentDescription = "Live Evolution")
                        }
                        IconButton(onClick = { navController.navigate("settings") }) {
                            Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    destinations.forEach { destination ->
                        val selected = backStack?.destination?.hierarchy?.any {
                            it.route == destination.route
                        } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.startDestinationId) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(destination.icon, contentDescription = destination.label)
                            },
                            label = { Text(destination.label) }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                NavHost(
                    navController = navController,
                    startDestination = if (initialDestination == "dashboard") "dashboard" else "dashboard",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    composable("dashboard") {
                        DashboardScreen(
                            backendStatus = backendStatus,
                            state = apiState,
                            onSelectRepository = viewModel::selectRepository,
                            onRefresh = viewModel::loadRepositories,
                            onOpenRepositories = { navController.navigate("repositories") },
                            onOpenSettings = { navController.navigate("settings") },
                            onOpenExplorer = { navController.navigate("explorer") },
                            onOpenFindings = { navController.navigate("findings") }
                        )
                    }
                    composable("repositories") {
                        RepositoriesScreen(
                            state = apiState,
                            backendStatus = backendStatus,
                            onRefresh = viewModel::loadRepositories,
                            onSelect = viewModel::selectRepository,
                            onImport = viewModel::importRepository
                        )
                    }
                    composable("explorer") {
                        ExplorerScreen(
                            state = apiState,
                            onSelectRepository = viewModel::selectRepository,
                            onRefresh = viewModel::loadArchitecture,
                            onSelectNode = viewModel::selectGraphNode,
                            onOpenRepositories = { navController.navigate("repositories") }
                        )
                    }
                    composable("findings") {
                        FindingsScreen(
                            state = apiState,
                            onSelectRepository = viewModel::selectRepository,
                            onRefresh = viewModel::loadDashboard,
                            onOpenRepositories = { navController.navigate("repositories") }
                        )
                    }
                    composable("assistant") {
                        AssistantScreen(
                            state = apiState,
                            onSelectRepository = viewModel::selectRepository,
                            onOpenRepositories = { navController.navigate("repositories") },
                            onAsk = viewModel::askQuestion
                        )
                    }
                    composable("impact") {
                        ImpactAnalysisScreen(
                            state = apiState,
                            onSelectRepository = viewModel::selectRepository,
                            onOpenRepositories = { navController.navigate("repositories") },
                            onAnalyze = viewModel::analyzeImpact
                        )
                    }
                    composable("evolution") {
                        EvolutionScreen(
                            state = apiState,
                            onRefresh = viewModel::loadEvolution,
                            onStartWatch = viewModel::startWatch,
                            onStopWatch = viewModel::stopWatch
                        )
                    }
                    composable("guardrails") {
                        GuardrailsScreen(
                            state = apiState,
                            role = settings.role,
                            onCreate = viewModel::createGuardrail,
                            onUpdate = viewModel::updateGuardrail,
                            onDelete = viewModel::deleteGuardrail,
                            onSetEnabled = viewModel::setGuardrailEnabled,
                            onOpenFindings = { navController.navigate("findings") }
                        )
                    }
                    composable("notifications") {
                        val activeComponentId = settings.activeComponents[apiState.selectedRepository]
                        val activeComponent = apiState.architecture.data?.graph?.nodes.orEmpty()
                            .firstOrNull { it.id == activeComponentId || it.label == activeComponentId }
                            ?.let { it.label ?: it.id }
                        NotificationCenterScreen(
                            state = apiState,
                            role = settings.role,
                            activeComponent = activeComponent,
                            onMarkRead = viewModel::markNotificationRead,
                            onMarkAllRead = viewModel::markAllNotificationsRead,
                            onSelectComponent = { navController.navigate("settings") },
                            onOpen = { notification ->
                                viewModel.markNotificationRead(notification.id)
                                navController.navigate("notification/${notification.id}")
                            }
                        )
                    }
                    composable("notification/{id}") { entry ->
                        val id = entry.arguments?.getString("id")
                        NotificationDetailScreen(
                            state = apiState,
                            notificationId = id,
                            onBack = { navController.popBackStack() },
                            onOpenGuardrails = { navController.navigate("guardrails") },
                            onOpenFindings = { navController.navigate("findings") }
                        )
                    }
                    composable("settings") {
                        SettingsScreen(
                            settings = settings,
                            backendStatus = backendStatus,
                            state = apiState,
                            onThemeSelected = viewModel::setThemeMode,
                            onRoleSelected = viewModel::setRole,
                            onActiveComponentSelected = viewModel::setActiveComponent,
                            onBackendUrlSaved = viewModel::setBackendUrl,
                            onCheckBackend = viewModel::checkBackend
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BrandHeader() {
    androidx.compose.foundation.layout.Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .background(
                    brush = androidx.compose.ui.graphics.Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                        )
                    ),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(11.dp)
                )
                .padding(8.dp)
        ) {
            Icon(
                Icons.Outlined.AccountTree,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary
            )
        }
        androidx.compose.foundation.layout.Spacer(Modifier.width(10.dp))
        androidx.compose.foundation.layout.Column {
            Text("ArchLens", style = MaterialTheme.typography.titleLarge)
            Text(
                "ENGINEERING INTELLIGENCE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.sp
            )
        }
    }
}
