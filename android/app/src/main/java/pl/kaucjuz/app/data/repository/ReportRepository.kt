package pl.kaucjuz.app.data.repository

import kotlinx.serialization.json.Json
import pl.kaucjuz.app.BuildConfig
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.remote.KaucApi
import pl.kaucjuz.app.data.remote.dto.ReportDto
import pl.kaucjuz.app.data.remote.dto.ReportRequest
import pl.kaucjuz.app.data.remote.safeApiCall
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

@Singleton
class ReportRepository @Inject constructor(
    private val api: KaucApi,
    private val json: Json,
) {
    companion object {
        const val MAX_TEXT = 2000
        const val MAX_LISTED = 10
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
