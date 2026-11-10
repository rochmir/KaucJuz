package pl.kaucjuz.app.ui.screens.share

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import pl.kaucjuz.app.R
import pl.kaucjuz.app.ui.components.PlaceholderScreen

/** Zaślepka udostępniania bonu. */
@Composable
fun ShareScreen(
    voucherId: String,
    onBack: () -> Unit,
) {
    PlaceholderScreen(
        title = stringResource(R.string.screen_share),
        onBack = onBack,
    )
}
