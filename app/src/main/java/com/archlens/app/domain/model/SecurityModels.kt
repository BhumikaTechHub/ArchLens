package com.archlens.app.domain.model

enum class NotificationSeverity {
    CRITICAL,
    HIGH,
    MEDIUM,
    LOW
}

data class ArchLensNotification(
    val id: String,
    val title: String,
    val description: String,
    val severity: NotificationSeverity,
    val timestampEpochMillis: Long,
    val repository: String,
    val relatedComponent: String? = null,
    val destinationRoute: String = "guardrails",
    val isRead: Boolean = false,
    val role: AppRole = AppRole.DEVELOPER,
    val eventType: NotificationEventType = NotificationEventType.GUARDRAIL_VIOLATION,
    val relatedIdentifier: String? = null
)

enum class NotificationEventType {
    DEPENDENCY_ISSUE,
    GUARDRAIL_VIOLATION,
    TECHNICAL_RISK,
    CRITICAL_ARCHITECTURE_VIOLATION,
    MULTIPLE_GUARDRAIL_VIOLATIONS,
    REPOSITORY_RISK_INCREASE,
    MULTI_COMPONENT_RISK
}

data class ArchitectureRiskSnapshot(
    val fingerprint: String,
    val riskScore: Int
)

enum class GuardrailRule {
    CIRCULAR_DEPENDENCY_PROHIBITION,
    MAX_COMPONENT_COMPLEXITY,
    MAX_COMPONENT_COUPLING,
    FORBIDDEN_DEPENDENCY,
    FORBIDDEN_IMPORT,
    ISOLATED_COMPONENT_DETECTION,
    ARCHITECTURE_BOUNDARY_VIOLATION
}

enum class BoundaryDirection {
    FORBID_SOURCE_TO_TARGET,
    FORBID_TARGET_TO_SOURCE,
    FORBID_BOTH_DIRECTIONS
}

data class GuardrailPolicy(
    val id: String,
    val name: String,
    val rule: GuardrailRule,
    val description: String,
    val repository: String? = null,
    val sourceModule: String? = null,
    val targetModule: String? = null,
    val threshold: Int? = null,
    val severity: NotificationSeverity = NotificationSeverity.HIGH,
    val enabled: Boolean = true,
    val boundaryDirection: BoundaryDirection? = null
)

data class GuardrailViolation(
    val id: String,
    val ruleName: String,
    val description: String,
    val severity: NotificationSeverity,
    val repository: String,
    val affectedComponent: String,
    val evidence: String?,
    val dependencyPath: List<String> = emptyList(),
    val remediation: String,
    val policyId: String
)
