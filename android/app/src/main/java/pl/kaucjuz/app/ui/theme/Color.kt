package pl.kaucjuz.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Tokeny kolorów motywu „obieg” (nazwy jak w CSS demo: --tlo, --pow, --tusz ...). */
@Immutable
data class KaucColors(
    val isDark: Boolean,
    val tlo: Color,
    val pow: Color,
    val tusz: Color,
    val pom: Color,
    val linia: Color,
    val zielen: Color,
    val turkus: Color,
    val zielenTekst: Color,
    val mieta: Color,
    val slonce: Color,
    val sloncTlo: Color,
    val sloncTekst: Color,
    val koral: Color,
    val koralTlo: Color,
    val koralTekst: Color,
    val blekit: Color,
    val blekitTlo: Color,
    val blekitTekst: Color,
    /** Tekst na zieleni - zawsze tusz, także w trybie ciemnym. */
    val ink: Color,
    /** Kolor cienia kart. */
    val cien: Color,
)

val LightKaucColors = KaucColors(
    isDark = false,
    tlo = Color(0xFFF3F9F6),
    pow = Color(0xFFFFFFFF),
    tusz = Color(0xFF0C2419),
    pom = Color(0xFF587066),
    linia = Color(0xFFE2ECE7),
    zielen = Color(0xFF16D67A),
    turkus = Color(0xFF0FC7A0),
    zielenTekst = Color(0xFF007A47),
    mieta = Color(0xFFDDF9EB),
    slonce = Color(0xFFFFC22E),
    sloncTlo = Color(0xFFFFF3CF),
    sloncTekst = Color(0xFF8A5A00),
    koral = Color(0xFFFF5C5C),
    koralTlo = Color(0xFFFFE6E4),
    koralTekst = Color(0xFFC4202B),
    blekit = Color(0xFF2E7BFF),
    blekitTlo = Color(0xFFE3EEFF),
    blekitTekst = Color(0xFF1B5FD0),
    ink = Color(0xFF0C2419),
    cien = Color(0xFF0C2419),
)

val DarkKaucColors = KaucColors(
    isDark = true,
    tlo = Color(0xFF0B1712),
    pow = Color(0xFF14241C),
    tusz = Color(0xFFEFFAF4),
    pom = Color(0xFF9DB5A9),
    linia = Color(0xFF21362B),
    zielen = Color(0xFF16D67A),
    turkus = Color(0xFF0FC7A0),
    zielenTekst = Color(0xFF2BE58C),
    mieta = Color(0xFF123B29),
    slonce = Color(0xFFFFC22E),
    sloncTlo = Color(0x29FFCF5C), // rgba(255,207,92,.16)
    sloncTekst = Color(0xFFFFCF5C),
    koral = Color(0xFFFF5C5C),
    koralTlo = Color(0x29FF8A80), // rgba(255,138,128,.16)
    koralTekst = Color(0xFFFF8A80),
    blekit = Color(0xFF2E7BFF),
    blekitTlo = Color(0x297AB0FF), // rgba(122,176,255,.16)
    blekitTekst = Color(0xFF7AB0FF),
    ink = Color(0xFF0C2419),
    cien = Color.Black,
)

/** Kolory marek sieci (awatary) z CSS demo. */
object NetworkColors {
    val Biedronka = Color(0xFFE30613)
    val Lidl = Color(0xFF0050AA)
    val Kaufland = Color(0xFFE10915)
    val Zabka = Color(0xFF00843D)
    val Auchan = Color(0xFFD2232A)
}

/**
 * Bezpiecznie parsuje kolor szesnastkowy sieci (np. "#E30613") na Compose [Color].
 * W razie błędu zwraca neutralny kolor zastępczy (#587066).
 */
fun parseNetworkColor(colorHex: String?): Color {
    if (colorHex.isNullOrBlank()) return Color(0xFF587066)
    return try {
        Color(android.graphics.Color.parseColor(colorHex.trim()))
    } catch (_: Exception) {
        Color(0xFF587066)
    }
}

