package pl.kaucjuz.app.data.remote

import okhttp3.Interceptor
import okhttp3.Response
import pl.kaucjuz.app.data.session.SessionStore
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthInterceptor @Inject constructor(
    private val sessionStore: SessionStore
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val token = sessionStore.getToken()

        val request = if (!token.isNullOrBlank()) {
            originalRequest.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            originalRequest
        }

        val response = chain.proceed(request)

        if (response.code == 401 && !token.isNullOrBlank() && sessionStore.getToken() == token) {
            val isBrakAutoryzacji = try {
                val body = response.peekBody(4096).string()
                body.contains("\"BRAK_AUTORYZACJI\"")
            } catch (_: Exception) {
                false
            }
            if (isBrakAutoryzacji) {
                sessionStore.notifySessionExpired()
            }
        }

        return response
    }
}
