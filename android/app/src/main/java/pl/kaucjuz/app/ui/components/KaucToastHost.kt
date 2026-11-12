package pl.kaucjuz.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.kaucjuz.app.ui.theme.KaucShapes
import pl.kaucjuz.app.ui.theme.KaucTheme

val LocalToastHostState = staticCompositionLocalOf<SnackbarHostState> {
    error("No SnackbarHostState provided")
}

/**
 * Komunikaty w stylu demo: ciemna pigułka u dołu (.d-toast).
 * Tekst na pełną szerokość (fillMaxWidth przed clip, marginesy 18 dp), fontSize 13.sp, wyśrodkowany.
 * [bottomPadding] pozwala odsunąć toast od dołu (np. 92.dp nad dolnym paskiem).
 */
@Composable
fun KaucToastHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 0.dp,
) {
    SnackbarHost(
        hostState = hostState,
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = bottomPadding),
    ) { data ->
        val c = KaucTheme.colors
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            val actionLabel = data.visuals.actionLabel
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(KaucShapes.Button)
                    .background(c.tusz)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = data.visuals.message,
                    color = c.pow,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.sp,
                        textAlign = if (actionLabel == null) TextAlign.Center else TextAlign.Start,
                    ),
                    modifier = Modifier.weight(1f),
                )
                if (actionLabel != null) {
                    Text(
                        text = actionLabel,
                        color = c.zielen,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        modifier = Modifier.clickable(role = Role.Button) { data.performAction() },
                    )
                }
            }
        }
    }
}
