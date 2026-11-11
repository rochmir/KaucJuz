package pl.kaucjuz.app.data.training

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import pl.kaucjuz.app.BuildConfig
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Wysyła zdjęcia z filesDir/training na POST {API_URL}/api/zdjecia (poza /api/v1).
 * 2xx -> plik usuwany; błąd sieci/5xx/429 -> plik zostaje i zadanie jest ponawiane; pozostałe 4xx -> plik usuwany.
 */
@HiltWorker
class TrainingPhotoWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    okHttpClient: OkHttpClient,
    private val preferences: TrainingPhotoPreferences
) : CoroutineWorker(appContext, workerParams) {

    // własny klient bez interceptorów (bez nagłówka Authorization - endpoint jest anonimowy)
    private val client: OkHttpClient = okHttpClient.newBuilder()
        .apply { interceptors().clear() }
        .callTimeout(60, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val dir = File(applicationContext.filesDir, TrainingPhotoQueue.DIR_NAME)
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".jpg") }?.sortedBy { it.name }
            ?: return@withContext Result.success()

        if (!preferences.isEnabled()) {
            files.forEach { it.delete() }
            return@withContext Result.success()
        }

        val url = BuildConfig.API_URL.trimEnd('/') + "/api/zdjecia"
        val jpeg = "image/jpeg".toMediaType()
        var retry = false

        for (file in files) {
            if (isStopped) return@withContext Result.retry()
            val request = Request.Builder()
                .url(url)
                .header("X-Zgoda", "tak")
                .post(file.asRequestBody(jpeg))
                .build()
            try {
                client.newCall(request).execute().use { response ->
                    val code = response.code
                    when {
                        code in 200..299 -> file.delete()
                        code == 429 || code >= 500 -> retry = true
                        code in 400..499 -> file.delete()
                        else -> retry = true
                    }
                }
            } catch (_: IOException) {
                return@withContext Result.retry()
            }
        }
        if (retry) Result.retry() else Result.success()
    }
}
