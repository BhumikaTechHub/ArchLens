package com.archlens.app.presentation.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import com.archlens.app.data.notification.ArchLensNotificationPoster
import com.archlens.app.domain.model.AppPermission
import com.archlens.app.domain.model.AppPermissions
import com.archlens.app.domain.model.AppRole
import com.archlens.app.domain.model.ArchLensNotification
import com.archlens.app.domain.model.BoundaryDirection
import com.archlens.app.domain.model.GuardrailPolicy
import com.archlens.app.domain.model.GuardrailRule
import com.archlens.app.domain.model.NotificationSeverity
import com.archlens.app.presentation.ArchLensApiState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlinx.coroutines.launch

@Composable
fun GuardrailsScreen(
    state: ArchLensApiState,
    role: AppRole,
    onCreate: suspend (GuardrailPolicy) -> Result<Unit>,
    onUpdate: suspend (GuardrailPolicy) -> Result<Unit>,
    onDelete: (String) -> Boolean,
    onSetEnabled: (String, Boolean) -> Boolean,
    onOpenFindings: () -> Unit
) {
    var editorPolicy by remember { mutableStateOf<GuardrailPolicy?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    val canManage = AppPermissions.can(role, AppPermission.MANAGE_GUARDRAILS)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        PageHeading(
            "Architecture guardrails",
            if (canManage) {
                "Manage device-local policies and review violations."
            } else {
                "View active guardrails and violations for the selected repository."
            }
        )

        if (!canManage) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    "Developer role: guardrail policies are read-only. Violations are evaluated from live analyzer data.",
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Manager role · Local policy configuration",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        "Policies are stored on this device. Backend authorization and shared team policies require new FastAPI endpoints.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Button(
                onClick = {
                    editorPolicy = null
                    showEditor = true
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Outlined.Policy, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Create guardrail")
            }
        }

        if (state.guardrailsLoading) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Text("Evaluating guardrails…")
            }
        }
        state.guardrailsError?.let { message ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                Text(
                    message,
                    modifier = Modifier.padding(12.dp),
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }

        SectionHeading("Policies", "${state.guardrailPolicies.count { it.enabled }} enabled")
        if (state.guardrailPolicies.isEmpty()) {
            EmptyStateCard(
                Icons.Outlined.Policy,
                "No guardrails configured",
                "The analyzer has no local policies to evaluate."
            )
        } else {
            state.guardrailPolicies.forEach { policy ->
                GuardrailPolicyCard(
                    policy = policy,
                    canManage = canManage,
                    onEdit = {
                        editorPolicy = policy
                        showEditor = true
                    },
                    onDelete = { onDelete(policy.id) },
                    onSetEnabled = { enabled -> onSetEnabled(policy.id, enabled) }
                )
            }
        }

        SectionHeading(
            "Violations",
            "${state.guardrailViolations.size} for ${state.selectedRepository.ifBlank { "no repository" }}"
        )
        if (state.selectedRepository.isBlank()) {
            EmptyStateCard(
                Icons.Outlined.AccountTree,
                "Select a repository",
                "Violations are evaluated from the selected repository dashboard and architecture graph."
            )
        } else if (state.guardrailViolations.isEmpty() &&
            !state.guardrailsLoading &&
            state.dashboard.data != null &&
            state.architecture.data != null
        ) {
            EmptyStateCard(
                Icons.Outlined.AccountTree,
                "No active violations",
                "The selected policies found no violations in the currently loaded analyzer data."
            )
        } else {
            state.guardrailViolations.forEach { violation ->
                GuardrailViolationCard(
                    violation = violation,
                    onOpenFindings = onOpenFindings
                )
            }
        }
    }

    if (showEditor) {
        GuardrailEditorDialog(
            initial = editorPolicy,
            repository = state.selectedRepository,
            componentReferences = state.architecture.data?.graph?.nodes.orEmpty().let { nodes ->
                nodes.map { it.id }.toSet() +
                    nodes.mapNotNull { node ->
                        node.label?.takeIf { label ->
                            nodes.count { it.label.equals(label, ignoreCase = true) } == 1
                        }
                    }
            },
            onDismiss = { showEditor = false },
            onSave = { policy ->
                if (editorPolicy == null) onCreate(policy) else onUpdate(policy)
            }
        )
    }
}

