package pl.kaucjuz.app.data.remote

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import pl.kaucjuz.app.data.remote.dto.ErrorDto
import retrofit2.HttpException
import java.io.IOException

sealed interface ApiResult<out T> {
    data class Success<out T>(val data: T) : ApiResult<T>
    data class Error(
        val code: String? = null,
        val message: String = "Wystąpił błąd serwera",
        val httpCode: Int? = null
    ) : ApiResult<Nothing>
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
        val message = errorDto?.blad ?: when (httpCode) {
            400 -> "Niepoprawne dane żądania"
            401 -> "Brak autoryzacji"
            403 -> "Konto zostało zablokowane"
            404 -> "Nie znaleziono zasobu"
            409 -> "Podany adres e-mail jest już zajęty"
            410 -> "Link jest nieaktywny lub wygasł"
            429 -> "Za dużo prób. Spróbuj ponownie później"
            500 -> "Błąd serwera"
            else -> "Błąd serwera ($httpCode)"
        }
        ApiResult.Error(code = code, message = message, httpCode = httpCode)
    } catch (e: IOException) {
        ApiResult.NetworkError(e)
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        ApiResult.Error(code = null, message = e.message ?: "Nieoczekiwany błąd", httpCode = null)
    }
}
