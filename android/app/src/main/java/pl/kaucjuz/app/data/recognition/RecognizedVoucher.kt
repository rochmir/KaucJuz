package pl.kaucjuz.app.data.recognition

/** Pola formularza, które można odczytać ze zdjęcia bonu. */
enum class VoucherField { NETWORK, AMOUNT, ISSUE_DATE, EXPIRY }

/** Wynik rozpoznania bonu ze zdjęcia; daty w formacie ISO RRRR-MM-DD. */
data class RecognizedVoucher(
    val networkId: String? = null,
    val amountGr: Int? = null,
    val issueDate: String? = null,
    val expiry: String? = null,
    val uncertain: Set<VoucherField> = emptySet(),
    /** Tylko w pamięci, dla zdjęcia do nauki; nie przechodzi do formularza. */
    val layout: VoucherLayout? = null,
)
