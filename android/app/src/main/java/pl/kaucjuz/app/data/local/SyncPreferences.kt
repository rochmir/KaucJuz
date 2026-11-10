package pl.kaucjuz.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SyncPreferences @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    companion object {
        val KEY_SYNC_CURSOR = longPreferencesKey("sync_cursor")
    }

    suspend fun getCursor(): Long {
        return dataStore.data.map { prefs ->
            prefs[KEY_SYNC_CURSOR] ?: 0L
        }.first()
    }

    suspend fun saveCursor(cursor: Long) {
        dataStore.edit { prefs ->
            prefs[KEY_SYNC_CURSOR] = cursor
        }
    }

    suspend fun clearCursor() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_SYNC_CURSOR)
        }
    }
}
