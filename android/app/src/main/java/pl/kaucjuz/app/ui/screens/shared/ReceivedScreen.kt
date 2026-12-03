package pl.kaucjuz.app.ui.screens.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.kaucjuz.app.R
import pl.kaucjuz.app.domain.model.Network
import pl.kaucjuz.app.domain.model.ReceivedShare
import pl.kaucjuz.app.ui.components.ButtonVariant
import pl.kaucjuz.app.ui.components.GradientButton
import pl.kaucjuz.app.ui.components.KaucCard
import pl.kaucjuz.app.ui.components.KaucTopBar
import pl.kaucjuz.app.ui.components.LocalToastHostState
import pl.kaucjuz.app.ui.components.NetworkAvatar
import pl.kaucjuz.app.ui.theme.KaucTheme
import pl.kaucjuz.app.ui.theme.parseNetworkColor
import pl.kaucjuz.app.util.Money
import pl.kaucjuz.app.util.formatDisplayDate

/** Otrzymane bony: lista bonów wysłanych przez znajomych z możliwością dodania do portfela. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceivedScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReceivedViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = KaucTheme.colors
    val context = LocalContext.current
    val toastHost = LocalToastHostState.current

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResume() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { e ->
            toastHost.showSnackbar(
                when (e) {
                    is ReceivedEvent.Message -> context.getString(e.resId)
                    is ReceivedEvent.Text -> e.text
                },
            )
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = c.tlo,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { KaucTopBar(title = stringResource(R.string.received_title), onBack = onBack) },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.refresh() },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.navigationBars),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.received.isEmpty()) {
                    item(key = "empty") {
                        KaucCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(R.string.received_empty_title),
                                color = c.tusz,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.received_empty_hint),
                                color = c.pom,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
                items(state.received, key = { it.id }) { share ->
                    ReceivedShareCard(
                        share = share,
                        networks = state.networks,
                        busy = state.isBusy,
                        addingKey = state.addingKey,
                        onAdd = { voucherId -> viewModel.addReceived(share, voucherId) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ReceivedShareCard(
    share: ReceivedShare,
    networks: Map<String, Network>,
    busy: Boolean,
    addingKey: Pair<String, String>?,
    onAdd: (String) -> Unit,
) {
    val c = KaucTheme.colors
    KaucCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.friends_received_from, share.fromName),
            color = c.pom,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
        share.vouchers.forEachIndexed { index, v ->
            if (index > 0) Spacer(Modifier.height(10.dp)) else Spacer(Modifier.height(4.dp))
            val n = v.networkId?.let { networks[it] }
            val netLetter = n?.letter ?: v.networkId?.take(1)?.uppercase() ?: "?"
            val netName = n?.name
                ?: v.networkId?.replaceFirstChar { it.uppercase() }
                ?: stringResource(R.string.shared_no_network)
            val expiryDisplay = if (!v.expiry.isNullOrBlank()) {
                stringResource(R.string.voucher_valid_until_format, formatDisplayDate(v.expiry))
            } else {
                stringResource(R.string.shared_no_expiry)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                NetworkAvatar(
                    letter = netLetter,
                    color = parseNetworkColor(n?.color),
                    size = 36.dp,
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = netName,
                        color = c.tusz,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    Text(
                        text = expiryDisplay,
                        color = c.pom,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                Text(
                    text = Money.format(v.amountGr),
                    color = c.tusz,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (v.used) {
                Text(
                    text = stringResource(R.string.friends_voucher_used),
                    color = c.pom,
                    style = MaterialTheme.typography.labelMedium,
                )
            } else {
                GradientButton(
                    text = stringResource(R.string.friends_add_to_wallet),
                    onClick = { onAdd(v.id) },
                    modifier = Modifier.fillMaxWidth(),
                    variant = ButtonVariant.Soft,
                    enabled = !busy,
                    loading = addingKey == (share.id to v.id),
                )
            }
        }
    }
}
