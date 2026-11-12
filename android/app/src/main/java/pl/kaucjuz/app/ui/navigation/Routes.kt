package pl.kaucjuz.app.ui.navigation

import android.net.Uri

/** Trasy nawigacji aplikacji. */
object Routes {
    const val LOGIN = "auth/login"
    const val REGISTER = "auth/register"
    const val WALLET = "wallet"
    const val STATS = "stats"
    const val SHARED = "shared"
    const val SETTINGS = "settings"
    const val PROFILE_COMPLETE = "profile/complete"
    const val PROFILE_EDIT = "profile/edit"
    const val SCAN = "scan"
    const val VOUCHER_FORM = "voucherForm"

    const val ARG_ID = "id"
    const val VOUCHER = "voucher/{$ARG_ID}"
    const val SHARE = "share/{$ARG_ID}"

    const val ARG_TOKEN = "token"
    const val ARG_BON_ID = "bonId"
    const val ADD_SHARED = "addShared/{$ARG_TOKEN}/{$ARG_BON_ID}"

    const val ARG_JOIN = "join"
    const val GROUP = "group"
    const val GROUP_ROUTE = "group?join={join}"
    const val ARG_INVITE = "invite"
    const val FRIENDS = "friends"
    const val FRIENDS_ROUTE = "friends?invite={invite}"
    const val SHARED_LIST = "sharedList"
    const val ARCHIVE = "archive"
    const val VERSION = "version"
    const val REPORTS = "reports"

    const val ARG_CODE = "code"
    const val ARG_CODE_TYPE = "codeType"
    const val ARG_SCAN_SUCCESS = "scanSuccess"
    const val ARG_SCAN_ATTEMPTED = "scanAttempted"

    const val VOUCHER_FORM_ROUTE = "voucherForm?code={code}&codeType={codeType}&scanSuccess={scanSuccess}&scanAttempted={scanAttempted}"

    fun voucher(id: String) = "voucher/$id"
    fun share(id: String) = "share/$id"
    fun addShared(token: String, bonId: String) = "addShared/${Uri.encode(token)}/${Uri.encode(bonId)}"
    fun groupJoin(code: String) = "group?join=${Uri.encode(code)}"
    fun friendInvite(code: String) = "friends?invite=${Uri.encode(code)}"

    fun voucherForm(
        code: String? = null,
        codeType: String? = null,
        scanSuccess: Boolean = false,
        scanAttempted: Boolean = false,
    ): String {
        val params = mutableListOf<String>()
        if (!code.isNullOrEmpty()) params.add("code=${Uri.encode(code)}")
        if (!codeType.isNullOrEmpty()) params.add("codeType=${Uri.encode(codeType)}")
        if (scanSuccess) params.add("scanSuccess=true")
        if (scanAttempted) params.add("scanAttempted=true")
        return if (params.isEmpty()) VOUCHER_FORM else "$VOUCHER_FORM?${params.joinToString("&")}"
    }
}
