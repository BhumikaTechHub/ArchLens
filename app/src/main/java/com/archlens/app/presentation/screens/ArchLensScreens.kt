package com.archlens.app.presentation.screens

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.drawscope.withTransform
import com.archlens.app.data.remote.dto.ArchitectureResponse
import com.archlens.app.data.remote.dto.ComponentMetric
import com.archlens.app.data.remote.dto.DashboardResponse
import com.archlens.app.data.remote.dto.GraphEdge
import com.archlens.app.data.remote.dto.GraphNode
import com.archlens.app.data.remote.dto.ImpactResponse
import com.archlens.app.domain.model.AppSettings
import com.archlens.app.domain.model.AppRole
import com.archlens.app.domain.model.BackendStatus
import com.archlens.app.domain.model.ThemeMode
import com.archlens.app.presentation.ArchLensApiState
import com.archlens.app.presentation.ChatTurn
import com.archlens.app.presentation.RequestState
import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import java.net.URI
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun DashboardScreen(
    backendStatus: BackendStatus,
    state: ArchLensApiState,
    onSelectRepository: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenRepositories: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExplorer: () -> Unit,
    onOpenFindings: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(17.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PageHeading("Architecture, clearly.", "Live insights from your selected repository.")
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onRefresh, enabled = !state.repositories.loading) {
                if (state.repositories.loading) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh repository data")
                }
            }
        }
        RepositorySelector(
            repositories = state.repositories.data.orEmpty(),
            selectedRepository = state.selectedRepository,
            loading = state.repositories.loading,
            onSelect = onSelectRepository,
            onOpenRepositories = onOpenRepositories
        )
        BackendStatusCard(backendStatus)

        when {
            state.repositories.loading && state.repositories.data == null -> LoadingCard("Loading repositories…")
            state.repositories.error != null && state.repositories.data == null -> ErrorCard(
                title = "Repositories unavailable",
                message = state.repositories.error,
                onRetry = onRefresh
            )
            state.selectedRepository.isBlank() -> EmptyStateCard(
                icon = Icons.Outlined.FolderOpen,
                title = "No repositories available",
                message = "Import a GitHub repository or check the backend, then refresh this list.",
                action = onOpenRepositories
            )
            else -> {
                SectionHeading("Architecture overview", state.selectedRepository)
                when {
                    state.dashboard.loading && state.dashboard.data == null -> LoadingCard("Loading dashboard…")
                    state.dashboard.error != null && state.dashboard.data == null -> ErrorCard(
                        "Dashboard unavailable",
                        state.dashboard.error,
                        onRefresh
                    )
                    state.dashboard.data != null -> DashboardMetricsCard(
                        state.dashboard.data,
                        onOpenExplorer,
                        onOpenFindings
                    )
                    else -> EmptyStateCard(
                        Icons.Outlined.AccountTree,
                        "No dashboard data",
                        "The backend returned no dashboard for this repository."
                    )
                }

                SectionHeading("Highly connected components", "From the backend dashboard")
                val components = state.dashboard.data?.topConnectedComponents.orEmpty()
                if (components.isNotEmpty()) {
                    components.forEach { component ->
                        ComponentMetricCard(component, onOpenExplorer)
                    }
                } else if (state.dashboard.loading) {
                    LoadingCard("Loading component metrics…")
                } else {
                    EmptyStateCard(
                        Icons.Outlined.AccountTree,
                        "No component ranking returned",
                        "The backend did not report highly connected components for this repository."
                    )
                }

                SectionHeading("Latest findings", "Backend analyzer results")
                val findings = state.dashboard.data?.findings.orEmpty()
                if (findings.isNotEmpty()) {
                    findings.forEachIndexed { index, finding ->
                        JsonCard("Finding ${index + 1}", finding)
                    }
                    TextButton(onClick = onOpenFindings) { Text("View findings") }
                } else if (state.dashboard.loading) {
                    LoadingCard("Loading findings…")
                } else {
                    EmptyStateCard(
                        Icons.Outlined.CheckCircle,
                        "No findings returned",
                        "The analyzer reported no findings for this repository."
                    )
                }
            }
        }
        TextButton(onClick = onOpenSettings, modifier = Modifier.align(Alignment.Start)) {
            Icon(Icons.Outlined.Settings, null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
            Text("Configure backend")
        }
    }
}

