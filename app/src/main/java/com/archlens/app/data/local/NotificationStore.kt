package com.archlens.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.archlens.app.domain.model.AppRole
import com.archlens.app.domain.model.ArchLensNotification
import com.archlens.app.domain.model.ArchitectureRiskSnapshot
import com.archlens.app.domain.model.NotificationEventType
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.notificationDataStore by preferencesDataStore(name = "archlens_notifications")

class NotificationStore @Inject constructor(
    @ApplicationContext context: Context,
    private val gson: Gson
) {
    private val dataStore = context.notificationDataStore
    private val notificationsType = object : TypeToken<List<ArchLensNotification>>() {}.type
    private val riskSnapshotsType = object : TypeToken<Map<String, ArchitectureRiskSnapshot>>() {}.type

    fun notifications(role: AppRole): Flow<List<ArchLensNotification>> =
        dataStore.data.map { preferences ->
            decodeNotifications(preferences[notificationKey(role)])
                .sortedByDescending { it.timestampEpochMillis }
        }

    suspend fun migrateLegacyNotifications() {
        dataStore.edit { preferences ->
            if (preferences[LEGACY_MIGRATED] == true) return@edit

            val legacy = decodeNotifications(preferences[LEGACY_NOTIFICATIONS])
                .map { notification ->
                    notification.copy(
                        role = AppRole.ENGINEERING_MANAGER,
                        eventType = NotificationEventType.GUARDRAIL_VIOLATION,
                        relatedIdentifier = notification.relatedIdentifier ?: notification.id
                    )
                }
            if (legacy.isNotEmpty()) {
                val managerItems = decodeNotifications(preferences[notificationKey(AppRole.ENGINEERING_MANAGER)])
                preferences[notificationKey(AppRole.ENGINEERING_MANAGER)] =
                    encodeNotifications(merge(managerItems, legacy).take(MAX_NOTIFICATIONS))
            }
            preferences[LEGACY_MIGRATED] = true
        }
    }

    suspend fun mergeDerivedNotifications(
        derived: List<ArchLensNotification>
    ): List<ArchLensNotification> {
        val newlyAdded = mutableListOf<ArchLensNotification>()
        dataStore.edit { preferences ->
            derived.groupBy(ArchLensNotification::role).forEach { (role, roleItems) ->
                val current = decodeNotifications(preferences[notificationKey(role)])
                val knownIds = current.mapTo(mutableSetOf(), ArchLensNotification::id)
                roleItems.forEach { notification ->
                    if (knownIds.add(notification.id)) newlyAdded += notification
                }
                preferences[notificationKey(role)] =
                    encodeNotifications(merge(current, roleItems).take(MAX_NOTIFICATIONS))
            }
        }
        return newlyAdded
    }

    suspend fun markRead(role: AppRole, id: String) {
        updateReadState(role) { notification -> notification.id == id }
    }

    suspend fun markAllRead(role: AppRole) {
        updateReadState(role) { true }
    }

    suspend fun updateRiskSnapshot(
        repository: String,
        snapshot: ArchitectureRiskSnapshot
    ): ArchitectureRiskSnapshot? {
        var previousChangedSnapshot: ArchitectureRiskSnapshot? = null
        dataStore.edit { preferences ->
            val snapshots = decodeRiskSnapshots(preferences[RISK_SNAPSHOTS]).toMutableMap()
            val previous = snapshots[repository]
            if (previous?.fingerprint != snapshot.fingerprint) {
                if (previous != null) previousChangedSnapshot = previous
                snapshots[repository] = snapshot
                preferences[RISK_SNAPSHOTS] = gson.toJson(snapshots)
            }
        }
        return previousChangedSnapshot
    }

    private suspend fun updateReadState(
        role: AppRole,
        predicate: (ArchLensNotification) -> Boolean
    ) {
        dataStore.edit { preferences ->
            val key = notificationKey(role)
            val current = decodeNotifications(preferences[key])
            preferences[key] = encodeNotifications(
                current.map { notification ->
                    if (predicate(notification)) notification.copy(isRead = true) else notification
                }
            )
        }
    }

    private fun merge(
        existing: List<ArchLensNotification>,
        derived: List<ArchLensNotification>
    ): List<ArchLensNotification> {
        val indexed = existing.associateByTo(LinkedHashMap(), ArchLensNotification::id)
        derived.forEach { notification ->
            val previous = indexed[notification.id]
            indexed[notification.id] = notification.copy(
                timestampEpochMillis = previous?.timestampEpochMillis ?: notification.timestampEpochMillis,
                isRead = previous?.isRead ?: notification.isRead
            )
        }
        return indexed.values.sortedByDescending(ArchLensNotification::timestampEpochMillis)
    }

    private fun decodeNotifications(json: String?): List<ArchLensNotification> =
        json
            ?.takeIf(String::isNotBlank)
            ?.let { runCatching { gson.fromJson<List<ArchLensNotification>>(it, notificationsType) }.getOrNull() }
            .orEmpty()

    private fun decodeRiskSnapshots(json: String?): Map<String, ArchitectureRiskSnapshot> =
        json
            ?.takeIf(String::isNotBlank)
            ?.let { runCatching { gson.fromJson<Map<String, ArchitectureRiskSnapshot>>(it, riskSnapshotsType) }.getOrNull() }
            .orEmpty()

    private fun encodeNotifications(notifications: List<ArchLensNotification>): String =
        gson.toJson(notifications)

    private fun notificationKey(role: AppRole): Preferences.Key<String> =
        stringPreferencesKey("notification_items_${role.name.lowercase()}")

    private companion object {
        const val MAX_NOTIFICATIONS = 500
        val LEGACY_NOTIFICATIONS = stringPreferencesKey("notification_items")
        val LEGACY_MIGRATED = booleanPreferencesKey("notification_items_migrated")
        val RISK_SNAPSHOTS = stringPreferencesKey("architecture_risk_snapshots")
    }
}
