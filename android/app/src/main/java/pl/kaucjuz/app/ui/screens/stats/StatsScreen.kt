package pl.kaucjuz.app.ui.screens.stats

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.kaucjuz.app.R
import pl.kaucjuz.app.ui.components.BottomTab
import pl.kaucjuz.app.ui.components.KaucBottomBar
import pl.kaucjuz.app.ui.components.KaucTopBar
import pl.kaucjuz.app.ui.theme.KaucGradient
import pl.kaucjuz.app.ui.theme.KaucTheme
import pl.kaucjuz.app.ui.theme.kaucShadow
import pl.kaucjuz.app.util.Money

@Composable
fun StatsScreen(
    onTabSelected: (BottomTab) -> Unit,
    onScan: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = KaucTheme.colors

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = c.tlo,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            KaucTopBar(title = stringResource(R.string.stats_title))
        },
        bottomBar = {
            KaucBottomBar(
                selected = BottomTab.STATS,
                onTabSelected = onTabSelected,
                onScan = onScan,
            )
        },
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Sekcja „Kwoty według statusu”
            Text(
                text = stringResource(R.string.stats_by_status),
                color = c.tusz,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 2.dp),
            )

            val total = state.totalGr
            val totalFloat = if (total > 0) total.toFloat() else 1f

            StatBar(
                label = stringResource(R.string.stats_status_all),
                amount = Money.format(state.totalGr),
                ratio = if (total > 0) 1f else 0f,
                brush = KaucGradient,
            )

            StatBar(
                label = stringResource(R.string.stats_status_active),
                amount = Money.format(state.activeGr),
                ratio = if (total > 0) state.activeGr / totalFloat else 0f,
                brush = KaucGradient,
            )

            StatBar(
                label = stringResource(R.string.stats_status_used),
                amount = Money.format(state.usedGr),
                ratio = if (total > 0) state.usedGr / totalFloat else 0f,
                color = c.blekit,
            )

            StatBar(
                label = stringResource(R.string.stats_status_expired),
                amount = Money.format(state.expiredGr),
                ratio = if (total > 0) state.expiredGr / totalFloat else 0f,
                color = c.koral,
            )

            // Sekcja „Według sieci”
            Text(
                text = stringResource(R.string.stats_by_network),
                color = c.tusz,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 2.dp),
            )

            if (state.networkStats.isEmpty()) {
                Text(
                    text = stringResource(R.string.wallet_empty_state),
                    color = c.pom,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                )
            } else {
                for (item in state.networkStats) {
                    StatBar(
                        label = item.networkName,
                        amount = Money.format(item.amountGr),
                        ratio = item.ratio,
                        color = c.slonce,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun StatBar(
    label: String,
    amount: String,
    ratio: Float,
    modifier: Modifier = Modifier,
    color: Color? = null,
    brush: Brush? = null,
) {
    val c = KaucTheme.colors
    val shape = RoundedCornerShape(18.dp)
    val trackShape = RoundedCornerShape(10.dp)

    val animatedRatio by animateFloatAsState(
        targetValue = ratio.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 400),
        label = "statBarRatio",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .kaucShadow(shape)
            .clip(shape)
            .background(c.pow)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    color = c.tusz,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = amount,
                    color = c.tusz,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                )
            }

            Spacer(Modifier.height(8.dp))

            // Tor paska
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(trackShape)
                    .background(c.linia),
            ) {
                if (animatedRatio > 0f) {
                    val fillModifier = Modifier
                        .fillMaxWidth(animatedRatio)
                        .fillMaxHeight()
                        .clip(trackShape)
                    if (brush != null) {
                        Box(modifier = fillModifier.background(brush))
                    } else if (color != null) {
                        Box(modifier = fillModifier.background(color))
                    }
                }
            }
        }
    }
}
