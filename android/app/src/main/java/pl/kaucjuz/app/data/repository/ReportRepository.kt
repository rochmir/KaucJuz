package pl.kaucjuz.app.data.repository

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okio.BufferedSink
import okio.source
import pl.kaucjuz.app.BuildConfig
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.remote.KaucApi
import pl.kaucjuz.app.data.remote.dto.ReportDto
import pl.kaucjuz.app.data.remote.dto.ReportRequest
import pl.kaucjuz.app.data.remote.safeApiCall
import java.io.IOException
import java.io.InputStream
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

enum class ReportType(val api: String) {
    BUG("blad"), IDEA("pomysl"), OTHER("inne");

    companion object {
        fun fromApi(value: String?): ReportType = entries.firstOrNull { it.api == value } ?: OTHER
    }
}

enum class ReportStatus(val api: String) {
    SENT("nowe"), ACCEPTED("przyjete"), REJECTED("odrzucone"), DONE("zrobione");

    companion object {
        /** Nieznany status traktujemy jak „Wysłane”. */
        fun fromApi(value: String?): ReportStatus = entries.firstOrNull { it.api == value } ?: SENT
    }
}

data class Report(
    val id: String,
    val type: ReportType,
    val text: String,
    val status: ReportStatus,
    val reply: String?,
    val createdAt: Long,
)

fun ReportDto.toDomain() = Report(
    id = id,
    type = ReportType.fromApi(typ),
    text = tresc,
    status = ReportStatus.fromApi(status),
    reply = odpowiedz?.takeIf { it.isNotBlank() },
    createdAt = utworzono,
)

enum class AttachmentValidationError(val defaultMessage: String) {
    HEIC_UNSUPPORTED("Format HEIC nie jest obsługiwany (dozwolone: JPEG, PNG, WebP, MP4)"),
    UNSUPPORTED_TYPE("Nieobsługiwany typ pliku (dozwolone: JPEG, PNG, WebP, MP4)"),
    EMPTY_FILE("Plik jest pusty"),
    TOO_LARGE("Plik przekracza limit 10 MB"),
    UNREADABLE("Nie udało się odczytać pliku"),
}

sealed interface AttachmentValidationResult {
    data class Valid(val mimeType: String, val sizeBytes: Long) : AttachmentValidationResult
    data class Invalid(
        val error: AttachmentValidationError,
        val detectedMime: String? = null,
    ) : AttachmentValidationResult
}

data class InspectedAttachment(
    val uriString: String,
    val name: String,
    val sizeBytes: Long,
    val mimeType: String,
    val thumbnail: ImageBitmap? = null,
)

data class RejectedAttachment(
    val uriString: String,
    val name: String,
    val error: AttachmentValidationError,
)

data class AttachmentInspectionBatch(
    val accepted: List<InspectedAttachment>,
    val rejected: List<RejectedAttachment>,
    val skippedLimitCount: Int = 0,
)

sealed interface PreparedAttachmentUpload {
    data class Ready(val mimeType: String, val body: RequestBody) : PreparedAttachmentUpload
    data class Invalid(val error: AttachmentValidationError) : PreparedAttachmentUpload
}

internal sealed interface AttachmentInspectResult {
    data class Accepted(val attachment: InspectedAttachment) : AttachmentInspectResult
    data class Rejected(val name: String, val error: AttachmentValidationError) : AttachmentInspectResult
}

internal interface AttachmentSource {
    suspend fun inspect(uriString: String): AttachmentInspectResult
    suspend fun prepareUpload(uriString: String, fallbackMimeType: String): PreparedAttachmentUpload
}

private val HEIC_DECLARED_MIMES = setOf(
    "image/heic",
    "image/heif",
    "image/heic-sequence",
    "image/heif-sequence",
)

private val HEIC_FTYP_BRANDS = setOf(
    "heic", "heix", "hevc", "hevx", "mif1", "msf1", "heim", "heis", "hevm", "hevs",
)

private val MP4_FTYP_BRANDS = setOf(
    "isom", "iso2", "iso3", "iso4", "iso5", "iso6",
    "mp41", "mp42", "m4v ", "avc1", "hvc1", "hev1",
    "3gp4", "3gp5", "3gp6", "3g2a", "dash", "f4v ",
)

fun normalizeAttachmentMime(mime: String?): String? {
    val clean = mime?.trim()?.lowercase(Locale.ROOT)?.substringBefore(';')?.trim()?.takeIf { it.isNotEmpty() }
        ?: return null
    return if (clean == "image/jpg") "image/jpeg" else clean
}