@Composable
fun RepositoriesScreen(
    state: ArchLensApiState,
    backendStatus: BackendStatus,
    onRefresh: () -> Unit,
    onSelect: (String) -> Unit,
    onImport: (String) -> Unit
) {
    var repositoryUrl by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(17.dp)
    ) {
        PageHeading("Repositories", "Select an available repository or import from GitHub.")
        BackendStatusCard(backendStatus)
        SectionHeading("Import from GitHub", "Public or backend-accessible repository")
        OutlinedTextField(
            value = repositoryUrl,
            onValueChange = { repositoryUrl = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            leadingIcon = { Icon(Icons.Outlined.FolderOpen, null) },
            placeholder = { Text("https://github.com/owner/repository") },
            label = { Text("Repository URL") },
            supportingText = { Text("Enter a GitHub HTTPS URL with owner and repository.") }
        )
        Button(
            onClick = { onImport(repositoryUrl) },
            enabled = !state.importedRepository.loading,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            if (state.importedRepository.loading) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Outlined.CloudUpload, null, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(if (state.importedRepository.loading) "Importing…" else "Import repository")
        }
        state.importedRepository.error?.let { ErrorCard("Import failed", it) }
        state.importedRepository.data?.let { response ->
            val importedName = repositoryName(repositoryUrl)
            val confirmed = importedName != null &&
                importedName in state.repositories.data.orEmpty()
            InfoCard(
                title = if (confirmed) "Repository is available" else "Import response received",
                description = if (confirmed) {
                    "$importedName appears in the backend repository list."
                } else {
                    "The backend returned HTTP success, but the refreshed list does not confirm this repository yet."
                }
            )
            JsonCard("Backend import response", response)
        }

        SectionHeading("Available repositories", "Fetched from GET /repositories")
        OutlinedButton(
            onClick = onRefresh,
            enabled = !state.repositories.loading,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            if (state.repositories.loading) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text("Refresh repository list")
        }
        state.repositories.error?.let {
            ErrorCard("Could not load repositories", it, onRefresh)
        }
        val repositories = state.repositories.data
        when {
            state.repositories.loading && repositories == null -> LoadingCard("Loading repositories…")
            repositories.isNullOrEmpty() && state.repositories.error == null -> EmptyStateCard(
                Icons.Outlined.FolderOpen,
                "No repositories returned",
                "The backend repository list is currently empty."
            )
            repositories != null -> repositories.forEach { repository ->
                RepositoryCard(
                    name = repository,
                    selected = state.selectedRepository == repository,
                    onClick = { onSelect(repository) }
                )
            }
        }
    }
}

@Composable
fun ExplorerScreen(
    state: ArchLensApiState,
    onSelectRepository: (String) -> Unit,
    onRefresh: () -> Unit,
    onSelectNode: (String?) -> Unit,
    onOpenRepositories: () -> Unit
) {
    var search by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf("All") }
    val graph = state.architecture.data?.graph
    val allNodes = graph?.nodes.orEmpty()
    val query = search.trim()
    val nodes = allNodes.filter { node ->
        val typeMatches = when (selectedFilter) {
            "Files" -> node.type.equals("file", true)
            "Functions" -> node.type.equals("function", true)
            "Modules" -> node.type.equals("module", true)
            "Classes" -> node.type.equals("class", true)
            else -> true
        }
        typeMatches && (query.isBlank() ||
            node.label.orEmpty().contains(query, true) ||
            node.id.contains(query, true) ||
            node.type.orEmpty().contains(query, true))
    }
    val visibleIds = nodes.mapTo(HashSet()) { it.id }
    val edges = graph?.edges.orEmpty().filter {
        it.source in visibleIds && it.target in visibleIds
    }
    val selectedNode = allNodes.firstOrNull { it.id == state.selectedGraphNodeId }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        PageHeading("Architecture explorer", "Live dependency graph for the selected repository.")
        RepositorySelector(
            state.repositories.data.orEmpty(),
            state.selectedRepository,
            state.repositories.loading,
            onSelectRepository,
            onOpenRepositories
        )
        OutlinedButton(
            onClick = onRefresh,
            enabled = state.selectedRepository.isNotBlank() && !state.architecture.loading,
            modifier = Modifier.align(Alignment.End),
            shape = RoundedCornerShape(12.dp)
        ) {
            if (state.architecture.loading) {
                CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.width(6.dp))
            Text("Refresh graph")
        }
        when {
            state.architecture.loading && state.architecture.data == null -> LoadingCard("Loading architecture graph…")
            state.architecture.error != null && state.architecture.data == null -> ErrorCard(
                "Architecture unavailable",
                state.architecture.error,
                onRefresh
            )
            graph == null -> EmptyStateCard(
                Icons.Outlined.AccountTree,
                "No architecture graph returned",
                "The selected repository has no graph data from the backend."
            )
            else -> {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    placeholder = { Text("Search components") },
                    label = { Text("Filter graph nodes") }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf("All", "Files", "Functions", "Modules", "Classes").forEach { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter) }
                        )
                    }
                }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(330.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    if (nodes.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            EmptyStateCard(
                                icon = Icons.Outlined.Search,
                                title = "No matching graph nodes",
                                message = "Try another search or component type."
                            )
                        }
                    } else {
                        InteractiveDependencyGraph(
                            nodes = nodes,
                            edges = edges,
                            selectedNodeId = state.selectedGraphNodeId,
                            onSelectNode = onSelectNode
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LegendDot(MaterialTheme.colorScheme.primary, "Selected")
                    LegendDot(MaterialTheme.colorScheme.tertiary, "Component")
                    Text(
                        "${nodes.size} nodes · ${edges.size} directed edges",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SectionHeading("Component details", "Select a node in the graph")
                if (selectedNode == null) {
                    EmptyStateCard(
                        Icons.Outlined.Info,
                        "No component selected",
                        "Tap a graph node to inspect its incoming and outgoing dependencies."
                    )
                } else {
                    ComponentDetailsCard(selectedNode, graph.edges.orEmpty())
                }
                SectionHeading("Graph components", "Backend nodes")
                nodes.forEach { node ->
                    RepositoryCard(
                        name = node.label ?: node.id,
                        supporting = "${node.type ?: "Component"} · ${node.id}",
                        selected = node.id == state.selectedGraphNodeId,
                        onClick = { onSelectNode(node.id) }
                    )
                }
            }
        }
    }
}

