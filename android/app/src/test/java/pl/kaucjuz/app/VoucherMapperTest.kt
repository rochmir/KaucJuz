package pl.kaucjuz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.kaucjuz.app.data.local.entity.VoucherEntity
import pl.kaucjuz.app.data.mapper.toSyncDto

class VoucherMapperTest {

    @Test
    fun toSyncDto_whenRestorePendingIsTrue_setsPrzywrocTrue() {
        val entity = VoucherEntity(
            id = "test-id",
            networkId = "biedronka",
            amountGr = 600,
            expiry = "2026-12-31",
            issueDate = null,
            code = null,
            codeType = null,
            address = null,
            used = false,
            usedAt = null,
            deleted = false,
            modifiedAt = 123456L,
            serverVersion = 1L,
            dirty = true,
            createdAt = 123456L,
            restorePending = true,
            syncError = null
        )

        val dto = entity.toSyncDto()
        assertEquals(true, dto.przywroc)
    }

    @Test
    fun toSyncDto_whenRestorePendingIsFalse_setsPrzywrocNull() {
        val entity = VoucherEntity(
            id = "test-id",
            networkId = "biedronka",
            amountGr = 600,
            expiry = "2026-12-31",
            issueDate = null,
            code = null,
            codeType = null,
            address = null,
            used = false,
            usedAt = null,
            deleted = false,
            modifiedAt = 123456L,
            serverVersion = 1L,
            dirty = true,
            createdAt = 123456L,
            restorePending = false,
            syncError = null
        )

        val dto = entity.toSyncDto()
        assertNull(dto.przywroc)
    }
}
