package com.archlens.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.archlens.app.domain.model.GuardrailPolicy
import com.archlens.app.domain.model.GuardrailRule
import com.archlens.app.domain.model.NotificationSeverity
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.guardrailDataStore by preferencesDataStore(name = "archlens_guardrails")

class GuardrailStore @Inject constructor(
    @ApplicationContext context: Context,
    private val gson: Gson
) {
    private val dataStore = context.guardrailDataStore
    private val policiesType = object : TypeToken<List<GuardrailPolicy>>() {}.type

    val policies: Flow<List<GuardrailPolicy>> = dataStore.data.map { preferences ->
        val json = preferences[POLICIES]
        if (json.isNullOrBlank()) defaultPolicies() else
            runCatching { gson.fromJson<List<GuardrailPolicy>>(json, policiesType) }
                .getOrDefault(defaultPolicies())
    }

    suspend fun save(policies: List<GuardrailPolicy>) {
        dataStore.edit { it[POLICIES] = gson.toJson(policies) }
    }

    private fun defaultPolicies(): List<GuardrailPolicy> = listOf(
        GuardrailPolicy(
            id = "default-circular",
            name = "Prohibit circular dependencies",
            rule = GuardrailRule.CIRCULAR_DEPENDENCY_PROHIBITION,
            description = "Components must not participate in a circular dependency.",
            severity = NotificationSeverity.CRITICAL
        ),
        GuardrailPolicy(
            id = "default-coupling",
            name = "Maximum component coupling",
            rule = GuardrailRule.MAX_COMPONENT_COUPLING,
            description = "Component coupling must remain at or below the configured threshold.",
            threshold = 5,
            severity = NotificationSeverity.HIGH
        ),
        GuardrailPolicy(
            id = "default-isolated",
            name = "Detect isolated components",
            rule = GuardrailRule.ISOLATED_COMPONENT_DETECTION,
            description = "A component with no incoming or outgoing graph relationship should be investigated.",
            severity = NotificationSeverity.MEDIUM
        )
    )

    private companion object {
        val POLICIES = stringPreferencesKey("guardrail_policies")
    }
}
