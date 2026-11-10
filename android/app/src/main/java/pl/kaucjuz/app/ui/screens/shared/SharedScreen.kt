package pl.kaucjuz.app.ui.screens.shared

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import pl.kaucjuz.app.R
import pl.kaucjuz.app.ui.components.BottomTab
import pl.kaucjuz.app.ui.components.KaucBottomBar
import pl.kaucjuz.app.ui.components.PlaceholderScreen

/** Zaślepka listy udostępnionych bonów. */
@Composable
fun SharedScreen(
    onTabSelected: (BottomTab) -> Unit,
    onScan: () -> Unit,
) {
    PlaceholderScreen(
        title = stringResource(R.string.screen_shared),
        bottomBar = { KaucBottomBar(BottomTab.SHARED, onTabSelected, onScan) },
    )
}
