// KaucJuż – animacja ładowania aplikacji (Jetpack Compose, Material 3, minSdk 26).
// UWAGA: ten plik NIE był kompilowany (nie ma jeszcze projektu Android ani kompilatora Kotlina);
// wzorzec ruchu i geometria są sprawdzone w animacja_ladowania.html, a wywołania API Compose
// ograniczono do stabilnych, podstawowych. Pakiet jest tymczasowy.
package pl.kaucjuz.ui.loader

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sqrt

/**
 * Animacja ładowania: dwie strzałki logo krążą po ramce, po czym znika, gdy dane są gotowe.
 *
 * Co się dzieje:
 *  1. Wejście (650 ms): strzałki rosną od ogona do pełnej długości, groty wędrują przed nimi
 *     na miejsce; napis „Kauc” pojawia się i unosi lekko, z opóźnieniem 250 ms,
 *     a „Już” wskakuje chwilę później (600 ms, 520 ms): skala 0,82 → 1,08 → 1 (moment „już!”).
 *  2. Pętla: obie strzałki jadą zgodnie z ruchem wskazówek zegara o pół obwodu ramki
 *     (1100 ms, krzywa cubic-bezier(.65, 0, .35, 1)), pauza 180 ms na pełnym logo, i od nowa.
 *     Logo jest symetryczne środkowo, więc po połowie okrążenia wygląda dokładnie jak na starcie.
 *     Napis stoi w miejscu.
 *  3. Wyjście: gdy [isReady] jest prawdą, wyjście zaczyna się dopiero po lądowaniu bieżącego
 *     ruchu (nigdy w jego trakcie): lekki puls skali 1 → 1,04 → 1, potem zanik 250 ms
 *     i wywołanie [onFinished].
 *
 * Loader nie opóźnia aplikacji: nie ma wymuszonych dodatkowych okrążeń. Jeśli dane są gotowe
 * już w trakcie wejścia, wyjście zaczyna się zaraz po wejściu.
 *
 * Ograniczony ruch: gdy systemowa skala animacji (ANIMATOR_DURATION_SCALE) wynosi 0, logo jest
 * nieruchome: prosty zanik/pojawienie, bez pętli.
 *
 * Użycie (z androidx.core:core-splashscreen; ekran systemowy od API 26 pokazuje statyczną
 * ikonę, a po nim ten composable; `isReady` pochodzi z prawdziwego pierwszego odczytu z Room):
 *
 * ```
 * class MainActivity : ComponentActivity() {
 *     override fun onCreate(savedInstanceState: Bundle?) {
 *         installSplashScreen()               // systemowy ekran startowy: statyczna ikona
 *         super.onCreate(savedInstanceState)
 *         setContent { KaucJuzApp() }
 *     }
 * }
 *
 * class StartViewModel(repo: BonyRepository) : ViewModel() {
 *     // pierwsza emisja z Room = dane gotowe (Flow<List<Bon>> z DAO)
 *     val gotowe: StateFlow<Boolean> = repo.obserwujBony()
 *         .map { true }
 *         .stateIn(viewModelScope, SharingStarted.Eagerly, false)
 * }
 *
 * @Composable
 * fun KaucJuzApp(vm: StartViewModel = viewModel()) {
 *     val gotowe by vm.gotowe.collectAsState()
 *     var loaderWidoczny by remember { mutableStateOf(true) }
 *     Box(Modifier.fillMaxSize()) {
 *         EkranPortfela()                      // składa się pod spodem, loader go nie wstrzymuje
 *         if (loaderWidoczny) {
 *             KaucJuzLoader(
 *                 isReady = gotowe,
 *                 onFinished = { loaderWidoczny = false },
 *                 modifier = Modifier.fillMaxSize(),
 *             )
 *         }
 *     }
 * }
 * ```
 *
 * @param isReady czy dane startowe są gotowe (można zakończyć animację po lądowaniu).
 * @param onFinished wywoływane raz, po zaniku; tu usuwamy loader z ekranu.
 * @param modifier najlepiej `Modifier.fillMaxSize()`: loader rysuje własne tło i znika razem z nim.
 * @param fontFamily rodzina czcionki napisu (Lato); gdy `null`, czcionka domyślna z wagą Black.
 */
