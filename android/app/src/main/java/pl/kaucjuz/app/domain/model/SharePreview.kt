package pl.kaucjuz.app.domain.model

/** Dane bonu z publicznego linku udostępnienia (do wstępnego wypełnienia formularza). */
data class SharedLinkVoucher(
    val id: String,
    val networkId: String? = null,
    val networkName: String = "Brak",
    val networkLetter: String = "?",
    val networkColor: String = "",
    val amountGr: Int? = null,
    val expiry: String? = null,
    val code: String?,
    val codeKind: CodeKind,
    val address: String?,
    val used: Boolean,
    val usedAt: Long?
)

data class SharePreview(
    val expiresAt: Long,
    val vouchers: List<SharedLinkVoucher>
)
