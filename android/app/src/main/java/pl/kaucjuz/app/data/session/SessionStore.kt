package pl.kaucjuz.app.data.session

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.security.KeyStore
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionStore @Inject constructor(
    @ApplicationContext private val context: Context
) {

    companion object {
        private const val PREFS_FILE = "kaucjuz_secure_prefs"
        private const val KEY_TOKEN = "auth_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_EMAIL = "user_email"
        // alias, pod którym MasterKeys.AES256_GCM_SPEC zapisuje klucz w AndroidKeyStore
        private const val MASTER_KEY_ALIAS = "_androidx_security_master_key_"
    }

    private val prefs: SharedPreferences = createEncryptedPrefs(context)

    private val _session = MutableStateFlow<Session?>(loadSession())
    val session: StateFlow<Session?> = _session.asStateFlow()

    private val _sessionExpired = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val sessionExpired: SharedFlow<Unit> = _sessionExpired.asSharedFlow()

    val currentSession: Session?
        get() = _session.value

    fun getToken(): String? = _session.value?.token ?: prefs.getString(KEY_TOKEN, null)

    fun hasSession(): Boolean = _session.value != null || !prefs.getString(KEY_TOKEN, null).isNullOrBlank()

    @Synchronized
    fun save(token: String, userId: String, email: String) {
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putString(KEY_USER_ID, userId)
            .putString(KEY_EMAIL, email)
            .apply()
        _session.value = Session(token = token, userId = userId, email = email)
    }

    fun save(session: Session) {
        save(session.token, session.userId, session.email)
    }

    @Synchronized
    fun clear() {
        prefs.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_USER_ID)
            .remove(KEY_EMAIL)
            .apply()
        _session.value = null
    }

    fun notifySessionExpired() {
        clear()
        _sessionExpired.tryEmit(Unit)
    }

    private fun loadSession(): Session? {
        val token = prefs.getString(KEY_TOKEN, null) ?: return null
        val userId = prefs.getString(KEY_USER_ID, null) ?: return null
        val email = prefs.getString(KEY_EMAIL, null) ?: return null
        return Session(token = token, userId = userId, email = email)
    }

    private fun createEncryptedPrefs(context: Context): SharedPreferences {
        return try {
            buildPrefs(context)
        } catch (_: Exception) {
            deletePrefsFile(context)
            try {
                buildPrefs(context)
            } catch (_: Exception) {
                deleteMasterKeyEntry()
                deletePrefsFile(context)
                buildPrefs(context)
            }
        }
    }

    private fun buildPrefs(context: Context): SharedPreferences {
        // security-crypto 1.0.0: klucz główny przez MasterKeys (alias w AndroidKeyStore)
        val masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)

        return EncryptedSharedPreferences.create(
            PREFS_FILE,
            masterKeyAlias,
            context,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private fun deletePrefsFile(context: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                context.deleteSharedPreferences(PREFS_FILE)
            } else {
                context.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE).edit().clear().commit()
                val file = File(context.filesDir.parent, "shared_prefs/$PREFS_FILE.xml")
                if (file.exists()) {
                    file.delete()
                }
            }
        } catch (_: Exception) {
            // Ignoruj błędy przy usuwaniu
        }
    }

    private fun deleteMasterKeyEntry() {
        try {
            val keyStore = KeyStore.getInstance("AndroidKeyStore")
            keyStore.load(null)
            keyStore.deleteEntry(MASTER_KEY_ALIAS)
        } catch (_: Exception) {
            // Ignoruj błędy przy czyszczeniu KeyStore
        }
    }
}
