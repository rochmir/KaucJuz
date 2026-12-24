package pl.kaucjuz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.kaucjuz.app.data.recognition.Box
import pl.kaucjuz.app.data.recognition.OcrLine
import pl.kaucjuz.app.data.recognition.PackageCounts
import pl.kaucjuz.app.data.recognition.VoucherFeatures
import pl.kaucjuz.app.data.recognition.VoucherLayout
import pl.kaucjuz.app.data.training.TrainingMetadata

class VoucherLayoutTest {
    private val lines = listOf("BIEDRONKA", "SUMA PLN 6,00", "01.11.2026", "31.12.2026", "5901234123457")
        .mapIndexed { i, t -> OcrLine(t, Box(100.0, 100.0 + 100 * i, 500.0, 140.0 + 100 * i)) }

    /** Sieć wskazuje: linia 1 = kwota, 2 = data wydania, 3 = termin. */
    private val probabilities = FloatArray(VoucherFeatures.LINES * VoucherFeatures.CLASSES).also {
        it[1 * VoucherFeatures.CLASSES + VoucherFeatures.AMOUNT] = .9f
        it[2 * VoucherFeatures.CLASSES + VoucherFeatures.ISSUE] = .9f
        it[3 * VoucherFeatures.CLASSES + VoucherFeatures.EXPIRY] = .9f
    }
    private val code = Box(-20.0, 700.0, 1010.0, 900.0)
    private fun layout(l: List<OcrLine> = lines) =
        VoucherLayout(l, probabilities, code, mapOf("biedronka" to "Biedronka", "lidl" to "Lidl"), 1000, 1000, 0)

    /** Numer linii, w której leży ramka. */
    private fun VoucherLayout.lineOf(network: String, amount: Int, issue: String?, expiry: String) =
        boxes(TrainingMetadata(network, amount, expiry, issue)).filter { it.field != "kod" }.associate { it.field to ((it.y * 1000 - 90) / 100).toInt() }

    @Test
    fun confirmedValuesGetTheirLines() = assertEquals(
        mapOf("siec" to 0, "kwota" to 1, "dataWydania" to 2, "termin" to 3),
        layout().lineOf("biedronka", 600, "2026-11-01", "2026-12-31"),
    )

    @Test
    fun correctedValues() {
        // zamienione daty: ramki idą za wartością, nie za pomyłką sieci
        assertEquals(mapOf("siec" to 0, "kwota" to 1, "dataWydania" to 3, "termin" to 2), layout().lineOf("biedronka", 600, "2026-12-31", "2026-11-01"))
        // kwoty 6,50 OCR nie odczytał: zostaje linia wskazana przez sieć; inny sklep i puste daty bez ramek
        assertEquals(mapOf("kwota" to 1), layout().lineOf("lidl", 650, null, ""))
        assertEquals(emptyMap<String, Int>(), layout().lineOf("", 0, null, ""))
    }

    @Test
    fun expiryFromDays() {
        val l = lines.toMutableList().also { it[3] = it[3].copy(text = "WAZNY 100 DNI") }
        assertEquals(3, layout(l).lineOf("biedronka", 600, "2026-11-01", "2027-02-09")["termin"])
    }

    @Test
    fun packagesAddressAndStoreOnly() {
        val texts = listOf("ul. Zebrzydowicka 67, 44-210 Rybnik", "8x Puszka 4.00", "2x But. plastikowa 1.00", "wyłącznie w sklepie", "Biedronka")
        val l = lines.mapIndexed { i, line -> line.copy(text = texts[i]) }
        val empty = TrainingMetadata("", 0, "")
        assertEquals(listOf("kod"), layout(l).boxes(empty).map { it.field })
        val boxes = layout(l).boxes(empty.copy(packages = PackageCounts(8, 2), address = "ul. Zebrzydowicka 67", storeOnly = true)).associateBy { it.field }
        assertEquals(setOf("kod", "opakowania", "adres", "tylkoPlacowka"), boxes.keys)
        val p = boxes.getValue("opakowania") // obejmuje obie linie: 200..340
        assertTrue(p.y in .18..0.2 && p.y + p.h in .34..0.36)
    }

    @Test
    fun boxesStayInsidePhotoAndHeaderHasNoCode() {
        val boxes = layout().boxes(TrainingMetadata("biedronka", 600, "2026-12-31", "2026-11-01"))
        assertEquals(5, boxes.size)
        assertTrue(boxes.all { it.x >= 0 && it.y >= 0 && it.w > 0 && it.h > 0 && it.x + it.w <= 1 + 1e-9 && it.y + it.h <= 1 + 1e-9 })
        val json = TrainingMetadata("biedronka", 600, "2026-12-31", "2026-11-01", boxes = boxes).toJson()
        assertFalse(json.contains("5901234123457"))
        assertNotNull(TrainingMetadata.encodeHeader(json))
    }
}
