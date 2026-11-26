package pl.kaucjuz.app.data.remote

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import pl.kaucjuz.app.data.remote.dto.ErrorDto
import retrofit2.HttpException
import java.io.IOException

/** Typowane kody błędów serwera, żeby UI mogło pokazać własny polski komunikat. */
enum class ApiErrorType(val defaultMessage: String) {
    TOO_YOUNG("Aby założyć konto, musisz mieć co najmniej 13 lat"),
    ALREADY_IN_GROUP("Należysz już do grupy rodzinnej"),
    GROUP_FULL("Ta grupa jest już pełna"),
    LINK_INACTIVE("Link lub kod jest nieaktywny albo wygasł"),
    ALREADY_ADDED("Ten bon masz już w swoim portfelu"),
    NO_PERMISSION("Tylko administrator grupy może to zrobić"),
    INVALID_DATA("Niepoprawne dane"),
    UNAUTHORIZED("Brak autoryzacji"),
    ACCOUNT_BLOCKED("Konto zostało zablokowane"),
    NOT_FOUND("Nie znaleziono zasobu"),
    EMAIL_TAKEN("Podany adres e-mail jest już zajęty"),
    BAD_CREDENTIALS("Nieprawidłowy e-mail lub hasło"),
    TOO_MANY_ATTEMPTS("Za dużo prób. Spróbuj ponownie później"),
    PROFILE_LOCKED("Imienia, daty urodzenia i płci nie można zmienić"),
    SERVER("Błąd serwera"),
    UNKNOWN("Wystąpił błąd serwera");

    companion object {
        fun fromCode(code: String?, httpCode: Int? = null): ApiErrorType = when (code) {
            "ZA_MLODY" -> TOO_YOUNG
            "JUZ_W_GRUPIE" -> ALREADY_IN_GROUP
            "GRUPA_PELNA" -> GROUP_FULL
            "LINK_NIEAKTYWNY" -> LINK_INACTIVE
            "JUZ_DODANY" -> ALREADY_ADDED
            "BRAK_UPRAWNIEN" -> NO_PERMISSION
            "NIEPOPRAWNE_DANE" -> INVALID_DATA
            "BRAK_AUTORYZACJI" -> UNAUTHORIZED
            "KONTO_ZABLOKOWANE" -> ACCOUNT_BLOCKED
            "NIE_ZNALEZIONO" -> NOT_FOUND
            "EMAIL_ZAJETY" -> EMAIL_TAKEN
            "ZLE_DANE_LOGOWANIA" -> BAD_CREDENTIALS
            "ZA_DUZO_PROB" -> TOO_MANY_ATTEMPTS
            "PROFIL_ZABLOKOWANY" -> PROFILE_LOCKED
            "BLAD_SERWERA" -> SERVER
            else -> when (httpCode) {
                null -> UNKNOWN
                400 -> INVALID_DATA
                401 -> UNAUTHORIZED
                403 -> ACCOUNT_BLOCKED
                404 -> NOT_FOUND
                409 -> PROFILE_LOCKED
                410 -> LINK_INACTIVE
                429 -> TOO_MANY_ATTEMPTS
                in 500..599 -> SERVER
                else -> UNKNOWN
            }
        }
    }
}

sealed interface ApiResult<out T> {
    data class Success<out T>(val data: T) : ApiResult<T>
    data class Error(
        val code: String? = null,
        val message: String = "Wystąpił błąd serwera",
        val httpCode: Int? = null
    ) : ApiResult<Nothing> {
        val type: ApiErrorType get() = ApiErrorType.fromCode(code, httpCode)
    }
    data class NetworkError(val cause: Throwable? = null) : ApiResult<Nothing>

    val isSuccess: Boolean
        get() = this is Success

    val isError: Boolean
        get() = this is Error

    val isNetworkError: Boolean
        get() = this is NetworkError

    fun getOrNull(): T? = (this as? Success)?.data
}

suspend fun <T> safeApiCall(
    json: Json = Json { ignoreUnknownKeys = true },
    apiCall: suspend () -> T
): ApiResult<T> {
    return try {
        ApiResult.Success(apiCall())
    } catch (e: HttpException) {
        val httpCode = e.code()
        val errorBody = try {
            e.response()?.errorBody()?.string()
        } catch (_: Exception) {
            null
        }
        val errorDto = errorBody?.let {
            try {
                json.decodeFromString<ErrorDto>(it)
            } catch (_: Exception) {
                null
            }
        }
        val code = errorDto?.kod
        val type = ApiErrorType.fromCode(code, httpCode)
        val message = errorDto?.blad ?: if (type == ApiErrorType.UNKNOWN) {
            "Błąd serwera ($httpCode)"
        } else {
            type.defaultMessage
        }
        ApiResult.Error(code = code, message = message, httpCode = httpCode)
    } catch (e: IOException) {
        ApiResult.NetworkError(e)
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        ApiResult.Error(code = null, message = e.message ?: "Nieoczekiwany błąd", httpCode = null)
    }
}
