package com.archlens.app.domain.model

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class AppRole {
    DEVELOPER,
    ENGINEERING_MANAGER
}

enum class AppPermission {
    VIEW_REPOSITORIES,
    VIEW_ARCHITECTURE,
    VIEW_FINDINGS,
    VIEW_GUARDRAILS,
    VIEW_VIOLATIONS,
    VIEW_AI_ASSISTANT,
    VIEW_IMPACT_ANALYSIS,
    MANAGE_GUARDRAILS,
    MANAGE_TEAM_ROLES,
    VIEW_REPOSITORY_WIDE_RISKS,
    RECEIVE_DEVELOPER_NOTIFICATIONS,
    RECEIVE_MANAGER_NOTIFICATIONS
}

object AppPermissions {
    fun forRole(role: AppRole): Set<AppPermission> = when (role) {
        AppRole.DEVELOPER -> setOf(
            AppPermission.VIEW_REPOSITORIES,
            AppPermission.VIEW_ARCHITECTURE,
            AppPermission.VIEW_FINDINGS,
            AppPermission.VIEW_GUARDRAILS,
            AppPermission.VIEW_VIOLATIONS,
            AppPermission.VIEW_AI_ASSISTANT,
            AppPermission.VIEW_IMPACT_ANALYSIS,
            AppPermission.RECEIVE_DEVELOPER_NOTIFICATIONS
        )
        AppRole.ENGINEERING_MANAGER -> setOf(
            AppPermission.VIEW_REPOSITORIES,
            AppPermission.VIEW_ARCHITECTURE,
            AppPermission.VIEW_FINDINGS,
            AppPermission.VIEW_GUARDRAILS,
            AppPermission.VIEW_VIOLATIONS,
            AppPermission.VIEW_AI_ASSISTANT,
            AppPermission.VIEW_IMPACT_ANALYSIS,
            AppPermission.MANAGE_GUARDRAILS,
            AppPermission.MANAGE_TEAM_ROLES,
            AppPermission.VIEW_REPOSITORY_WIDE_RISKS,
            AppPermission.RECEIVE_DEVELOPER_NOTIFICATIONS,
            AppPermission.RECEIVE_MANAGER_NOTIFICATIONS
        )
    }

    fun can(role: AppRole, permission: AppPermission): Boolean =
        permission in forRole(role)
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val backendUrl: String = "https://archlens-6dxl.onrender.com/",
    val role: AppRole = AppRole.DEVELOPER,
    val activeComponents: Map<String, String> = emptyMap()
)

sealed interface BackendStatus {
    data object NotChecked : BackendStatus
    data object Checking : BackendStatus
    data class Connected(val title: String?) : BackendStatus
    data class Error(val message: String) : BackendStatus
}
