package pl.kaucjuz.app.domain.model

/** Dane bonu z publicznego linku udostępnienia (do wstępnego wypełnienia formularza). */
data class SharedLinkVoucher(
    val id: String,
    val networkId: String,
    val networkName: String,
    val networkLetter: String,
    val networkColor: String,
    val amountGr: Int,
    val expiry: String,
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
