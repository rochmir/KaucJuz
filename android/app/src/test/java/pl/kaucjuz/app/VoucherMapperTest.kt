package pl.kaucjuz.app

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.kaucjuz.app.data.local.entity.VoucherEntity
import pl.kaucjuz.app.data.mapper.isOwnedBy
import pl.kaucjuz.app.data.mapper.toDomain
import pl.kaucjuz.app.data.mapper.toEntity
import pl.kaucjuz.app.data.mapper.toSyncDto
import pl.kaucjuz.app.data.remote.ApiErrorType
import pl.kaucjuz.app.data.remote.dto.SyncVoucherItemDto
import pl.kaucjuz.app.data.remote.dto.VoucherDto
import pl.kaucjuz.app.data.repository.shouldResetForGroupChange
import pl.kaucjuz.app.data.training.TrainingPhotoQueue
import pl.kaucjuz.app.domain.model.CodeKind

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

class VoucherMapperGroupTest {

    private fun entity(
        ownerId: String? = null,
        family: Boolean = false,
        deleted: Boolean = false,
        restorePending: Boolean = false
    ) = VoucherEntity(
        id = "v1", networkId = "biedronka", amountGr = 600, expiry = "2026-12-31",
        issueDate = null, code = "123", codeType = "EAN_13", address = null,
        used = false, usedAt = null, deleted = deleted, modifiedAt = 1L, serverVersion = 1L,
        dirty = true, createdAt = 1L, restorePending = restorePending, family = family,
        ownerId = ownerId, ownerName = "Anna K.", sourceId = "src"
    )

    @Test
    fun toSyncDto_includesFamily() {
        assertEquals(true, entity(family = true).toSyncDto().rodzinny)
    }

    @Test
    fun packagesAndStoreOnly_roundtrip() {
        val e = entity().copy(cans = 3, bottles = 0, otherPackages = 2, storeOnly = true)
        assertEquals(e, e.toDomain().toEntity())
        val dto = VoucherDto(id = "v1", puszki = 3, butelki = 0, opakowaniaInne = 2, tylkoPlacowka = true)
        val fromServer = dto.toEntity()
        assertEquals(listOf(3, 0, 2), listOf(fromServer.cans, fromServer.bottles, fromServer.otherPackages))
        assertEquals(true, fromServer.storeOnly)
        assertEquals(2, dto.toDomain().otherPackages)
        assertEquals(true, dto.toDomain().storeOnly)
    }

    @Test
    fun toSyncDto_sendsExplicitNullOnlyWhenClearing() {
        // ta sama konfiguracja co w NetworkModule
        val json = Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = true }
        val keys = listOf("puszki", "butelki", "opakowaniaInne", "tylkoPlacowka")

        val cleared = json.encodeToString(SyncVoucherItemDto.serializer(), entity().toSyncDto())
        keys.forEach { assertTrue(cleared, cleared.contains("\"$it\":null")) }
        assertFalse(cleared.contains("przywroc"))

        val beforeFirstPull = json.encodeToString(SyncVoucherItemDto.serializer(), entity().toSyncDto(clearMissing = false))
        keys.forEach { assertFalse(beforeFirstPull, beforeFirstPull.contains(it)) }

        val filled = json.encodeToString(SyncVoucherItemDto.serializer(), entity().copy(cans = 4, storeOnly = false).toSyncDto(false))
        assertTrue(filled, filled.contains("\"puszki\":4"))
        assertTrue(filled, filled.contains("\"tylkoPlacowka\":false"))
    }

    @Test
    fun isOwnedBy_handlesNullOwnerAndSession() {
        assertTrue(entity(ownerId = null).isOwnedBy("me"))
        assertTrue(entity(ownerId = "me").isOwnedBy("me"))
        assertFalse(entity(ownerId = "other").isOwnedBy("me"))
    }

    @Test
    fun toDomain_setsIsOwnAndFields() {
        val v = entity(ownerId = "other", family = true).toDomain("me")
        assertFalse(v.isOwn)
        assertEquals("Anna K.", v.ownerName)
        assertEquals("src", v.sourceId)
        assertTrue(v.family)
        assertEquals(CodeKind.BARCODE, v.codeKind)
    }

    @Test
    fun dto_stubAndOwnerMapping() {
        val json = Json { ignoreUnknownKeys = true }
        val stub = json.decodeFromString<VoucherDto>("""{"id":"x","usuniety":true,"wersja":15}""")
        assertTrue(stub.usuniety)
        val full = json.decodeFromString<VoucherDto>(
            """{"id":"x","siec":"lidl","kwotaGr":50,"termin":"2026-12-31","zmieniono":5,"rodzinny":true,
               "wlasciciel":{"id":"u1","imie":"Anna K."},"zrodloId":"o1","typKodu":"PDF_417"}"""
        )
        val e = full.toEntity()
        assertEquals("u1", e.ownerId)
        assertEquals("Anna K.", e.ownerName)
        assertEquals("o1", e.sourceId)
        assertTrue(e.family)
        assertEquals(CodeKind.QR, e.toDomain().codeKind)
    }

    @Test
    fun codeKind_mapping() {
        assertEquals(CodeKind.QR, CodeKind.fromApi("QR_CODE"))
        assertEquals(CodeKind.QR, CodeKind.fromApi("data_matrix"))
        assertEquals(CodeKind.QR, CodeKind.fromApi("PDF_417"))
        assertEquals(CodeKind.BARCODE, CodeKind.fromApi("EAN_13"))
        assertEquals(CodeKind.BARCODE, CodeKind.fromApi(null))
        assertEquals("CODE_128", CodeKind.BARCODE.apiValue)
        assertEquals("QR_CODE", CodeKind.QR.apiValue)
    }

    @Test
    fun groupReset_logic() {
        assertFalse(shouldResetForGroupChange(null, null))
        assertFalse(shouldResetForGroupChange("g", "g"))
        assertTrue(shouldResetForGroupChange(null, "g"))
        assertTrue(shouldResetForGroupChange("g", null))
        assertTrue(shouldResetForGroupChange("g", "h"))
    }

    @Test
    fun apiErrorType_mapsCodes() {
        assertEquals(ApiErrorType.TOO_YOUNG, ApiErrorType.fromCode("ZA_MLODY", 400))
        assertEquals(ApiErrorType.ALREADY_IN_GROUP, ApiErrorType.fromCode("JUZ_W_GRUPIE", 409))
        assertEquals(ApiErrorType.GROUP_FULL, ApiErrorType.fromCode("GRUPA_PELNA", 409))
        assertEquals(ApiErrorType.LINK_INACTIVE, ApiErrorType.fromCode("LINK_NIEAKTYWNY", 410))
        assertEquals(ApiErrorType.ALREADY_ADDED, ApiErrorType.fromCode("JUZ_DODANY", 409))
        assertEquals(ApiErrorType.NO_PERMISSION, ApiErrorType.fromCode("BRAK_UPRAWNIEN", 403))
        assertEquals(ApiErrorType.LINK_INACTIVE, ApiErrorType.fromCode(null, 410))
    }

    @Test
    fun scaledSize_limitsLongerSide() {
        assertEquals(1600 to 1200, TrainingPhotoQueue.scaledSize(3200, 2400))
        assertEquals(1200 to 1600, TrainingPhotoQueue.scaledSize(2400, 3200))
        assertEquals(800 to 600, TrainingPhotoQueue.scaledSize(800, 600))
    }
}
