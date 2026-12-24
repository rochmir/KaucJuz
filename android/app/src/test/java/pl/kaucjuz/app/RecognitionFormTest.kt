package pl.kaucjuz.app

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.kaucjuz.app.data.recognition.PackageCounts
import pl.kaucjuz.app.data.recognition.PhotoScan
import pl.kaucjuz.app.data.recognition.RecognizedVoucher
import pl.kaucjuz.app.data.recognition.VoucherField
import pl.kaucjuz.app.domain.model.Network
import pl.kaucjuz.app.ui.navigation.Routes
import pl.kaucjuz.app.ui.screens.voucherform.VoucherFormUiState
import pl.kaucjuz.app.ui.screens.voucherform.withPhoto
import pl.kaucjuz.app.util.Money

class RecognitionFormTest {

    private val lidl = Network(id = "lidl", name = "Lidl", letter = "L", color = "#0050AA")
    private val photo = RecognizedVoucher("lidl", 650, "2026-01-02", "2026-12-31", uncertain = setOf(VoucherField.AMOUNT, VoucherField.EXPIRY))
    private val reading = VoucherFormUiState(networks = listOf(lidl), isReadingPhoto = true)

    @Test
    fun `odczyt wypelnia nietkniete pola`() {
        val s = reading.withPhoto(photo)
        assertEquals(lidl, s.selectedNetwork)
        assertEquals("6,50", s.amountText)
        assertEquals(650, s.amountGr)
        assertEquals("2026-01-02", s.issueDateIso)
        assertEquals("2026-12-31", s.expiryIso)
        assertEquals(photo.uncertain, s.uncertainFields)
        assertTrue(s.isFilledFromPhoto)
        assertFalse(s.isReadingPhoto)
    }

    @Test
    fun `odczyt nie rusza pol uzytkownika ani zapisywanego bonu`() {
        // kwota wpisana, data wydania celowo wyczyszczona
        val s = reading.copy(amountText = "7", amountGr = 700, touchedFields = setOf(VoucherField.AMOUNT, VoucherField.ISSUE_DATE)).withPhoto(photo)
        assertEquals(700, s.amountGr)
        assertEquals("", s.issueDateIso)
        assertEquals(setOf(VoucherField.EXPIRY), s.uncertainFields)
        assertEquals("", reading.copy(isSaving = true).withPhoto(photo).amountText)
        assertEquals(reading.copy(isReadingPhoto = false), reading.withPhoto(null))
    }

    @Test
    fun `odczyt wypelnia opakowania, przelacznik i adres`() {
        val s = reading.withPhoto(
            photo.copy(
                packages = PackageCounts(cans = 3, bottles = 2),
                storeOnly = true,
                address = "ul. Długa 1",
                uncertain = setOf(VoucherField.PACKAGES, VoucherField.ADDRESS),
            ),
        )
        assertEquals("3", s.cansText)
        assertEquals("2", s.bottlesText)
        assertEquals("", s.otherText)
        assertEquals(5, s.packagesTotal)
        assertTrue(s.storeOnly)
        assertEquals("ul. Długa 1", s.address)
        assertEquals(setOf(VoucherField.PACKAGES, VoucherField.ADDRESS), s.uncertainFields)
    }

    @Test
    fun `odczyt nie rusza opakowan ani wylaczonego przelacznika`() {
        val s = reading.copy(
            cansText = "7",
            storeOnlyChoice = false,
            touchedFields = setOf(VoucherField.PACKAGES, VoucherField.STORE_ONLY),
        ).withPhoto(photo.copy(packages = PackageCounts(bottles = 2), storeOnly = true, address = "ul. Długa 1"))
        assertEquals("7", s.cansText)
        assertEquals("", s.bottlesText)
        assertFalse(s.storeOnly)
        assertEquals("", s.address)
    }

    @Test
    fun `przelacznik domyslnie idzie za siecia`() {
        val onlyHere = lidl.copy(id = "inna", onlyIssuingStore = true)
        assertFalse(VoucherFormUiState(selectedNetwork = lidl).storeOnly)
        assertTrue(VoucherFormUiState(selectedNetwork = onlyHere).storeOnly)
        assertFalse(VoucherFormUiState(selectedNetwork = onlyHere, storeOnlyChoice = false).storeOnly)
        // zdjęcie bez takiej informacji nie wyłącza domyślnego „tak”
        assertTrue(reading.copy(networks = listOf(onlyHere)).withPhoto(photo.copy(networkId = "inna")).storeOnly)
    }

