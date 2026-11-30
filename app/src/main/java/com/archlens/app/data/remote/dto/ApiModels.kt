package com.archlens.app.data.remote.dto

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName

data class RepositoriesResponse(
    val repositories: List<String>
)

data class ImportRepositoryRequest(
    val url: String
)

data class AskRequest(
    val question: String,
    val repository: String
)

data class ImpactAnalysisRequest(
    val repository: String,
    val component: String,
    @SerializedName("max_depth")
    val maxDepth: Int = 10
)

data class DashboardResponse(
    val repository: String?,
    val metrics: DashboardMetrics?,
    @SerializedName("component_types")
    val componentTypes: Map<String, Int>?,
    @SerializedName("language_distribution")
    val languageDistribution: Map<String, Int>?,
    @SerializedName("top_connected_components")
    val topConnectedComponents: List<ComponentMetric>?,
    @SerializedName("highly_connected_components")
    val highlyConnectedComponents: List<ComponentMetric>?,
    @SerializedName("isolated_components")
    val isolatedComponents: List<JsonElement>?,
    val health: DashboardHealth?,
    val summary: DashboardSummary?,
    val findings: List<JsonObject>?
)

data class DashboardMetrics(
    @SerializedName("total_components")
    val totalComponents: Int?,
    @SerializedName("total_relationships")
    val totalRelationships: Int?,
    @SerializedName("graph_density")
    val graphDensity: Double?,
    @SerializedName("average_connections_per_component")
    val averageConnectionsPerComponent: Double?,
    @SerializedName("average_complexity")
    val averageComplexity: Double?,
    @SerializedName("maximum_connections")
    val maximumConnections: Int?,
    @SerializedName("isolated_components")
    val isolatedComponents: Int?,
    @SerializedName("highly_connected_components")
    val highlyConnectedComponents: Int?
)

data class ComponentMetric(
    val id: String?,
    val label: String?,
    val type: String?,
    val file: String?,
    val language: String?,
    @SerializedName("incoming_dependencies")
    val incomingDependencies: Int?,
    @SerializedName("outgoing_dependencies")
    val outgoingDependencies: Int?,
    @SerializedName("total_connections")
    val totalConnections: Int?
)

data class DashboardHealth(
    val score: Double?,
    val label: String?,
    val method: String?
)

data class DashboardSummary(
    @SerializedName("total_findings")
    val totalFindings: Int?,
    val critical: Int?,
    val high: Int?,
    val medium: Int?,
    val low: Int?,
    @SerializedName("circular_dependency_groups")
    val circularDependencyGroups: Int?,
    @SerializedName("isolated_components")
    val isolatedComponents: Int?,
    @SerializedName("high_coupling_components")
    val highCouplingComponents: Int?
)

data class ArchitectureResponse(
    val repository: String?,
    val graph: DependencyGraph?
)

data class DependencyGraph(
    val nodes: List<GraphNode>?,
    val edges: List<GraphEdge>?
)

data class GraphNode(
    val id: String,
    val type: String?,
    val label: String?
)

data class GraphEdge(
    val source: String,
    val target: String,
    val relationship: String?
)

data class ImpactResponse(
    @SerializedName("selected_component")
    val selectedComponent: ImpactComponent?,
    val summary: ImpactSummary?,
    @SerializedName("impacted_components")
    val impactedComponents: List<ImpactedComponent>?,
    @SerializedName("related_tests")
    val relatedTests: List<JsonElement>?,
    val limitations: List<String>?,
    val repository: String?
)

data class ImpactComponent(
    val id: String?,
    val label: String?,
    val type: String?
)

data class ImpactSummary(
    @SerializedName("direct_dependencies")
    val directDependencies: Int?,
    @SerializedName("indirect_dependencies")
    val indirectDependencies: Int?,
    @SerializedName("related_tests")
    val relatedTests: Int?,
    @SerializedName("impact_score")
    val impactScore: Double?,
    @SerializedName("overall_risk")
    val overallRisk: String?
)

data class ImpactedComponent(
    val id: String?,
    val label: String?,
    val type: String?,
    val direction: String?,
    val depth: Int?,
    val relationship: String?,
    val risk: String?,
    @SerializedName("is_test")
    val isTest: Boolean?,
    @SerializedName("dependency_path")
    val dependencyPath: DependencyPath?
)

data class DependencyPath(
    val direction: String?,
    val nodes: List<DependencyPathNode>?,
    val length: Int?
)

data class DependencyPathNode(
    val id: String?,
    val label: String?,
    val type: String?,
    @SerializedName("relationship_to_next")
    val relationshipToNext: String?
)


data class WatchStartRequest(
    val repository: String,
    val path: String
)

data class WatchActionResponse(
    val status: String,
    val repository: String? = null,
    val message: String? = null
)

data class WatchStatusResponse(
    val watching: List<String> = emptyList(),
    val count: Int = 0
)

data class WatchAnalysisStatusResponse(
    val repositories: Map<String, RepoAnalysisStatusDto> = emptyMap()
)

data class RepoAnalysisStatusDto(
    val repository: String,
    val stage: String,
    @SerializedName("changed_files") val changedFiles: List<String> = emptyList(),
    @SerializedName("last_updated") val lastUpdated: String? = null,
    @SerializedName("last_success") val lastSuccess: String? = null,
    val error: String? = null
)

data class WatchEventsResponse(
    val events: List<WatchEventDto> = emptyList()
)

data class WatchEventDto(
    val repository: String,
    val timestamp: String,
    @SerializedName("changed_files") val changedFiles: List<String> = emptyList(),
    val status: String,
    @SerializedName("analysis_status") val analysisStatus: String,
    val summary: ChangeSummaryDto? = null,
    @SerializedName("risks_count") val risksCount: Int? = null,
    val error: String? = null
)

data class ArchitectureChangeReportDto(
    val repository: String,
    val timestamp: String,
    @SerializedName("changed_files") val changedFiles: List<String> = emptyList(),
    val status: String,
    @SerializedName("analysis_status") val analysisStatus: String,
    val summary: ChangeSummaryDto,
    val changes: ArchitectureChangesDto,
    val risks: List<ArchitectureRiskDto> = emptyList()
)

data class ChangeSummaryDto(
    @SerializedName("added_components") val addedComponents: Int = 0,
    @SerializedName("removed_components") val removedComponents: Int = 0,
    @SerializedName("modified_components") val modifiedComponents: Int = 0,
    @SerializedName("added_dependencies") val addedDependencies: Int = 0,
    @SerializedName("removed_dependencies") val removedDependencies: Int = 0
)

data class ArchitectureChangesDto(
    @SerializedName("added_components") val addedComponents: List<ChangedComponentDto> = emptyList(),
    @SerializedName("removed_components") val removedComponents: List<ChangedComponentDto> = emptyList(),
    @SerializedName("modified_components") val modifiedComponents: List<ChangedComponentDto> = emptyList(),
    @SerializedName("added_dependencies") val addedDependencies: List<ChangedDependencyDto> = emptyList(),
    @SerializedName("removed_dependencies") val removedDependencies: List<ChangedDependencyDto> = emptyList()
)

data class ChangedComponentDto(
    val key: String,
    val type: String? = null,
    val label: String? = null,
    val file: String? = null
)

data class ChangedDependencyDto(
    val source: String,
    val target: String,
    val relationship: String
)

data class ArchitectureRiskDto(
    val type: String,
    val severity: String,
    val message: String
)

data class ArchitectureHistoryResponse(
    val repository: String,
    val history: List<ArchitectureChangeReportDto> = emptyList()
)