package pl.kaucjuz.app.data.training

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt

/** Kolejka zdjęć do nauki: zapis w filesDir/training oraz wysyłka w tle tylko na Wi-Fi. */
@Singleton
class TrainingPhotoQueue @Inject constructor(
    @ApplicationContext private val context: Context,
    private val workManager: WorkManager,
    private val preferences: TrainingPhotoPreferences
) {
    companion object {
        const val WORK_NAME = "kaucjuz_training_upload"
        const val DIR_NAME = "training"
        const val MAX_SIDE = 1600
        const val JPEG_QUALITY = 85
        const val MAX_QUEUED_FILES = 100

        /** Rozmiar po skalowaniu tak, by dłuższy bok nie przekraczał [maxSide]; nigdy nie powiększa. */
        fun scaledSize(width: Int, height: Int, maxSide: Int = MAX_SIDE): Pair<Int, Int> {
            val longer = max(width, height)
            if (longer <= maxSide || longer <= 0) return width to height
            val f = maxSide.toDouble() / longer
            return max(1, (width * f).roundToInt()) to max(1, (height * f).roundToInt())
        }
    }

    fun directory(): File = File(context.filesDir, DIR_NAME).also { it.mkdirs() }

    /** Zapisuje klatkę (jeśli zgoda włączona) i planuje wysyłkę. Zwraca true, gdy plik trafił do kolejki. */
    suspend fun enqueue(bitmap: Bitmap): Boolean = withContext(Dispatchers.IO) {
        if (!preferences.isEnabled()) return@withContext false
        try {
            val (w, h) = scaledSize(bitmap.width, bitmap.height)
            val scaled = if (w != bitmap.width || h != bitmap.height) {
                Bitmap.createScaledBitmap(bitmap, w, h, true)
            } else {
                bitmap
            }
            val dir = directory()
            trimQueue(dir)
            val name = "${System.currentTimeMillis()}_${UUID.randomUUID()}"
            val tmp = File(dir, "$name.tmp")
            val file = File(dir, "$name.jpg")
            tmp.outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
            if (scaled !== bitmap) scaled.recycle()
            if (!tmp.renameTo(file)) {
                tmp.delete()
                return@withContext false
            }
            schedule()
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Wariant dla gotowego JPEG-a (np. z ImageProxy): dekoduje, skaluje i zapisuje. */
    suspend fun enqueue(jpegBytes: ByteArray): Boolean = withContext(Dispatchers.IO) {
        val bitmap = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size) ?: return@withContext false
        try {
            enqueue(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    /** Ponawia wysyłkę zaległych plików (np. po starcie aplikacji). */
    fun schedule() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.UNMETERED)
            .build()
        val request = OneTimeWorkRequestBuilder<TrainingPhotoWorker>()
            .setConstraints(constraints)
            .build()
        workManager.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    /** Usuwa wszystkie niewysłane pliki (np. po cofnięciu zgody). */
    suspend fun clear() = withContext(Dispatchers.IO) {
        directory().listFiles()?.forEach { it.delete() }
    }

    private fun trimQueue(dir: File) {
        val cutoff = System.currentTimeMillis() - 60_000L
        dir.listFiles { f -> f.isFile && f.name.endsWith(".tmp") && f.lastModified() < cutoff }
            ?.forEach { it.delete() }
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".jpg") }?.sortedBy { it.name } ?: return
        if (files.size >= MAX_QUEUED_FILES) {
            files.take(files.size - MAX_QUEUED_FILES + 1).forEach { it.delete() }
        }
    }
}
