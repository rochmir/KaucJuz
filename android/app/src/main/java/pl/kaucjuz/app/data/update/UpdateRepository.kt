package pl.kaucjuz.app.data.update

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import pl.kaucjuz.app.BuildConfig
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.remote.KaucApi
import pl.kaucjuz.app.data.remote.dto.LatestVersionDto
import pl.kaucjuz.app.data.remote.safeApiCall
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Najnowsza wersja udostępniona przez serwer (GET /wersja). */
data class AppRelease(
    val code: Int,
    val name: String,
    val sizeBytes: Long,
    val sha256: String,
    val notes: String,
    val critical: Boolean,
)

fun LatestVersionDto.toRelease() = AppRelease(
    code = kod,
    name = nazwa,
    sizeBytes = rozmiar,
    sha256 = sha256,
    notes = notatki,
    critical = krytyczna,
)

/** Wynik sprawdzenia dostępności aktualizacji. */
sealed interface UpdateCheck {
    data object UpToDate : UpdateCheck
    data class Available(val release: AppRelease) : UpdateCheck
    data object Failed : UpdateCheck
}

sealed interface DownloadResult {
    data class Done(val file: File) : DownloadResult
    data object HashMismatch : DownloadResult
    data object Failed : DownloadResult
}

@Singleton
class UpdateRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: KaucApi,
    okHttpClient: OkHttpClient,
    private val preferences: UpdatePreferences,
    private val json: Json,
) {
    companion object {
        /** Automatyczne sprawdzenie przy starcie najwyżej raz na tyle ms. */
        const val AUTO_CHECK_INTERVAL_MS = 4L * 60L * 60L * 1000L
        private const val UPDATES_DIR = "updates"

        /** Czy wersja z serwera jest nowsza od zainstalowanej. */
        fun isNewer(latestCode: Int, currentCode: Int): Boolean = latestCode > currentCode

        /** Czy minął próg od ostatniego sprawdzenia (force = ręczne sprawdzenie zawsze). */
        fun shouldAutoCheck(now: Long, lastCheckAt: Long, force: Boolean): Boolean =
            force || lastCheckAt <= 0L || now - lastCheckAt >= AUTO_CHECK_INTERVAL_MS || now < lastCheckAt

        /** Porównanie sum SHA-256 (hex) bez względu na wielkość liter. */
        fun hashMatches(expectedHex: String, actualHex: String): Boolean =
            expectedHex.trim().equals(actualHex.trim(), ignoreCase = true)
    }

    private val downloadClient: OkHttpClient = okHttpClient.newBuilder()
        .apply { interceptors().clear() }
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.SECONDS)
        .build()

    private val _available = MutableStateFlow<AppRelease?>(null)

    /** Nowsza wersja, o której wiemy (po ostatnim sprawdzeniu); null = brak lub nieznana. */
    val available: StateFlow<AppRelease?> = _available.asStateFlow()

    private val _downloaded = MutableStateFlow<File?>(null)

    /** Pobrany i zweryfikowany plik APK, gotowy do instalacji. */
    val downloaded: StateFlow<File?> = _downloaded.asStateFlow()

    /**
     * Sprawdza dostępność aktualizacji. Zwraca null, gdy pominięto automatyczne sprawdzenie
     * (zbyt wcześnie od poprzedniego); [force] = ręczne sprawdzenie, zawsze wykonywane.
     */
    suspend fun check(force: Boolean): UpdateCheck? {
        val now = System.currentTimeMillis()
        if (!shouldAutoCheck(now, preferences.lastCheckAt(), force)) return null
        return when (val result = safeApiCall(json) { api.latestVersion() }) {
            is ApiResult.Success -> {
                preferences.setLastCheckAt(now)
                val latest = result.data.najnowsza?.toRelease()
                if (latest != null && isNewer(latest.code, BuildConfig.VERSION_CODE)) {
                    if (_available.value?.code != latest.code) _downloaded.value = null
                    _available.value = latest
                    UpdateCheck.Available(latest)
                } else {
                    _available.value = null
                    _downloaded.value = null
                    UpdateCheck.UpToDate
                }
            }
            is ApiResult.Error, is ApiResult.NetworkError -> UpdateCheck.Failed
        }
    }

    /** Pobiera APK do cache z postępem 0..1 i sprawdza SHA-256. */
    suspend fun download(release: AppRelease, onProgress: (Float) -> Unit): DownloadResult =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, UPDATES_DIR).also { it.mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val target = File(dir, "KaucJuz-${release.name.filter { it.isLetterOrDigit() || it == '.' }}.apk")
            val tmp = File(dir, target.name + ".part")
            _downloaded.value = null
            try {
                val url = BuildConfig.API_URL.trimEnd('/') + "/api/v1/wersja/apk"
                val request = Request.Builder().url(url).get().build()
                val digest = MessageDigest.getInstance("SHA-256")
                downloadClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext DownloadResult.Failed
                    val body = response.body ?: return@withContext DownloadResult.Failed
                    val total = body.contentLength().takeIf { it > 0 } ?: release.sizeBytes
                    var read = 0L
                    body.byteStream().use { input ->
                        tmp.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                ensureActive()
                                val n = input.read(buffer)
                                if (n < 0) break
                                output.write(buffer, 0, n)
                                digest.update(buffer, 0, n)
                                read += n
                                if (total > 0) onProgress((read.toFloat() / total).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                if (!hashMatches(release.sha256, actual)) {
                    tmp.delete()
                    return@withContext DownloadResult.HashMismatch
                }
                target.delete()
                if (!tmp.renameTo(target)) {
                    tmp.delete()
                    return@withContext DownloadResult.Failed
                }
                _downloaded.value = target
                DownloadResult.Done(target)
            } catch (e: IOException) {
                tmp.delete()
                DownloadResult.Failed
            }
        }
}