@Composable
private fun GuardrailPolicyCard(
    policy: GuardrailPolicy,
    canManage: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSetEnabled: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(policy.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        policy.rule.name.replace('_', ' ').lowercase()
                            .replaceFirstChar(Char::titlecase),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    policy.severity.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = severityColor(policy.severity)
                )
            }
            Text(
                policy.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            policy.repository?.takeIf(String::isNotBlank)?.let {
                Text("Repository: $it", style = MaterialTheme.typography.bodySmall)
            }
            policy.sourceModule?.let { source ->
                Text(
                    "Source: $source → ${policy.targetModule.orEmpty()}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            policy.boundaryDirection?.let { direction ->
                Text(
                    "Boundary: ${direction.name.replace('_', ' ').lowercase().replaceFirstChar(Char::titlecase)}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            policy.threshold?.let {
                Text("Threshold: $it", style = MaterialTheme.typography.bodySmall)
            }
            if (policy.rule == GuardrailRule.MAX_COMPONENT_COMPLEXITY) {
                Text(
                    "Not evaluable: per-component complexity is not returned by the current backend contract.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (canManage) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (policy.enabled) "Enabled" else "Disabled",
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = policy.enabled,
                        onCheckedChange = onSetEnabled
                    )
                    TextButton(onClick = onEdit) { Text("Edit") }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = "Delete guardrail",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GuardrailViolationCard(
    violation: com.archlens.app.domain.model.GuardrailViolation,
    onOpenFindings: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.WarningAmber,
                    null,
                    tint = severityColor(violation.severity)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    violation.ruleName,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    violation.severity.name,
                    color = severityColor(violation.severity),
                    style = MaterialTheme.typography.labelMedium
                )
            }
            Text(violation.description, style = MaterialTheme.typography.bodyMedium)
            Text(
                "Repository: ${violation.repository}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Affected component: ${violation.affectedComponent}",
                style = MaterialTheme.typography.bodySmall
            )
            violation.evidence?.let {
                Text("Evidence: $it", style = MaterialTheme.typography.bodySmall)
            }
            if (violation.dependencyPath.isNotEmpty()) {
                Text(
                    "Dependency path: ${violation.dependencyPath.joinToString(" -> ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                "Remediation: ${violation.remediation}",
                style = MaterialTheme.typography.bodySmall
            )
            OutlinedButton(
                onClick = onOpenFindings,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Open architecture findings")
            }
        }
    }
}

@Composable
private fun GuardrailEditorDialog(
    initial: GuardrailPolicy?,
    repository: String,
    componentReferences: Set<String>,
    onDismiss: () -> Unit,
    onSave: suspend (GuardrailPolicy) -> Result<Unit>
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var description by remember(initial) { mutableStateOf(initial?.description.orEmpty()) }
    var repositoryFilter by remember(initial) {
        mutableStateOf(initial?.repository ?: repository)
    }
    var sourceModule by remember(initial) { mutableStateOf(initial?.sourceModule.orEmpty()) }
    var targetModule by remember(initial) { mutableStateOf(initial?.targetModule.orEmpty()) }
    var threshold by remember(initial) { mutableStateOf(initial?.threshold?.toString().orEmpty()) }
    var rule by remember(initial) {
        mutableStateOf(initial?.rule ?: GuardrailRule.MAX_COMPONENT_COUPLING)
    }
    var severity by remember(initial) {
        mutableStateOf(initial?.severity ?: NotificationSeverity.HIGH)
    }
    var enabled by remember(initial) { mutableStateOf(initial?.enabled ?: true) }
    var boundaryDirection by remember(initial) {
        mutableStateOf(initial?.boundaryDirection ?: BoundaryDirection.FORBID_SOURCE_TO_TARGET)
    }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember(initial) { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(if (initial == null) "Create guardrail" else "Edit guardrail") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Name") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Description") },
                    maxLines = 3
                )
                OutlinedTextField(
                    value = repositoryFilter,
                    onValueChange = { repositoryFilter = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Repository (blank for all)") },
                    singleLine = true
                )
                Text("Rule", style = MaterialTheme.typography.labelMedium)
                GuardrailRule.entries.forEach { candidate ->
                    FilterChip(
                        selected = rule == candidate,
                        onClick = { rule = candidate },
                        label = {
                            Text(
                                candidate.name.replace('_', ' ').lowercase()
                                    .replaceFirstChar(Char::titlecase),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
                if (rule == GuardrailRule.FORBIDDEN_DEPENDENCY ||
                    rule == GuardrailRule.FORBIDDEN_IMPORT ||
                    rule == GuardrailRule.ARCHITECTURE_BOUNDARY_VIOLATION
                ) {
                    OutlinedTextField(
                        value = sourceModule,
                        onValueChange = { sourceModule = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Source component/module · exact graph ID or label") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = targetModule,
                        onValueChange = { targetModule = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Target component/module · exact graph ID or label") },
                        singleLine = true
                    )
                    if (componentReferences.isNotEmpty() &&
                        (rule == GuardrailRule.FORBIDDEN_DEPENDENCY ||
                            rule == GuardrailRule.FORBIDDEN_IMPORT ||
                            rule == GuardrailRule.ARCHITECTURE_BOUNDARY_VIOLATION)
                    ) {
                        Text(
                            "Names must exactly match a component ID or label in the loaded graph.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (rule == GuardrailRule.ARCHITECTURE_BOUNDARY_VIOLATION) {
                    Text(
                        "A boundary policy defines which directed dependency crossing is prohibited.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    BoundaryDirection.entries.forEach { candidate ->
                        FilterChip(
                            selected = boundaryDirection == candidate,
                            onClick = { boundaryDirection = candidate },
                            label = {
                                Text(
                                    when (candidate) {
                                        BoundaryDirection.FORBID_SOURCE_TO_TARGET ->
                                            "Forbid source → target"
                                        BoundaryDirection.FORBID_TARGET_TO_SOURCE ->
                                            "Forbid target → source"
                                        BoundaryDirection.FORBID_BOTH_DIRECTIONS ->
                                            "Forbid either direction"
                                    }
                                )
                            }
                        )
                    }
                }
                if (rule == GuardrailRule.MAX_COMPONENT_COMPLEXITY ||
                    rule == GuardrailRule.MAX_COMPONENT_COUPLING
                ) {
                    OutlinedTextField(
                        value = threshold,
                        onValueChange = { threshold = it.filter(Char::isDigit) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Maximum threshold") },
                        singleLine = true
                    )
                    if (rule == GuardrailRule.MAX_COMPONENT_COMPLEXITY) {
                        Text(
                            "Per-component complexity is not included in the current backend contract. This policy can be saved, but it will not produce violations until that data is available.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text("Severity", style = MaterialTheme.typography.labelMedium)
                NotificationSeverity.entries.forEach { candidate ->
                    FilterChip(
                        selected = severity == candidate,
                        onClick = { severity = candidate },
                        label = { Text(candidate.name) }
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Enabled", modifier = Modifier.weight(1f))
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    if (name.isBlank()) {
                        error = "Enter a guardrail name."
                    } else if (description.isBlank()) {
                        error = "Enter a description."
                    } else if ((rule == GuardrailRule.MAX_COMPONENT_COMPLEXITY ||
                            rule == GuardrailRule.MAX_COMPONENT_COUPLING) &&
                        threshold.toIntOrNull()?.let { it >= 0 } != true
                    ) {
                        error = "Enter a non-negative integer threshold."
                    } else if ((rule == GuardrailRule.FORBIDDEN_DEPENDENCY ||
                            rule == GuardrailRule.FORBIDDEN_IMPORT ||
                            rule == GuardrailRule.ARCHITECTURE_BOUNDARY_VIOLATION) &&
                        (sourceModule.isBlank() || targetModule.isBlank())
                    ) {
                        error = "Enter both source and target components."
                    } else if (componentReferences.isNotEmpty() &&
                        (rule == GuardrailRule.FORBIDDEN_DEPENDENCY ||
                            rule == GuardrailRule.FORBIDDEN_IMPORT ||
                            rule == GuardrailRule.ARCHITECTURE_BOUNDARY_VIOLATION) &&
                        (componentReferences.none { it.equals(sourceModule.trim(), ignoreCase = true) } ||
                            componentReferences.none { it.equals(targetModule.trim(), ignoreCase = true) })
                    ) {
                        error = "Source and target must exactly match component IDs or labels in the loaded graph."
                    } else {
                        val policy = GuardrailPolicy(
                            id = initial?.id ?: "local-${UUID.randomUUID()}",
                            name = name.trim(),
                            rule = rule,
                            description = description.trim(),
                            repository = repositoryFilter.trim().takeIf(String::isNotBlank),
                            sourceModule = sourceModule.trim().takeIf(String::isNotBlank),
                            targetModule = targetModule.trim().takeIf(String::isNotBlank),
                            threshold = threshold.toIntOrNull(),
                            severity = severity,
                            enabled = enabled,
                            boundaryDirection = if (
                                rule == GuardrailRule.ARCHITECTURE_BOUNDARY_VIOLATION
                            ) boundaryDirection else null
                        )
                        error = null
                        saving = true
                        coroutineScope.launch {
                            val result = onSave(policy)
                            result.fold(
                                onSuccess = { onDismiss() },
                                onFailure = { failure ->
                                    error = failure.message
                                        ?.takeIf(String::isNotBlank)
                                        ?: "The guardrail could not be saved. Try again."
                                }
                            )
                            saving = false
                        }
                    }
                }
            ) {
                if (saving) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Saving…")
                } else {
                    Text("Save")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") }
        }
    )
}

@Composable
fun NotificationCenterScreen(
    state: ArchLensApiState,
    role: AppRole,
    activeComponent: String?,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onSelectComponent: () -> Unit,
    onOpen: (ArchLensNotification) -> Unit
) {
    val context = LocalContext.current
    val poster = remember(context) { ArchLensNotificationPoster(context) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            state.notifications
                .filter { !it.isRead }
                .take(3)
                .forEach(poster::post)
        }
    }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        PageHeading(
            "Notification center",
            "${role.displayName()} · ${state.notifications.count { !it.isRead }} unread"
        )
        if (role == AppRole.DEVELOPER && activeComponent == null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(
                    Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Select an active component to see Developer notifications.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = onSelectComponent) {
                        Text("Choose component in Settings")
                    }
                }
            }
        } else if (role == AppRole.DEVELOPER) {
            Text(
                "Showing findings for $activeComponent",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Text(
                "This center contains only notifications derived from current backend dashboard/graph data or guardrail evaluation. It does not provide real-time delivery.",
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onMarkAllRead,
                enabled = state.notifications.any { !it.isRead }
            ) {
                Text("Mark all read")
            }
            OutlinedButton(onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    state.notifications
                        .filter { !it.isRead }
                        .take(3)
                        .forEach(poster::post)
                }
            }) {
                Icon(Icons.Outlined.Notifications, null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Enable Android notifications")
            }
        }
        if (state.notifications.isEmpty()) {
            EmptyStateCard(
                Icons.Outlined.Notifications,
                "No notifications",
                if (role == AppRole.DEVELOPER && activeComponent == null) {
                    "Choose a component in Settings. ArchLens will not assume a component assignment."
                } else {
                    "No current or previously recorded notifications are available for this role."
                }
            )
        } else {
            state.notifications.forEach { notification ->
                NotificationCard(
                    notification = notification,
                    onMarkRead = { onMarkRead(notification.id) },
                    onOpen = { onOpen(notification) }
                )
            }
        }
    }
}

private fun AppRole.displayName(): String =
    when (this) {
        AppRole.DEVELOPER -> "Developer"
        AppRole.ENGINEERING_MANAGER -> "Engineering Manager"
    }

private fun com.archlens.app.domain.model.NotificationEventType.displayName(): String =
    name.lowercase().split('_').joinToString(" ") { word ->
        word.replaceFirstChar(Char::uppercase)
    }

@Composable
private fun NotificationCard(
    notification: ArchLensNotification,
    onMarkRead: () -> Unit,
    onOpen: () -> Unit
) {
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(notification.title, style = MaterialTheme.typography.titleSmall)
                    Text(
                        formatTimestamp(notification.timestampEpochMillis),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    notification.severity.name,
                    color = severityColor(notification.severity),
                    style = MaterialTheme.typography.labelMedium
                )
            }
            Text(notification.description, style = MaterialTheme.typography.bodyMedium)
            Text(
                notification.eventType.displayName(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Repository: ${notification.repository}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            notification.relatedComponent?.let {
                Text(
                    "Component: $it",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row {
                if (!notification.isRead) {
                    TextButton(onClick = onMarkRead) { Text("Mark as read") }
                } else {
                    Text("Read", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun NotificationDetailScreen(
    state: ArchLensApiState,
    notificationId: String?,
    onBack: () -> Unit,
    onOpenGuardrails: () -> Unit,
    onOpenFindings: () -> Unit
) {
    val notification = state.notifications.firstOrNull { it.id == notificationId }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Back") }
        }
        if (notification == null) {
            EmptyStateCard(
                Icons.Outlined.Notifications,
                "Notification unavailable",
                "The notification is no longer in the local notification center."
            )
        } else {
            PageHeading(notification.title, formatTimestamp(notification.timestampEpochMillis))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        notification.severity.name,
                        color = severityColor(notification.severity),
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(notification.description)
                    Text("Repository: ${notification.repository}")
                    notification.relatedComponent?.let {
                        Text("Related component: $it")
                    }
                    Text(
                        if (notification.isRead) "Read" else "Unread",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
            OutlinedButton(
                onClick = onOpenGuardrails,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Open guardrails")
            }
            OutlinedButton(
                onClick = onOpenFindings,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Open findings")
            }
        }
    }
}

@Composable
private fun severityColor(severity: NotificationSeverity) =
    when (severity) {
        NotificationSeverity.CRITICAL -> MaterialTheme.colorScheme.error
        NotificationSeverity.HIGH -> MaterialTheme.colorScheme.error
        NotificationSeverity.MEDIUM -> MaterialTheme.colorScheme.primary
        NotificationSeverity.LOW -> MaterialTheme.colorScheme.onSurfaceVariant
    }

private fun formatTimestamp(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("MMM d, yyyy · HH:mm"))