fun detectAttachmentMimeFromHeader(header: ByteArray, declaredMime: String? = null): String? {
    if (header.size >= 3 &&
        header[0] == 0xFF.toByte() &&
        header[1] == 0xD8.toByte() &&
        header[2] == 0xFF.toByte()
    ) {
        return "image/jpeg"
    }
    if (header.size >= 8 &&
        header[0] == 0x89.toByte() &&
        header[1] == 0x50.toByte() &&
        header[2] == 0x4E.toByte() &&
        header[3] == 0x47.toByte() &&
        header[4] == 0x0D.toByte() &&
        header[5] == 0x0A.toByte() &&
        header[6] == 0x1A.toByte() &&
        header[7] == 0x0A.toByte()
    ) {
        return "image/png"
    }
    if (header.size >= 12 &&
        asciiAt(header, 0, 4) == "RIFF" &&
        asciiAt(header, 8, 4) == "WEBP"
    ) {
        return "image/webp"
    }
    if (header.size >= 12 && asciiAt(header, 4, 4) == "ftyp") {
        val brand = asciiAt(header, 8, 4).lowercase(Locale.ROOT)
        return when {
            brand in HEIC_FTYP_BRANDS -> "image/heic"
            brand == "avif" || brand == "avis" -> "image/avif"
            brand == "qt  " -> "video/quicktime"
            brand in MP4_FTYP_BRANDS -> "video/mp4"
            normalizeAttachmentMime(declaredMime) == "video/mp4" -> "video/mp4"
            else -> null
        }
    }
    return null
}

fun validateAttachmentCandidate(
    declaredMime: String?,
    fileName: String?,
    sizeBytes: Long,
    header: ByteArray,
): AttachmentValidationResult {
    if (sizeBytes < 0L) {
        return AttachmentValidationResult.Invalid(AttachmentValidationError.UNREADABLE)
    }
    if (sizeBytes == 0L) {
        return AttachmentValidationResult.Invalid(AttachmentValidationError.EMPTY_FILE)
    }
    val normDeclared = normalizeAttachmentMime(declaredMime)
    val sigMime = detectAttachmentMimeFromHeader(header, normDeclared)
    val lowerName = fileName?.trim()?.lowercase(Locale.ROOT).orEmpty()
    val hasHeicExt = lowerName.endsWith(".heic") || lowerName.endsWith(".heif")

    if (normDeclared in HEIC_DECLARED_MIMES || sigMime == "image/heic" || hasHeicExt) {
        return AttachmentValidationResult.Invalid(
            error = AttachmentValidationError.HEIC_UNSUPPORTED,
            detectedMime = "image/heic",
        )
    }
    if (normDeclared != null &&
        normDeclared != "application/octet-stream" &&
        normDeclared !in ReportRepository.SUPPORTED_ATTACHMENT_MIMES
    ) {
        return AttachmentValidationResult.Invalid(
            error = AttachmentValidationError.UNSUPPORTED_TYPE,
            detectedMime = normDeclared,
        )
    }
    if (sigMime !in ReportRepository.SUPPORTED_ATTACHMENT_MIMES) {
        return AttachmentValidationResult.Invalid(
            error = AttachmentValidationError.UNSUPPORTED_TYPE,
            detectedMime = sigMime ?: normDeclared,
        )
    }
    if (sizeBytes > ReportRepository.MAX_ATTACHMENT_BYTES) {
        return AttachmentValidationResult.Invalid(
            error = AttachmentValidationError.TOO_LARGE,
            detectedMime = sigMime,
        )
    }
    return AttachmentValidationResult.Valid(mimeType = sigMime!!, sizeBytes = sizeBytes)
}

fun formatAttachmentSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    if (bytes < 1024L) return "$bytes B"
    if (bytes < 1024L * 1024L) return "${maxOf(1L, (bytes + 512L) / 1024L)} KB"
    return String.format(Locale("pl", "PL"), "%.1f MB", bytes / (1024.0 * 1024.0))
}

private fun asciiAt(bytes: ByteArray, offset: Int, length: Int): String =
    String(bytes, offset, length, Charsets.US_ASCII)

