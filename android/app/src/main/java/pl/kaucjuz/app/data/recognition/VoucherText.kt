package pl.kaucjuz.app.data.recognition

import java.text.Normalizer
import java.time.LocalDate
import java.util.Locale
import kotlin.math.min

/**
 * Parser wartości z linii OCR. Te same reguły co ml/cechy.py (na nich uczyła się sieć),
 * zgodności pilnuje VoucherFeaturesTest.
 */
object VoucherText {
    /** Odczytana wartość; [corrected] = trzeba było poprawić znaki, więc pole jest niepewne. */
    data class Parsed<T>(val value: T, val corrected: Boolean)

    private val MARKS = Regex("\\p{Mn}+")
    private val SPACES = Regex("\\s")
    private val MONTHS = listOf("STY", "LUT", "MAR", "KWI", "MAJ", "CZE", "LIP", "SIE", "WRZ", "PAZ", "LIS", "GRU")
    private val DIGITS = mapOf(
        'O' to '0', 'Q' to '0', 'D' to '0', 'I' to '1', 'L' to '1', 'Z' to '2', 'S' to '5', 'G' to '6', 'E' to '6', 'B' to '8',
    )

    private val AMOUNT = Regex("(?<![0-9.,])([0-9]{1,3}) ?[.,]{1,2} ?([0-9SO]{2})(?![0-9])(?! ?[.,:-] ?[0-9])")
    private val ISO = Regex("(20[0-9]{2})[-.,]([0-9]{2})[-.,]([0-9]{2})")
    private val DMY = Regex("([0-9]{2})[-.,]([0-9]{2})[-.,](20[0-9]{2})")
    private val MONTH_NAME = Regex("([0-9O]{2})-?([A-Z]{3,4})-?(2[0O]2[0-9OQDILZSGEB])")
    private val DAYS = Regex("(?<![0-9])([0-9][0-9O]{1,2}) ?C?DN[IL1]")
    private val FOREIGN = Regex("€|\\bEUR\\b")
    private val WORD = Regex("[A-Z0-9]+")

    /** Wielkie litery bez znaków diakrytycznych. */
    fun fold(text: String): String =
        Normalizer.normalize(text.replace('ł', 'l').replace('Ł', 'L'), Normalizer.Form.NFD)
            .replace(MARKS, "").uppercase(Locale.ROOT)

    private fun digits(s: String) = s.map { DIGITS[it] ?: it }.joinToString("")

    /** Kwota w groszach; euro i godzina przy dacie to nie kwota. */
    fun amount(text: String): Parsed<Int>? {
        val u = fold(text)
        if ("€" in u || "EUR" in u || date(text) != null) return null
        val (zl, gr) = AMOUNT.findAll(u).lastOrNull()?.destructured ?: return null
        val value = zl.toInt() * 100 + digits(gr).toInt()
        return if (value in 1..50000) Parsed(value, digits(gr) != gr) else null
    }

    /** Bon w euro: suma bywa powtórzona bez znaku waluty, więc żadna kwota z niego nie jest w PLN. */
    fun isForeignCurrency(texts: List<String>): Boolean = texts.any { FOREIGN.containsMatchIn(fold(it)) }

    private fun month(raw: String): Pair<Int, Boolean>? {
        val s = raw.replace("LJ", "U").replace("IJ", "U")
        if (s.length != 3) return null
        val distances = MONTHS.map { m -> m.indices.count { m[it] != s[it] } }
        val best = distances.min()
        return if (best <= 1 && distances.count { it == best } == 1) distances.indexOf(best) + 1 to (best > 0) else null
    }

    fun date(text: String): Parsed<LocalDate>? {
        val u = fold(text).replace(SPACES, "")
        val candidates = sequence {
            ISO.findAll(u).forEach { val (y, m, d) = it.destructured; yield(Parsed(Triple(y, m, d), false)) }
            DMY.findAll(u).forEach { val (d, m, y) = it.destructured; yield(Parsed(Triple(y, m, d), false)) }
            MONTH_NAME.findAll(u).forEach {
                val (d, m, y) = it.destructured
                val name = month(m) ?: return@forEach
                yield(Parsed(Triple(digits(y), name.first.toString(), digits(d)), name.second || digits(y) != y || digits(d) != d))
            }
        }
        return candidates.firstNotNullOfOrNull { c ->
            val (y, m, d) = c.value
            runCatching { LocalDate.of(y.toInt(), m.toInt(), d.toInt()) }.getOrNull()
                ?.takeIf { it.year in 2025..2035 }?.let { Parsed(it, c.corrected) }
        }
    }

