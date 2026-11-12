package pl.kaucjuz.app.data.update

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Ustawienia aktualizacji: baner przy starcie (domyślnie włączony) i czas ostatniego sprawdzenia. */
@Singleton
class UpdatePreferences @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    companion object {
        val KEY_NOTIFICATIONS = booleanPreferencesKey("update_notifications_enabled")
        val KEY_LAST_CHECK = longPreferencesKey("update_last_check_at")
    }

    val notificationsEnabled: Flow<Boolean> = dataStore.data.map { it[KEY_NOTIFICATIONS] ?: true }

    suspend fun isNotificationsEnabled(): Boolean = notificationsEnabled.first()

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_NOTIFICATIONS] = enabled }
    }

    suspend fun lastCheckAt(): Long = dataStore.data.map { it[KEY_LAST_CHECK] ?: 0L }.first()

    suspend fun setLastCheckAt(at: Long) {
        dataStore.edit { it[KEY_LAST_CHECK] = at }
    }
}
