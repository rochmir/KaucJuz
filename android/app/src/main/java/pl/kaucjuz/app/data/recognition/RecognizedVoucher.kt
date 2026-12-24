package pl.kaucjuz.app.data.recognition

/** Pola formularza, które można odczytać ze zdjęcia bonu. */
enum class VoucherField { NETWORK, AMOUNT, ISSUE_DATE, EXPIRY, PACKAGES, STORE_ONLY, ADDRESS }

/** Liczba opakowań na bonie; [other] = bon nie rozdziela puszek i butelek. Liczniki się nie nakładają. */
data class PackageCounts(val cans: Int? = null, val bottles: Int? = null, val other: Int? = null)

/** Wynik rozpoznania bonu ze zdjęcia; daty w formacie ISO RRRR-MM-DD. */
data class RecognizedVoucher(
    val networkId: String? = null,
    val amountGr: Int? = null,
    val issueDate: String? = null,
    val expiry: String? = null,
    /** Ustawione, gdy [expiry] policzono z „ważny N dni”, a nie z wydrukowanej daty. */
    val expiryDays: Int? = null,
    val packages: PackageCounts? = null,
    /** Bon ważny tylko w placówce wydania; false = na zdjęciu nie ma takiej informacji. */
    val storeOnly: Boolean = false,
    /** Adres placówki; odczytywany tylko dla [storeOnly]. */
    val address: String? = null,
    val uncertain: Set<VoucherField> = emptySet(),
    /** Tylko w pamięci, dla zdjęcia do nauki; nie przechodzi do formularza. */
    val layout: VoucherLayout? = null,
)
