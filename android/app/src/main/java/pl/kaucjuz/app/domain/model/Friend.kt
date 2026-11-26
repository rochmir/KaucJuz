package pl.kaucjuz.app.domain.model

data class Friend(
    val id: String,
    val name: String,
    val since: Long,
    /** Kiedy ostatnio wysłano mu bon (null = jeszcze nie). */
    val lastSentAt: Long?
)

data class FriendInvite(
    val code: String,
    val url: String,
    val expiresAt: Long
)

data class ReceivedVoucher(
    val id: String,
    val networkId: String? = null,
    val amountGr: Int? = null,
    val expiry: String? = null,
    val used: Boolean
)

/** Udostępnienie bonów skierowane do mnie przez znajomego. */
data class ReceivedShare(
    val id: String,
    val token: String,
    val fromId: String,
    val fromName: String,
    val vouchers: List<ReceivedVoucher>,
    val createdAt: Long,
    val expiresAt: Long
)

/** Odbiorca udostępnienia („dla: Anna K.”). */
data class ShareRecipient(val id: String, val name: String)
