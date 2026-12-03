/*package com.archlens.app.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.archlens.app.presentation.ArchLensApiState

@Composable
fun EvolutionScreen(
    state: ArchLensApiState,
    onRefresh: () -> Unit,
    onStartWatch: (String) -> Unit,
    onStopWatch: () -> Unit
) {
    val repo = state.selectedRepository
    val isWatching = state.watchStatus.data?.watching?.contains(repo) == true
    val analysisStatus = state.watchAnalysisStatus.data?.repositories?.get(repo)
    val latest = state.latestChanges.data
    val history = state.architectureHistory.data?.history.orEmpty()

    var watchPath by rememberSaveable(repo) {
        mutableStateOf("/home/vboxuser/Documents/old archlens/ArchLens-main/evaluation/demo_repos")
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Live Evolution", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = if (repo.isBlank()) "No repository selected" else "Repository: $repo",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh evolution")
                }
            }
        }

        // Watcher Controls Card
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isWatching) "Watcher: Active" else "Watcher: Stopped",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (analysisStatus != null) {
                        Text(
                            text = "Analysis stage: ${analysisStatus.stage}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (!analysisStatus.error.isNullOrBlank()) {
                            Text(
                                text = "Error: ${analysisStatus.error}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    if (!isWatching) {
                        OutlinedTextField(
                            value = watchPath,
                            onValueChange = { watchPath = it },
                            label = { Text("Ubuntu VM Repository Path") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { onStartWatch(watchPath) },
                            enabled = repo.isNotBlank() && watchPath.isNotBlank()
                        ) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Start Watching")
                        }
                    } else {
                        OutlinedButton(onClick = onStopWatch) {
                            Icon(Icons.Outlined.Stop, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Stop Watching")
                        }
                    }
                }
            }
        }

        // Latest Change Report Card
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Latest Architecture Diff", style = MaterialTheme.typography.titleMedium)

                    when {
                        state.latestChanges.loading -> CircularProgressIndicator()
                        latest == null -> Text(
                            text = state.latestChanges.error ?: "No change reports recorded yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        else -> {
                            Text(
                                text = "Updated: ${latest.timestamp}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "+${latest.summary.addedComponents} added · " +
                                        "-${latest.summary.removedComponents} removed · " +
                                        "~${latest.summary.modifiedComponents} modified components",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "+${latest.summary.addedDependencies} added · " +
                                        "-${latest.summary.removedDependencies} removed dependencies",
                                style = MaterialTheme.typography.bodyMedium
                            )

                            if (latest.changes.addedComponents.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text("Added Components:", style = MaterialTheme.typography.labelLarge)
                                latest.changes.addedComponents.take(8).forEach { comp ->
                                    Text(
                                        text = "• [${comp.type ?: "item"}] ${comp.label ?: comp.key}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }

                            if (latest.risks.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Detected Risks:",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.error
                                )
                                latest.risks.forEach { risk ->
                                    Text(
                                        text = "• [${risk.severity.uppercase()}] ${risk.message}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // History Section
        item {
            Text(
                text = "Change History (${history.size})",
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (history.isEmpty() && !state.architectureHistory.loading) {
            item {
                Text(
                    text = "Save a Python file in the watched repository to see evolution history here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(history) { report ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(report.timestamp, style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = "+${report.summary.addedComponents} / " +
                                    "-${report.summary.removedComponents} / " +
                                    "~${report.summary.modifiedComponents} components · " +
                                    "${report.risks.size} risks",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (report.changedFiles.isNotEmpty()) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Text(
                                text = report.changedFiles.joinToString { it.substringAfterLast('/') },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

*/
package com.archlens.app.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.archlens.app.presentation.ArchLensApiState

