package pl.kaucjuz.app

import kotlinx.serialization.json.*
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import pl.kaucjuz.app.data.recognition.Box
import pl.kaucjuz.app.data.recognition.GrayImage
import pl.kaucjuz.app.data.recognition.OcrLine
import pl.kaucjuz.app.data.recognition.PackageCounts
import pl.kaucjuz.app.data.recognition.VoucherFeatures
import pl.kaucjuz.app.data.recognition.VoucherField
import pl.kaucjuz.app.data.recognition.VoucherText
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.LocalDate
import java.util.Base64
import java.util.zip.GZIPInputStream

/** Kotlin musi liczyć to samo co Python, na którym uczyła się sieć (plik: python ml/trenuj.py wzorzec). */
class VoucherFeaturesTest {
    private val golden = GZIPInputStream(javaClass.getResourceAsStream("/wzorzec_bony.json.gz")!!)
        .bufferedReader().use { Json.parseToJsonElement(it.readText()).jsonObject }
    private val networks = golden["nazwy"]!!.jsonObject.mapValues { it.value.jsonPrimitive.content }

    private fun JsonObject.str(k: String) = this[k]!!.jsonPrimitive.content
    private fun JsonObject.floats(k: String): FloatArray {
        val b = ByteBuffer.wrap(Base64.getDecoder().decode(str(k))).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
        return FloatArray(b.remaining()).also { b.get(it) }
    }
    private fun JsonElement.box() = jsonArray.map { it.jsonPrimitive.double }.let { Box(it[0], it[1], it[2], it[3]) }

    @Test
    fun parserMatchesPython() {
        for (e in golden["teksty"]!!.jsonArray.map { it.jsonObject }) {
            val t = e.str("t")
            val amount = (e["kwota"] as? JsonArray)?.let { it[0].jsonPrimitive.int to it[1].jsonPrimitive.boolean }
            val date = (e["data"] as? JsonArray)?.let { it[0].jsonPrimitive.content to it[1].jsonPrimitive.boolean }
            assertEquals(t, amount, VoucherText.amount(t)?.let { it.value to it.corrected })
            assertEquals(t, date, VoucherText.date(t)?.let { it.value.toString() to it.corrected })
            assertEquals(t, e["dni"]!!.jsonPrimitive.intOrNull, VoucherText.days(t))
            val packages = (e["opakowania"] as? JsonArray)?.map { it.jsonPrimitive.content }
            val kinds = mapOf("CANS" to "puszki", "BOTTLES" to "butelki", "OTHER" to "opakowaniaInne")
            assertEquals(t, packages, VoucherText.packages(t)?.let {
                listOf(kinds.getValue(it.kind.name), "${it.count}", "${it.corrected}", "${it.valueGr != it.count * 50}")
            })
            assertEquals(t, e["placowka"]!!.jsonPrimitive.boolean, VoucherText.isStoreOnly(t))
            assertEquals(t, e["adres"]!!.jsonPrimitive.boolean, VoucherText.addressLine(listOf(t)) != null)
            assertEquals(t, e["znaki"]!!.jsonArray.map { it.jsonPrimitive.long }, VoucherFeatures.encode(t).toList())
        }
    }

    @Test
    fun featuresAndAssemblyMatchPython() {
        for (c in golden["przypadki"]!!.jsonArray.map { it.jsonObject }) {
            val all = c["linie"]!!.jsonArray.map { OcrLine(it.jsonObject.str("t"), it.jsonObject["b"]!!.box()) }
            val today = LocalDate.parse(c.str("dzis"))
            var lines = all
            if ("obraz" in c) {
                val raw = Base64.getDecoder().decode(c.str("obraz"))
                val image = GrayImage(FloatArray(raw.size) { (raw[it].toInt() and 255) / 255f }, c.str("w").toInt(), c.str("h").toInt())
                val x = VoucherFeatures.build(image, all, c["kod"]!!.takeIf { it !is JsonNull }?.box(), today)
                val crops = c.floats("W")
                assertArrayEquals(crops, x.crops.copyOf(crops.size), 2e-3f)
                assertArrayEquals(c.floats("G"), x.numbers, 1e-4f)
                assertArrayEquals(c.floats("M"), x.mask, 0f)
                assertArrayEquals(c.floats("H"), x.header, 2e-3f)
                assertEquals(c["Z"]!!.jsonArray.map { it.jsonPrimitive.long }, x.chars.toList())
                lines = x.lines
            }
            val store = c["sklep"]!!.jsonArray.map { it.jsonPrimitive.float }.toFloatArray()
            val r = VoucherFeatures.assemble(lines, all, c.floats("P"), store, networks, today)
            val extra = c["pola"]!!.jsonObject
            val counts = (extra["opakowania"] as? JsonObject)?.mapValues { it.value.jsonPrimitive.int }
            assertEquals(counts?.let { PackageCounts(it["puszki"], it["butelki"], it["opakowaniaInne"]) }, r.packages)
            assertEquals("tylkoPlacowka" in extra, r.storeOnly)
            assertEquals(extra["adres"]?.jsonPrimitive?.content, r.address)
            val f = extra.filterKeys { it != "opakowania" }.mapValues { it.value.jsonPrimitive.content }
            assertEquals(f["siec"], r.networkId)
            assertEquals(f["kwota"]?.toInt(), r.amountGr)
            assertEquals(f["dataWydania"], r.issueDate)
            assertEquals(f["termin"], r.expiry)
            val names = mapOf("siec" to VoucherField.NETWORK, "kwota" to VoucherField.AMOUNT, "dataWydania" to VoucherField.ISSUE_DATE, "termin" to VoucherField.EXPIRY,
                "opakowania" to VoucherField.PACKAGES, "adres" to VoucherField.ADDRESS)
            assertEquals(c["niepewne"]!!.jsonArray.map { names.getValue(it.jsonPrimitive.content) }.toSet(), r.uncertain)
        }
    }

    @Test
    fun expiryDaysOnlyWhenExpiryComesFromDays() {
        fun read(vararg texts: String, byNetwork: Boolean): Pair<String?, Int?> {
            val lines = texts.mapIndexed { i, t -> OcrLine(t, Box(0.0, i * 20.0, 200.0, i * 20.0 + 15)) }
            val p = FloatArray(lines.size * VoucherFeatures.CLASSES)
            if (byNetwork) {
                p[VoucherFeatures.ISSUE] = 1f
                p[VoucherFeatures.CLASSES + VoucherFeatures.EXPIRY] = 1f
            }
            val r = VoucherFeatures.assemble(lines, lines, p, FloatArray(VoucherFeatures.NETWORKS.size), networks, LocalDate.of(2026, 1, 10))
            return r.expiry to r.expiryDays
        }
        // raz z sieci neuronowej, raz z samych reguł
        for (byNetwork in listOf(true, false)) {
            assertEquals("2026-02-01" to 30, read("02.01.2026", "WAZNY 30 DNI", byNetwork = byNetwork))
            assertEquals("2026-12-31" to null, read("02.01.2026", "31.12.2026", "WAZNY 30 DNI", byNetwork = byNetwork))
        }
    }
}
