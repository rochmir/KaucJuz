package pl.kaucjuz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.kaucjuz.app.domain.model.Network
import pl.kaucjuz.app.domain.model.ReceivedShare
import pl.kaucjuz.app.domain.model.ReceivedVoucher
import pl.kaucjuz.app.domain.model.Share
import pl.kaucjuz.app.domain.model.ShareRecipient
import pl.kaucjuz.app.domain.model.Voucher
import pl.kaucjuz.app.ui.screens.shared.countUniqueActiveSharedVouchers
import pl.kaucjuz.app.ui.screens.shared.filterVisibleReceivedShares
import pl.kaucjuz.app.ui.screens.shared.groupSharesByVoucher

class Shared05GroupingTest {

    private val now = 1_000_000L

    private val networks = listOf(
        Network(id = "biedronka", name = "Biedronka", letter = "B", color = "#E30613"),
        Network(id = "lidl", name = "Lidl", letter = "L", color = "#0050AA"),
    )

    private val vouchers = listOf(
        Voucher(id = "v1", networkId = "biedronka", amountGr = 600, expiry = "2026-12-31"),
        Voucher(id = "v2", networkId = "lidl", amountGr = 1250, expiry = null),
    )

    @Test
    fun groupsSharesByVoucherAndPreservesRecipientsAndCounts() {
        val shares = listOf(
            Share(
                id = "sLinkOld",
                url = "https://kaucjuz.pl/u/1",
                voucherIds = listOf("v1"),
                createdAt = 100L,
                expiresAt = now + 10_000L,
            ),
            Share(
                id = "sBundleNew",
                url = "https://kaucjuz.pl/u/2",
                voucherIds = listOf("v1", "v2"),
                createdAt = 300L,
                expiresAt = now + 20_000L,
            ),
            Share(
                id = "sFriendMid",
                url = "https://kaucjuz.pl/u/3",
                voucherIds = listOf("v2"),
                createdAt = 200L,
                expiresAt = now + 20_000L,
            ),
        )
        val recipients = mapOf(
            "sBundleNew" to ShareRecipient(id = "f1", name = "Anna K."),
            "sFriendMid" to ShareRecipient(id = "f2", name = "Jan N."),
        )

        val grouped = groupSharesByVoucher(shares, vouchers, networks, recipients, now)

        assertEquals(2, grouped.size)
        // Oba bony miały najnowsze udostępnienie o createdAt = 300, tie-breaker po voucherId rosnąco
        assertEquals(listOf("v1", "v2"), grouped.map { it.voucherId })

        val g1 = grouped[0]
        assertEquals("Biedronka", g1.networkName)
        assertEquals("B", g1.letter)
        assertEquals("6,00 zł", g1.amount)
        assertEquals("2026-12-31", g1.expiryIso)
        assertEquals(2, g1.shares.size)
        assertEquals("sBundleNew", g1.shares[0].share.id)
        assertEquals("Anna K.", g1.shares[0].recipientName)
        assertEquals(2, g1.shares[0].shareVoucherCount)
        assertEquals("sLinkOld", g1.shares[1].share.id)
        assertNull(g1.shares[1].recipientName)
        assertEquals(1, g1.shares[1].shareVoucherCount)

        val g2 = grouped[1]
        assertEquals("Lidl", g2.networkName)
        assertEquals("12,50 zł", g2.amount)
        assertNull(g2.expiryIso)
        assertEquals(listOf("sBundleNew", "sFriendMid"), g2.shares.map { it.share.id })
    }

    @Test
    fun ignoresRevokedAndExpiredSharesAndDeduplicatesVoucherIdsInShare() {
        val shares = listOf(
            Share(
                id = "revoked",
                url = "u1",
                voucherIds = listOf("v1"),
                createdAt = 500L,
                expiresAt = now + 10_000L,
                revoked = true,
            ),
            Share(
                id = "expired",
                url = "u2",
                voucherIds = listOf("v1"),
                createdAt = 400L,
                expiresAt = now,
                revoked = false,
            ),
            Share(
                id = "active",
                url = "u3",
                voucherIds = listOf("v2", "v2"),
                createdAt = 200L,
                expiresAt = now + 1L,
            ),
        )

        val grouped = groupSharesByVoucher(shares, vouchers, networks, emptyMap(), now)

        assertEquals(1, grouped.size)
        assertEquals("v2", grouped.single().voucherId)
        assertEquals(1, grouped.single().shares.size)
        assertEquals(1, grouped.single().shares.single().shareVoucherCount)
    }

    @Test
    fun ordersGroupsByNewestShareDescendingAndProvidesFallbackForMissingVoucher() {
        val shares = listOf(
            Share(id = "sOld", url = "u1", voucherIds = listOf("v1"), createdAt = 100L, expiresAt = now + 500L),
            Share(id = "sNew", url = "u2", voucherIds = listOf("missing"), createdAt = 900L, expiresAt = now + 500L),
        )

        val grouped = groupSharesByVoucher(shares, vouchers, networks, emptyMap(), now)

        assertEquals(listOf("missing", "v1"), grouped.map { it.voucherId })
        assertEquals("Brak", grouped[0].networkName)
        assertEquals("?", grouped[0].letter)
        assertEquals("— zł", grouped[0].amount)
        assertTrue(grouped[0].shares.single().share.id == "sNew")
    }

    @Test
    fun countsUniqueActiveSharedVouchers() {
        val shares = listOf(
            Share(id = "s1", url = "u1", voucherIds = listOf("v1", "v2"), createdAt = 1L, expiresAt = now + 100L),
            Share(id = "s2", url = "u2", voucherIds = listOf("v1", "v3"), createdAt = 2L, expiresAt = now + 100L),
            Share(id = "sRev", url = "u3", voucherIds = listOf("v4"), createdAt = 3L, expiresAt = now + 100L, revoked = true),
            Share(id = "sExp", url = "u4", voucherIds = listOf("v5"), createdAt = 4L, expiresAt = now - 1L),
        )

        assertEquals(3, countUniqueActiveSharedVouchers(shares, now))
    }

    @Test
    fun filtersAddedReceivedVouchersImmediately() {
        val received = listOf(
            ReceivedShare(
                id = "r1",
                token = "t1",
                fromId = "f1",
                fromName = "Anna K.",
                vouchers = listOf(
                    ReceivedVoucher(id = "b1", networkId = "biedronka", amountGr = 500, expiry = null, used = false),
                    ReceivedVoucher(id = "b2", networkId = "lidl", amountGr = 600, expiry = null, used = false),
                ),
                createdAt = 1L,
                expiresAt = now + 100L,
            ),
            ReceivedShare(
                id = "r2",
                token = "t2",
                fromId = "f2",
                fromName = "Jan N.",
                vouchers = listOf(
                    ReceivedVoucher(id = "b3", networkId = "biedronka", amountGr = 700, expiry = null, used = false),
                ),
                createdAt = 2L,
                expiresAt = now + 100L,
            ),
        )

        val afterFirstAdd = filterVisibleReceivedShares(received, setOf("r1" to "b1"))
        assertEquals(2, afterFirstAdd.size)
        assertEquals(listOf("b2"), afterFirstAdd[0].vouchers.map { it.id })
        assertEquals(listOf("b3"), afterFirstAdd[1].vouchers.map { it.id })

        val afterSecondAdd = filterVisibleReceivedShares(received, setOf("r1" to "b1", "r1" to "b2"))
        assertEquals(listOf("r2"), afterSecondAdd.map { it.id })
    }
}