private class AndroidAttachmentSource(
    private val context: Context,
) : AttachmentSource {

    private val resolver: ContentResolver get() = context.contentResolver

    override suspend fun inspect(uriString: String): AttachmentInspectResult = withContext(Dispatchers.IO) {
        val uri = Uri.parse(uriString)
        val (name, sizeBytes) = readNameAndSize(uri)
        val declaredMime = runCatching { resolver.getType(uri) }.getOrNull()
        val header = readHeader(uri)
            ?: return@withContext AttachmentInspectResult.Rejected(name, AttachmentValidationError.UNREADABLE)

        when (val validation = validateAttachmentCandidate(declaredMime, name, sizeBytes, header)) {
            is AttachmentValidationResult.Invalid -> {
                AttachmentInspectResult.Rejected(name, validation.error)
            }
            is AttachmentValidationResult.Valid -> {
                val thumb = loadThumbnail(uri, validation.mimeType)
                AttachmentInspectResult.Accepted(
                    InspectedAttachment(
                        uriString = uriString,
                        name = name,
                        sizeBytes = validation.sizeBytes,
                        mimeType = validation.mimeType,
                        thumbnail = thumb,
                    ),
                )
            }
        }
    }

    override suspend fun prepareUpload(uriString: String, fallbackMimeType: String): PreparedAttachmentUpload =
        withContext(Dispatchers.IO) {
            val uri = Uri.parse(uriString)
            val (name, sizeBytes) = readNameAndSize(uri)
            val declaredMime = runCatching { resolver.getType(uri) }.getOrNull() ?: fallbackMimeType
            val header = readHeader(uri)
                ?: return@withContext PreparedAttachmentUpload.Invalid(AttachmentValidationError.UNREADABLE)

            when (val validation = validateAttachmentCandidate(declaredMime, name, sizeBytes, header)) {
                is AttachmentValidationResult.Invalid -> PreparedAttachmentUpload.Invalid(validation.error)
                is AttachmentValidationResult.Valid -> {
                    val fdLength = runCatching {
                        resolver.openAssetFileDescriptor(uri, "r")?.use { it.length.takeIf { len -> len > 0L } }
                    }.getOrNull() ?: -1L
                    val mediaType = validation.mimeType.toMediaType()
                    val body = object : RequestBody() {
                        override fun contentType() = mediaType
                        override fun contentLength(): Long = fdLength
                        override fun writeTo(sink: BufferedSink) {
                            val stream = resolver.openInputStream(uri)
                                ?: throw IOException("Nie można otworzyć załącznika")
                            stream.use { input ->
                                input.source().use { source ->
                                    sink.writeAll(source)
                                }
                            }
                        }
                    }
                    PreparedAttachmentUpload.Ready(mimeType = validation.mimeType, body = body)
                }
            }
        }

    private fun readNameAndSize(uri: Uri): Pair<String, Long> {
        var name: String? = null
        var reportedSize: Long? = null
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0 && !c.isNull(nameIdx)) name = c.getString(nameIdx)
                    val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !c.isNull(sizeIdx)) reportedSize = c.getLong(sizeIdx)
                }
            }
        }
        val cleanName = name?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "zalacznik"

        val validReported = reportedSize?.takeIf { it > 0L }
        val fdSize = validReported ?: runCatching {
            resolver.openAssetFileDescriptor(uri, "r")?.use { it.length.takeIf { len -> len > 0L } }
        }.getOrNull()
        val measuredSize = fdSize ?: countBytesStreaming(uri)
        return cleanName to measuredSize
    }

    private fun countBytesStreaming(uri: Uri): Long {
        val stream = runCatching { resolver.openInputStream(uri) }.getOrNull() ?: return -1L
        return try {
            stream.use { input ->
                val buf = ByteArray(8192)
                var total = 0L
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > ReportRepository.MAX_ATTACHMENT_BYTES) {
                        return ReportRepository.MAX_ATTACHMENT_BYTES + 1L
                    }
                }
                total
            }
        } catch (_: Exception) {
            -1L
        }
    }

    private fun readHeader(uri: Uri): ByteArray? {
        val stream: InputStream = runCatching { resolver.openInputStream(uri) }.getOrNull() ?: return null
        return try {
            stream.use { input ->
                val buf = ByteArray(16)
                var offset = 0
                while (offset < buf.size) {
                    val read = input.read(buf, offset, buf.size - offset)
                    if (read <= 0) break
                    offset += read
                }
                buf.copyOf(offset)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun loadThumbnail(uri: Uri, mimeType: String): ImageBitmap? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { resolver.loadThumbnail(uri, Size(160, 160), null) }.getOrNull()?.let {
                return@runCatching it.asImageBitmap()
            }
        }
        if (mimeType.startsWith("image/")) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= 160 && bounds.outHeight / (sample * 2) >= 160) {
                sample *= 2
            }
            val bitmap = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            }
            bitmap?.asImageBitmap()
        } else {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 160, 160)
                } else {
                    retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let { raw ->
                        val maxDim = maxOf(raw.width, raw.height)
                        if (maxDim <= 160) {
                            raw
                        } else {
                            val scale = 160f / maxDim.toFloat()
                            val w = (raw.width * scale).toInt().coerceAtLeast(1)
                            val h = (raw.height * scale).toInt().coerceAtLeast(1)
                            val scaled = Bitmap.createScaledBitmap(raw, w, h, true)
                            if (scaled !== raw) raw.recycle()
                            scaled
                        }
                    }
                }
                frame?.asImageBitmap()
            } finally {
                runCatching { retriever.release() }
            }
        }
    }.getOrNull()
}

