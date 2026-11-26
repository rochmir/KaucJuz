package pl.kaucjuz.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import pl.kaucjuz.app.ui.theme.KaucTheme
import pl.kaucjuz.app.ui.theme.Lato
import kotlin.math.sqrt

/**
 * Animacja ładowania KaucJuż: dwie strzałki logo krążące po ramce z napisem w środku.
 * Adaptacja wzorca z animacji prezentacji / demo.js (.d-ladow).
 */
@Composable
fun KaucJuzLoader(
    modifier: Modifier = Modifier,
    message: String = "Odczytuję bon…",
    containerColor: Color = KaucTheme.colors.tlo,
    textColor: Color? = null,
) {
    val c = KaucTheme.colors
    val kolorRamki = c.zielen
    val isDark = containerColor == Color.Transparent || containerColor.alpha < 0.9f
    val kolorNapisu = textColor ?: if (isDark) Color.White else c.tusz
    val kolorKomunikatu = textColor ?: if (isDark) Color.White.copy(alpha = 0.9f) else c.pom

    val geometria = remember { GeometriaLogo() }

    val infiniteTransition = rememberInfiniteTransition(label = "kaucjuz_loader_loop")
    val progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "arrow_progress",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(containerColor)
            .semantics {
                contentDescription = message
                liveRegion = LiveRegionMode.Polite
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .aspectRatio(GeometriaLogo.SZEROKOSC / GeometriaLogo.WYSOKOSC),
            ) {
                val przesuniecie = progress * geometria.polowaObwodu

                Canvas(modifier = Modifier.fillMaxSize()) {
                    scale(scale = size.width / GeometriaLogo.SZEROKOSC, pivot = Offset.Zero) {
                        rysujStrzalke(geometria, przesuniecie, geometria.dlugoscStrzalki, kolorRamki)
                        rysujStrzalke(
                            geometria,
                            przesuniecie + geometria.polowaObwodu,
                            geometria.dlugoscStrzalki,
                            kolorRamki,
                        )
                    }
                }

                // Napis w środku logo: "Kauc" (tusz) + "Już" (zieleń)
                val rozmiar = with(LocalDensity.current) { (maxWidth * (22f / GeometriaLogo.SZEROKOSC)).toSp() }
                val stylNapisu = TextStyle(
                    fontFamily = Lato,
                    fontWeight = FontWeight.Black,
                    fontSize = rozmiar,
                    letterSpacing = (-0.3f / 22f).em,
                )

                Row(
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = kolorNapisu)) { append("Kauc") }
                            withStyle(SpanStyle(color = kolorRamki)) { append("Już") }
                        },
                        style = stylNapisu,
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = message,
                color = kolorKomunikatu,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            )
        }
    }
}

private class GeometriaLogo {
    companion object {
        const val SZEROKOSC = 128f
        const val WYSOKOSC = 60f
        const val GRUBOSC = 4.2f
        const val PROMIEN = 7f
        const val DLUGOSC_GROTU = GRUBOSC * 2.5f
        const val WYSOKOSC_GROTU = GRUBOSC * 2.7f
        const val ZAKLAD = 0.25f
    }

    private val m = GRUBOSC / 2f
    private val pad = (WYSOKOSC_GROTU - GRUBOSC) / 2f
    private val x0 = m + pad
    private val x1 = SZEROKOSC - m - pad
    private val y0 = m + pad
    private val y1 = WYSOKOSC - m - pad
    private val przerwa = SZEROKOSC * 0.07f
    private val startPaska = SZEROKOSC * 0.40f + przerwa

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
    val obwod: Float = pomiar.length
    val polowaObwodu: Float = obwod / 2f
    val dlugoscStrzalki: Float = polowaObwodu - przerwa

    val pasek = Path()
    val grot = Path()
}

private fun GeometriaLogo.zawin(s: Float): Float {
    val r = s % obwod
    return if (r < 0f) r + obwod else r
}

private fun DrawScope.rysujStrzalke(g: GeometriaLogo, ogon: Float, dl: Float, kolor: Color) {
    if (dl <= 0.01f) return
    val dlGrotu = GeometriaLogo.DLUGOSC_GROTU
    val wysGrotu = GeometriaLogo.WYSOKOSC_GROTU
    val dlPaska = dl - dlGrotu

    if (dlPaska > 0.01f) {
        val od = g.zawin(ogon)
        val doo = od + minOf(dlPaska + GeometriaLogo.ZAKLAD, dl)
        g.pasek.reset()
        if (doo <= g.obwod) {
            g.pomiar.getSegment(od, doo, g.pasek, true)
        } else {
            g.pomiar.getSegment(od, g.obwod, g.pasek, true)
            g.pomiar.getSegment(0f, doo - g.obwod, g.pasek, false)
        }
        drawPath(
            path = g.pasek,
            color = kolor,
            style = Stroke(width = GeometriaLogo.GRUBOSC, cap = StrokeCap.Butt, join = StrokeJoin.Round),
        )
    }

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