@Composable
fun EvolutionScreen(
    state: ArchLensApiState,
    onRefresh: () -> Unit,
    onStartWatch: (String) -> Unit,
    onStopWatch: () -> Unit
) {
    val repo = state.selectedRepository
    val watchedRepos = state.watchStatus.data?.watching.orEmpty()
    val isWatching = repo.isNotBlank() && watchedRepos.contains(repo)
    val otherWatchedRepos = watchedRepos.filter { it != repo }
    val analysisStatus = state.watchAnalysisStatus.data?.repositories?.get(repo)
    val latest = state.latestChanges.data
    val history = state.architectureHistory.data?.history.orEmpty()

    val defaultWatchPath = remember(repo) {
        when {
            repo.isBlank() -> ""
            repo.startsWith("gh_") -> "imported_repositories/repositories/$repo"
            else -> "evaluation/demo_repos/$repo"
        }
    }

    var showCustomPath by rememberSaveable(repo) { mutableStateOf(false) }
    var customPath by rememberSaveable(repo) { mutableStateOf(defaultWatchPath) }
    val effectivePath = if (showCustomPath) customPath.trim() else defaultWatchPath

    LaunchedEffect(repo) {
        if (repo.isNotBlank()) {
            onRefresh()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Live Evolution", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = if (repo.isBlank()) "No repository selected" else "Repository: $repo",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh evolution")
                }
            }
        }

        // Watcher Controls Card
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isWatching) "Watcher: Active" else "Watcher: Stopped",
                        style = MaterialTheme.typography.titleMedium
                    )

                    if (otherWatchedRepos.isNotEmpty() && !isWatching) {
                        Text(
                            text = "Another repository is currently being watched: ${otherWatchedRepos.joinToString()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (analysisStatus != null) {
                        Text(
                            text = "Analysis stage: ${analysisStatus.stage}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (!analysisStatus.error.isNullOrBlank()) {
                            Text(
                                text = "Error: ${analysisStatus.error}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    if (!isWatching) {
                        if (repo.isBlank()) {
                            Text(
                                text = "Select or import a repository in the Repos tab to start watching.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = "Target path: $effectivePath",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (showCustomPath) {
                                OutlinedTextField(
                                    value = customPath,
                                    onValueChange = { customPath = it },
                                    label = { Text("Custom Repository Path") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onStartWatch(effectivePath) },
                                    enabled = effectivePath.isNotBlank()
                                ) {
                                    Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Start Watching")
                                }

                                TextButton(onClick = { showCustomPath = !showCustomPath }) {
                                    Text(if (showCustomPath) "Use default path" else "Custom path")
                                }
                            }
                        }
                    } else {
                        OutlinedButton(onClick = onStopWatch) {
                            Icon(Icons.Outlined.Stop, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Stop Watching")
                        }
                    }
                }
            }
        }

        // Latest Change Report Card
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Latest Architecture Diff", style = MaterialTheme.typography.titleMedium)

                    when {
                        state.latestChanges.loading -> CircularProgressIndicator()
                        latest == null -> Text(
                            text = state.latestChanges.error ?: "No change reports recorded yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        else -> {
                            Text(
                                text = "Updated: ${latest.timestamp}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "+${latest.summary.addedComponents} added · " +
                                        "-${latest.summary.removedComponents} removed · " +
                                        "~${latest.summary.modifiedComponents} modified components",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "+${latest.summary.addedDependencies} added · " +
                                        "-${latest.summary.removedDependencies} removed dependencies",
                                style = MaterialTheme.typography.bodyMedium
                            )

                            if (latest.changes.addedComponents.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text("Added Components:", style = MaterialTheme.typography.labelLarge)
                                latest.changes.addedComponents.take(8).forEach { comp ->
                                    Text(
                                        text = "• [${comp.type ?: "item"}] ${comp.label ?: comp.key}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }

                            if (latest.risks.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Detected Risks:",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.error
                                )
                                latest.risks.forEach { risk ->
                                    Text(
                                        text = "• [${risk.severity.uppercase()}] ${risk.message}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // History Section
        item {
            Text(
                text = "Change History (${history.size})",
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (history.isEmpty() && !state.architectureHistory.loading) {
            item {
                Text(
                    text = "Save a Python file in the watched repository to see evolution history here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(history) { report ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(report.timestamp, style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = "+${report.summary.addedComponents} / " +
                                    "-${report.summary.removedComponents} / " +
                                    "~${report.summary.modifiedComponents} components · " +
                                    "${report.risks.size} risks",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (report.changedFiles.isNotEmpty()) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Text(
                                text = report.changedFiles.joinToString { it.substringAfterLast('/') },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}