package pl.kaucjuz.app

import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.kaucjuz.app.data.mapper.toDomain
import pl.kaucjuz.app.data.remote.dto.UserDto
import pl.kaucjuz.app.data.training.TrainingMetadata
import pl.kaucjuz.app.data.update.UpdateRepository
import pl.kaucjuz.app.domain.model.Voucher
import pl.kaucjuz.app.domain.model.VoucherArchive
import pl.kaucjuz.app.domain.model.isArchived
import pl.kaucjuz.app.util.minuteTicker
import java.util.Base64

class ArchiveAndUpdateTest {

    private val hour = VoucherArchive.HOLD_MS

    private fun voucher(used: Boolean, usedAt: Long?) = Voucher(
        id = "v", networkId = "biedronka", amountGr = 600, expiry = "2026-12-31", used = used, usedAt = usedAt,
    )

    @Test
    fun archive_boundaries() {
        val usedAt = 1_000_000L
        assertFalse(VoucherArchive.isArchived(true, usedAt, usedAt))
        assertFalse(VoucherArchive.isArchived(true, usedAt, usedAt + hour - 1))
        assertTrue(VoucherArchive.isArchived(true, usedAt, usedAt + hour))
        assertTrue(VoucherArchive.isArchived(true, usedAt, usedAt + 5 * hour))
    }

    @Test
    fun archive_notUsedOrNoTimestamp_neverArchived() {
        assertFalse(VoucherArchive.isArchived(false, 1L, 10 * hour))
        assertFalse(VoucherArchive.isArchived(true, null, 10 * hour))
        assertFalse(voucher(used = false, usedAt = null).isArchived(10 * hour))
        assertTrue(voucher(used = true, usedAt = 0L).isArchived(hour))
    }

    @Test
    fun archive_remainingMs() {
        assertEquals(hour, VoucherArchive.remainingMs(true, 100L, 100L))
        assertEquals(0L, VoucherArchive.remainingMs(true, 100L, 100L + 2 * hour))
        assertNull(VoucherArchive.remainingMs(false, 100L, 100L))
    }

    @Test
    fun ticker_emitsClockValues() = runTest {
        var t = 0L
        val values = minuteTicker(periodMs = 1L, clock = { ++t }).take(3).toList()
        assertEquals(listOf(1L, 2L, 3L), values)
    }

    @Test
    fun update_isNewer() {
        assertTrue(UpdateRepository.isNewer(4, 3))
        assertFalse(UpdateRepository.isNewer(3, 3))
        assertFalse(UpdateRepository.isNewer(2, 3))
    }

    @Test
    fun update_autoCheckThrottle() {
        val now = 100L * 60 * 60 * 1000
        assertTrue(UpdateRepository.shouldAutoCheck(now, 0L, force = false))
        assertFalse(UpdateRepository.shouldAutoCheck(now, now - 1000, force = false))
        assertTrue(UpdateRepository.shouldAutoCheck(now, now - UpdateRepository.AUTO_CHECK_INTERVAL_MS, force = false))
        assertTrue(UpdateRepository.shouldAutoCheck(now, now - 1000, force = true))
    }

    @Test
    fun update_hashMatchIgnoresCase() {
        assertTrue(UpdateRepository.hashMatches("ABCDEF", "abcdef"))
        assertFalse(UpdateRepository.hashMatches("abc", "abd"))
    }

    @Test
    fun trainingMetadata_jsonAndHeader() {
        val meta = TrainingMetadata("biedronka", 600, "2026-12-31", "2026-11-01")
        val json = meta.toJson()
        assertTrue(json.contains("\"siec\":\"biedronka\""))
        assertTrue(json.contains("\"kwotaGr\":600"))
        assertTrue(json.contains("\"termin\":\"2026-12-31\""))
        assertTrue(json.contains("\"dataWydania\":\"2026-11-01\""))
        assertFalse(json.contains("kod"))
        val header = TrainingMetadata.encodeHeader(json)
        assertNotNull(header)
        assertFalse(header!!.contains("="))
        assertEquals(json, String(Base64.getUrlDecoder().decode(header), Charsets.UTF_8))
        assertTrue(header.length <= 1000)
    }

    @Test
    fun trainingMetadata_withoutIssueDateOmitsField() {
        val json = TrainingMetadata("lidl", 250, "2026-12-01").toJson()
        assertFalse(json.contains("dataWydania"))
    }

    @Test
    fun trainingMetadata_tooLongHeaderIsNull() {
        assertNull(TrainingMetadata.encodeHeader("x".repeat(TrainingMetadata.MAX_HEADER_BYTES)))
    }

    @Test
    fun user_rankDefaultsToUserWhenMissing() {
        val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
        val missing = json.decodeFromString<UserDto>("""{"id":"u","email":"a@b.pl","utworzono":1}""").toDomain()
        assertEquals("user", missing.rank)
        val admin = json.decodeFromString<UserDto>("""{"id":"u","email":"a@b.pl","utworzono":1,"ranga":"admin"}""").toDomain()
        assertEquals("admin", admin.rank)
    }
}
