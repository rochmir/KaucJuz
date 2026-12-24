package pl.kaucjuz.app.data.recognition

import java.time.LocalDate
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sqrt

/** Prostokąt w pikselach zdjęcia. */
data class Box(val left: Double, val top: Double, val right: Double, val bottom: Double) {
    val width get() = right - left
    val height get() = bottom - top
}

data class OcrLine(val text: String, val box: Box)

/** Zdjęcie w skali szarości, wartości 0..1. */
class GrayImage(val pixels: FloatArray, val width: Int, val height: Int)

/** Wejście sieci; kształty stałe, jak w ml/cechy.py. */
class VoucherInput(
    val lines: List<OcrLine>,
    val crops: FloatArray,
    val chars: LongArray,
    val numbers: FloatArray,
    val mask: FloatArray,
    val header: FloatArray,
)

/** Cechy wejściowe i składanie wyniku. Odpowiednik ml/cechy.py; każda zmiana musi trafić w oba miejsca. */
object VoucherFeatures {
    const val LINES = 64
    const val CHARS = 32
    const val CROP_H = 24
    const val CROP_W = 96
    const val HEADER = 96
    const val NUMBERS = 14
    const val CLASSES = 5

    /** Kolejność wyjść głowy sklepu (SIECI w ml/trenuj.py). */
    val NETWORKS = listOf("biedronka", "lidl", "kaufland", "spolem", "inna")

    private const val ALPHABET = "\u0000 0ABCDEFGHIJKLMNOPQRSTUVWXYZ.,:-/*%€"
    const val AMOUNT = 2
    const val ISSUE = 3
    const val EXPIRY = 4
    private const val SURE = 0.8
    const val MINIMUM = 0.4
    private const val LOGO_ONLY_MINIMUM = 0.75

    fun build(image: GrayImage, all: List<OcrLine>, code: Box?, today: LocalDate): VoucherInput {
        val lines = select(all)
        val anchor = code ?: anchorFromText(all)
        val crops = FloatArray(LINES * CROP_H * CROP_W)
        val chars = LongArray(LINES * CHARS)
        lines.forEachIndexed { i, line ->
            val m = .25 * line.box.height
            val b = line.box
            crop(image, Box(b.left - m, b.top - m, b.right + m, b.bottom + m), CROP_H, CROP_W).copyInto(crops, i * CROP_H * CROP_W)
            encode(line.text).copyInto(chars, i * CHARS)
        }
        val w = anchor.width
        return VoucherInput(
            lines = lines,
            crops = crops,
            chars = chars,
            numbers = numbers(lines, anchor, today).copyOf(LINES * NUMBERS),
            mask = FloatArray(LINES) { if (it < lines.size) 1f else 0f },
            header = crop(image, Box(anchor.left - .2 * w, anchor.top - 1.4 * w, anchor.right + .2 * w, anchor.top), HEADER, HEADER),
        )
    }

    /** Do LINES linii od góry; gdy jest ich więcej, najpierw te z wartością. */
    private fun select(all: List<OcrLine>): List<OcrLine> {
        val byTop = compareBy<IndexedValue<OcrLine>>({ it.value.box.top }, { it.index })
        return all.withIndex()
            .sortedWith(compareBy<IndexedValue<OcrLine>> { !hasValue(it.value.text) }.then(byTop))
            .take(LINES).sortedWith(byTop).map { it.value }
    }

    private fun hasValue(t: String) = VoucherText.amount(t) != null || VoucherText.date(t) != null || VoucherText.days(t) != null

    fun encode(text: String): LongArray {
        val u = VoucherText.fold(text)
        return LongArray(CHARS) { i ->
            when {
                i >= u.length -> 0L
                u[i] in '0'..'9' -> ALPHABET.indexOf('0').toLong()
                else -> ALPHABET.indexOf(u[i], 1).let { if (it < 0) ALPHABET.length else it }.toLong()
            }
        }
    }

    /** Bez kodu kreskowego: przybliżone miejsce kodu na podstawie linii tekstu. */
    private fun anchorFromText(lines: List<OcrLine>): Box {
        val centers = lines.map { (it.box.left + it.box.right) / 2 }.sorted()
        val n = centers.size
        val cx = (centers[(n - 1) / 2] + centers[n / 2]) / 2
        val w = max(40.0, .8 * (lines.maxOf { it.box.right } - lines.minOf { it.box.left }))
        val digits = lines.firstOrNull { l -> l.text.count { it.isDigit() } >= 12 }?.box
        val cy = if (digits != null) (digits.top + digits.bottom) / 2 - .15 * w else lines.minOf { it.box.top } + .5 * w
        return Box(cx - w / 2, cy - .17 * w, cx + w / 2, cy + .17 * w)
    }

