package com.archlens.app.domain.service

import com.archlens.app.data.remote.dto.ArchitectureResponse
import com.archlens.app.data.remote.dto.DashboardResponse
import com.archlens.app.domain.model.ArchLensNotification
import com.archlens.app.domain.model.BoundaryDirection
import com.archlens.app.domain.model.GuardrailPolicy
import com.archlens.app.domain.model.GuardrailRule
import com.archlens.app.domain.model.GuardrailViolation
import com.archlens.app.domain.model.NotificationSeverity
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GuardrailEvaluator @Inject constructor() {
    private data class CouplingMetric(
        val componentId: String,
        val incoming: Int?,
        val outgoing: Int?,
        val total: Int
    )

    fun evaluate(
        repository: String,
        dashboard: DashboardResponse?,
        architecture: ArchitectureResponse?,
        policies: List<GuardrailPolicy>,
        evaluatedAtEpochMillis: Long = System.currentTimeMillis()
    ): List<GuardrailViolation> {
        val graph = architecture?.graph
        val nodes = graph?.nodes.orEmpty()
        val edges = graph?.edges.orEmpty()
        val nodeLabels = nodes.associate { it.id to (it.label ?: it.id) }

        return policies.asSequence()
            .filter { policy ->
                policy.enabled &&
                    (policy.repository.isNullOrBlank() ||
                        policy.repository.equals(repository, ignoreCase = true))
            }
            .flatMap { policy ->
                when (policy.rule) {
                    GuardrailRule.CIRCULAR_DEPENDENCY_PROHIBITION ->
                        evaluateCycles(repository, policy, edges, nodeLabels)

                    GuardrailRule.MAX_COMPONENT_COUPLING ->
                        evaluateCoupling(repository, policy, dashboard, nodes, edges, nodeLabels)

                    GuardrailRule.MAX_COMPONENT_COMPLEXITY ->
                        evaluateComplexity(repository, policy, dashboard)

                    GuardrailRule.FORBIDDEN_DEPENDENCY ->
                        evaluateForbiddenEdges(repository, policy, edges, nodeLabels)

                    GuardrailRule.FORBIDDEN_IMPORT ->
                        evaluateForbiddenEdges(
                            repository = repository,
                            policy = policy,
                            edges = edges.filter {
                                it.relationship?.trim()?.equals("import", ignoreCase = true) == true ||
                                    it.relationship?.trim()?.equals("imports", ignoreCase = true) == true
                            },
                            nodeLabels = nodeLabels
                        )

                    GuardrailRule.ISOLATED_COMPONENT_DETECTION ->
                        evaluateIsolatedNodes(repository, policy, nodes, edges)

                    GuardrailRule.ARCHITECTURE_BOUNDARY_VIOLATION ->
                        evaluateBoundaryEdges(repository, policy, edges, nodeLabels)
                }.asSequence()
            }
            .distinctBy { it.id }
            .toList()
            .sortedByDescending { it.severity.ordinal }
    }

    fun toNotifications(
        repository: String,
        violations: List<GuardrailViolation>,
        timestampEpochMillis: Long = System.currentTimeMillis()
    ): List<ArchLensNotification> =
        violations.map { violation ->
            ArchLensNotification(
                id = "guardrail:${violation.policyId}:${violation.repository}:${violation.affectedComponent}",
                title = "${violation.severity.name.lowercase().replaceFirstChar(Char::titlecase)} guardrail violation",
                description = "${violation.ruleName}: ${violation.description}",
                severity = violation.severity,
                timestampEpochMillis = timestampEpochMillis,
                repository = repository,
                relatedComponent = violation.affectedComponent,
                destinationRoute = "guardrails"
            )
        }

    private fun evaluateCycles(
        repository: String,
        policy: GuardrailPolicy,
        edges: List<com.archlens.app.data.remote.dto.GraphEdge>,
        nodeLabels: Map<String, String>
    ): List<GuardrailViolation> {
        val adjacency = edges.groupBy({ it.source }) { it.target }
        val state = mutableMapOf<String, Int>()
        val stack = mutableListOf<String>()
        val cycles = mutableSetOf<List<String>>()

        fun visit(node: String) {
            state[node] = 1
            stack += node
            adjacency[node].orEmpty().forEach { next ->
                when (state[next]) {
                    null -> visit(next)
                    1 -> {
                        val cycleStart = stack.indexOf(next)
                        if (cycleStart >= 0) {
                            val cycle = stack.subList(cycleStart, stack.size).toList() + next
                            val canonical = canonicalCycle(cycle)
                            cycles += canonical
                        }
                    }
                }
            }
            stack.removeAt(stack.lastIndex)
            state[node] = 2
        }

        (adjacency.keys + adjacency.values.flatten()).distinct().forEach { node ->
            if (state[node] == null) visit(node)
        }

        return cycles.map { cycle ->
            val labels = cycle.map { nodeLabels[it] ?: it }
            val affected = labels.firstOrNull().orEmpty()
            GuardrailViolation(
                id = "${policy.id}:cycle:${cycle.joinToString("->")}",
                ruleName = policy.name,
                description = "A circular dependency was found.",
                severity = policy.severity,
                repository = repository,
                affectedComponent = affected,
                evidence = labels.joinToString(" -> "),
                dependencyPath = labels,
                remediation = "Break the dependency cycle by introducing an interface, inversion, or removing the unnecessary relationship.",
                policyId = policy.id
            )
        }
    }

    private fun canonicalCycle(cycle: List<String>): List<String> {
        val withoutRepeatedEnd = if (cycle.size > 1 && cycle.first() == cycle.last()) {
            cycle.dropLast(1)
        } else cycle
        if (withoutRepeatedEnd.isEmpty()) return emptyList()
        val rotations = withoutRepeatedEnd.indices.map { index ->
            val rotated = withoutRepeatedEnd.drop(index) + withoutRepeatedEnd.take(index)
            rotated
        }
        val canonical = rotations.minWithOrNull(
            compareBy<List<String>> { it.joinToString("|") }
        ) ?: withoutRepeatedEnd
        return canonical + listOf(canonical.first())
    }

    private fun evaluateCoupling(
        repository: String,
        policy: GuardrailPolicy,
        dashboard: DashboardResponse?,
        nodes: List<com.archlens.app.data.remote.dto.GraphNode>,
        edges: List<com.archlens.app.data.remote.dto.GraphEdge>,
        nodeLabels: Map<String, String>
    ): List<GuardrailViolation> {
        val threshold = policy.threshold ?: return emptyList()
        val graphMetrics = if (nodes.isNotEmpty()) {
            val uniqueEdges = edges.distinctBy { it.source to it.target }
            val incomingByNode = mutableMapOf<String, MutableSet<String>>()
            val outgoingByNode = mutableMapOf<String, MutableSet<String>>()
            uniqueEdges.forEach { edge ->
                incomingByNode.getOrPut(edge.target) { mutableSetOf() } += edge.source
                outgoingByNode.getOrPut(edge.source) { mutableSetOf() } += edge.target
            }
            nodes.map { node ->
                val incoming = incomingByNode[node.id]?.size ?: 0
                val outgoing = outgoingByNode[node.id]?.size ?: 0
                CouplingMetric(node.id, incoming, outgoing, incoming + outgoing)
            }
        } else {
            (dashboard?.topConnectedComponents.orEmpty() +
                dashboard?.highlyConnectedComponents.orEmpty())
                .distinctBy { it.id ?: it.label }
                .mapNotNull { component ->
                    val id = component.id ?: component.label ?: return@mapNotNull null
                    val incoming = component.incomingDependencies
                    val outgoing = component.outgoingDependencies
                    val total = component.totalConnections
                        ?: (if (incoming != null && outgoing != null) incoming + outgoing else null)
                        ?: return@mapNotNull null
                    CouplingMetric(id, incoming, outgoing, total)
                }
        }
        return graphMetrics
            .filter { it.total > threshold }
            .map { metric ->
                val affected = nodeLabels[metric.componentId] ?: metric.componentId
                GuardrailViolation(
                    id = "${policy.id}:coupling:${metric.componentId}",
                    ruleName = policy.name,
                    description = "The component has ${metric.total} direct connections, above the threshold of $threshold.",
                    severity = policy.severity,
                    repository = repository,
                    affectedComponent = affected,
                    evidence = "incoming=${metric.incoming ?: "unknown"}, outgoing=${metric.outgoing ?: "unknown"}, total=${metric.total}",
                    remediation = "Reduce direct dependencies, extract a smaller boundary, or introduce an interface/adapter.",
                    policyId = policy.id
                )
            }
    }

    private fun evaluateComplexity(
        repository: String,
        policy: GuardrailPolicy,
        dashboard: DashboardResponse?
    ): List<GuardrailViolation> {
        if (policy.threshold == null) return emptyList()
        // The current dashboard contract has no per-component complexity field.
        // Do not fabricate component violations from the repository-average metric.
        return emptyList()
    }

    private fun evaluateForbiddenEdges(
        repository: String,
        policy: GuardrailPolicy,
        edges: List<com.archlens.app.data.remote.dto.GraphEdge>,
        nodeLabels: Map<String, String>
    ): List<GuardrailViolation> {
        val source = policy.sourceModule?.trim()?.takeIf(String::isNotBlank)
        val target = policy.targetModule?.trim()?.takeIf(String::isNotBlank)
        if (source == null || target == null) return emptyList()

        return edges.filter { edge ->
            matchesComponent(source, edge.source, nodeLabels) &&
                matchesComponent(target, edge.target, nodeLabels)
        }.map { edge ->
            val affected = nodeLabels[edge.source] ?: edge.source
            val evidenceTarget = nodeLabels[edge.target] ?: edge.target
            GuardrailViolation(
                id = "${policy.id}:edge:${edge.source}:${edge.target}",
                ruleName = policy.name,
                description = "The dependency $affected -> $evidenceTarget is forbidden by this policy.",
                severity = policy.severity,
                repository = repository,
                affectedComponent = affected,
                evidence = "${edge.relationship ?: "dependency"}: $affected -> $evidenceTarget",
                dependencyPath = listOf(affected, evidenceTarget),
                remediation = "Remove or invert the forbidden dependency and route access through an allowed interface.",
                policyId = policy.id
            )
        }
    }

    private fun evaluateBoundaryEdges(
        repository: String,
        policy: GuardrailPolicy,
        edges: List<com.archlens.app.data.remote.dto.GraphEdge>,
        nodeLabels: Map<String, String>
    ): List<GuardrailViolation> {
        val source = policy.sourceModule?.trim()?.takeIf(String::isNotBlank) ?: return emptyList()
        val target = policy.targetModule?.trim()?.takeIf(String::isNotBlank) ?: return emptyList()
        val direction = policy.boundaryDirection ?: BoundaryDirection.FORBID_SOURCE_TO_TARGET
        val forbiddenPairs = when (direction) {
            BoundaryDirection.FORBID_SOURCE_TO_TARGET -> listOf(source to target)
            BoundaryDirection.FORBID_TARGET_TO_SOURCE -> listOf(target to source)
            BoundaryDirection.FORBID_BOTH_DIRECTIONS -> listOf(source to target, target to source)
        }

        return edges.filter { edge ->
            forbiddenPairs.any { (forbiddenSource, forbiddenTarget) ->
                matchesComponent(forbiddenSource, edge.source, nodeLabels) &&
                    matchesComponent(forbiddenTarget, edge.target, nodeLabels)
            }
        }.map { edge ->
            val affected = nodeLabels[edge.source] ?: edge.source
            val targetLabel = nodeLabels[edge.target] ?: edge.target
            GuardrailViolation(
                id = "${policy.id}:boundary:${edge.source}:${edge.target}",
                ruleName = policy.name,
                description = "The dependency crosses the configured boundary from $affected to $targetLabel.",
                severity = policy.severity,
                repository = repository,
                affectedComponent = affected,
                evidence = "${edge.relationship ?: "dependency"}: $affected -> $targetLabel",
                dependencyPath = listOf(affected, targetLabel),
                remediation = "Remove the disallowed cross-boundary dependency or introduce an allowed interface at the boundary.",
                policyId = policy.id
            )
        }
    }

    private fun matchesComponent(
        configuredName: String,
        nodeId: String,
        nodeLabels: Map<String, String>
    ): Boolean {
        val matchingIds = nodeLabels.keys.filter { it.equals(configuredName, ignoreCase = true) }
        if (matchingIds.isNotEmpty()) return matchingIds.size == 1 && nodeId == matchingIds.single()

        val matchingLabels = nodeLabels.filterValues {
            it.equals(configuredName, ignoreCase = true)
        }.keys
        if (matchingLabels.isNotEmpty()) {
            return matchingLabels.size == 1 && nodeId == matchingLabels.single()
        }
        return nodeId.equals(configuredName, ignoreCase = true)
    }

    private fun evaluateIsolatedNodes(
        repository: String,
        policy: GuardrailPolicy,
        nodes: List<com.archlens.app.data.remote.dto.GraphNode>,
        edges: List<com.archlens.app.data.remote.dto.GraphEdge>
    ): List<GuardrailViolation> {
        val connected = edges.flatMap { listOf(it.source, it.target) }.toSet()
        return nodes.filter { it.id !in connected }.map { node ->
            val affected = node.label ?: node.id
            GuardrailViolation(
                id = "${policy.id}:isolated:${node.id}",
                ruleName = policy.name,
                description = "The component has no incoming or outgoing dependency in the architecture graph.",
                severity = policy.severity,
                repository = repository,
                affectedComponent = affected,
                evidence = "No graph edges reference ${node.id}.",
                remediation = "Confirm that the component is still used, wire it into the architecture, or remove dead code.",
                policyId = policy.id
            )
        }
    }
}
