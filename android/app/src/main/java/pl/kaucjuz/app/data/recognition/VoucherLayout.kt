package pl.kaucjuz.app.data.recognition

import pl.kaucjuz.app.data.training.TrainingMetadata
import java.time.LocalDate
import kotlin.math.roundToInt

/** Ramka pola we współrzędnych względnych 0-1 (lewy górny róg + rozmiar), jak `pola` w docs/api-0.3.md. */
data class FieldBox(val field: String, val x: Double, val y: Double, val w: Double, val h: Double)

/**
 * Położenie odczytanych linii na zdjęciu obróconym o [rotation] względem oryginału.
 * Zostaje w pamięci telefonu: linie zawierają numer bonu, wysyłane są tylko ramki z [boxes].
 */
class VoucherLayout(
    private val lines: List<OcrLine>,
    private val probabilities: FloatArray,
    private val code: Box?,
    private val networks: Map<String, String>,
    private val width: Int,
    private val height: Int,
    val rotation: Int,
) {
    /**
     * Ramki dla wartości zatwierdzonych przez użytkownika: linia z tą wartością, a gdy OCR jej nie odczytał
     * (użytkownik ją poprawił), linia wskazana przez sieć. Pole puste w formularzu nie dostaje ramki.
     */
    fun boxes(confirmed: TrainingMetadata): List<FieldBox> {
        val (network, amountGr, expiry) = confirmed
        val issued = confirmed.issueDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        fun date(i: Int) = VoucherText.date(lines[i].text)?.value
        fun days(i: Int) = VoucherText.days(lines[i].text)
        fun best(cls: Int, matches: (Int) -> Boolean) =
            lines.indices.filter(matches).maxByOrNull { probability(it, cls) }

        val store = lines.indices.firstOrNull { VoucherText.network(listOf(lines[it].text), networks) == network }
        val exact = mapOf(
            VoucherFeatures.AMOUNT to best(VoucherFeatures.AMOUNT) { VoucherText.amount(lines[it].text)?.value == amountGr },
            VoucherFeatures.ISSUE to best(VoucherFeatures.ISSUE) { issued != null && date(it) == issued },
            VoucherFeatures.EXPIRY to (
                best(VoucherFeatures.EXPIRY) { date(it)?.toString() == expiry }
                    ?: best(VoucherFeatures.EXPIRY) { i -> days(i)?.let { issued?.plusDays(it.toLong()).toString() } == expiry }
                ),
        )
        fun line(cls: Int, filled: Boolean, hasValue: (Int) -> Boolean): Box? {
            if (!filled) return null
            val i = exact[cls] ?: best(cls) { it !in exact.values && hasValue(it) && probability(it, cls) >= VoucherFeatures.MINIMUM }
            return i?.let { lines[it].box }
        }
        return listOfNotNull(
            relative("siec", store?.let { lines[it].box }),
            relative("kwota", line(VoucherFeatures.AMOUNT, amountGr > 0) { VoucherText.amount(lines[it].text) != null }),
            relative("dataWydania", line(VoucherFeatures.ISSUE, issued != null) { date(it) != null }),
            relative("termin", line(VoucherFeatures.EXPIRY, expiry.isNotBlank()) { date(it) != null || days(it) != null }),
            relative("kod", code),
            relative("opakowania", if (confirmed.packages == PackageCounts()) null else packagesBox()),
            relative("adres", if (confirmed.address.isNullOrBlank()) null else VoucherText.addressLine(lines.map { it.text })?.let { lines[it].box }),
            relative("tylkoPlacowka", if (!confirmed.storeOnly) null else lines.firstOrNull { VoucherText.isStoreOnly(it.text) }?.box),
        )
    }

    /** Jedna ramka na wszystkie linie opakowań. */
    private fun packagesBox(): Box? = lines.filter { VoucherText.packages(it.text) != null }.map { it.box }
        .reduceOrNull { a, b -> Box(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom)) }

    private fun probability(line: Int, cls: Int) = probabilities[line * VoucherFeatures.CLASSES + cls]

    /** Margines jak w wycinkach dla sieci; całe 1/10000, żeby x + w nie przekroczyło 1. */
    private fun relative(field: String, box: Box?): FieldBox? {
        if (box == null) return null
        val m = when (field) {
            "kod" -> 0.0
            "opakowania" -> .1 * box.height // kilka linii naraz
            else -> .25 * box.height
        }
        fun scale(v: Double, size: Int) = (v / size * 10000).roundToInt().coerceIn(0, 10000)
        val x = scale(box.left - m, width)
        val y = scale(box.top - m, height)
        val w = scale(box.right + m, width) - x
        val h = scale(box.bottom + m, height) - y
        return if (w > 0 && h > 0) FieldBox(field, x / 1e4, y / 1e4, w / 1e4, h / 1e4) else null
    }
}
