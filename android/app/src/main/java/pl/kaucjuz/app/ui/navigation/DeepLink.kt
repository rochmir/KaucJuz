package pl.kaucjuz.app.ui.navigation

import android.net.Uri
import pl.kaucjuz.app.BuildConfig

/** Link otwarty spoza aplikacji, czekający na obsłużenie po zalogowaniu i uzupełnieniu profilu. */
sealed interface PendingLink {
    /** https://kaucjuz.pl/dodaj/<token>/<bonId> lub https://kaucjuz.pl/dodaj/<token> */
    data class AddShared(val token: String, val bonId: String = "") : PendingLink

    /** https://kaucjuz.pl/g/<KOD> */
    data class JoinGroup(val code: String) : PendingLink

    /** https://kaucjuz.pl/z/<KOD> */
    data class AddFriend(val code: String) : PendingLink
}

private val apiHost: String? = runCatching { Uri.parse(BuildConfig.API_URL).host }.getOrNull()

private fun isAcceptedHost(host: String?): Boolean {
    if (host == null) return false
    val h = host.lowercase()
    return h == "kaucjuz.pl" || h == "www.kaucjuz.pl" || (BuildConfig.DEBUG && h == apiHost?.lowercase())
}

private val TOKEN_RE = Regex("^[A-Za-z0-9_-]{16,64}$")
private val BON_ID_RE = Regex("^[0-9a-f-]{36}$")
private val CODE_RE = Regex("^[A-Za-z0-9]{1,16}$")

fun parseDeepLink(uri: Uri?): PendingLink? {
    if (uri == null) return null
    return parseDeepLinkParts(uri.scheme, uri.host, uri.pathSegments)
}

/** Parser właściwy (przyjmuje już rozłożony adres). */
fun parseDeepLinkParts(scheme: String?, host: String?, segments: List<String>): PendingLink? {
    val s = scheme?.lowercase()
    if (s != "https" && !(BuildConfig.DEBUG && s == "http")) return null
    if (!isAcceptedHost(host)) return null
    return when {
        segments.size == 2 && segments[0] == "dodaj" && TOKEN_RE.matches(segments[1]) ->
            PendingLink.AddShared(segments[1], "")
        segments.size == 3 && segments[0] == "dodaj" &&
            TOKEN_RE.matches(segments[1]) && BON_ID_RE.matches(segments[2]) ->
            PendingLink.AddShared(segments[1], segments[2])
        segments.size == 2 && segments[0] == "g" && CODE_RE.matches(segments[1]) ->
            PendingLink.JoinGroup(segments[1].uppercase())
        segments.size == 2 && segments[0] == "z" && CODE_RE.matches(segments[1]) ->
            PendingLink.AddFriend(segments[1].uppercase())
        else -> null
    }
}
