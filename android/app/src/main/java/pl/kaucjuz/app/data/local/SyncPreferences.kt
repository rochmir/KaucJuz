package pl.kaucjuz.app.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SyncPreferences @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    companion object {
        // nowy klucz = po aktualizacji jedno pełne pobranie, by edycja z tego telefonu nie wyczyściła pól ustawionych na innym
        val KEY_SYNC_CURSOR = longPreferencesKey("sync_cursor_v2")
        val KEY_GROUP_ID = stringPreferencesKey("sync_group_id")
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

    /** Ostatnio znane id grupy zwrócone przez serwer (null = brak grupy). */
    suspend fun getGroupId(): String? {
        return dataStore.data.map { prefs -> prefs[KEY_GROUP_ID] }.first()
    }

    suspend fun saveGroupId(groupId: String?) {
        dataStore.edit { prefs ->
            if (groupId == null) prefs.remove(KEY_GROUP_ID) else prefs[KEY_GROUP_ID] = groupId
        }
    }

    suspend fun clearCursor() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_SYNC_CURSOR)
            prefs.remove(KEY_GROUP_ID)
        }
    }
}
