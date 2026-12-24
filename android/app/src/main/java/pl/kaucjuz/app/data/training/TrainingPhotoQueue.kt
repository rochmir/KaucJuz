package pl.kaucjuz.app.data.training

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import pl.kaucjuz.app.data.recognition.FieldBox
import pl.kaucjuz.app.data.recognition.PackageCounts
import pl.kaucjuz.app.data.recognition.VoucherLayout
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Metadane zatwierdzone przez użytkownika w formularzu bonu (nigdy kod bonu ani id konta)
 * i ramki tych pól na zdjęciu; admin już tylko je poprawia.
 * Wysyłane razem ze zdjęciem w nagłówku X-Dane (base64url JSON, do 4 kB).
 */
data class TrainingMetadata(
    val network: String,
    val amountGr: Int,
    val expiry: String,
    val issueDate: String? = null,
    val packages: PackageCounts = PackageCounts(),
    val address: String? = null,
    val storeOnly: Boolean = false,
    val boxes: List<FieldBox> = emptyList(),
) {
    fun toJson(): String = buildJsonObject {
        put("siec", network)
        put("kwotaGr", amountGr)
        put("termin", expiry)
        if (!issueDate.isNullOrBlank()) put("dataWydania", issueDate)
        packages.cans?.let { put("puszki", it) }
        packages.bottles?.let { put("butelki", it) }
        packages.other?.let { put("opakowaniaInne", it) }
        if (!address.isNullOrBlank()) put("adres", address)
        put("tylkoPlacowka", storeOnly)
        if (boxes.isNotEmpty()) {
            putJsonArray("pola") {
                boxes.forEach {
                    addJsonObject {
                        put("pole", it.field)
                        put("x", it.x)
                        put("y", it.y)
                        put("w", it.w)
                        put("h", it.h)
                    }
                }
            }
        }
    }.toString()

    companion object {
        const val MAX_HEADER_BYTES = 4000

        /** JSON -> base64url bez dopełnienia; null, gdy wynik przekracza limit nagłówka. */
        fun encodeHeader(json: String): String? {
            val encoded = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString(json.toByteArray(Charsets.UTF_8))
            return encoded.takeIf { it.length <= MAX_HEADER_BYTES }
        }
    }
}

/** Kolejka zdjęć do nauki: zapis w filesDir/training oraz wysyłka w tle (dane komórkowe lub tylko Wi-Fi). */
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

    /** Zdjęcie zapisane, ale jeszcze nieoddane do wysyłki. */
    class StagedPhoto internal constructor(internal val name: String, internal val layout: VoucherLayout?)

    /**
     * Zapisuje całe zdjęcie obrócone o [rotationDegrees] (jeśli zgoda włączona) jako oczekujące (nazwa.pend).
     * Dopiero [commit] po zapisaniu bonu dołącza metadane i oddaje je do wysyłki.
     * [layout] musi dotyczyć tego samego obrotu.
     */
    suspend fun stage(bitmap: Bitmap, rotationDegrees: Int, layout: VoucherLayout?): StagedPhoto? = withContext(Dispatchers.IO) {
        if (!preferences.isEnabled()) return@withContext null
        val (w, h) = scaledSize(bitmap.width, bitmap.height)
        val small = Bitmap.createScaledBitmap(bitmap, w, h, true)
        val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
        val upright = Bitmap.createBitmap(small, 0, 0, w, h, matrix, true)
        val dir = directory()
        trimQueue(dir)
        val name = "${System.currentTimeMillis()}_${UUID.randomUUID()}"
        val tmp = File(dir, "$name.tmp")
        tmp.outputStream().use { upright.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
        if (tmp.renameTo(File(dir, "$name.pend"))) {
            StagedPhoto(name, layout)
        } else {
            tmp.delete()
            null
        }
    }

    /**
     * Po zapisaniu bonu: zapisuje metadane z ramkami obok zdjęcia (nazwa.json) i przenosi zdjęcie do kolejki wysyłki.
     * Gdy zgoda została cofnięta w międzyczasie, usuwa zdjęcie.
     */
    suspend fun commit(photo: StagedPhoto, metadata: TrainingMetadata) = withContext(Dispatchers.IO) {
        val name = photo.name
        val dir = directory()
        val pend = File(dir, "$name.pend")
        if (!pend.exists()) return@withContext
        if (!preferences.isEnabled()) {
            pend.delete()
            return@withContext
        }
        try {
            val boxes = photo.layout?.boxes(metadata)
            val tmp = File(dir, "$name.tmp")
            tmp.writeText(metadata.copy(boxes = boxes.orEmpty()).toJson(), Charsets.UTF_8)
            if (!tmp.renameTo(File(dir, "$name.json"))) tmp.delete()
            if (pend.renameTo(File(dir, "$name.jpg"))) {
                schedule()
            } else {
                pend.delete()
                File(dir, "$name.json").delete()
            }
        } catch (_: Exception) {
            pend.delete()
            File(dir, "$name.json").delete()
        }
    }

    /** Odrzuca oczekujące zdjęcie (formularz porzucony bez zapisu bonu). */
    fun discard(photo: StagedPhoto) {
        File(directory(), "${photo.name}.pend").delete()
    }

    /** Zmiana sieci dotyczy też zdjęć, które już czekają na wysłanie. */
    suspend fun setWifiOnly(wifiOnly: Boolean) {
        preferences.setWifiOnly(wifiOnly)
        schedule(ExistingWorkPolicy.REPLACE)
    }

    /** Ponawia wysyłkę zaległych plików (np. po starcie aplikacji). */
    suspend fun schedule(policy: ExistingWorkPolicy = ExistingWorkPolicy.APPEND_OR_REPLACE) {
        val network = if (preferences.wifiOnly.first()) NetworkType.UNMETERED else NetworkType.CONNECTED
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(network)
            .build()
        val request = OneTimeWorkRequestBuilder<TrainingPhotoWorker>()
            .setConstraints(constraints)
            .build()
        workManager.enqueueUniqueWork(WORK_NAME, policy, request)
    }

    /** Usuwa wszystkie niewysłane pliki (zdjęcia, metadane, oczekujące), np. po cofnięciu zgody. */
    suspend fun clear() = withContext(Dispatchers.IO) {
        directory().listFiles()?.forEach { it.delete() }
    }

    private fun trimQueue(dir: File) {
        val now = System.currentTimeMillis()
        val tmpCutoff = now - 60_000L
        val pendCutoff = now - 60L * 60_000L
        dir.listFiles { f -> f.isFile && f.name.endsWith(".tmp") && f.lastModified() < tmpCutoff }
            ?.forEach { it.delete() }
        // porzucone oczekujące zdjęcia (np. po zabiciu procesu w trakcie wypełniania formularza)
        dir.listFiles { f -> f.isFile && f.name.endsWith(".pend") && f.lastModified() < pendCutoff }
            ?.forEach { it.delete() }
        // osierocone pliki metadanych (bez zdjęcia)
        dir.listFiles { f -> f.isFile && f.name.endsWith(".json") && f.lastModified() < tmpCutoff }
            ?.filter { !File(dir, it.name.removeSuffix(".json") + ".jpg").exists() }
            ?.forEach { it.delete() }
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".jpg") }?.sortedBy { it.name } ?: return
        if (files.size >= MAX_QUEUED_FILES) {
            files.take(files.size - MAX_QUEUED_FILES + 1).forEach {
                it.delete()
                File(dir, it.name.removeSuffix(".jpg") + ".json").delete()
            }
        }
    }
}