@Composable
fun KaucJuzLoader(
    isReady: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    fontFamily: FontFamily? = null,
) {
    val ciemny = isSystemInDarkTheme()
    val kolorTla = if (ciemny) Color(0xFF0B1712) else Color(0xFFF3F9F6)
    val kolorRamki = if (ciemny) Color(0xFF16D67A) else Color(0xFF009E5A)
    val kolorNapisu = if (ciemny) Color(0xFFFFFFFF) else Color(0xFF0C2419)

    // Skala animacji z ustawień dla programistów (0 = animacje wyłączone).
    val context = LocalContext.current
    val ograniczonyRuch = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }

    // Najnowsze wartości widzi długo żyjący LaunchedEffect bez jego restartu.
    val gotowe = rememberUpdatedState(isReady)
    val koniec = rememberUpdatedState(onFinished)

    val geometria = remember { GeometriaLogo() }

    // Stan animacji (wszystko w jednostkach 0..1 albo w jednostkach logo).
    val wejscie = remember { Animatable(if (ograniczonyRuch) 1f else 0f) }   // długość strzałek: 0..1
    val napis = remember { Animatable(if (ograniczonyRuch) 1f else 0f) }     // krycie i uniesienie „Kauc”
    val juz = remember { Animatable(if (ograniczonyRuch) 1f else 0f) }       // „Już”: postęp 0..1 (sprężynka)
    val przesuniecie = remember { Animatable(0f) }                           // 0..pół obwodu
    val skalaWyjscia = remember { Animatable(1f) }
    val krycie = remember { Animatable(if (ograniczonyRuch) 0f else 1f) }    // krycie całego loadera

    LaunchedEffect(Unit) {
        if (ograniczonyRuch) {
            // Bez ruchu: pojawienie, czekanie na dane, zanik. Żadnej pętli (przy skali 0
            // nieskończona pętla kręciłaby się bez przerwy).
            krycie.animateTo(1f, tween(durationMillis = 250))
            snapshotFlow { gotowe.value }.first { it }
            krycie.animateTo(0f, tween(durationMillis = 250))
            koniec.value.invoke()
            return@LaunchedEffect
        }

        // 1. Wejście: strzałki rosną od ogona, napis z opóźnieniem 250 ms.
        coroutineScope {
            launch { wejscie.animateTo(1f, tween(durationMillis = 650, easing = ZwolnienieWyjscia)) }
            launch {
                delay(250)
                napis.animateTo(1f, tween(durationMillis = 400, easing = ZwolnienieWyjscia))
            }
            launch {
                delay(600)
                juz.animateTo(1f, tween(durationMillis = 520, easing = LinearEasing))
            }
        }

        // 2. Pętla: pół okrążenia, pauza na dokładnym logo; po lądowaniu sprawdzamy gotowość.
        //    Pierwszy ruch w ogóle się nie zaczyna, jeśli dane były gotowe już w trakcie wejścia.
        while (!gotowe.value) {
            przesuniecie.snapTo(0f)
            przesuniecie.animateTo(geometria.polowaObwodu, tween(durationMillis = 1100, easing = PrzejscieRuchu))
            // Koniec ruchu = logo wygląda jak na starcie, więc można wyjść bez skoku.
            // Gotowość w pauzie kończy ją od razu, bez czekania do końca 180 ms.
            withTimeoutOrNull(180L) { snapshotFlow { gotowe.value }.first { it } }
        }

        // 3. Wyjście: puls i zanik. Przesunięcie stoi na lądowisku (pół obwodu = ten sam obraz).
        skalaWyjscia.animateTo(1.04f, tween(durationMillis = 100))
        skalaWyjscia.animateTo(1f, tween(durationMillis = 100))
        krycie.animateTo(0f, tween(durationMillis = 250))
        koniec.value.invoke()
    }

    Box(
        modifier = modifier
            .graphicsLayer { alpha = krycie.value }
            .background(kolorTla)
            .semantics {
                contentDescription = "Ładowanie aplikacji KaucJuż"
                liveRegion = LiveRegionMode.Polite
            },
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth(0.6f)
                .aspectRatio(GeometriaLogo.SZEROKOSC / GeometriaLogo.WYSOKOSC)
                .graphicsLayer {
                    scaleX = skalaWyjscia.value
                    scaleY = skalaWyjscia.value
                },
        ) {
            val szerokoscPx = with(LocalDensity.current) { maxWidth.toPx() }

            Canvas(modifier = Modifier.fillMaxSize()) {
                // Rysujemy w jednostkach logo (128 × 60), skalując do szerokości pola.
                scale(scale = size.width / GeometriaLogo.SZEROKOSC, pivot = Offset.Zero) {
                    val dl = geometria.dlugoscStrzalki * wejscie.value
                    // Ogon strzałki A leży w odległości `przesuniecie` od początku prowadnicy,
                    // strzałki B o pół obwodu dalej (symetria środkowa logo).
                    rysujStrzalke(geometria, przesuniecie.value, dl, kolorRamki)
                    rysujStrzalke(geometria, przesuniecie.value + geometria.polowaObwodu, dl, kolorRamki)
                }
            }

            // Napis: Lato Black, 22/128 szerokości logo, stoi w miejscu. „Kauc” wchodzi z lekkim
            // uniesieniem, „Już” (zieleń marki) wskakuje później ze sprężynką 0,82 → 1,08 → 1.
            val rozmiar = with(LocalDensity.current) { (maxWidth * (22f / GeometriaLogo.SZEROKOSC)).toSp() }
            val jednostka = szerokoscPx / GeometriaLogo.SZEROKOSC
            val stylNapisu = TextStyle(
                fontFamily = fontFamily,
                fontWeight = FontWeight.Black,
                fontSize = rozmiar,
                letterSpacing = (-0.3f / 22f).em,   // jak tracking: -0.3pt przy 22pt w logo_src.typ
            )
            // Jeden AnnotatedString w dwóch kolorach jest tu opisem dla czytników i dla pomiaru;
            // rysujemy go jako dwa człony, żeby „Już” mogło mieć własną skalę i krycie.
            val kauc = buildAnnotatedString { withStyle(SpanStyle(color = kolorNapisu)) { append("Kauc") } }
            val juzTekst = buildAnnotatedString { withStyle(SpanStyle(color = kolorRamki)) { append("Już") } }
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clearAndSetSemantics { },   // opis czyta kontener, nie napis osobno
            ) {
                Text(
                    text = kauc,
                    style = stylNapisu,
                    modifier = Modifier.graphicsLayer {
                        alpha = napis.value
                        translationY = (1f - napis.value) * 2.5f * jednostka
                    },
                )
                Text(
                    text = juzTekst,
                    style = stylNapisu,
                    modifier = Modifier.graphicsLayer {
                        val j = juz.value
                        val skala = SkalaJuz(j)
                        alpha = (j / 0.35f).coerceIn(0f, 1f)
                        scaleX = skala
                        scaleY = skala
                        transformOrigin = TransformOrigin(0.5f, 0.75f)
                        translationY = (1f - ZwolnienieWyjscia.transform(j)) * 3f * jednostka
                    },
                )
            }
        }
    }
}

