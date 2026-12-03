package pl.kaucjuz.app.data.notifications

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Trwały lokalny magazyn historii powiadomień i stanu „przeczytane”, kluczowany po id użytkownika.
 */
@Singleton
class NotificationStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val json: Json,
) {
    private fun keyForUser(userId: String) = stringPreferencesKey("notifications_state_v1_$userId")

    fun observe(userId: String): Flow<PersistedNotificationState> {
        val key = keyForUser(userId)
        return dataStore.data
            .map { prefs -> decode(prefs[key]) }
            .distinctUntilChanged()
    }

    suspend fun update(
        userId: String,
        transform: (PersistedNotificationState) -> PersistedNotificationState,
    ) {
        val key = keyForUser(userId)
        dataStore.edit { prefs ->
            val current = decode(prefs[key])
            val next = transform(current)
            prefs[key] = json.encodeToString(PersistedNotificationState.serializer(), next)
        }
    }

    suspend fun markRead(userId: String, notificationIds: Collection<String>) {
        if (notificationIds.isEmpty()) return
        update(userId) { state ->
            val incoming = notificationIds.toSet()
            val updatedRead = (state.readIds.filterNot { it in incoming } + notificationIds)
                .takeLast(MAX_READ_IDS)
            state.copy(readIds = updatedRead)
        }
    }

    suspend fun clear(userId: String) {
        val key = keyForUser(userId)
        dataStore.edit { prefs -> prefs.remove(key) }
    }

    private fun decode(raw: String?): PersistedNotificationState {
        if (raw.isNullOrBlank()) return PersistedNotificationState()
        return runCatching {
            json.decodeFromString(PersistedNotificationState.serializer(), raw)
        }.getOrDefault(PersistedNotificationState())
    }
}
