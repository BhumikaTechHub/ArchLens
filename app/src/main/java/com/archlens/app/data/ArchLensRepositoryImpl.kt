package com.archlens.app.data

import com.archlens.app.data.local.SettingsStore
import com.archlens.app.data.remote.ApiService
import com.archlens.app.data.remote.dto.ArchitectureResponse
import com.archlens.app.data.remote.dto.AskRequest
import com.archlens.app.data.remote.dto.DashboardResponse
import com.archlens.app.data.remote.dto.HealthResponse
import com.archlens.app.data.remote.dto.ImpactAnalysisRequest
import com.archlens.app.data.remote.dto.ImpactResponse
import com.archlens.app.data.remote.dto.ImportRepositoryRequest
import com.archlens.app.data.remote.dto.WatchActionResponse
import com.archlens.app.data.remote.dto.WatchStartRequest
import com.archlens.app.domain.model.AppSettings
import com.archlens.app.domain.model.ThemeMode
import com.archlens.app.domain.model.AppRole
import com.archlens.app.domain.repository.ArchLensRepository
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonParseException
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import retrofit2.Response
import com.archlens.app.data.remote.dto.*

class ArchLensRepositoryImpl @Inject constructor(
    private val settingsStore: SettingsStore,
    private val api: ApiService
) : ArchLensRepository {
    override val settings: Flow<AppSettings> = settingsStore.settings

    override suspend fun setThemeMode(mode: ThemeMode) {
        settingsStore.setThemeMode(mode)
    }

    override suspend fun setBackendUrl(url: String) {
        settingsStore.setBackendUrl(url)
    }

    override suspend fun setRole(role: AppRole) {
        settingsStore.setRole(role)
    }

    override suspend fun setActiveComponent(repository: String, componentId: String?) {
        settingsStore.setActiveComponent(repository, componentId)
    }

    override suspend fun checkBackend(url: String): Result<String?> =
        request { api.checkBackend(endpoint(url)) }.map { health ->
            if (!health.status.equals("running", ignoreCase = true)) {
                throw IOException("Backend reported status '${health.status}'.")
            }
            listOf(health.project, health.status, health.service)
                .filter(String::isNotBlank)
                .joinToString(" · ")
        }

    override suspend fun getRepositories(baseUrl: String): Result<List<String>> =
        request { api.getRepositories(endpoint(baseUrl, "repositories")) }
            .map { it.repositories }

    override suspend fun importRepository(
        baseUrl: String,
        request: ImportRepositoryRequest
    ): Result<JsonObject> = request {
        api.importRepository(
            endpoint(baseUrl, "import-repository"),
            request
        )
    }

    override suspend fun getDashboard(
        baseUrl: String,
        repository: String
    ): Result<DashboardResponse> = request {
        api.getDashboard(endpoint(baseUrl, "dashboard", repository))
    }

    override suspend fun getArchitecture(
        baseUrl: String,
        repository: String
    ): Result<ArchitectureResponse> = request {
        api.getArchitecture(endpoint(baseUrl, "architecture", repository))
    }

    override suspend fun askQuestion(
        baseUrl: String,
        request: AskRequest
    ): Result<JsonObject> = request {
        api.askQuestion(endpoint(baseUrl, "ask"), request)
    }

    override suspend fun analyzeImpact(
        baseUrl: String,
        request: ImpactAnalysisRequest
    ): Result<ImpactResponse> = request {
        api.analyzeImpact(endpoint(baseUrl, "impact-analysis"), request)
    }
    override suspend fun startWatch(
        baseUrl: String,
        request: WatchStartRequest
    ): Result<WatchActionResponse> = request {
        api.startWatch(endpoint(baseUrl, "watch", "start"), request)
    }

    override suspend fun stopWatch(
        baseUrl: String,
        repository: String
    ): Result<WatchActionResponse> = request {
        api.stopWatch(endpoint(baseUrl, "watch", "stop", repository))
    }

    override suspend fun getWatchStatus(
        baseUrl: String
    ): Result<WatchStatusResponse> = request {
        api.getWatchStatus(endpoint(baseUrl, "watch", "status"))
    }

    override suspend fun getWatchAnalysisStatus(
        baseUrl: String
    ): Result<WatchAnalysisStatusResponse> = request {
        api.getWatchAnalysisStatus(endpoint(baseUrl, "watch", "analysis-status"))
    }

    override suspend fun getWatchEvents(
        baseUrl: String
    ): Result<WatchEventsResponse> = request {
        api.getWatchEvents(endpoint(baseUrl, "watch", "events"))
    }

    override suspend fun getLatestArchitectureChanges(
        baseUrl: String,
        repository: String
    ): Result<ArchitectureChangeReportDto> = request {
        api.getLatestArchitectureChanges(
            endpoint(baseUrl, "architecture", repository, "changes", "latest")
        )
    }

    override suspend fun getArchitectureHistory(
        baseUrl: String,
        repository: String
    ): Result<ArchitectureHistoryResponse> = request {
        api.getArchitectureHistory(
            endpoint(baseUrl, "architecture", repository, "history")
        )
    }

    private suspend fun <T> request(block: suspend () -> Response<T>): Result<T> {
        return try {
            val response = block()
            if (!response.isSuccessful) {
                val detail = response.errorBody()?.use { body ->
                    body.string().takeIf(String::isNotBlank)?.let(::errorDetail)
                }
                val message = detail ?: "Backend request failed (HTTP ${response.code()})."
                return Result.failure(IOException(message))
            }
            val body = response.body()
                ?: return Result.failure(IOException("Backend returned an empty response."))
            Result.success(body)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: IOException) {
            Result.failure(error)
        } catch (error: JsonParseException) {
            Result.failure(IOException("Backend response could not be parsed.", error))
        } catch (error: IllegalArgumentException) {
            Result.failure(error)
        } catch (error: RuntimeException) {
            Result.failure(IOException("Backend request failed: ${error.message ?: "unexpected response"}", error))
        }
    }

    private fun errorDetail(body: String): String {
        val parsed = runCatching { JsonParser.parseString(body) }.getOrNull()
        val detail = parsed
            ?.takeIf { it.isJsonObject }
            ?.asJsonObject
            ?.get("detail")
            ?.takeUnless { it.isJsonNull }
            ?.let { element ->
                if (element.isJsonPrimitive) element.asString else element.toString()
            }
        return detail?.takeIf(String::isNotBlank) ?: body
    }

    private fun endpoint(baseUrl: String, vararg pathSegments: String): String {
        val parsed = baseUrl.trim().toHttpUrlOrNull()
            ?: throw IllegalArgumentException("Enter a valid backend URL.")
        if (parsed.scheme != "http" && parsed.scheme != "https") {
            throw IllegalArgumentException("Backend URL must use HTTP or HTTPS.")
        }
        var url: HttpUrl = parsed
        pathSegments.forEach { segment ->
            url = url.newBuilder().addPathSegment(segment).build()
        }
        return url.toString()
    }

}