// Krzywe ruchu: ease-out dla wejścia, ease-in-out dla pół okrążenia (jak w wersji HTML).
private val ZwolnienieWyjscia = CubicBezierEasing(0.215f, 0.61f, 0.355f, 1f)
/** Sprężynka „Już”: 0,82 → 1,08 (ease-out, pierwsze 60%) → 1,0 (cosinusowo); j to postęp 0..1. Jak w wersji HTML. */
private fun SkalaJuz(j: Float): Float =
    if (j < 0.6f) 0.82f + 0.26f * ZwolnienieWyjscia.transform(j / 0.6f)
    else 1.08f - 0.08f * (0.5f - 0.5f * cos(PI.toFloat() * (j - 0.6f) / 0.4f))

private val PrzejscieRuchu = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)

/**
 * Geometria logo w jednostkach logo (pole 128 × 60), przepisana z `petla()` w assets/logo_src.typ.
 * Jedna zamknięta prowadnica zgodna z ruchem wskazówek zegara, zaczyna się na górnym pasku
 * w punkcie (topBarStart, y0). Rogi to krzywe kwadratowe ze sterowaniem w rogu, jak w źródle.
 */
private class GeometriaLogo {
    companion object {
        const val SZEROKOSC = 128f
        const val WYSOKOSC = 60f
        const val GRUBOSC = 4.2f            // t
        const val PROMIEN = 7f              // r
        const val DLUGOSC_GROTU = GRUBOSC * 2.5f
        const val WYSOKOSC_GROTU = GRUBOSC * 2.7f
        const val ZAKLAD = 0.25f            // pasek lekko wchodzi pod grot, by na zakrętach nie było szczeliny
    }

    // Marginesy ramki (grot wystaje poza linię, stąd pad).
    private val m = GRUBOSC / 2f
    private val pad = (WYSOKOSC_GROTU - GRUBOSC) / 2f
    private val x0 = m + pad
    private val x1 = SZEROKOSC - m - pad
    private val y0 = m + pad
    private val y1 = WYSOKOSC - m - pad
    private val przerwa = SZEROKOSC * 0.07f
    private val startPaska = SZEROKOSC * 0.40f + przerwa   // topBarStart

