package com.archlens.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.archlens.app.domain.model.AppSettings
import com.archlens.app.domain.model.AppRole
import com.archlens.app.domain.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "archlens_settings"
)

class SettingsStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val dataStore = context.settingsDataStore

    val settings: Flow<AppSettings> = dataStore.data.map { preferences ->
        AppSettings(
            themeMode = preferences[THEME_MODE]
                ?.let { stored -> ThemeMode.entries.firstOrNull { it.name == stored } }
                ?: ThemeMode.SYSTEM,
            backendUrl = preferences[BACKEND_URL]
                ?.takeUnless { it == "http://10.0.2.2:8000/" }
                ?: AppSettings().backendUrl,
            role = preferences[APP_ROLE]
                ?.let { stored -> AppRole.entries.firstOrNull { it.name == stored } }
                ?: AppRole.DEVELOPER,
            activeComponents = preferences.asMap().mapNotNull { (key, value) ->
                if (key.name.startsWith(ACTIVE_COMPONENT_PREFIX) && value is String) {
                    key.name.removePrefix(ACTIVE_COMPONENT_PREFIX)
                        .takeIf(String::isNotBlank)
                        ?.let { it to value }
                } else {
                    null
                }
            }.toMap()
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[THEME_MODE] = mode.name }
    }

    suspend fun setBackendUrl(url: String) {
        dataStore.edit { it[BACKEND_URL] = url }
    }

    suspend fun setRole(role: AppRole) {
        dataStore.edit { it[APP_ROLE] = role.name }
    }

    suspend fun setActiveComponent(repository: String, componentId: String?) {
        val key = activeComponentKey(repository)
        dataStore.edit { preferences ->
            if (componentId.isNullOrBlank()) {
                preferences.remove(key)
            } else {
                preferences[key] = componentId
            }
        }
    }

    private fun activeComponentKey(repository: String) =
        stringPreferencesKey("$ACTIVE_COMPONENT_PREFIX$repository")

    private companion object {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val BACKEND_URL = stringPreferencesKey("backend_url")
        val APP_ROLE = stringPreferencesKey("app_role")
        const val ACTIVE_COMPONENT_PREFIX = "active_component:"
    }
}