    private fun numbers(lines: List<OcrLine>, anchor: Box, today: LocalDate): FloatArray {
        val w = max(anchor.width, 1.0)
        val amounts = lines.map { VoucherText.amount(it.text)?.value }
        val dates = lines.map { VoucherText.date(it.text)?.value }
        val known = dates.filterNotNull()
        val many = known.toSet().size > 1
        return lines.flatMapIndexed { i, line ->
            val b = line.box
            val a = amounts[i]
            val d = dates[i]
            fun flag(v: Boolean) = if (v) 1.0 else 0.0
            listOf(
                ((b.left + b.right) / 2 - (anchor.left + anchor.right) / 2) / w,
                ((b.top + b.bottom) / 2 - (anchor.top + anchor.bottom) / 2) / w,
                b.width / w,
                5 * b.height / w,
                flag(a != null), flag(d != null), flag(VoucherText.days(line.text) != null),
                flag(d != null && many && d == known.max()),
                flag(d != null && many && d == known.min()),
                flag(a != null && a == amounts.filterNotNull().max()),
                flag(a != null && amounts.count { it == a } > 1),
                line.text.count { it in '0'..'9' }.toDouble() / max(1, line.text.length),
                flag(d != null && d > today), flag(d != null && d <= today),
            ).map { it.coerceIn(-6.0, 6.0).toFloat() }
        }.toFloatArray()
    }

    /** Wycinek dwuliniowy, 3x3 próbki na piksel, znormalizowany; poza zdjęciem 0.5. */
    private fun crop(img: GrayImage, box: Box, h: Int, w: Int): FloatArray {
        val s = 3
        val out = DoubleArray(h * w)
        val xs = DoubleArray(w * s) { box.left + (it + .5) * box.width / (w * s) - .5 }
        for (r in 0 until h * s) {
            val y = box.top + (r + .5) * box.height / (h * s) - .5
            val yi = floor(y).toInt()
            val fy = y - yi
            for (c in 0 until w * s) {
                val xi = floor(xs[c]).toInt()
                val v = if (yi >= 0 && yi < img.height - 1 && xi >= 0 && xi < img.width - 1) {
                    val fx = xs[c] - xi
                    val p = yi * img.width + xi
                    val q = p + img.width
                    (img.pixels[p] * (1 - fy) + img.pixels[q] * fy) * (1 - fx) +
                        (img.pixels[p + 1] * (1 - fy) + img.pixels[q + 1] * fy) * fx
                } else {
                    .5
                }
                out[r / s * w + c / s] += v / (s * s)
            }
        }
        val mean = out.average()
        val std = sqrt(out.sumOf { (it - mean) * (it - mean) } / out.size)
        return FloatArray(out.size) { ((out[it] - mean) / (std + .05)).toFloat() }
    }