    val prowadnica: Path = Path().apply {
        moveTo(startPaska, y0)
        lineTo(x1 - PROMIEN, y0)
        quadraticTo(x1, y0, x1, y0 + PROMIEN)
        lineTo(x1, y1 - PROMIEN)
        quadraticTo(x1, y1, x1 - PROMIEN, y1)
        lineTo(x0 + PROMIEN, y1)
        quadraticTo(x0, y1, x0, y1 - PROMIEN)
        lineTo(x0, y0 + PROMIEN)
        quadraticTo(x0, y0, x0 + PROMIEN, y0)
        close()
    }

    val pomiar: PathMeasure = PathMeasure().apply { setPath(prowadnica, true) }

    /** Obwód prowadnicy (P). */
    val obwod: Float = pomiar.length

    /** Pół obwodu: przesunięcie obu strzałek o tyle odwzorowuje logo na samo siebie. */
    val polowaObwodu: Float = obwod / 2f

    /** Długość jednej strzałki od ogona do czubka grotu: P/2 minus przerwa. */
    val dlugoscStrzalki: Float = polowaObwodu - przerwa

    // Bufory używane przy rysowaniu, żeby nie alokować w każdej klatce.
    val pasek = Path()
    val grot = Path()
}

/** Odległość s sprowadzona do zakresu [0, P) (zawinięcie poza koniec prowadnicy). */
private fun GeometriaLogo.zawin(s: Float): Float {
    val r = s % obwod
    return if (r < 0f) r + obwod else r
}

/**
 * Jedna strzałka: pasek to łuk prowadnicy o stałej długości od ogona `ogon`, grot siedzi na jego
 * przednim końcu (czubek w `ogon + dl`). Podstawa i czubek grotu leżą na prowadnicy, więc grot
 * skręca razem z linią na zakrętach. Zawinięcie poza koniec to dwa wywołania getSegment.
 */
private fun DrawScope.rysujStrzalke(g: GeometriaLogo, ogon: Float, dl: Float, kolor: Color) {
    if (dl <= 0.01f) return
    // Przy wejściu grot rośnie razem ze strzałką, żeby nie wystawał przed początek.
    val k = minOf(1f, dl / GeometriaLogo.DLUGOSC_GROTU)
    val dlGrotu = GeometriaLogo.DLUGOSC_GROTU * k
    val wysGrotu = GeometriaLogo.WYSOKOSC_GROTU * k
    val dlPaska = dl - dlGrotu

    if (dlPaska > 0.01f) {
        val od = g.zawin(ogon)
        val doo = od + minOf(dlPaska + GeometriaLogo.ZAKLAD, dl)
        g.pasek.reset()
        if (doo <= g.obwod) {
            g.pomiar.getSegment(od, doo, g.pasek, true)
        } else {
            // pasek przechodzi przez początek prowadnicy: dwa kawałki
            g.pomiar.getSegment(od, g.obwod, g.pasek, true)
            g.pomiar.getSegment(0f, doo - g.obwod, g.pasek, false)   // bez moveTo: linia bez szwu
        }
        drawPath(
            path = g.pasek,
            color = kolor,
            style = Stroke(width = GeometriaLogo.GRUBOSC, cap = StrokeCap.Butt, join = StrokeJoin.Round),
        )
    }

    // Grot: cięciwa od podstawy do czubka wyznacza kierunek, prostopadła wyznacza szerokość.
    val czubek = g.pomiar.getPosition(g.zawin(ogon + dl))
    val podstawa = g.pomiar.getPosition(g.zawin(ogon + dl - dlGrotu))
    val dx = czubek.x - podstawa.x
    val dy = czubek.y - podstawa.y
    val dlugosc = sqrt(dx * dx + dy * dy).coerceAtLeast(0.0001f)
    val nx = -dy / dlugosc * wysGrotu / 2f
    val ny = dx / dlugosc * wysGrotu / 2f
    g.grot.reset()
    g.grot.moveTo(czubek.x, czubek.y)
    g.grot.lineTo(podstawa.x + nx, podstawa.y + ny)
    g.grot.lineTo(podstawa.x - nx, podstawa.y - ny)
    g.grot.close()
    drawPath(path = g.grot, color = kolor, style = Fill)
}
