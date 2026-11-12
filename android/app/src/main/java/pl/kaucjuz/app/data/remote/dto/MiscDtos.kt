package pl.kaucjuz.app.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class LatestVersionDto(
    val kod: Int,
    val nazwa: String = "",
    val rozmiar: Long = 0L,
    val sha256: String = "",
    val notatki: String = "",
    val krytyczna: Boolean = false,
    val data: Long = 0L
)

@Serializable
data class VersionResponseDto(
    val ok: Boolean = true,
    val najnowsza: LatestVersionDto? = null
)

@Serializable
data class ReportRequest(
    val typ: String,
    val tresc: String,
    val wersjaApp: String
)

@Serializable
data class ReportDto(
    val id: String,
    val typ: String = "inne",
    val tresc: String = "",
    val status: String = "nowe",
    val odpowiedz: String? = null,
    val utworzono: Long = 0L,
    val zmieniono: Long = 0L
)

@Serializable
data class ReportResponseDto(
    val ok: Boolean = true,
    val zgloszenie: ReportDto? = null
)

@Serializable
data class ReportsResponseDto(
    val ok: Boolean = true,
    val zgloszenia: List<ReportDto> = emptyList()
)
