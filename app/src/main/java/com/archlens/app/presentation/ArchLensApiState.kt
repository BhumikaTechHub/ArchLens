package com.archlens.app.presentation

import com.archlens.app.data.remote.dto.ArchitectureResponse
import com.archlens.app.data.remote.dto.DashboardResponse
import com.archlens.app.data.remote.dto.ImpactResponse
import com.archlens.app.domain.model.ArchLensNotification
import com.archlens.app.domain.model.GuardrailPolicy
import com.archlens.app.domain.model.GuardrailViolation
import com.google.gson.JsonObject
import com.archlens.app.data.remote.dto.*

data class RequestState<T>(
    val loading: Boolean = false,
    val data: T? = null,
    val error: String? = null
)

data class ChatTurn(
    val question: String,
    val response: JsonObject
)

data class ArchLensApiState(
    val repositories: RequestState<List<String>> = RequestState(),
    val selectedRepository: String = "",
    val dashboard: RequestState<DashboardResponse> = RequestState(),
    val architecture: RequestState<ArchitectureResponse> = RequestState(),
    val importedRepository: RequestState<JsonObject> = RequestState(),
    val chatTurns: List<ChatTurn> = emptyList(),
    val asking: Boolean = false,
    val askError: String? = null,
    val impact: RequestState<ImpactResponse> = RequestState(),
    val selectedGraphNodeId: String? = null,
    val guardrailPolicies: List<GuardrailPolicy> = emptyList(),
    val guardrailViolations: List<GuardrailViolation> = emptyList(),
    val guardrailsLoading: Boolean = false,
    val guardrailsError: String? = null,
    val notifications: List<ArchLensNotification> = emptyList(),
    val notificationsLoading: Boolean = false,
    val notificationsError: String? = null,
    val watchStatus: RequestState<WatchStatusResponse> = RequestState(),
    val watchAnalysisStatus: RequestState<WatchAnalysisStatusResponse> = RequestState(),
    val latestChanges: RequestState<ArchitectureChangeReportDto> = RequestState(),
    val architectureHistory: RequestState<ArchitectureHistoryResponse> = RequestState(),
)