    /** „ważny 100 dni”. */
    fun days(text: String): Int? =
        DAYS.find(fold(text))?.let { digits(it.groupValues[1]).toInt() }?.takeIf { it in 7..730 }

    private val PACKAGES = Regex("^[^0-9A-Z]*([0-9OQILZSB]{1,3})[X*%]?([0-9]{8}|[0-9][.,][0-9]{2})?(PU+[SZ]|BU[TI]|PET|OPAK)")
    private val STORE_ONLY = Regex("WYL[A-Z]{3,6}EWSKLEPIE|ZREALI[A-Z]{3,6}WKASIESKL")
    private val POSTCODE = Regex("(?<![0-9-])[0-9]{2}-[0-9]{3} ?[A-Z]")
    private val STREET = Regex("(?<![A-Z])[UA]L[. ]+[A-Z]{3}.*[0-9]")

    /** Siedziby Biedronki, Lidla, Aldi i Kauflandu: to nie adres sklepu. */
    private val HEAD_OFFICE = Regex("62-025|62-080|41-506|50-541|ZNIWNA|POZNANSKA 48")

    /** Linia opakowań „8x Puszka 4,00”; [valueGr]: kaucja 0,50 zł, bez kaucji 0,10 zł. */
    data class PackageLine(val kind: Kind, val count: Int, val corrected: Boolean, val valueGr: Int) {
        enum class Kind { CANS, BOTTLES, OTHER }
    }

    fun packages(text: String): PackageLine? {
        val u = fold(text).replace(SPACES, "")
        val match = PACKAGES.find(u) ?: return null
        val raw = match.groupValues[1]
        val count = digits(raw).toInt()
        val kind = when (match.groupValues[3].take(2)) {
            "PU" -> PackageLine.Kind.CANS
            "OP" -> PackageLine.Kind.OTHER
            else -> PackageLine.Kind.BOTTLES
        }
        return PackageLine(kind, count, digits(raw) != raw, count * if ("BEZ" in u) 10 else 50)
    }

    /** „wyłącznie w sklepie, w którym był wydany”, „zrealizować w kasie sklepu”; nie „wyłącznie raz” ani „wymienić w kasie sklepu”. */
    fun isStoreOnly(text: String): Boolean = STORE_ONLY.containsMatchIn(fold(text).filter { it in 'A'..'Z' })

    /** Indeks linii z adresem sklepu: kod pocztowy, a gdy go brak, ulica. */
    fun addressLine(texts: List<String>): Int? {
        val folded = texts.map(::fold)
        return listOf(POSTCODE, STREET).firstNotNullOfOrNull { r ->
            folded.indexOfFirst { r.containsMatchIn(it) && !HEAD_OFFICE.containsMatchIn(it) }.takeIf { it >= 0 }
        }
    }

    /** Sieć po nazwie w tekście (1 błąd na 6 liter). [networks]: id -> nazwa. */
    fun network(texts: List<String>, networks: Map<String, String>): String? {
        val patterns = networks.filterKeys { it != "inna" }.map { (id, name) -> fold(name) to id }.toMutableList()
        if ("biedronka" in networks) patterns += "JERONIMO" to "biedronka"
        var best: Pair<Int, String>? = null
        for (text in texts) for (word in WORD.findAll(fold(text))) for ((pattern, id) in patterns) {
            val k = distance(word.value, pattern)
            if (k <= pattern.length / 6 && (best == null || k < best.first)) best = k to id
        }
        return best?.second
    }

    private fun distance(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val next = IntArray(b.length + 1)
            next[0] = i
            for (j in 1..b.length) {
                next[j] = min(min(prev[j] + 1, next[j - 1] + 1), prev[j - 1] + if (a[i - 1] != b[j - 1]) 1 else 0)
            }
            prev = next
        }
        return prev[b.length]
    }
}