    /**
     * Składa pola bonu: wartości wyciąga parser, sieć wskazuje linię, a reguły są drugim głosem.
     * [probabilities]: linie x CLASSES, [networkProbabilities]: jak NETWORKS, [networks]: id -> nazwa.
     */
    fun assemble(
        lines: List<OcrLine>,
        all: List<OcrLine>,
        probabilities: FloatArray,
        networkProbabilities: FloatArray,
        networks: Map<String, String>,
        today: LocalDate,
    ): RecognizedVoucher {
        val uncertain = mutableSetOf<VoucherField>()

        fun <T : Any> best(cls: Int, parse: (String) -> T?): Pair<Float, T>? = lines.indices
            .mapNotNull { i -> parse(lines[i].text)?.let { probabilities[i * CLASSES + cls] to it } }
            .filter { it.first >= MINIMUM }
            .maxByOrNull { it.first }

        val foreign = VoucherText.isForeignCurrency(all.map { it.text })
        val amount = if (foreign) null else best(AMOUNT, VoucherText::amount)
        if (amount != null && (amount.first < SURE || amount.second.corrected)) uncertain += VoucherField.AMOUNT

        val issue = lines.indices
            .filter { !isUnderValidUntil(lines, it) }
            .mapNotNull { i -> VoucherText.date(lines[i].text)?.takeIf { it.value <= today }?.let { probabilities[i * CLASSES + ISSUE] to it } }
            .filter { it.first >= MINIMUM }
            .maxByOrNull { it.first }
        val issued = issue?.second?.value
        if (issue != null && (issue.first < SURE || issue.second.corrected)) uncertain += VoucherField.ISSUE_DATE

        var expiry: LocalDate? = null
        var expiryDays: Int? = null
        val printed = best(EXPIRY) { t -> VoucherText.date(t)?.takeIf { issued == null || it.value > issued } }
        if (printed != null) {
            expiry = printed.second.value
            if (printed.first < SURE || printed.second.corrected || (issued != null && expiry > issued.plusDays(400))) {
                uncertain += VoucherField.EXPIRY
            }
        } else if (issued != null) {
            val days = best(EXPIRY, VoucherText::days)
            if (days != null) {
                expiryDays = days.second
                expiry = issued.plusDays(days.second.toLong())
                if (days.first < SURE || VoucherField.ISSUE_DATE in uncertain) uncertain += VoucherField.EXPIRY
            }
        }

        val byName = VoucherText.network(all.map { it.text }, networks)
        val top = networkProbabilities.indices.maxBy { networkProbabilities[it] }
        val sure = networkProbabilities[top]
        val byLogo = NETWORKS[top].takeIf {
            // samo logo, bez nazwy w tekście: wyższy próg, bo nieznany sklep bywa podobny do znanego
            it != "inna" && sure >= (if (byName != null) MINIMUM else LOGO_ONLY_MINIMUM) && it in networks
        }
        if ((byName != null && byLogo != null && byName != byLogo && sure >= SURE) || (byName == null && byLogo != null && sure < SURE)) {
            uncertain += VoucherField.NETWORK
        }

        // Drugi głos: czego sieć nie znalazła, uzupełniają reguły, zawsze jako niepewne.
        val rules = rules(all, today)
        var amountGr = amount?.second?.value
        if (amountGr == null && !foreign && rules.amount != null) {
            amountGr = rules.amount
            uncertain += VoucherField.AMOUNT
        }
        var issueDate = issued
        if (issueDate == null && rules.issue != null && rules.issue != expiry && (expiry == null || rules.issue < expiry)) {
            issueDate = rules.issue
            uncertain += VoucherField.ISSUE_DATE
        }
        if (expiry == null && rules.expiry != null && (issueDate == null || rules.expiry > issueDate)) {
            expiry = rules.expiry
            expiryDays = rules.expiryDays
            uncertain += VoucherField.EXPIRY
        }
        val packageLines = all.mapNotNull { VoucherText.packages(it.text) }.filter { it.count > 0 }
        fun count(kind: VoucherText.PackageLine.Kind) = packageLines.filter { it.kind == kind }.sumOf { it.count }.takeIf { it > 0 }
        // Liczba opakowań jest pewna, gdy zgadza się z kwotą.
        if (packageLines.isNotEmpty() && (packageLines.any { it.corrected } || packageLines.sumOf { it.valueGr } != amountGr)) {
            uncertain += VoucherField.PACKAGES
        }
        val storeOnly = all.any { VoucherText.isStoreOnly(it.text) }
        val address = if (storeOnly) VoucherText.addressLine(all.map { it.text })?.let { all[it].text.trim() } else null
        if (address != null) uncertain += VoucherField.ADDRESS
        return RecognizedVoucher(
            networkId = byName ?: byLogo,
            amountGr = amountGr,
            issueDate = issueDate?.toString(),
            expiry = expiry?.toString(),
            expiryDays = expiryDays,
            packages = if (packageLines.isEmpty()) null else PackageCounts(
                cans = count(VoucherText.PackageLine.Kind.CANS),
                bottles = count(VoucherText.PackageLine.Kind.BOTTLES),
                other = count(VoucherText.PackageLine.Kind.OTHER),
            ),
            storeOnly = storeOnly,
            address = address,
            uncertain = uncertain,
        )
    }

    /** Data tuż pod „BON WAŻNY DO DNIA:” to zawsze termin, także na przeterminowanym bonie. */
    private fun isUnderValidUntil(lines: List<OcrLine>, i: Int) =
        i > 0 && "DODNIA" in VoucherText.fold(lines[i - 1].text).filterNot { it.isWhitespace() }

    private class Rules(val amount: Int?, val issue: LocalDate?, val expiry: LocalDate?, val expiryDays: Int? = null)

    private fun rules(lines: List<OcrLine>, today: LocalDate): Rules {
        val amount = lines.mapNotNull { l ->
            val u = VoucherText.fold(l.text)
            VoucherText.amount(l.text)?.let { (("SUMA" in u || "PLN" in u || "ZL" in u)) to it.value }
        }.maxWithOrNull(compareBy({ it.first }, { it.second }))?.second
        val dates = lines.mapNotNull { VoucherText.date(it.text)?.value }.distinct().sorted()
        val days = lines.filter { "TERAZ" !in VoucherText.fold(it.text) }.firstNotNullOfOrNull { VoucherText.days(it.text) }
        return when {
            dates.size > 1 -> Rules(amount, dates.first(), dates.last())
            dates.isEmpty() -> Rules(amount, null, null)
            dates[0] > today || lines.indices.any { VoucherText.date(lines[it].text) != null && isUnderValidUntil(lines, it) } ->
                Rules(amount, null, dates[0])
            else -> Rules(amount, dates[0], days?.let { dates[0].plusDays(it.toLong()) }, days)
        }
    }
}
