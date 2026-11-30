package com.archlens.app.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.archlens.app.data.remote.dto.AskRequest
import com.archlens.app.data.remote.dto.ImpactAnalysisRequest
import com.archlens.app.data.remote.dto.ImportRepositoryRequest
import com.archlens.app.data.local.GuardrailStore
import com.archlens.app.data.local.NotificationStore
import com.archlens.app.data.notification.ArchLensNotificationPoster
import com.archlens.app.data.remote.dto.WatchStartRequest
import com.archlens.app.domain.model.AppSettings
import com.archlens.app.domain.model.AppRole
import com.archlens.app.domain.model.AppPermission
import com.archlens.app.domain.model.AppPermissions
import com.archlens.app.domain.model.ArchLensNotification
import com.archlens.app.domain.model.ArchitectureRiskSnapshot
import com.archlens.app.domain.model.GuardrailPolicy
import com.archlens.app.domain.model.GuardrailRule
import com.archlens.app.domain.model.GuardrailViolation
import com.archlens.app.domain.model.NotificationEventType
import com.archlens.app.domain.model.NotificationSeverity
import com.archlens.app.domain.service.GuardrailEvaluator
import com.archlens.app.domain.model.BackendStatus
import com.archlens.app.domain.model.ThemeMode
import com.archlens.app.domain.repository.ArchLensRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import com.google.gson.JsonIOException
import com.google.gson.JsonObject
import java.io.IOException
import java.net.URI
import java.security.MessageDigest
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class ArchLensViewModel @Inject constructor(
    private val repository: ArchLensRepository,
    private val guardrailStore: GuardrailStore,
    private val notificationStore: NotificationStore,
    private val guardrailEvaluator: GuardrailEvaluator,
    private val notificationPoster: ArchLensNotificationPoster
) : ViewModel() {
    val settings: StateFlow<AppSettings> = repository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings()
    )

    private val _backendStatus = MutableStateFlow<BackendStatus>(BackendStatus.NotChecked)
    val backendStatus: StateFlow<BackendStatus> = _backendStatus.asStateFlow()
    private var evolutionJob: Job? = null

    private val _apiState = MutableStateFlow(ArchLensApiState())
    val apiState: StateFlow<ArchLensApiState> = _apiState.asStateFlow()

    private var repositoriesJob: Job? = null
    private var dashboardJob: Job? = null
    private var architectureJob: Job? = null
    private var persistedNotifications: List<ArchLensNotification> = emptyList()

    fun initialize() {
        viewModelScope.launch {
            val baseUrl = repository.settings.first().backendUrl
            checkBackend(baseUrl)
            loadRepositories(baseUrl)
        }
        viewModelScope.launch {
            guardrailStore.policies.collect { policies ->
                _apiState.value = _apiState.value.copy(
                    guardrailPolicies = policies
                )
                refreshGuardrails()
            }
        }
        viewModelScope.launch {
            notificationStore.migrateLegacyNotifications()
            repository.settings.flatMapLatest { currentSettings ->
                notificationStore.notifications(currentSettings.role).map { currentSettings to it }
            }.collect { (currentSettings, notifications) ->
                persistedNotifications = notifications
                updateVisibleNotifications(currentSettings)
            }
        }
    }

    fun setRole(role: AppRole) {
        viewModelScope.launch { repository.setRole(role) }
    }

    fun setActiveComponent(componentId: String?) {
        val repositoryName = _apiState.value.selectedRepository
        if (repositoryName.isBlank()) return
        viewModelScope.launch {
            repository.setActiveComponent(repositoryName, componentId)
            updateVisibleNotifications()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setBackendUrl(url: String) {
        val normalized = validateBackendUrl(url) ?: return
        viewModelScope.launch {
            repository.setBackendUrl(normalized)
            _apiState.value = ArchLensApiState()
            checkBackend(normalized)
            loadRepositories(normalized)
        }
    }

    fun checkBackend(url: String = settings.value.backendUrl) {
        val normalized = validateBackendUrl(url)
        if (normalized == null) {
            _backendStatus.value = BackendStatus.Error("Enter a valid HTTP or HTTPS backend URL.")
            return
        }
        _backendStatus.value = BackendStatus.Checking
        viewModelScope.launch {
            repository.checkBackend(normalized).fold(
                onSuccess = { BackendStatus.Connected(it) },
                onFailure = {
                    BackendStatus.Error(
                        it.message?.takeIf(String::isNotBlank) ?: "Backend connection failed."
                    )
                }
            ).also { _backendStatus.value = it }
        }
    }

    fun loadRepositories(baseUrl: String = settings.value.backendUrl) {
        repositoriesJob?.cancel()
        _apiState.value = _apiState.value.copy(
            repositories = _apiState.value.repositories.copy(loading = true, error = null)
        )
        repositoriesJob = viewModelScope.launch {
            val result = repository.getRepositories(baseUrl)
            if (result.isSuccess) {
                val repositories = result.getOrThrow()
                val current = _apiState.value.selectedRepository
                val selected = current.takeIf { it in repositories } ?: repositories.firstOrNull().orEmpty()
                _apiState.value = _apiState.value.copy(
                    repositories = RequestState(data = repositories),
                    selectedRepository = selected
                )
                if (selected.isNotBlank()) {
                    selectRepository(selected)
                } else {
                    dashboardJob?.cancel()
                    architectureJob?.cancel()
                    _apiState.value = _apiState.value.copy(
                        dashboard = RequestState(),
                        architecture = RequestState(),
                        chatTurns = emptyList(),
                        impact = RequestState(),
                        guardrailViolations = emptyList()
                    )
                }
                updateVisibleNotifications()
            } else {
                _apiState.value = _apiState.value.copy(
                    repositories = RequestState(
                        data = _apiState.value.repositories.data,
                        error = result.exceptionOrNull().displayMessage()
                    )
                )
            }
        }
    }

    fun selectRepository(name: String) {
        if (name.isBlank() || name !in _apiState.value.repositories.data.orEmpty()) return
        dashboardJob?.cancel()
        architectureJob?.cancel()
        evolutionJob?.cancel()
        _apiState.value = _apiState.value.copy(
            selectedRepository = name,
            dashboard = RequestState(loading = true),
            architecture = RequestState(loading = true),
            chatTurns = emptyList(),
            asking = false,
            askError = null,
            impact = RequestState(),
            selectedGraphNodeId = null,
            guardrailViolations = emptyList()
        )
        updateVisibleNotifications()
        loadDashboard(name)
        loadArchitecture(name)
        loadEvolution(name)
    }

    fun loadDashboard(name: String = _apiState.value.selectedRepository) {
        if (name.isBlank()) return
        dashboardJob?.cancel()
        _apiState.value = _apiState.value.copy(
            dashboard = _apiState.value.dashboard.copy(loading = true, error = null)
        )
        dashboardJob = viewModelScope.launch {
            val result = repository.getDashboard(settings.value.backendUrl, name)
            if (_apiState.value.selectedRepository == name) {
                _apiState.value = _apiState.value.copy(
                    dashboard = result.toRequestState()
                )
                refreshGuardrails()
            }
        }
    }

    fun loadArchitecture(name: String = _apiState.value.selectedRepository) {
        if (name.isBlank()) return
        architectureJob?.cancel()
        _apiState.value = _apiState.value.copy(
            architecture = _apiState.value.architecture.copy(loading = true, error = null)
        )
        architectureJob = viewModelScope.launch {
            val result = repository.getArchitecture(settings.value.backendUrl, name)
            if (_apiState.value.selectedRepository == name) {
                _apiState.value = _apiState.value.copy(
                    architecture = result.toRequestState()
                )
                refreshGuardrails()
            }
        }
    }

    fun importRepository(url: String) {
        val normalizedUrl = validateGitHubUrl(url)
        if (normalizedUrl == null) {
            _apiState.value = _apiState.value.copy(
                importedRepository = RequestState(error = "Enter a valid https://github.com/owner/repository URL.")
            )
            return
        }
        _apiState.value = _apiState.value.copy(importedRepository = RequestState(loading = true))
        viewModelScope.launch {
            val result = repository.importRepository(
                settings.value.backendUrl,
                ImportRepositoryRequest(normalizedUrl)
            )
            result.fold(
                onSuccess = { response ->
                    _apiState.value = _apiState.value.copy(
                        importedRepository = RequestState(data = response)
                    )
                    loadRepositories()
                },
                onFailure = { error ->
                    _apiState.value = _apiState.value.copy(
                        importedRepository = RequestState(error = error.displayMessage())
                    )
                }
            )
        }
    }

    fun askQuestion(question: String) {
        val repositoryName = _apiState.value.selectedRepository
        if (repositoryName.isBlank()) {
            _apiState.value = _apiState.value.copy(askError = "Select a repository first.")
            return
        }
        val query = question.trim()
        if (query.isBlank()) {
            _apiState.value = _apiState.value.copy(askError = "Enter a question.")
            return
        }
        _apiState.value = _apiState.value.copy(asking = true, askError = null)
        viewModelScope.launch {
            repository.askQuestion(
                settings.value.backendUrl,
                AskRequest(question = query, repository = repositoryName)
            ).fold(
                onSuccess = { answer ->
                    if (_apiState.value.selectedRepository == repositoryName) {
                        _apiState.value = _apiState.value.copy(
                            asking = false,
                            askError = null,
                            chatTurns = _apiState.value.chatTurns + ChatTurn(query, answer)
                        )
                    }
                },
                onFailure = { error ->
                    _apiState.value = _apiState.value.copy(
                        asking = false,
                        askError = error.displayMessage()
                    )
                }
            )
        }
    }

    fun analyzeImpact(component: String, maxDepth: Int) {
        val repositoryName = _apiState.value.selectedRepository
        val componentName = component.trim()
        if (repositoryName.isBlank()) {
            _apiState.value = _apiState.value.copy(
                impact = RequestState(error = "Select a repository first.")
            )
            return
        }
        if (componentName.isBlank()) {
            _apiState.value = _apiState.value.copy(
                impact = RequestState(error = "Select or enter a component.")
            )
            return
        }
        if (maxDepth !in 1..50) {
            _apiState.value = _apiState.value.copy(
                impact = RequestState(error = "Maximum depth must be between 1 and 50.")
            )
            return
        }
        _apiState.value = _apiState.value.copy(impact = RequestState(loading = true))
        viewModelScope.launch {
            val result = repository.analyzeImpact(
                settings.value.backendUrl,
                ImpactAnalysisRequest(repositoryName, componentName, maxDepth)
            )
            if (_apiState.value.selectedRepository == repositoryName) {
                _apiState.value = _apiState.value.copy(impact = result.toRequestState())
            }
        }
    }

    fun selectGraphNode(id: String?) {
        _apiState.value = _apiState.value.copy(selectedGraphNodeId = id)
    }

    fun refreshGuardrails() {
        val selectedRepository = _apiState.value.selectedRepository
        if (selectedRepository.isBlank()) {
            _apiState.value = _apiState.value.copy(
                guardrailViolations = emptyList(),
                guardrailsLoading = false
            )
            return
        }
        val dashboard = _apiState.value.dashboard.data
        val architecture = _apiState.value.architecture.data
        if (_apiState.value.dashboard.loading ||
            _apiState.value.architecture.loading
        ) return
        if (dashboard == null || architecture == null) {
            _apiState.value = _apiState.value.copy(
                guardrailViolations = emptyList(),
                guardrailsLoading = false
            )
            return
        }

        viewModelScope.launch {
            _apiState.value = _apiState.value.copy(
                guardrailsLoading = true,
                guardrailsError = null
            )
            val violations = guardrailEvaluator.evaluate(
                repository = selectedRepository,
                dashboard = dashboard,
                architecture = architecture,
                policies = _apiState.value.guardrailPolicies
            )
            _apiState.value = _apiState.value.copy(
                guardrailViolations = violations,
                guardrailsLoading = false
            )
            if (_apiState.value.selectedRepository != selectedRepository) return@launch

            val currentSettings = settings.value
            val activeComponentId = currentSettings.activeComponents[selectedRepository]
            val activeNode = architecture.graph?.nodes.orEmpty().firstOrNull {
                it.id == activeComponentId || it.label == activeComponentId
            }
            val activeComponentName = activeNode?.label ?: activeComponentId
            val derivedNotifications = buildList {
                addAll(
                    developerNotifications(
                        selectedRepository,
                        activeComponentId,
                        activeComponentName,
                        dashboard.findings.orEmpty(),
                        violations
                    )
                )
                addAll(managerNotifications(selectedRepository, dashboard, architecture, violations))
            }
            val newlyAdded = notificationStore.mergeDerivedNotifications(derivedNotifications)
            newlyAdded
                .filter { it.role == currentSettings.role }
                .forEach(notificationPoster::post)
            if (currentSettings.role == AppRole.DEVELOPER) {
                updateVisibleNotifications()
            }
        }
    }

    suspend fun createGuardrail(policy: GuardrailPolicy): Result<Unit> {
        if (!AppPermissions.can(settings.value.role, AppPermission.MANAGE_GUARDRAILS)) {
            return guardrailFailure("Only an Engineering Manager can manage guardrail policies.")
        }
        val existing = _apiState.value.guardrailPolicies
        val validationError = validateGuardrailPolicy(policy)
            ?: if (existing.any { it.id == policy.id }) "A guardrail with this identifier already exists." else null
        if (validationError != null) {
            return guardrailFailure(validationError)
        }
        return persistGuardrailPolicies(existing + policy)
    }

    suspend fun updateGuardrail(policy: GuardrailPolicy): Result<Unit> {
        if (!AppPermissions.can(settings.value.role, AppPermission.MANAGE_GUARDRAILS)) {
            return guardrailFailure("Only an Engineering Manager can manage guardrail policies.")
        }
        if (_apiState.value.guardrailPolicies.none { it.id == policy.id }) {
            return guardrailFailure("The selected guardrail no longer exists.")
        }
        val validationError = validateGuardrailPolicy(policy)
        if (validationError != null) {
            return guardrailFailure(validationError)
        }
        val updated = _apiState.value.guardrailPolicies.map {
            if (it.id == policy.id) policy else it
        }
        return persistGuardrailPolicies(updated)
    }

    fun deleteGuardrail(policyId: String): Boolean {
        if (!AppPermissions.can(settings.value.role, AppPermission.MANAGE_GUARDRAILS)) {
            _apiState.value = _apiState.value.copy(
                guardrailsError = "Only an Engineering Manager can manage guardrail policies."
            )
            return false
        }
        if (_apiState.value.guardrailPolicies.none { it.id == policyId }) {
            _apiState.value = _apiState.value.copy(guardrailsError = "The selected guardrail no longer exists.")
            return false
        }
        viewModelScope.launch {
            guardrailStore.save(
                _apiState.value.guardrailPolicies.filterNot { it.id == policyId }
            )
            refreshGuardrails()
        }
        return true
    }

    fun setGuardrailEnabled(policyId: String, enabled: Boolean): Boolean {
        val policy = _apiState.value.guardrailPolicies.firstOrNull { it.id == policyId }
            ?: return false
        if (!AppPermissions.can(settings.value.role, AppPermission.MANAGE_GUARDRAILS)) {
            _apiState.value = _apiState.value.copy(
                guardrailsError = "Only an Engineering Manager can manage guardrail policies."
            )
            return false
        }
        val updated = _apiState.value.guardrailPolicies.map {
            if (it.id == policyId) policy.copy(enabled = enabled) else it
        }
        viewModelScope.launch { persistGuardrailPolicies(updated) }
        return true
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { notificationStore.markRead(settings.value.role, id) }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch { notificationStore.markAllRead(settings.value.role) }
    }
    fun loadEvolution(name: String = _apiState.value.selectedRepository) {
        if (name.isBlank()) return
        evolutionJob?.cancel()
        _apiState.value = _apiState.value.copy(
            watchStatus = _apiState.value.watchStatus.copy(loading = true, error = null),
            watchAnalysisStatus = _apiState.value.watchAnalysisStatus.copy(loading = true, error = null),
            latestChanges = _apiState.value.latestChanges.copy(loading = true, error = null),
            architectureHistory = _apiState.value.architectureHistory.copy(loading = true, error = null)
        )
        evolutionJob = viewModelScope.launch {
            val baseUrl = settings.value.backendUrl
            val statusResult = repository.getWatchStatus(baseUrl)
            val analysisStatusResult = repository.getWatchAnalysisStatus(baseUrl)
            val latestResult = repository.getLatestArchitectureChanges(baseUrl, name)
            val historyResult = repository.getArchitectureHistory(baseUrl, name)

            if (_apiState.value.selectedRepository == name) {
                _apiState.value = _apiState.value.copy(
                    watchStatus = statusResult.toRequestState(),
                    watchAnalysisStatus = analysisStatusResult.toRequestState(),
                    latestChanges = latestResult.toRequestState(),
                    architectureHistory = historyResult.toRequestState()
                )
            }
        }
    }

    fun startWatch(path: String, repositoryName: String = _apiState.value.selectedRepository) {
        if (repositoryName.isBlank() || path.isBlank()) return
        viewModelScope.launch {
            repository.startWatch(
                settings.value.backendUrl,
                WatchStartRequest(repository = repositoryName, path = path.trim())
            )
            loadEvolution(repositoryName)
        }
    }

    fun stopWatch(repositoryName: String = _apiState.value.selectedRepository) {
        if (repositoryName.isBlank()) return
        viewModelScope.launch {
            repository.stopWatch(settings.value.backendUrl, repositoryName)
            loadEvolution(repositoryName)
        }
    }

    private fun validateGuardrailPolicy(policy: GuardrailPolicy): String? {
        if (policy.id.isBlank() || policy.name.isBlank() || policy.description.isBlank()) {
            return "Guardrails require an identifier, name and description."
        }
        if (policy.rule == GuardrailRule.MAX_COMPONENT_COMPLEXITY ||
            policy.rule == GuardrailRule.MAX_COMPONENT_COUPLING
        ) {
            if (policy.threshold == null || policy.threshold < 0) {
                return "Enter a non-negative integer threshold."
            }
        }
        if (policy.rule == GuardrailRule.FORBIDDEN_DEPENDENCY ||
            policy.rule == GuardrailRule.FORBIDDEN_IMPORT ||
            policy.rule == GuardrailRule.ARCHITECTURE_BOUNDARY_VIOLATION
        ) {
            val source = policy.sourceModule?.trim()
            val target = policy.targetModule?.trim()
            if (source.isNullOrBlank() || target.isNullOrBlank()) {
                return "Select both source and target components."
            }
            val graphNodes = _apiState.value.architecture.data?.graph?.nodes.orEmpty()
            if (graphNodes.isNotEmpty()) {
                fun isUnambiguousReference(reference: String): Boolean {
                    if (graphNodes.count { it.id.equals(reference, ignoreCase = true) } == 1) {
                        return true
                    }
                    return graphNodes.count { it.label?.equals(reference, ignoreCase = true) == true } == 1
                }
                if (!isUnambiguousReference(source) || !isUnambiguousReference(target)) {
                    return "Use exact component IDs or unambiguous labels from the loaded graph."
                }
            }
        }
        return null
    }

    private suspend fun persistGuardrailPolicies(
        policies: List<GuardrailPolicy>
    ): Result<Unit> {
        try {
            guardrailStore.save(policies)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: IOException) {
            return guardrailFailure(
                "Could not save guardrails to this device: ${error.message ?: "storage is unavailable."}",
                error
            )
        } catch (error: JsonIOException) {
            return guardrailFailure(
                "Could not serialize guardrail policies: ${error.message ?: "invalid policy data."}",
                error
            )
        } catch (error: IllegalStateException) {
            return guardrailFailure(
                "Could not save guardrails to this device: ${error.message ?: "storage is unavailable."}",
                error
            )
        } catch (error: SecurityException) {
            return guardrailFailure(
                "Could not save guardrails because storage access was denied.",
                error
            )
        }

        _apiState.value = _apiState.value.copy(
            guardrailPolicies = policies,
            guardrailsError = null
        )
        refreshGuardrails()
        return Result.success(Unit)
    }

    private fun guardrailFailure(
        message: String,
        cause: Throwable? = null
    ): Result<Unit> {
        _apiState.value = _apiState.value.copy(guardrailsError = message)
        return Result.failure(IllegalStateException(message, cause))
    }

    private fun updateVisibleNotifications(currentSettings: AppSettings = settings.value) {
        val roleNotifications = persistedNotifications.filter { it.role == currentSettings.role }
        val visible = if (currentSettings.role == AppRole.DEVELOPER) {
            val repositoryName = _apiState.value.selectedRepository
            val activeId = currentSettings.activeComponents[repositoryName]
            val activeNode = _apiState.value.architecture.data?.graph?.nodes.orEmpty()
                .firstOrNull { it.id == activeId || it.label == activeId }
            val activeName = activeNode?.label ?: activeId
            if (activeId.isNullOrBlank()) {
                emptyList()
            } else {
                roleNotifications.filter {
                    it.repository == repositoryName &&
                        (it.relatedComponent == activeId || it.relatedComponent == activeName)
                }
            }
        } else {
            roleNotifications
        }
        _apiState.value = _apiState.value.copy(
            notifications = visible,
            notificationsLoading = false
        )
    }

    private fun developerNotifications(
        repository: String,
        activeComponentId: String?,
        activeComponentName: String?,
        findings: List<JsonObject>,
        violations: List<GuardrailViolation>
    ): List<ArchLensNotification> {
        if (activeComponentId.isNullOrBlank() || activeComponentName.isNullOrBlank()) return emptyList()
        val componentNames = setOf(activeComponentId, activeComponentName)
        val componentViolations = violations.filter { violation ->
            componentNames.any { component ->
                violation.affectedComponent.equals(component, ignoreCase = true) ||
                    violation.dependencyPath.any { it.equals(component, ignoreCase = true) }
            }
        }
        return buildList {
            componentViolations.forEach { violation ->
                add(
                    notification(
                        role = AppRole.DEVELOPER,
                        repository = repository,
                        component = activeComponentName,
                        eventType = NotificationEventType.GUARDRAIL_VIOLATION,
                        relevantIdentifier = violation.id,
                        title = "Guardrail violation: ${violation.ruleName}",
                        description = violation.description,
                        severity = violation.severity,
                        destination = "guardrails"
                    )
                )
            }
            findings.forEachIndexed { index, finding ->
                val findingComponent = finding.stringValue(
                    "affected_component", "component", "module", "component_name", "file"
                ) ?: return@forEachIndexed
                if (componentNames.none { it.equals(findingComponent, ignoreCase = true) }) {
                    return@forEachIndexed
                }
                val findingId = finding.stringValue("id", "finding_id", "rule_id")
                    ?: stableDigest(finding.toString())
                val category = finding.stringValue("type", "category", "rule", "title").orEmpty()
                val eventType = if (
                    category.contains("depend", ignoreCase = true) ||
                    category.contains("circular", ignoreCase = true) ||
                    category.contains("coupl", ignoreCase = true)
                ) NotificationEventType.DEPENDENCY_ISSUE else NotificationEventType.TECHNICAL_RISK
                add(
                    notification(
                        role = AppRole.DEVELOPER,
                        repository = repository,
                        component = activeComponentName,
                        eventType = eventType,
                        relevantIdentifier = findingId,
                        title = finding.stringValue("title", "name", "type")
                            ?: "Architecture risk",
                        description = finding.stringValue("description", "message", "details")
                            ?: finding.toString(),
                        severity = finding.stringValue("severity", "level").toSeverity(),
                        destination = "findings"
                    )
                )
            }
        }
    }

    private suspend fun managerNotifications(
        repository: String,
        dashboard: com.archlens.app.data.remote.dto.DashboardResponse,
        architecture: com.archlens.app.data.remote.dto.ArchitectureResponse,
        violations: List<GuardrailViolation>
    ): List<ArchLensNotification> {
        val result = mutableListOf<ArchLensNotification>()
        violations.filter { it.severity == NotificationSeverity.CRITICAL }.forEach { violation ->
            result += notification(
                role = AppRole.ENGINEERING_MANAGER,
                repository = repository,
                component = violation.affectedComponent,
                eventType = NotificationEventType.CRITICAL_ARCHITECTURE_VIOLATION,
                relevantIdentifier = violation.id,
                title = "Critical architecture violation",
                description = "${violation.ruleName}: ${violation.description}",
                severity = violation.severity,
                destination = "guardrails"
            )
        }
        if (violations.size > 1) {
            val violationIds = violations.map(GuardrailViolation::id).sorted()
            result += notification(
                role = AppRole.ENGINEERING_MANAGER,
                repository = repository,
                component = null,
                eventType = NotificationEventType.MULTIPLE_GUARDRAIL_VIOLATIONS,
                relevantIdentifier = violationIds.joinToString("|"),
                title = "Multiple active guardrail violations",
                description = "${violations.size} active violations are present across this repository.",
                severity = violations.maxBy { it.severity.ordinal }.severity,
                destination = "guardrails"
            )
        }
        val affectedComponents = violations.map(GuardrailViolation::affectedComponent)
            .distinctBy { it.lowercase() }
        if (affectedComponents.size > 1) {
            result += notification(
                role = AppRole.ENGINEERING_MANAGER,
                repository = repository,
                component = null,
                eventType = NotificationEventType.MULTI_COMPONENT_RISK,
                relevantIdentifier = violations.map(GuardrailViolation::id).sorted().joinToString("|"),
                title = "Architecture risks span multiple components",
                description = "Active violations affect ${affectedComponents.size} components: ${affectedComponents.joinToString()}.",
                severity = violations.maxBy { it.severity.ordinal }.severity,
                destination = "guardrails"
            )
        }

        val summary = dashboard.summary
        val findings = dashboard.findings.orEmpty()
        val severityCounts = listOf(
            summary?.critical ?: findings.count { it.stringValue("severity", "level").toSeverity() == NotificationSeverity.CRITICAL },
            summary?.high ?: findings.count { it.stringValue("severity", "level").toSeverity() == NotificationSeverity.HIGH },
            summary?.medium ?: findings.count { it.stringValue("severity", "level").toSeverity() == NotificationSeverity.MEDIUM },
            summary?.low ?: findings.count { it.stringValue("severity", "level").toSeverity() == NotificationSeverity.LOW }
        )
        val guardrailRisk = violations.sumOf { it.severity.riskWeight() }
        val summaryRisk = severityCounts[0] * 8 + severityCounts[1] * 5 +
            severityCounts[2] * 2 + severityCounts[3]
        val graphNodes = architecture.graph?.nodes.orEmpty().map { it.id }.sorted()
        val graphEdges = architecture.graph?.edges.orEmpty()
            .map { "${it.source}->${it.target}:${it.relationship.orEmpty()}" }
            .sorted()
        val fingerprint = stableDigest(
            listOf(
                severityCounts.joinToString(","),
                violations.map { "${it.id}:${it.severity}" }.sorted().joinToString("|"),
                findings.map { it.toString() }.sorted().joinToString("|"),
                graphNodes.joinToString("|"),
                graphEdges.joinToString("|"),
                dashboard.metrics?.averageComplexity,
                dashboard.health?.score
            ).joinToString("::")
        )
        val healthRisk = dashboard.health?.score?.let { ((100.0 - it).coerceAtLeast(0.0) / 10.0).toInt() } ?: 0
        val snapshot = ArchitectureRiskSnapshot(
            fingerprint = fingerprint,
            riskScore = summaryRisk + guardrailRisk + healthRisk
        )
        val previous = notificationStore.updateRiskSnapshot(repository, snapshot)
        if (previous != null && snapshot.riskScore > previous.riskScore) {
            result += notification(
                role = AppRole.ENGINEERING_MANAGER,
                repository = repository,
                component = null,
                eventType = NotificationEventType.REPOSITORY_RISK_INCREASE,
                relevantIdentifier = "${previous.fingerprint}:${snapshot.fingerprint}",
                title = "Repository architecture risk increased",
                description = "The locally calculated risk indicator increased from ${previous.riskScore} to ${snapshot.riskScore} based on current analyzer findings, guardrail violations, and backend health data.",
                severity = when {
                    snapshot.riskScore - previous.riskScore >= 8 -> NotificationSeverity.CRITICAL
                    snapshot.riskScore - previous.riskScore >= 4 -> NotificationSeverity.HIGH
                    else -> NotificationSeverity.MEDIUM
                },
                destination = "findings"
            )
        }
        return result
    }

    private fun notification(
        role: AppRole,
        repository: String,
        component: String?,
        eventType: NotificationEventType,
        relevantIdentifier: String,
        title: String,
        description: String,
        severity: NotificationSeverity,
        destination: String
    ) = ArchLensNotification(
        id = stableDigest(
            listOf(role.name, repository, eventType.name, component.orEmpty(), relevantIdentifier)
                .joinToString("::")
        ),
        title = title,
        description = description,
        severity = severity,
        timestampEpochMillis = System.currentTimeMillis(),
        repository = repository,
        relatedComponent = component,
        destinationRoute = destination,
        role = role,
        eventType = eventType,
        relatedIdentifier = relevantIdentifier
    )

    private fun JsonObject.stringValue(vararg keys: String): String? =
        keys.firstNotNullOfOrNull { key ->
            get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
                ?.asString?.takeIf(String::isNotBlank)
        }

    private fun String?.toSeverity(): NotificationSeverity =
        when (this?.uppercase()) {
            "CRITICAL" -> NotificationSeverity.CRITICAL
            "HIGH" -> NotificationSeverity.HIGH
            "MEDIUM", "MODERATE" -> NotificationSeverity.MEDIUM
            "LOW", "INFO", "INFORMATIONAL" -> NotificationSeverity.LOW
            else -> NotificationSeverity.MEDIUM
        }

    private fun NotificationSeverity.riskWeight(): Int =
        when (this) {
            NotificationSeverity.CRITICAL -> 8
            NotificationSeverity.HIGH -> 5
            NotificationSeverity.MEDIUM -> 2
            NotificationSeverity.LOW -> 1
        }

    private fun stableDigest(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray())
            .joinToString("") { byte -> "%02x".format(byte) }

    private fun validateGitHubUrl(value: String): String? {
        val candidate = value.trim()
        val uri = runCatching { URI(candidate) }.getOrNull() ?: return null
        if (uri.scheme != "https" ||
            uri.host?.equals("github.com", ignoreCase = true) != true ||
            uri.query != null ||
            uri.fragment != null
        ) return null
        val segments = uri.path.trim('/').split('/')
        if (segments.size != 2 || segments.any(String::isBlank)) return null
        return candidate
    }

    private fun validateBackendUrl(value: String): String? {
        val candidate = value.trim()
        val uri = runCatching { URI(candidate) }.getOrNull() ?: return null
        return candidate.takeIf {
            (uri.scheme == "http" || uri.scheme == "https") && !uri.host.isNullOrBlank()
        }
    }

    private fun <T> Result<T>.toRequestState(): RequestState<T> = fold(
        onSuccess = { RequestState(data = it) },
        onFailure = { RequestState(error = it.displayMessage()) }
    )

    private fun Throwable?.displayMessage(): String =
        this?.message?.takeIf(String::isNotBlank) ?: "The backend request failed."
}
