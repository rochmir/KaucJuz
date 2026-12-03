package pl.kaucjuz.app.data.remote

import okhttp3.RequestBody
import pl.kaucjuz.app.data.remote.dto.AddFriendRequest
import pl.kaucjuz.app.data.remote.dto.AddFriendResponseDto
import pl.kaucjuz.app.data.remote.dto.FriendPreviewResponseDto
import pl.kaucjuz.app.data.remote.dto.FriendsResponseDto
import pl.kaucjuz.app.data.remote.dto.ReceivedSharesResponseDto
import pl.kaucjuz.app.data.remote.dto.AddSharedVoucherRequest
import pl.kaucjuz.app.data.remote.dto.AddSharedVoucherResponseDto
import pl.kaucjuz.app.data.remote.dto.AuthResponseDto
import pl.kaucjuz.app.data.remote.dto.GroupNameRequest
import pl.kaucjuz.app.data.remote.dto.GroupPreviewResponseDto
import pl.kaucjuz.app.data.remote.dto.GroupResponseDto
import pl.kaucjuz.app.data.remote.dto.InviteResponseDto
import pl.kaucjuz.app.data.remote.dto.JoinGroupRequest
import pl.kaucjuz.app.data.remote.dto.ProfileDto
import pl.kaucjuz.app.data.remote.dto.PublicShareResponseDto
import pl.kaucjuz.app.data.remote.dto.TransferAdminRequest
import pl.kaucjuz.app.data.remote.dto.BasicResponseDto
import pl.kaucjuz.app.data.remote.dto.CreateShareRequest
import pl.kaucjuz.app.data.remote.dto.CreateShareResponseDto
import pl.kaucjuz.app.data.remote.dto.DeleteAccountRequest
import pl.kaucjuz.app.data.remote.dto.DirectInvitesResponseDto
import pl.kaucjuz.app.data.remote.dto.SendInviteRequest
import pl.kaucjuz.app.data.remote.dto.LoginRequest
import pl.kaucjuz.app.data.remote.dto.MeResponseDto
import pl.kaucjuz.app.data.remote.dto.NetworksResponseDto
import pl.kaucjuz.app.data.remote.dto.ReportRequest
import pl.kaucjuz.app.data.remote.dto.ReportResponseDto
import pl.kaucjuz.app.data.remote.dto.ReportsResponseDto
import pl.kaucjuz.app.data.remote.dto.VersionResponseDto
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
import retrofit2.http.PUT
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

    @PUT("ja/profil")
    suspend fun updateProfile(@Body request: ProfileDto): MeResponseDto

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

    @DELETE("udostepnienia/{id}/bony/{bonId}")
    suspend fun removeShareVoucher(@Path("id") id: String, @Path("bonId") voucherId: String): BasicResponseDto

    @POST("udostepnienia/dodaj")
    suspend fun addSharedVoucher(@Body request: AddSharedVoucherRequest): AddSharedVoucherResponseDto

    @GET("udostepnienia/odebrane")
    suspend fun receivedShares(): ReceivedSharesResponseDto

    // Znajomi
    @GET("znajomi")
    suspend fun friends(): FriendsResponseDto

    @POST("znajomi/zaproszenie")
    suspend fun createFriendInvite(): InviteResponseDto

    @POST("znajomi/dodaj")
    suspend fun addFriend(@Body request: AddFriendRequest): AddFriendResponseDto

    @DELETE("znajomi/{id}")
    suspend fun removeFriend(@Path("id") id: String): BasicResponseDto

    @GET("pub/z/{kod}")
    suspend fun publicFriend(@Path("kod") code: String): FriendPreviewResponseDto

    // Publiczne (bez logowania; nagłówek Authorization, jeśli jest, serwer ignoruje)
    @GET("pub/u/{token}")
    suspend fun publicShare(@Path("token") token: String): PublicShareResponseDto

    @GET("pub/g/{kod}")
    suspend fun publicGroup(@Path("kod") code: String): GroupPreviewResponseDto

    // Grupa rodzinna
    @GET("grupa")
    suspend fun group(): GroupResponseDto

    @POST("grupa")
    suspend fun createGroup(@Body request: GroupNameRequest): GroupResponseDto

    @PUT("grupa")
    suspend fun renameGroup(@Body request: GroupNameRequest): GroupResponseDto

    @POST("grupa/zaproszenie")
    suspend fun createInvite(): InviteResponseDto

    @DELETE("grupa/zaproszenie")
    suspend fun revokeInvite(): BasicResponseDto

    @POST("grupa/dolacz")
    suspend fun joinGroup(@Body request: JoinGroupRequest): GroupResponseDto

    @POST("grupa/opusc")
    suspend fun leaveGroup(): BasicResponseDto

    @DELETE("grupa/czlonkowie/{id}")
    suspend fun removeMember(@Path("id") id: String): BasicResponseDto

    @POST("grupa/admin")
    suspend fun transferAdmin(@Body request: TransferAdminRequest): GroupResponseDto

    // Zaproszenia w aplikacji (do grupy / do znajomych)
    @GET("zaproszenia")
    suspend fun directInvites(): DirectInvitesResponseDto

    @POST("zaproszenia")
    suspend fun sendDirectInvite(@Body request: SendInviteRequest): BasicResponseDto

    @POST("zaproszenia/{id}/przyjmij")
    suspend fun acceptDirectInvite(@Path("id") id: String): BasicResponseDto

    @DELETE("zaproszenia/{id}")
    suspend fun deleteDirectInvite(@Path("id") id: String): BasicResponseDto

    // Wersje aplikacji (publiczne)
    @GET("wersja")
    suspend fun latestVersion(): VersionResponseDto

    // Zgłoszenia od użytkownika
    @POST("zgloszenia")
    suspend fun sendReport(@Body request: ReportRequest): ReportResponseDto

    @GET("zgloszenia")
    suspend fun reports(): ReportsResponseDto

    @POST("zgloszenia/{id}/zalaczniki")
    suspend fun uploadReportAttachment(
        @Path("id") reportId: String,
        @Body body: RequestBody,
    ): BasicResponseDto
}
