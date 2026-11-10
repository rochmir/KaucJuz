package pl.kaucjuz.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import pl.kaucjuz.app.R
import pl.kaucjuz.app.ui.theme.KaucTheme

/**
 * Wspólna zaślepka ekranu: pasek tytułu, opcjonalny dolny pasek, tytuł na środku.
 * [extra] pozwala dorzucić przyciski nawigacji testowej pod tytułem.
 */
@Composable
fun PlaceholderScreen(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    showLogo: Boolean = false,
    bottomBar: (@Composable () -> Unit)? = null,
    extra: @Composable () -> Unit = {},
) {
    val hasBottomBar = bottomBar != null
    Scaffold(
        modifier = modifier,
        containerColor = KaucTheme.colors.tlo,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { KaucTopBar(title = title, onBack = onBack) },
        bottomBar = { bottomBar?.invoke() },
    ) { padding: PaddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .then(if (hasBottomBar) Modifier else Modifier.navigationBarsPadding())
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (showLogo) {
                    Image(
                        painter = painterResource(R.drawable.logo_kaucjuz),
                        contentDescription = stringResource(R.string.app_name),
                        modifier = Modifier.size(width = 160.dp, height = 75.dp),
                    )
                }
                Text(
                    text = title,
                    color = KaucTheme.colors.tusz,
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.screen_placeholder_hint),
                    color = KaucTheme.colors.pom,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
                extra()
            }
        }
    }
}