@Composable
fun FindingsScreen(
    state: ArchLensApiState,
    onSelectRepository: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenRepositories: () -> Unit
) {
    var filter by rememberSaveable { mutableStateOf("All") }
    val dashboard = state.dashboard.data
    val findings = dashboard?.findings.orEmpty().filter { finding ->
        filter == "All" || finding.toString().contains(filter, ignoreCase = true)
    }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        PageHeading("Architecture findings", "Evidence returned by the repository analyzer.")
        RepositorySelector(
            state.repositories.data.orEmpty(),
            state.selectedRepository,
            state.repositories.loading,
            onSelectRepository,
            onOpenRepositories
        )
        OutlinedButton(
            onClick = onRefresh,
            enabled = state.selectedRepository.isNotBlank() && !state.dashboard.loading,
            modifier = Modifier.align(Alignment.End),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text("Refresh findings")
        }
        when {
            state.dashboard.loading && dashboard == null -> LoadingCard("Loading analyzer findings…")
            state.dashboard.error != null && dashboard == null -> ErrorCard(
                "Findings unavailable",
                state.dashboard.error,
                onRefresh
            )
            dashboard == null -> EmptyStateCard(
                Icons.Outlined.WarningAmber,
                "Select a repository",
                "Findings are loaded with the selected repository dashboard."
            )
            else -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("All", "Circular", "Coupling", "Complexity").forEach { category ->
                        FilterChip(
                            selected = filter == category,
                            onClick = { filter = category },
                            label = { Text(category) }
                        )
                    }
                }
                dashboard.summary?.let { summary ->
                    SectionHeading("Severity summary", "Counts supplied by the backend")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        summary.critical?.let { MetricCard("Critical", it.toString()) }
                        summary.high?.let { MetricCard("High", it.toString()) }
                        summary.medium?.let { MetricCard("Medium", it.toString()) }
                        summary.low?.let { MetricCard("Low", it.toString()) }
                    }
                }
                SectionHeading("Findings", "${findings.size} returned for ${state.selectedRepository}")
                if (findings.isEmpty()) {
                    EmptyStateCard(
                        Icons.Outlined.CheckCircle,
                        "No matching findings",
                        if (dashboard.findings.isNullOrEmpty()) {
                            "The backend returned no architecture findings."
                        } else {
                            "No findings match the selected filter."
                        }
                    )
                } else {
                    findings.forEachIndexed { index, finding ->
                        JsonCard("Finding ${index + 1}", finding)
                    }
                }
            }
        }
    }
}

