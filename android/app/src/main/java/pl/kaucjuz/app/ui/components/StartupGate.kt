package pl.kaucjuz.app.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay

/**
 * Ekran startowy (cold start):
 * Wyświetla animowany loader [KaucJuzLoader] na pełnym ekranie przez co najmniej 1200 ms,
 * a następnie płynnie przechodzi (crossfade 300 ms) do właściwej zawartości aplikacji.
 *
 * Wykorzystuje [rememberSaveable], aby uniknąć ponownego odtwarzania przy obrocie ekranu
 * lub odtworzeniu procesu w ramach tej samej sesji.
 */
@Composable
fun StartupGate(
    content: @Composable () -> Unit,
) {
    var isReady by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!isReady) {
            delay(1200L)
            isReady = true
        }
    }

    Crossfade(
        targetState = isReady,
        animationSpec = tween(durationMillis = 300),
        label = "StartupGateCrossfade",
        modifier = Modifier.fillMaxSize(),
    ) { ready ->
        if (ready) {
            content()
        } else {
            KaucJuzLoader(modifier = Modifier.fillMaxSize(), message = "Wczytuję portfel…")
        }
    }
}
