package pl.kaucjuz.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/** Krycie kodu po wykorzystaniu – to samo co dawne .alpha(0.12f) na ekranie bonu. */
const val USED_CODE_ALPHA = 0.12f

/**
 * Kod bonu po wykorzystaniu: treść płynnie blednie do [USED_CODE_ALPHA] (~900 ms),
 * a na niej pojawia się [overlay] (napis „Wykorzystany”) z lekkim powiększeniem.
 * Gdy [dissolved] = true od pierwszej kompozycji – stan końcowy bez animacji.
 * Animatable respektuje systemową skalę animacji (0 = natychmiast).
 */
@Composable
fun DissolvingContent(
    dissolved: Boolean,
    modifier: Modifier = Modifier,
    overlay: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(if (dissolved) 1f else 0f) }
    LaunchedEffect(dissolved) {
        if (dissolved) progress.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        else progress.snapTo(0f)
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(Modifier.graphicsLayer { alpha = 1f - (1f - USED_CODE_ALPHA) * progress.value }) {
            content()
        }
        if (overlay != null && progress.value > 0f) {
            // Napis wchodzi w drugiej połowie animacji, gdy kod już wyraźnie zbladł.
            val p = ((progress.value - 0.4f) / 0.6f).coerceIn(0f, 1f)
            Box(Modifier.graphicsLayer { alpha = p; scaleX = 0.85f + 0.15f * p; scaleY = scaleX }) {
                overlay()
            }
        }
    }
}
