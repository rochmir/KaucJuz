package pl.kaucjuz.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.remote.KaucApi
import pl.kaucjuz.app.data.remote.dto.AddFriendRequest
import pl.kaucjuz.app.data.remote.dto.AddFriendResponseDto
import pl.kaucjuz.app.data.remote.dto.AddSharedVoucherRequest
import pl.kaucjuz.app.data.remote.dto.AddSharedVoucherResponseDto
import pl.kaucjuz.app.data.remote.dto.AuthResponseDto
import pl.kaucjuz.app.data.remote.dto.BasicResponseDto
import pl.kaucjuz.app.data.remote.dto.CreateShareRequest
import pl.kaucjuz.app.data.remote.dto.CreateShareResponseDto
import pl.kaucjuz.app.data.remote.dto.DeleteAccountRequest
import pl.kaucjuz.app.data.remote.dto.DirectInvitesResponseDto
import pl.kaucjuz.app.data.remote.dto.FriendPreviewResponseDto
import pl.kaucjuz.app.data.remote.dto.FriendsResponseDto
import pl.kaucjuz.app.data.remote.dto.GroupNameRequest
import pl.kaucjuz.app.data.remote.dto.GroupPreviewResponseDto
import pl.kaucjuz.app.data.remote.dto.GroupResponseDto
import pl.kaucjuz.app.data.remote.dto.InviteResponseDto
import pl.kaucjuz.app.data.remote.dto.JoinGroupRequest
import pl.kaucjuz.app.data.remote.dto.LoginRequest
import pl.kaucjuz.app.data.remote.dto.MeResponseDto
import pl.kaucjuz.app.data.remote.dto.NetworksResponseDto
import pl.kaucjuz.app.data.remote.dto.ProfileDto
import pl.kaucjuz.app.data.remote.dto.PublicShareResponseDto
import pl.kaucjuz.app.data.remote.dto.ReceivedSharesResponseDto
import pl.kaucjuz.app.data.remote.dto.RegisterRequest
import pl.kaucjuz.app.data.remote.dto.ReportDto
import pl.kaucjuz.app.data.remote.dto.ReportRequest
import pl.kaucjuz.app.data.remote.dto.ReportResponseDto
import pl.kaucjuz.app.data.remote.dto.ReportsResponseDto
import pl.kaucjuz.app.data.remote.dto.SendInviteRequest
import pl.kaucjuz.app.data.remote.dto.SharesResponseDto
import pl.kaucjuz.app.data.remote.dto.SyncVouchersRequest
import pl.kaucjuz.app.data.remote.dto.SyncVouchersResponseDto
import pl.kaucjuz.app.data.remote.dto.TransferAdminRequest
import pl.kaucjuz.app.data.remote.dto.VersionResponseDto
import pl.kaucjuz.app.data.remote.dto.VouchersResponseDto
import pl.kaucjuz.app.data.repository.AttachmentInspectResult
import pl.kaucjuz.app.data.repository.AttachmentSource
import pl.kaucjuz.app.data.repository.AttachmentValidationError
import pl.kaucjuz.app.data.repository.AttachmentValidationResult
import pl.kaucjuz.app.data.repository.InspectedAttachment
import pl.kaucjuz.app.data.repository.PreparedAttachmentUpload
import pl.kaucjuz.app.data.repository.ReportRepository
import pl.kaucjuz.app.data.repository.ReportType
import pl.kaucjuz.app.data.repository.detectAttachmentMimeFromHeader
import pl.kaucjuz.app.data.repository.formatAttachmentSize
import pl.kaucjuz.app.data.repository.validateAttachmentCandidate
import pl.kaucjuz.app.ui.screens.report.AttachmentUploadState
import pl.kaucjuz.app.ui.screens.report.ReportError
import pl.kaucjuz.app.ui.screens.report.ReportViewModel
import pl.kaucjuz.app.ui.screens.report.UploadProgress
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class ReportAttachmentsTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }

    private val jpegHeader = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
    private val pngHeader = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    private val webpHeader = "RIFF\u0000\u0000\u0000\u0000WEBP".toByteArray(Charsets.US_ASCII)
    private val mp4Header = "\u0000\u0000\u0000\u0018ftypisom".toByteArray(Charsets.US_ASCII)
    private val heicHeader = "\u0000\u0000\u0000\u0018ftypheic".toByteArray(Charsets.US_ASCII)
    private val gifHeader = "GIF89a".toByteArray(Charsets.US_ASCII)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun detectMimeAndValidate_acceptsSupportedTypes() {
        assertEquals("image/jpeg", detectAttachmentMimeFromHeader(jpegHeader))
        assertEquals("image/png", detectAttachmentMimeFromHeader(pngHeader))
        assertEquals("image/webp", detectAttachmentMimeFromHeader(webpHeader))
        assertEquals("video/mp4", detectAttachmentMimeFromHeader(mp4Header))

        val jpegResult = validateAttachmentCandidate("image/jpg", "foto.jpg", 1024L, jpegHeader)
        assertEquals(AttachmentValidationResult.Valid("image/jpeg", 1024L), jpegResult)

        val mp4Result = validateAttachmentCandidate("video/mp4", "nagranie.mp4", ReportRepository.MAX_ATTACHMENT_BYTES, mp4Header)
        assertEquals(
            AttachmentValidationResult.Valid("video/mp4", ReportRepository.MAX_ATTACHMENT_BYTES),
            mp4Result,
        )
    }

    @Test
    fun validate_usesSignatureWhenPngSavedAsJpg() {
        val result = validateAttachmentCandidate("image/jpeg", "photo.jpg", 2048L, pngHeader)
        assertEquals(AttachmentValidationResult.Valid("image/png", 2048L), result)
    }

    @Test
    fun validate_rejectsHeicAndOtherUnsupportedFormats() {
        val heicByMime = validateAttachmentCandidate("image/heic", "IMG_01.heic", 1000L, heicHeader)
        assertEquals(
            AttachmentValidationResult.Invalid(AttachmentValidationError.HEIC_UNSUPPORTED, "image/heic"),
            heicByMime,
        )

        val heicSpoofedMime = validateAttachmentCandidate("image/jpeg", "IMG_01.jpg", 1000L, heicHeader)
        assertEquals(
            AttachmentValidationResult.Invalid(AttachmentValidationError.HEIC_UNSUPPORTED, "image/heic"),
            heicSpoofedMime,
        )

        val gif = validateAttachmentCandidate("image/gif", "anim.gif", 1000L, gifHeader)
        assertEquals(
            AttachmentValidationResult.Invalid(AttachmentValidationError.UNSUPPORTED_TYPE, "image/gif"),
            gif,
        )
    }

    @Test
    fun validate_rejectsEmptyAndOversizedFiles() {
        val empty = validateAttachmentCandidate("image/jpeg", "empty.jpg", 0L, jpegHeader)
        assertEquals(AttachmentValidationResult.Invalid(AttachmentValidationError.EMPTY_FILE), empty)

        val tooBig = validateAttachmentCandidate(
            "video/mp4",
            "big.mp4",
            ReportRepository.MAX_ATTACHMENT_BYTES + 1L,
            mp4Header,
        )
        assertEquals(
            AttachmentValidationResult.Invalid(AttachmentValidationError.TOO_LARGE, "video/mp4"),
            tooBig,
        )
    }

    @Test
    fun formatSize_formatsBytesKilobytesAndMegabytes() {
        assertEquals("0 B", formatAttachmentSize(0L))
        assertEquals("512 B", formatAttachmentSize(512L))
        assertEquals("2 KB", formatAttachmentSize(2048L))
        assertEquals("1,5 MB", formatAttachmentSize((1.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun repository_inspectEnforcesMaxFiveAndSeparatesRejected() = runTest {
        val api = FakeKaucApi()
        val source = FakeAttachmentSource()
        for (i in 1..6) {
            source.addValid("content://media/$i", "img_$i.jpg", 1000L, "image/jpeg", byteArrayOf(1, 2, 3))
        }
        source.addRejected("content://media/heic", "bad.heic", AttachmentValidationError.HEIC_UNSUPPORTED)

        val repo = ReportRepository(api, json, source)
        val batch = repo.inspectAttachments(
            uriStrings = listOf(
                "content://media/heic",
                "content://media/1",
                "content://media/2",
                "content://media/3",
                "content://media/4",
                "content://media/5",
                "content://media/6",
            ),
            existingCount = 0,
        )

        assertEquals(5, batch.accepted.size)
        assertEquals(1, batch.rejected.size)
        assertEquals(AttachmentValidationError.HEIC_UNSUPPORTED, batch.rejected.single().error)
        assertEquals(1, batch.skippedLimitCount)
    }

    @Test
    fun repository_uploadSendsRawBytesWithProperContentType() = runTest {
        val api = FakeKaucApi()
        val source = FakeAttachmentSource()
        val raw = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 10, 20, 30)
        source.addValid("content://media/png", "shot.png", raw.size.toLong(), "image/png", raw)

        val repo = ReportRepository(api, json, source)
        val result = repo.uploadAttachment("rep-42", "content://media/png", "image/png")

        assertTrue(result is ApiResult.Success)
        assertEquals(1, api.uploadedCalls.size)
        val call = api.uploadedCalls.single()
        assertEquals("rep-42", call.reportId)
        assertEquals("image/png", call.contentType)
        assertArrayEquals(raw, call.bytes)
    }

    @Test
    fun repository_uploadChecksSizeBeforeCallingNetwork() = runTest {
        val api = FakeKaucApi()
        val source = FakeAttachmentSource()
        source.prepareOverride["content://media/late_big"] =
            PreparedAttachmentUpload.Invalid(AttachmentValidationError.TOO_LARGE)

        val repo = ReportRepository(api, json, source)
        val result = repo.uploadAttachment("rep-1", "content://media/late_big", "video/mp4")

        assertTrue(result is ApiResult.Error)
        assertEquals(0, api.uploadedCalls.size)
    }

    @Test
    fun viewModel_tracksSequentialProgressAndCompletes() = runTest {
        val api = FakeKaucApi()
        val source = FakeAttachmentSource().apply {
            addValid("uri://1", "1.jpg", 100L, "image/jpeg", byteArrayOf(1))
            addValid("uri://2", "2.png", 200L, "image/png", byteArrayOf(2))
            addValid("uri://3", "3.mp4", 300L, "video/mp4", byteArrayOf(3))
        }
        val vm = ReportViewModel(ReportRepository(api, json, source))

        val observedProgress = mutableListOf<UploadProgress>()
        val collectJob = launch(testDispatcher) {
            vm.uiState.collect { st ->
                st.uploadProgress?.let { p ->
                    if (observedProgress.lastOrNull() != p) observedProgress += p
                }
            }
        }

        vm.selectType(ReportType.BUG)
        vm.onTextChange("Skaner nie czyta kodu")
        vm.onAttachmentsPicked(listOf("uri://1", "uri://2", "uri://3"))
        vm.awaitIdle()
        assertEquals(3, vm.uiState.value.attachments.size)

        vm.send()
        vm.awaitIdle()
        collectJob.cancel()

        assertEquals(1, api.sendReportCalls)
        assertEquals(3, api.uploadedCalls.size)
        assertEquals(
            listOf(UploadProgress(1, 3), UploadProgress(2, 3), UploadProgress(3, 3)),
            observedProgress,
        )
        val finalState = vm.uiState.value
        assertTrue(finalState.sent)
        assertNull(finalState.pendingReportId)
        assertTrue(finalState.attachments.isEmpty())
        assertEquals("", finalState.text)
    }

    @Test
    fun viewModel_partialFailureDoesNotDuplicateReportAndRetriesOnlyUnsentFiles() = runTest {
        val api = FakeKaucApi()
        val source = FakeAttachmentSource().apply {
            addValid("uri://1", "1.jpg", 100L, "image/jpeg", byteArrayOf(1))
            addValid("uri://2", "2.png", 200L, "image/png", byteArrayOf(2))
            addValid("uri://3", "3.webp", 300L, "image/webp", byteArrayOf(3))
        }
        // Plik 2 zawiedzie przy pierwszej próbie (błąd sieci).
        api.uploadOutcomes.addLast(Result.success(Unit))
        api.uploadOutcomes.addLast(Result.failure(IOException("timeout")))
        // Na ponowienie: plik 2 i plik 3 przejdą.
        api.uploadOutcomes.addLast(Result.success(Unit))
        api.uploadOutcomes.addLast(Result.success(Unit))

        val vm = ReportViewModel(ReportRepository(api, json, source))
        vm.onTextChange("Błąd przy eksporcie")
        vm.onAttachmentsPicked(listOf("uri://1", "uri://2", "uri://3"))
        vm.awaitIdle()

        vm.send()
        vm.awaitIdle()

        val afterFailure = vm.uiState.value
        assertEquals(1, api.sendReportCalls)
        assertEquals(2, api.uploadedCalls.size)
        assertEquals("rep-1", afterFailure.pendingReportId)
        assertEquals(ReportError.Network, afterFailure.error)
        assertEquals(AttachmentUploadState.Uploaded, afterFailure.attachments[0].uploadState)
        assertTrue(afterFailure.attachments[1].uploadState is AttachmentUploadState.Failed)
        assertEquals(AttachmentUploadState.Pending, afterFailure.attachments[2].uploadState)

        // Ponów — NIE może ponownie wywołać POST /zgloszenia i wysyła TYLKO pliki 2 i 3!
        vm.send()
        vm.awaitIdle()

        val afterRetry = vm.uiState.value
        assertEquals(1, api.sendReportCalls)
        assertEquals(4, api.uploadedCalls.size)
        assertEquals(listOf(byteArrayOf(1), byteArrayOf(2), byteArrayOf(2), byteArrayOf(3)).map { it.toList() },
            api.uploadedCalls.map { it.bytes.toList() })
        assertTrue(afterRetry.sent)
        assertNull(afterRetry.pendingReportId)
        assertTrue(afterRetry.attachments.isEmpty())
        assertNull(afterRetry.error)
    }

    @Test
    fun viewModel_removingLastFailedAttachmentCompletesWithoutDuplication() = runTest {
        val api = FakeKaucApi()
        val source = FakeAttachmentSource().apply {
            addValid("uri://1", "1.jpg", 100L, "image/jpeg", byteArrayOf(1))
            addValid("uri://2", "2.mp4", 200L, "video/mp4", byteArrayOf(2))
        }
        api.uploadOutcomes.addLast(Result.success(Unit))
        api.uploadOutcomes.addLast(
            Result.failure(
                HttpException(
                    Response.error<BasicResponseDto>(
                        413,
                        """{"ok":false,"kod":"ZA_DUZY_PLIK","blad":"Plik jest za duży"}"""
                            .toResponseBody("application/json".toMediaType()),
                    ),
                ),
            ),
        )

        val vm = ReportViewModel(ReportRepository(api, json, source))
        vm.onTextChange("Za duży drugi plik")
        vm.onAttachmentsPicked(listOf("uri://1", "uri://2"))
        vm.awaitIdle()
        vm.send()
        vm.awaitIdle()

        assertNotNull(vm.uiState.value.pendingReportId)
        vm.removeAttachment("uri://2")

        val done = vm.uiState.value
        assertTrue(done.sent)
        assertNull(done.pendingReportId)
        assertTrue(done.attachments.isEmpty())
        assertEquals(1, api.sendReportCalls)
    }

    private suspend fun ReportViewModel.awaitIdle() {
        uiState.first { !it.sending && !it.inspectingAttachments }
    }

    private class FakeAttachmentSource : AttachmentSource {
        private val validItems = mutableMapOf<String, Pair<InspectedAttachment, ByteArray>>()
        private val rejectedItems = mutableMapOf<String, Pair<String, AttachmentValidationError>>()
        val prepareOverride = mutableMapOf<String, PreparedAttachmentUpload>()

        fun addValid(uri: String, name: String, size: Long, mime: String, bytes: ByteArray) {
            validItems[uri] = InspectedAttachment(uri, name, size, mime, thumbnail = null) to bytes
        }

        fun addRejected(uri: String, name: String, error: AttachmentValidationError) {
            rejectedItems[uri] = name to error
        }

        override suspend fun inspect(uriString: String): AttachmentInspectResult {
            rejectedItems[uriString]?.let { (name, err) ->
                return AttachmentInspectResult.Rejected(name, err)
            }
            validItems[uriString]?.let { (item, _) ->
                return AttachmentInspectResult.Accepted(item)
            }
            return AttachmentInspectResult.Rejected("missing", AttachmentValidationError.UNREADABLE)
        }

        override suspend fun prepareUpload(uriString: String, fallbackMimeType: String): PreparedAttachmentUpload {
            prepareOverride[uriString]?.let { return it }
            val (item, bytes) = validItems[uriString]
                ?: return PreparedAttachmentUpload.Invalid(AttachmentValidationError.UNREADABLE)
            val body = bytes.toRequestBody(item.mimeType.toMediaType())
            return PreparedAttachmentUpload.Ready(item.mimeType, body)
        }
    }

    private data class UploadedCall(
        val reportId: String,
        val contentType: String?,
        val bytes: ByteArray,
    )

    private class FakeKaucApi : KaucApi {
        var sendReportCalls = 0
        val uploadedCalls = mutableListOf<UploadedCall>()
        val uploadOutcomes = ArrayDeque<Result<Unit>>()

        override suspend fun sendReport(request: ReportRequest): ReportResponseDto {
            sendReportCalls++
            return ReportResponseDto(
                ok = true,
                zgloszenie = ReportDto(
                    id = "rep-$sendReportCalls",
                    typ = request.typ,
                    tresc = request.tresc,
                    status = "nowe",
                    utworzono = 1000L,
                ),
            )
        }

        override suspend fun reports(): ReportsResponseDto = ReportsResponseDto(ok = true, zgloszenia = emptyList())

        override suspend fun uploadReportAttachment(reportId: String, body: RequestBody): BasicResponseDto {
            val buffer = Buffer()
            body.writeTo(buffer)
            uploadedCalls += UploadedCall(
                reportId = reportId,
                contentType = body.contentType()?.toString(),
                bytes = buffer.readByteArray(),
            )
            val outcome = if (uploadOutcomes.isNotEmpty()) uploadOutcomes.removeFirst() else Result.success(Unit)
            outcome.getOrThrow()
            return BasicResponseDto(ok = true)
        }

        override suspend fun register(request: RegisterRequest): AuthResponseDto = error("unused")
        override suspend fun login(request: LoginRequest): AuthResponseDto = error("unused")
        override suspend fun logout(): BasicResponseDto = error("unused")
        override suspend fun me(): MeResponseDto = error("unused")
        override suspend fun updateProfile(request: ProfileDto): MeResponseDto = error("unused")
        override suspend fun deleteAccount(request: DeleteAccountRequest): BasicResponseDto = error("unused")
        override suspend fun networks(): NetworksResponseDto = error("unused")
        override suspend fun vouchers(od: Long): VouchersResponseDto = error("unused")
        override suspend fun syncVouchers(request: SyncVouchersRequest): SyncVouchersResponseDto = error("unused")
        override suspend fun createShare(request: CreateShareRequest): CreateShareResponseDto = error("unused")
        override suspend fun shares(): SharesResponseDto = error("unused")
        override suspend fun revokeShare(id: String): BasicResponseDto = error("unused")
        override suspend fun removeShareVoucher(id: String, voucherId: String): BasicResponseDto = error("unused")
        override suspend fun addSharedVoucher(request: AddSharedVoucherRequest): AddSharedVoucherResponseDto = error("unused")
        override suspend fun receivedShares(): ReceivedSharesResponseDto = error("unused")
        override suspend fun friends(): FriendsResponseDto = error("unused")
        override suspend fun createFriendInvite(): InviteResponseDto = error("unused")
        override suspend fun addFriend(request: AddFriendRequest): AddFriendResponseDto = error("unused")
        override suspend fun removeFriend(id: String): BasicResponseDto = error("unused")
        override suspend fun publicFriend(code: String): FriendPreviewResponseDto = error("unused")
        override suspend fun publicShare(token: String): PublicShareResponseDto = error("unused")
        override suspend fun publicGroup(code: String): GroupPreviewResponseDto = error("unused")
        override suspend fun group(): GroupResponseDto = error("unused")
        override suspend fun createGroup(request: GroupNameRequest): GroupResponseDto = error("unused")
        override suspend fun renameGroup(request: GroupNameRequest): GroupResponseDto = error("unused")
        override suspend fun createInvite(): InviteResponseDto = error("unused")
        override suspend fun revokeInvite(): BasicResponseDto = error("unused")
        override suspend fun joinGroup(request: JoinGroupRequest): GroupResponseDto = error("unused")
        override suspend fun leaveGroup(): BasicResponseDto = error("unused")
        override suspend fun removeMember(id: String): BasicResponseDto = error("unused")
        override suspend fun transferAdmin(request: TransferAdminRequest): GroupResponseDto = error("unused")
        override suspend fun directInvites(): DirectInvitesResponseDto = error("unused")
        override suspend fun sendDirectInvite(request: SendInviteRequest): BasicResponseDto = error("unused")
        override suspend fun acceptDirectInvite(id: String): BasicResponseDto = error("unused")
        override suspend fun deleteDirectInvite(id: String): BasicResponseDto = error("unused")
        override suspend fun latestVersion(): VersionResponseDto = error("unused")
    }
}
