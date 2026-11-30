package com.archlens.app.domain.repository

import com.archlens.app.domain.model.AppSettings
import com.archlens.app.domain.model.ThemeMode
import com.archlens.app.domain.model.AppRole
import com.archlens.app.data.remote.dto.ArchitectureResponse
import com.archlens.app.data.remote.dto.AskRequest
import com.archlens.app.data.remote.dto.DashboardResponse
import com.archlens.app.data.remote.dto.HealthResponse
import com.archlens.app.data.remote.dto.ImpactAnalysisRequest
import com.archlens.app.data.remote.dto.ImpactResponse
import com.archlens.app.data.remote.dto.ImportRepositoryRequest
import kotlinx.coroutines.flow.Flow
import com.google.gson.JsonObject
import com.archlens.app.data.remote.dto.*


interface ArchLensRepository {
    val settings: Flow<AppSettings>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setBackendUrl(url: String)
    suspend fun setRole(role: AppRole)
    suspend fun setActiveComponent(repository: String, componentId: String?)
    suspend fun checkBackend(url: String): Result<String?>
    suspend fun getRepositories(baseUrl: String): Result<List<String>>
    suspend fun importRepository(baseUrl: String, request: ImportRepositoryRequest): Result<JsonObject>
    suspend fun getDashboard(baseUrl: String, repository: String): Result<DashboardResponse>
    suspend fun getArchitecture(baseUrl: String, repository: String): Result<ArchitectureResponse>
    suspend fun askQuestion(baseUrl: String, request: AskRequest): Result<JsonObject>
    suspend fun analyzeImpact(baseUrl: String, request: ImpactAnalysisRequest): Result<ImpactResponse>
    suspend fun startWatch(baseUrl: String, request: WatchStartRequest): Result<WatchActionResponse>
    suspend fun stopWatch(baseUrl: String, repository: String): Result<WatchActionResponse>
    suspend fun getWatchStatus(baseUrl: String): Result<WatchStatusResponse>
    suspend fun getWatchAnalysisStatus(baseUrl: String): Result<WatchAnalysisStatusResponse>
    suspend fun getWatchEvents(baseUrl: String): Result<WatchEventsResponse>
    suspend fun getLatestArchitectureChanges(baseUrl: String, repository: String): Result<ArchitectureChangeReportDto>
    suspend fun getArchitectureHistory(baseUrl: String, repository: String): Result<ArchitectureHistoryResponse>
}
