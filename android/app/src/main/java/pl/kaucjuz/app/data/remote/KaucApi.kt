package pl.kaucjuz.app.data.remote

import pl.kaucjuz.app.data.remote.dto.AuthResponseDto
import pl.kaucjuz.app.data.remote.dto.BasicResponseDto
import pl.kaucjuz.app.data.remote.dto.CreateShareRequest
import pl.kaucjuz.app.data.remote.dto.CreateShareResponseDto
import pl.kaucjuz.app.data.remote.dto.DeleteAccountRequest
import pl.kaucjuz.app.data.remote.dto.LoginRequest
import pl.kaucjuz.app.data.remote.dto.MeResponseDto
import pl.kaucjuz.app.data.remote.dto.NetworksResponseDto
import pl.kaucjuz.app.data.remote.dto.RegisterRequest
import pl.kaucjuz.app.data.remote.dto.SharesResponseDto
import pl.kaucjuz.app.data.remote.dto.SyncVouchersRequest
import pl.kaucjuz.app.data.remote.dto.SyncVouchersResponseDto
import pl.kaucjuz.app.data.remote.dto.VouchersResponseDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface KaucApi {

    @POST("auth/rejestracja")
    suspend fun register(@Body request: RegisterRequest): AuthResponseDto

    @POST("auth/logowanie")
    suspend fun login(@Body request: LoginRequest): AuthResponseDto

    @POST("auth/wylogowanie")
    suspend fun logout(): BasicResponseDto

    @GET("ja")
    suspend fun me(): MeResponseDto

    @HTTP(method = "DELETE", path = "ja", hasBody = true)
    suspend fun deleteAccount(@Body request: DeleteAccountRequest): BasicResponseDto

    @GET("sieci")
    suspend fun networks(): NetworksResponseDto

    @GET("bony")
    suspend fun vouchers(@Query("od") od: Long = 0): VouchersResponseDto

    @POST("bony/sync")
    suspend fun syncVouchers(@Body request: SyncVouchersRequest): SyncVouchersResponseDto

    @POST("udostepnienia")
    suspend fun createShare(@Body request: CreateShareRequest): CreateShareResponseDto

    @GET("udostepnienia")
    suspend fun shares(): SharesResponseDto

    @DELETE("udostepnienia/{id}")
    suspend fun revokeShare(@Path("id") id: String): BasicResponseDto
}