    @Test
    fun `liczba dni uzytkownika liczy sie od odczytanej daty wydania`() {
        val s = reading.copy(isDaysMode = true, daysText = "30", expiryIso = "2099-01-01", touchedFields = setOf(VoucherField.EXPIRY)).withPhoto(photo)
        assertEquals("2026-02-01", s.expiryIso)
    }

    @Test
    fun `termin z liczby dni trafia do rubryki liczba dni`() {
        val inDays = photo.copy(expiry = "2026-02-01", expiryDays = 30)
        val s = reading.withPhoto(inDays)
        assertTrue(s.isDaysMode)
        assertEquals("30", s.daysText)
        assertEquals("2026-02-01", s.expiryIso)
        assertFalse(reading.withPhoto(photo).isDaysMode)
        // data wydania użytkownika wygrywa z odczytaną
        val ownDate = reading.copy(issueDateIso = "2026-01-10", touchedFields = setOf(VoucherField.ISSUE_DATE)).withPhoto(inDays)
        assertEquals("2026-02-09", ownDate.expiryIso)
        // termin użytkownika zostaje
        val ownExpiry = reading.copy(expiryIso = "2099-01-01", touchedFields = setOf(VoucherField.EXPIRY)).withPhoto(inDays)
        assertFalse(ownExpiry.isDaysMode)
        assertEquals("2099-01-01", ownExpiry.expiryIso)
    }

    @Test
    fun `nowy bon jest domyslnie osobisty`() = assertFalse(VoucherFormUiState().family)

    @Test
    fun `zdjecie wychodzi raz i tylko ze swojego skanu`() = runBlocking {
        val sent = mutableListOf<String>()
        val dropped = mutableListOf<String>()
        fun CoroutineScope.scan(name: String, read: CompletableDeferred<RecognizedVoucher?>) =
            PhotoScan(this, { read.await() }, { "$name ${it?.networkId}" }, { p: String -> dropped += p })

        coroutineScope { // zapis przed końcem odczytu: zdjęcie i tak wychodzi z odczytem, późniejsze odrzucenie nic nie robi
            val read = CompletableDeferred<RecognizedVoucher?>()
            val a = scan("a", read)
            a.codeRead(true)
            a.commit { sent += it }
            a.discard()
            read.complete(photo)
        }
        coroutineScope { // porzucony przed końcem odczytu
            val read = CompletableDeferred<RecognizedVoucher?>()
            val b = scan("b", read)
            b.codeRead(true)
            b.discard()
            b.commit { sent += it }
            read.complete(photo)
        }
        coroutineScope { // bez kodu na zdjęciu
            val c = scan("c", CompletableDeferred(photo))
            c.codeRead(false)
            c.commit { sent += it }
        }
        coroutineScope { // błąd odczytu nie blokuje zdjęcia
            val d = PhotoScan(this, { error("x") }, { "d ${it?.networkId}" }, { p: String -> dropped += p })
            d.codeRead(true)
            d.commit { sent += it }
        }
        assertEquals(listOf("a lidl", "d null"), sent)
        assertEquals(listOf("b lidl"), dropped)
    }

    @Test
    fun `tekst kwoty w formularzu daje te sama kwote`() {
        assertEquals("6", Money.formatInput(600))
        assertEquals("6,50", Money.formatInput(650))
        assertEquals("0,05", Money.formatInput(5))
        assertEquals("", Money.formatInput(null))
        listOf(5, 600, 650, 50000).forEach {
            assertEquals(it, Money.parseToGrosze(Money.formatInput(it)))
        }
    }

    @Test
    fun `trasa formularza niesie identyfikator skanu`() {
        assertEquals("voucherForm?scanAttempted=true&scanId=abc", Routes.voucherForm(scanAttempted = true, scanId = "abc"))
        assertTrue(Routes.VOUCHER_FORM_ROUTE.contains("${Routes.ARG_SCAN_ID}={${Routes.ARG_SCAN_ID}}"))
    }
}