@Composable
fun AssistantScreen(
    state: ArchLensApiState,
    onSelectRepository: (String) -> Unit,
    onOpenRepositories: () -> Unit,
    onAsk: (String) -> Unit
) {
    var question by rememberSaveable { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        PageHeading("Ask ArchLens", "Answers come from the selected repository's RAG service.")
        RepositorySelector(
            state.repositories.data.orEmpty(),
            state.selectedRepository,
            state.repositories.loading,
            onSelectRepository,
            onOpenRepositories
        )
        if (state.chatTurns.isEmpty() && !state.asking && state.askError == null) {
            EmptyStateCard(
                Icons.Outlined.AutoAwesome,
                "Ask about this repository",
                "Your question and selected repository will be sent to the backend."
            )
        }
        state.chatTurns.forEach { turn -> ChatTurnCard(turn) }
        if (state.asking) LoadingCard("Waiting for the RAG service…")
        state.askError?.let { ErrorCard("Could not get an answer", it) }
        OutlinedTextField(
            value = question,
            onValueChange = { question = it },
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
            enabled = !state.asking,
            shape = RoundedCornerShape(16.dp),
            placeholder = { Text("Ask about dependencies, architecture or code…") },
            label = { Text("Question") }
        )
        Button(
            onClick = {
                focusManager.clearFocus()
                onAsk(question)
                question = ""
            },
            enabled = !state.asking && question.isNotBlank() && state.selectedRepository.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            if (state.asking) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Outlined.AutoAwesome, null, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(if (state.asking) "Generating answer…" else "Ask ArchLens")
        }
    }
}

@Composable
fun ImpactAnalysisScreen(
    state: ArchLensApiState,
    onSelectRepository: (String) -> Unit,
    onOpenRepositories: () -> Unit,
    onAnalyze: (String, Int) -> Unit
) {
    val graphNodes = state.architecture.data?.graph?.nodes.orEmpty()
    var component by rememberSaveable(state.selectedRepository) { mutableStateOf("") }
    var depthText by rememberSaveable { mutableStateOf("10") }
    var expanded by remember { mutableStateOf(false) }
    val depth = depthText.toIntOrNull()
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        PageHeading("Change impact", "Estimate affected components using the backend architecture graph.")
        RepositorySelector(
            state.repositories.data.orEmpty(),
            state.selectedRepository,
            state.repositories.loading,
            onSelectRepository,
            onOpenRepositories
        )
        Box {
            OutlinedTextField(
                value = component,
                onValueChange = { component = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                label = { Text("Component name or graph ID") },
                placeholder = { Text("Select a component or enter its identifier") },
                supportingText = {
                    Text("Choose a component from the selected repository graph, or enter its backend identifier.")
                }
            )
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                graphNodes.forEach { node ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(node.label ?: node.id)
                                Text(node.id, style = MaterialTheme.typography.labelSmall)
                            }
                        },
                        onClick = {
                            component = node.id
                            expanded = false
                        }
                    )
                }
            }
        }
        if (graphNodes.isNotEmpty()) {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Outlined.AccountTree, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Choose from ${graphNodes.size} graph components")
            }
        }
        OutlinedTextField(
            value = depthText,
            onValueChange = { depthText = it.filter(Char::isDigit).take(2) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            label = { Text("Maximum dependency depth") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            supportingText = { Text("Enter a value from 1 to 50.") }
        )
        Button(
            onClick = { if (depth != null) onAnalyze(component, depth) },
            enabled = !state.impact.loading &&
                state.selectedRepository.isNotBlank() &&
                component.isNotBlank() &&
                depth != null && depth in 1..50,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            if (state.impact.loading) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Outlined.Search, null, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(if (state.impact.loading) "Analyzing…" else "Analyze impact")
        }
        state.impact.error?.let { ErrorCard("Impact analysis failed", it) }
        state.impact.data?.let { ImpactResultContent(it) }
    }
}

