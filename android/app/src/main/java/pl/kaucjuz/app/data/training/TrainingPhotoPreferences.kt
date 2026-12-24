package pl.kaucjuz.app.data.training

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

/** Zgoda i przełącznik "Pomagam uczyć KaucJuż" (wysyłka zdjęć skanów do nauki). */
@Singleton
class TrainingPhotoPreferences @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    companion object {
        val KEY_ENABLED = booleanPreferencesKey("training_photos_enabled")
        val KEY_WIFI_ONLY = booleanPreferencesKey("training_photos_wifi_only")

        /** Nowa treść zgody = nowy klucz: kto zgodził się na poprzednią, zostanie zapytany ponownie. */
        val KEY_CONSENT_AT = longPreferencesKey("training_photos_consent_v3_at")
    }

    /** Przełącznik włączony (zgoda na obecną treść udzielona i nie cofnięta). */
    val enabled: Flow<Boolean> = dataStore.data.map { it[KEY_ENABLED] == true && it[KEY_CONSENT_AT] != null }

    /** Włączone za zgodą na starszą treść: trzeba zapytać ponownie, a do tego czasu nic nie wysyłamy. */
    val needsNewConsent: Flow<Boolean> = dataStore.data.map { it[KEY_ENABLED] == true && it[KEY_CONSENT_AT] == null }

    /** Wysyłka tylko przez Wi-Fi; domyślnie także przez dane komórkowe. */
    val wifiOnly: Flow<Boolean> = dataStore.data.map { it[KEY_WIFI_ONLY] ?: false }

    suspend fun setWifiOnly(wifiOnly: Boolean) {
        dataStore.edit { it[KEY_WIFI_ONLY] = wifiOnly }
    }

    suspend fun isEnabled(): Boolean = enabled.first()

    /** Czy użytkownik kiedykolwiek udzielił zgody na obecną treść (UI pokazuje okno zgody tylko za pierwszym razem). */
    suspend fun hasConsented(): Boolean = dataStore.data.map { it[KEY_CONSENT_AT] != null }.first()

    /** Włączenie zapisuje moment zgody; wyłączenie tylko wyłącza przełącznik. */
    suspend fun setEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_ENABLED] = enabled
            if (enabled && prefs[KEY_CONSENT_AT] == null) {
                prefs[KEY_CONSENT_AT] = System.currentTimeMillis()
            }
        }
    }
}
