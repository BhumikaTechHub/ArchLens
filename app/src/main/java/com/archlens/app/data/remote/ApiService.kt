
package com.archlens.app.data.remote

import com.archlens.app.data.remote.dto.ArchitectureResponse
import com.archlens.app.data.remote.dto.AskRequest
import com.archlens.app.data.remote.dto.DashboardResponse
import com.archlens.app.data.remote.dto.HealthResponse
import com.archlens.app.data.remote.dto.ImpactAnalysisRequest
import com.archlens.app.data.remote.dto.ImpactResponse
import com.archlens.app.data.remote.dto.ImportRepositoryRequest
import com.archlens.app.data.remote.dto.RepositoriesResponse
import com.archlens.app.data.remote.dto.WatchAnalysisStatusResponse
import com.archlens.app.data.remote.dto.WatchStatusResponse
import com.google.gson.JsonObject
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Url
import com.archlens.app.data.remote.dto.*
import retrofit2.http.Path

interface ApiService {

    @GET
    suspend fun checkBackend(@Url url: String): Response<HealthResponse>

    @GET
    suspend fun getRepositories(@Url url: String): Response<RepositoriesResponse>

    @POST
    suspend fun importRepository(
        @Url url: String,
        @Body request: ImportRepositoryRequest
    ): Response<JsonObject>

    @GET
    suspend fun getDashboard(
        @Url url: String
    ): Response<DashboardResponse>

    @GET
    suspend fun getArchitecture(
        @Url url: String
    ): Response<ArchitectureResponse>

    @POST
    suspend fun askQuestion(
        @Url url: String,
        @Body request: AskRequest
    ): Response<JsonObject>

    @POST
    suspend fun analyzeImpact(
        @Url url: String,
        @Body request: ImpactAnalysisRequest
    ): Response<ImpactResponse>

    @POST
    suspend fun startWatch(
        @Url url: String,
        @Body request: WatchStartRequest
    ): Response<WatchActionResponse>

    @POST
    suspend fun stopWatch(
        @Url url: String
    ): Response<WatchActionResponse>

    @GET
    suspend fun getWatchStatus(
        @Url url: String
    ): Response<WatchStatusResponse>

    @GET
    suspend fun getWatchAnalysisStatus(
        @Url url: String
    ): Response<WatchAnalysisStatusResponse>

    @GET
    suspend fun getWatchEvents(
        @Url url: String
    ): Response<WatchEventsResponse>

    @GET
    suspend fun getLatestArchitectureChanges(
        @Url url: String
    ): Response<ArchitectureChangeReportDto>

    @GET
    suspend fun getArchitectureHistory(
        @Url url: String
    ): Response<ArchitectureHistoryResponse>
}