@Singleton
class ReportRepository internal constructor(
    private val api: KaucApi,
    private val json: Json,
    private val attachmentSource: AttachmentSource,
) {
    @Inject
    constructor(
        api: KaucApi,
        json: Json,
        @ApplicationContext context: Context,
    ) : this(api, json, AndroidAttachmentSource(context))

    companion object {
        const val MAX_TEXT = 2000
        const val MAX_LISTED = 10
        const val MAX_ATTACHMENTS = 5
        const val MAX_ATTACHMENT_BYTES = 10L * 1024L * 1024L
        val SUPPORTED_ATTACHMENT_MIMES = setOf("image/jpeg", "image/png", "image/webp", "video/mp4")
    }

    suspend fun send(type: ReportType, text: String): ApiResult<Report> {
        val result = safeApiCall(json) {
            api.sendReport(ReportRequest(typ = type.api, tresc = text.trim(), wersjaApp = BuildConfig.VERSION_NAME))
        }
        return when (result) {
            is ApiResult.Success -> result.data.zgloszenie?.let { ApiResult.Success(it.toDomain()) }
                ?: ApiResult.Error(message = "Brak danych zgłoszenia w odpowiedzi serwera")
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }

    /** Sprawdza wybrane pliki po jednym na wątku IO i wczytuje miniatury (bez trzymania pełnych plików w pamięci). */
    suspend fun inspectAttachments(
        uriStrings: List<String>,
        existingCount: Int,
    ): AttachmentInspectionBatch = withContext(Dispatchers.IO) {
        val remaining = (MAX_ATTACHMENTS - existingCount).coerceAtLeast(0)
        val accepted = mutableListOf<InspectedAttachment>()
        val rejected = mutableListOf<RejectedAttachment>()
        var skippedLimit = 0

        for (uriString in uriStrings) {
            if (accepted.size >= remaining) {
                skippedLimit++
                continue
            }
            when (val inspected = attachmentSource.inspect(uriString)) {
                is AttachmentInspectResult.Accepted -> accepted += inspected.attachment
                is AttachmentInspectResult.Rejected -> rejected += RejectedAttachment(
                    uriString = uriString,
                    name = inspected.name,
                    error = inspected.error,
                )
            }
        }
        AttachmentInspectionBatch(
            accepted = accepted,
            rejected = rejected,
            skippedLimitCount = skippedLimit,
        )
    }

    /** Weryfikuje typ i rozmiar załącznika przed wysyłką. */
    suspend fun validateAttachmentBeforeSend(
        uriString: String,
        fallbackMimeType: String,
    ): AttachmentValidationError? = withContext(Dispatchers.IO) {
        when (val check = attachmentSource.prepareUpload(uriString, fallbackMimeType)) {
            is PreparedAttachmentUpload.Ready -> null
            is PreparedAttachmentUpload.Invalid -> check.error
        }
    }

    /** Wysyła jeden załącznik strumieniowo na wątku IO jako surowe bajty z właściwym Content-Type. */
    suspend fun uploadAttachment(
        reportId: String,
        uriString: String,
        fallbackMimeType: String,
    ): ApiResult<Unit> = withContext(Dispatchers.IO) {
        val prepared = when (val check = attachmentSource.prepareUpload(uriString, fallbackMimeType)) {
            is PreparedAttachmentUpload.Ready -> check
            is PreparedAttachmentUpload.Invalid -> {
                return@withContext ApiResult.Error(
                    code = "NIEPOPRAWNE_DANE",
                    message = check.error.defaultMessage,
                )
            }
        }
        when (val result = safeApiCall(json) { api.uploadReportAttachment(reportId, prepared.body) }) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> {
                val message = if ((result.httpCode == 413 || result.code == "ZA_DUZY_PLIK") && result.code == null) {
                    AttachmentValidationError.TOO_LARGE.defaultMessage
                } else {
                    result.message
                }
                ApiResult.Error(code = result.code, message = message, httpCode = result.httpCode)
            }
            is ApiResult.NetworkError -> result
        }
    }

    /** Moje ostatnie zgłoszenia (najnowsze pierwsze, krótka lista). */
    suspend fun mine(): ApiResult<List<Report>> {
        return when (val result = safeApiCall(json) { api.reports() }) {
            is ApiResult.Success -> ApiResult.Success(
                result.data.zgloszenia.map { it.toDomain() }
                    .sortedByDescending { it.createdAt }
                    .take(MAX_LISTED),
            )
            is ApiResult.Error -> result
            is ApiResult.NetworkError -> result
        }
    }
}
