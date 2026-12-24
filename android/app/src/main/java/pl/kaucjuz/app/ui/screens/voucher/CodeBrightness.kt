package pl.kaucjuz.app.ui.screens.voucher

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Gainmap
import android.os.Build
import android.view.Display
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/** Najwyższe rozjaśnienie bieli; poniżej tej wartości biel ma tyle, ile ekran akurat daje. */
private const val MAX_BOOST = 8f

/** Przy słabszym rozjaśnieniu samego kodu lepiej widać go na całym jasnym ekranie. */
private const val MIN_BOOST = 2f

/**
 * Jasny kod do zeskanowania: na ekranie HDR (Android 14+) świeci tylko panel z [hdrWhite],
 * a gdzie to niemożliwe – cały ekran na pełnej jasności. Po wyjściu wraca poprzedni stan okna.
 */
@Composable
fun BrightCode() {
    val view = LocalView.current
    val window = remember(view) { view.context.findActivity()?.window } ?: return
    val display = view.display
    var wholeScreen by remember(window) { mutableStateOf(!supportsHdr(display)) }

    DisposableEffect(window, wholeScreen) {
        fun setBrightness(value: Float) {
            window.attributes = window.attributes.apply { screenBrightness = value }
        }
        if (wholeScreen) {
            val old = window.attributes.screenBrightness
            setBrightness(1f)
            onDispose { setBrightness(old) }
        } else {
            val old = window.colorMode
            window.colorMode = ActivityInfo.COLOR_MODE_HDR
            onDispose { window.colorMode = old }
        }
    }

    if (!wholeScreen && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        LaunchedEffect(window) {
            // Ekran zgłasza HDR, ale daje za mały zapas jasności (np. oszczędzanie baterii)
            val boosted = withTimeoutOrNull(1_500) {
                while (display.hdrSdrRatio < MIN_BOOST) delay(100)
            }
            if (boosted == null) wholeScreen = true
        }
    }
}

private fun supportsHdr(display: Display?): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
        display != null && display.isHdr && display.isHdrSdrRatioAvailable

/** Rozjaśnia biel obrazu w oknie HDR (czerń zostaje czarna); w zwykłym oknie nic nie zmienia. */
fun ImageBitmap.withHdrWhite(): ImageBitmap = apply {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        asAndroidBitmap().gainmap = Gainmap(whiteBitmap()).apply {
            setRatioMax(MAX_BOOST, MAX_BOOST, MAX_BOOST)
            displayRatioForFullHdr = MAX_BOOST
            // zero, żeby czerń nie zszarzała
            setEpsilonSdr(0f, 0f, 0f)
            setEpsilonHdr(0f, 0f, 0f)
        }
    }
}

/** Białe tło całego panelu z kodem, razem z marginesem ciszy – ta sama biel co w kodzie. */
fun Modifier.hdrWhite(): Modifier = drawBehind {
    drawImage(hdrWhiteImage, dstSize = IntSize(size.width.toInt() + 1, size.height.toInt() + 1))
}

private val hdrWhiteImage by lazy { whiteBitmap().asImageBitmap().withHdrWhite() }

private fun whiteBitmap(): Bitmap =
    Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }

private fun Context.findActivity(): Activity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
