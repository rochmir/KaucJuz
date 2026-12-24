package pl.kaucjuz.app.util

object Money {
    const val MIN_GROSZE = 1
    const val MAX_GROSZE = 50000

    /**
     * Formatuje kwotę w groszach na tekst z polskim symbolem waluty, np. 600 -> "6,00 zł".
     */
    fun format(grosze: Int): String {
        val zl = grosze / 100
        val gr = kotlin.math.abs(grosze % 100)
        return "%d,%02d zł".format(zl, gr)
    }

    /**
     * Formatuje kwotę w groszach na tekst ("6,00 zł") lub "— zł" w przypadku braku kwoty (null).
     */
    fun format(grosze: Int?): String {
        if (grosze == null) return "— zł"
        return format(grosze.toInt())
    }

    /** Kwota w postaci do pola formularza, np. 600 -> "6", 650 -> "6,50"; null -> "". */
    fun formatInput(grosze: Int?): String {
        if (grosze == null) return ""
        val zl = grosze / 100
        val rem = grosze % 100
        return if (rem == 0) "$zl" else "%d,%02d".format(zl, rem)
    }

    /**
     * Parsuje wpisany przez użytkownika ciąg znaków na kwotę w groszach.
     * Akceptuje m.in.: "6,5", "6.50", "6", "0,5", "0.05".
     * Zwraca null przy błędzie formatu lub gdy kwota wykracza poza zakres 1–50000 gr (0,01 zł – 500,00 zł).
     */
    fun parseToGrosze(text: String): Int? {
        val trimmed = text.trim()
            .removeSuffix("zł")
            .removeSuffix("zl")
            .removeSuffix("PLN")
            .trim()
        if (trimmed.isEmpty()) return null

        val normalized = trimmed.replace(',', '.')
        val parts = normalized.split('.')

        val totalGrosze = when (parts.size) {
            1 -> {
                // Tylko część całkowita w złotych, np. "6"
                val zlPart = parts[0]
                if (zlPart.isEmpty() || !zlPart.all { it.isDigit() }) return null
                val zl = zlPart.toLongOrNull() ?: return null
                if (zl > 500) return null
                zl * 100
            }
            2 -> {
                // Część całkowita i ułamkowa, np. "6.5", "6.50", "0.50", ".50"
                val zlPart = if (parts[0].isEmpty()) "0" else parts[0]
                if (!zlPart.all { it.isDigit() }) return null
                val zl = zlPart.toLongOrNull() ?: return null
                if (zl > 500) return null

                val grPart = parts[1]
                if (grPart.isEmpty() || grPart.length > 2 || !grPart.all { it.isDigit() }) return null

                val gr = if (grPart.length == 1) {
                    (grPart + "0").toLong()
                } else {
                    grPart.toLong()
                }
                zl * 100 + gr
            }
            else -> return null
        }

        return if (totalGrosze in MIN_GROSZE..MAX_GROSZE) totalGrosze.toInt() else null
    }
}

/** Formatuje grosze na czytelny tekst, np. 600 -> "6,00 zł" lub "— zł" gdy null. */
fun formatGrosze(grosze: Int?): String = Money.format(grosze)

/** Parsuje wprowadzony tekst kwoty (np. "6,5", "6.50") na grosze lub null przy błędzie (zakres 1–50000). */
fun parseKwotaDoGroszy(text: String): Int? = Money.parseToGrosze(text)
