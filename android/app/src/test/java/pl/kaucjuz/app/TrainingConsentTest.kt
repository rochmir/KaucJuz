package pl.kaucjuz.app

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import pl.kaucjuz.app.data.training.TrainingPhotoPreferences

class TrainingConsentTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun oldConsentStopsUploadsUntilAnswered() = runBlocking {
        val store = PreferenceDataStoreFactory.create { folder.root.resolve("t.preferences_pb") }
        val prefs = TrainingPhotoPreferences(store)
        assertFalse(prefs.needsNewConsent.first()) // nigdy nie włączone: nie pytamy

        // stan po wersjach 0.5.0 i 0.6.0
        store.edit {
            it[TrainingPhotoPreferences.KEY_ENABLED] = true
            it[longPreferencesKey("training_photos_consent_at")] = 1L
            it[longPreferencesKey("training_photos_consent_v2_at")] = 2L
        }
        assertFalse(prefs.isEnabled())
        assertTrue(prefs.needsNewConsent.first())

        prefs.setEnabled(false) // odmowa: nie pytamy drugi raz, a włączenie w ustawieniach pokaże zgodę
        assertFalse(prefs.needsNewConsent.first())
        assertFalse(prefs.hasConsented())

        prefs.setEnabled(true)
        assertTrue(prefs.isEnabled())
        assertFalse(prefs.needsNewConsent.first())
    }
}