@Composable
fun SettingsScreen(
    settings: AppSettings,
    backendStatus: BackendStatus,
    state: ArchLensApiState,
    onThemeSelected: (ThemeMode) -> Unit,
    onRoleSelected: (com.archlens.app.domain.model.AppRole) -> Unit,
    onActiveComponentSelected: (String?) -> Unit,
    onBackendUrlSaved: (String) -> Unit,
    onCheckBackend: (String) -> Unit
) {
    var backendUrl by remember(settings.backendUrl) { mutableStateOf(settings.backendUrl) }
    var urlError by rememberSaveable { mutableStateOf<String?>(null) }
    var componentMenuExpanded by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(17.dp)
    ) {
        PageHeading("Settings", "Theme, backend connection and app information.")
        SectionHeading("Appearance", "Applied immediately")
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = settings.themeMode == mode,
                            onClick = { onThemeSelected(mode) }
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(mode.label(), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            SectionHeading("Role", "Controls role-appropriate actions")
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    AppRole.entries.forEach { role ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.role == role,
                                onClick = { onRoleSelected(role) }
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (role == AppRole.DEVELOPER) "Developer" else "Engineering Manager",
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            }
            Text(
                "Role selection is an Android UI preference and does not grant backend authorization.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (settings.role == AppRole.ENGINEERING_MANAGER) {
                Text(
                    "Team role management requires authenticated FastAPI role endpoints and is currently unavailable.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (settings.role == AppRole.DEVELOPER) {
            SectionHeading("Active working component", "Prioritize Developer notifications")
            val components = state.architecture.data?.graph?.nodes.orEmpty()
            val activeComponentId = settings.activeComponents[state.selectedRepository]
            val activeComponent = components.firstOrNull {
                it.id == activeComponentId || it.label == activeComponentId
            }
            Box {
                OutlinedButton(
                    onClick = { componentMenuExpanded = true },
                    enabled = state.selectedRepository.isNotBlank() && components.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        activeComponent?.let { it.label ?: it.id }
                            ?: "Select a component",
                        modifier = Modifier.weight(1f)
                    )
                }
                DropdownMenu(
                    expanded = componentMenuExpanded,
                    onDismissRequest = { componentMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("No active component") },
                        onClick = {
                            onActiveComponentSelected(null)
                            componentMenuExpanded = false
                        }
                    )
                    components.forEach { node ->
                        DropdownMenuItem(
                            text = { Text(node.label ?: node.id) },
                            onClick = {
                                onActiveComponentSelected(node.id)
                                componentMenuExpanded = false
                            }
                        )
                    }
                }
            }
            Text(
                when {
                    state.selectedRepository.isBlank() ->
                        "Select a repository before choosing a component."
                    components.isEmpty() ->
                        "No components are available until the repository architecture graph is loaded."
                    activeComponent == null ->
                        "Select an existing graph component. No team assignment is assumed."
                    else ->
                        "Developer notifications are limited to findings affecting ${activeComponent.label ?: activeComponent.id}."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        SectionHeading("Backend", "FastAPI base URL")
        OutlinedTextField(
            value = backendUrl,
            onValueChange = {
                backendUrl = it
                urlError = null
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            label = { Text("API base URL") },
            supportingText = { Text("Development default: https://archlens-6dxl.onrender.com/") },
            isError = urlError != null
        )
        urlError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            onClick = {
                val validated = validateBackendUrl(backendUrl)
                if (validated == null) {
                    urlError = "Enter a valid HTTP or HTTPS URL with a host."
                } else {
                    backendUrl = validated
                    urlError = null
                    onBackendUrlSaved(validated)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Outlined.Tune, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Save backend URL")
        }
        OutlinedButton(
            onClick = { onCheckBackend(backendUrl) },
            modifier = Modifier.fillMaxWidth(),
            enabled = backendStatus !is BackendStatus.Checking,
            shape = RoundedCornerShape(14.dp)
        ) {
            if (backendStatus is BackendStatus.Checking) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Outlined.Sync, null, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text("Test connection")
        }
        BackendStatusCard(backendStatus)

        SectionHeading("Privacy", "Repository data is requested from your backend")
        InfoCard(
            title = "No local repository cache",
            description = "Repository and analysis data are loaded from the configured backend and are not persisted by this app."
        )
        SectionHeading("About", "ArchLens for Android")
        InfoCard(
            title = "ArchLens",
            description = "Native Android client · version 0.1.0 · Minimum Android 8.0 (API 26)"
        )
    }
}

@Composable
private fun DashboardMetricsCard(
    dashboard: DashboardResponse,
    onOpenExplorer: () -> Unit,
    onOpenFindings: () -> Unit
) {
    val metrics = dashboard.metrics
    val summary = dashboard.summary
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            dashboard.health?.let { health ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Health · ${health.label ?: "Backend score"}", style = MaterialTheme.typography.titleSmall)
                        Text(
                            health.method ?: "Health score supplied by the backend.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    health.score?.let { Text(formatNumber(it), style = MaterialTheme.typography.headlineSmall) }
                }
            }
            val metricItems = listOfNotNull(
                metrics?.totalComponents?.let { "Components" to it.toString() },
                metrics?.totalRelationships?.let { "Dependencies" to it.toString() },
                summary?.circularDependencyGroups?.let { "Circular groups" to it.toString() },
                metrics?.averageComplexity?.let { "Average complexity" to formatNumber(it) },
                metrics?.averageConnectionsPerComponent?.let { "Avg. connections" to formatNumber(it) },
                metrics?.graphDensity?.let { "Graph density" to formatNumber(it) },
                summary?.totalFindings?.let { "Findings" to it.toString() },
                metrics?.isolatedComponents?.let { "Isolated components" to it.toString() }
            )
            metricItems.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    row.forEach { (label, value) ->
                        MetricCard(label, value, Modifier.weight(1f))
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            if (metricItems.isEmpty() && dashboard.health == null) {
                Text(
                    "No metrics were included in the backend response.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenExplorer, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Outlined.AccountTree, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Explore graph")
                }
                OutlinedButton(onClick = onOpenFindings, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Outlined.WarningAmber, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Findings")
                }
            }
        }
    }
}

@Composable
private fun ComponentMetricCard(component: ComponentMetric, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.AccountTree, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(component.label ?: component.id.orEmpty(), fontWeight = FontWeight.SemiBold)
                Text(
                    listOfNotNull(component.type, component.file?.takeIf(String::isNotBlank))
                        .joinToString(" · "),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            component.totalConnections?.let {
                Text("$it links", color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun InteractiveDependencyGraph(
    nodes: List<GraphNode>,
    edges: List<GraphEdge>,
    selectedNodeId: String?,
    onSelectNode: (String) -> Unit
) {
    var scale by remember(nodes) { mutableFloatStateOf(1f) }
    var pan by remember(nodes) { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    val nodeColor = MaterialTheme.colorScheme.tertiary
    val selectedColor = MaterialTheme.colorScheme.primary
    val edgeColor = MaterialTheme.colorScheme.outline
    val textColor = MaterialTheme.colorScheme.onSurface
    Box(Modifier.fillMaxSize()) {
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(nodes) {
                    detectTransformGestures { _, gesturePan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(0.55f, 3f)
                        pan = Offset(
                            (pan.x + gesturePan.x).coerceIn(-size.width.toFloat(), size.width.toFloat()),
                            (pan.y + gesturePan.y).coerceIn(-size.height.toFloat(), size.height.toFloat())
                        )
                    }
                }
                .pointerInput(nodes, scale, pan) {
                    detectTapGestures { tap ->
                        val baseTap = Offset((tap.x - pan.x) / scale, (tap.y - pan.y) / scale)
                        val radius = with(density) { 24.dp.toPx() }
                        val picked = nodePositions(nodes, Size(size.width.toFloat(), size.height.toFloat()))
                            .entries
                            .firstOrNull { (_, point) -> (point - baseTap).getDistance() <= radius * 1.5f }
                        picked?.key?.let(onSelectNode)
                    }
                }
        ) {
            val positions = nodePositions(nodes, size)
            val radius = (with(density) { 20.dp.toPx() } - nodes.size * 0.12f)
                .coerceIn(with(density) { 8.dp.toPx() }, with(density) { 20.dp.toPx() })
            withTransform({
                translate(pan.x, pan.y)
                scale(scale, scale, pivot = Offset.Zero)
            }) {
                edges.forEach { edge ->
                    val start = positions[edge.source] ?: return@forEach
                    val end = positions[edge.target] ?: return@forEach
                    drawDirectedEdge(start, end, radius, edgeColor)
                }
                nodes.forEach { node ->
                    val point = positions[node.id] ?: return@forEach
                    val color = if (node.id == selectedNodeId) selectedColor else nodeColor
                    drawCircle(color.copy(alpha = 0.15f), radius * 1.5f, point)
                    drawCircle(color, radius, point)
                    val label = (node.label ?: node.id).take(18)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        this.color = textColor.toArgb()
                        textAlign = Paint.Align.CENTER
                        textSize = with(density) { 11.sp.toPx() }
                    }
                    drawContext.canvas.nativeCanvas.drawText(
                        label,
                        point.x,
                        point.y + radius + with(density) { 13.dp.toPx() },
                        paint
                    )
                }
            }
        }
        Row(
            Modifier
                .align(Alignment.TopEnd)
                .padding(7.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = { scale = (scale * 1.2f).coerceAtMost(3f) }) {
                Icon(Icons.Outlined.ZoomIn, contentDescription = "Zoom in")
            }
            IconButton(onClick = { scale = (scale / 1.2f).coerceAtLeast(0.55f) }) {
                Icon(Icons.Outlined.ZoomOut, contentDescription = "Zoom out")
            }
            TextButton(onClick = {
                scale = 1f
                pan = Offset.Zero
            }) { Text("Reset") }
        }
    }
}

private fun nodePositions(count: Int, size: Size): Map<String, Offset> {
    if (count <= 0) return emptyMap()
    val center = Offset(size.width / 2f, size.height / 2f)
    val radius = min(size.width, size.height) * 0.34f
    return (0 until count).associate { index ->
        val angle = -PI / 2.0 + 2.0 * PI * index / count
        val position = if (count == 1) center else Offset(
            center.x + cos(angle).toFloat() * radius,
            center.y + sin(angle).toFloat() * radius
        )
        index.toString() to position
    }
}

private fun nodePositions(nodes: List<GraphNode>, size: Size): Map<String, Offset> {
    val count = nodes.size
    val indexed = nodePositions(count, size)
    return nodes.mapIndexedNotNull { index, node ->
        indexed[index.toString()]?.let { node.id to it }
    }.toMap()
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDirectedEdge(
    start: Offset,
    end: Offset,
    radius: Float,
    color: Color
) {
    val vector = end - start
    val length = vector.getDistance()
    if (length <= radius * 2f) return
    val direction = vector / length
    val lineStart = start + direction * radius
    val tip = end - direction * radius
    val arrowLength = 9.dp.toPx()
    val arrowWidth = 5.dp.toPx()
    drawLine(color, lineStart, tip, strokeWidth = 1.5.dp.toPx())
    val base = tip - direction * arrowLength
    val perpendicular = Offset(-direction.y, direction.x) * arrowWidth
    val arrow = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(base.x + perpendicular.x, base.y + perpendicular.y)
        lineTo(base.x - perpendicular.x, base.y - perpendicular.y)
        close()
    }
    drawPath(arrow, color)
}

@Composable
private fun ComponentDetailsCard(node: GraphNode, edges: List<GraphEdge>) {
    val incoming = edges.filter { it.target == node.id }
    val outgoing = edges.filter { it.source == node.id }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(17.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(node.label ?: node.id, style = MaterialTheme.typography.titleMedium)
            Text(
                node.id,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
            Text("Type: ${node.type ?: "not provided"}")
            Text("Incoming dependencies: ${incoming.size}")
            incoming.forEach { edge ->
                Text(
                    "${edge.source}  ← ${edge.relationship ?: "related"}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Text("Outgoing dependencies: ${outgoing.size}")
            outgoing.forEach { edge ->
                Text(
                    "${edge.relationship ?: "related"} → ${edge.target}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun ImpactResultContent(response: ImpactResponse) {
    val summary = response.summary
    SectionHeading("Impact result", response.repository ?: "Backend response")
    response.selectedComponent?.let { selected ->
        InfoCard(
            title = selected.label ?: selected.id.orEmpty(),
            description = listOfNotNull(selected.type, selected.id).joinToString(" · ")
        )
    }
    if (summary != null) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                summary.impactScore?.let { Text("Impact score: ${formatNumber(it)}", style = MaterialTheme.typography.titleLarge) }
                summary.overallRisk?.let { Text("Overall risk: $it", style = MaterialTheme.typography.titleMedium) }
                summary.directDependencies?.let { Text("Direct dependencies: $it") }
                summary.indirectDependencies?.let { Text("Indirect dependencies: $it") }
                summary.relatedTests?.let { Text("Related tests: $it") }
                Text(
                    "Impact score is a backend heuristic, not a probability of failure.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
    SectionHeading(
        "Affected components",
        "${response.impactedComponents?.size ?: 0} returned"
    )
    val components = response.impactedComponents.orEmpty()
    if (components.isEmpty()) {
        EmptyStateCard(
            Icons.Outlined.CheckCircle,
            "No affected components returned",
            "The backend did not report any impacted components for this request."
        )
    } else {
        components.forEach { item ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(15.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(item.label ?: item.id.orEmpty(), style = MaterialTheme.typography.titleSmall)
                    Text(
                        listOfNotNull(item.risk, item.direction, item.depth?.let { "depth $it" }, item.relationship)
                            .joinToString(" · "),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                    item.dependencyPath?.nodes.orEmpty().forEachIndexed { index, node ->
                        val relationship = node.relationshipToNext?.let { " —$it→" }.orEmpty()
                        Text(
                            "${index + 1}. ${node.label ?: node.id.orEmpty()}$relationship",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
    response.relatedTests?.takeIf(List<JsonElement>::isNotEmpty)?.let { tests ->
        SectionHeading("Related tests", "${tests.size} returned")
        tests.forEachIndexed { index, test -> JsonCard("Test ${index + 1}", test) }
    }
    response.limitations?.takeIf(List<String>::isNotEmpty)?.let { limitations ->
        SectionHeading("Backend limitations", "Provided with this impact result")
        limitations.forEach { Text("• $it", color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun ChatTurnCard(turn: ChatTurn) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(17.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("You", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(turn.question, style = MaterialTheme.typography.bodyLarge)
            Text("Backend response", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            JsonText(turn.response)
        }
    }
}

@Composable
private fun RepositorySelector(
    repositories: List<String>,
    selectedRepository: String,
    loading: Boolean,
    onSelect: (String) -> Unit,
    onOpenRepositories: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = {
                if (repositories.isEmpty()) onOpenRepositories() else expanded = true
            },
            enabled = !loading,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Outlined.FolderOpen, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(9.dp))
            Text(
                when {
                    loading && repositories.isEmpty() -> "Loading repositories…"
                    selectedRepository.isNotBlank() -> selectedRepository
                    else -> "Choose a repository"
                },
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            repositories.forEach { repository ->
                DropdownMenuItem(
                    text = { Text(repository) },
                    onClick = {
                        expanded = false
                        onSelect(repository)
                    }
                )
            }
        }
    }
}

@Composable
private fun RepositoryCard(
    name: String,
    supporting: String? = null,
    selected: Boolean,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                if (selected) Icons.Outlined.CheckCircle else Icons.Outlined.FolderOpen,
                null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(name, fontWeight = FontWeight.SemiBold)
                supporting?.let {
                    Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (selected) Text("Selected", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun MetricCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun LoadingCard(message: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ErrorCard(
    title: String,
    message: String,
    onRetry: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onErrorContainer)
            Text(message, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
            onRetry?.let { retry ->
                TextButton(onClick = retry) {
                    Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Retry")
                }
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    message: String,
    action: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(25.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            action?.let {
                OutlinedButton(onClick = it, shape = RoundedCornerShape(12.dp)) {
                    Text("Open repositories")
                }
            }
        }
    }
}

@Composable
private fun BackendStatusCard(status: BackendStatus) {
    val (icon, title, description, tint) = when (status) {
        BackendStatus.NotChecked -> StatusPresentation(
            Icons.Outlined.CloudOff,
            "Not checked",
            "Connect to the configured backend to load live data.",
            MaterialTheme.colorScheme.onSurfaceVariant
        )
        BackendStatus.Checking -> StatusPresentation(
            Icons.Outlined.Sync,
            "Checking connection",
            "Requesting the backend health endpoint…",
            MaterialTheme.colorScheme.primary
        )
        is BackendStatus.Connected -> StatusPresentation(
            Icons.Outlined.CheckCircle,
            "Backend connected",
            status.title ?: "Backend health check succeeded.",
            MaterialTheme.colorScheme.primary
        )
        is BackendStatus.Error -> StatusPresentation(
            Icons.Outlined.CloudOff,
            "Connection unavailable",
            status.message,
            MaterialTheme.colorScheme.error
        )
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(11.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun PageHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun SectionHeading(title: String, supporting: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(supporting, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun InfoCard(title: String, description: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Outlined.Info, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun JsonCard(title: String, value: JsonElement) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(15.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            JsonText(value)
        }
    }
}

@Composable
private fun JsonText(value: JsonElement) {
    val formatted = remember(value) {
        GsonBuilder().setPrettyPrinting().create().toJson(value)
    }
    Text(
        formatted,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall
    )
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Spacer(Modifier.width(5.dp))
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
    }
}

private data class StatusPresentation(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: String,
    val description: String,
    val tint: Color
)

private fun formatNumber(value: Number): String {
    val double = value.toDouble()
    return if (double % 1.0 == 0.0) double.toLong().toString() else "%.3f".format(double).trimEnd('0').trimEnd('.')
}

private fun repositoryName(url: String): String? {
    val uri = runCatching { URI(url) }.getOrNull() ?: return null
    return uri.path.trim('/').substringAfterLast('/').removeSuffix(".git").takeIf(String::isNotBlank)
}

private fun validateBackendUrl(value: String): String? {
    val candidate = value.trim()
    val uri = runCatching { URI(candidate) }.getOrNull() ?: return null
    return candidate.takeIf {
        (uri.scheme == "http" || uri.scheme == "https") && !uri.host.isNullOrBlank()
    }
}

private fun ThemeMode.label(): String = when (this) {
    ThemeMode.SYSTEM -> "System default"
    ThemeMode.LIGHT -> "Light"
    ThemeMode.DARK -> "Dark"
}
