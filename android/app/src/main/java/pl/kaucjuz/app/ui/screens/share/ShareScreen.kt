package pl.kaucjuz.app.ui.screens.share

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import pl.kaucjuz.app.R
import pl.kaucjuz.app.ui.components.ButtonVariant
import pl.kaucjuz.app.ui.components.GradientButton
import pl.kaucjuz.app.ui.components.KaucCard
import pl.kaucjuz.app.ui.components.KaucTopBar
import pl.kaucjuz.app.ui.components.LocalToastHostState
import pl.kaucjuz.app.ui.components.NetworkAvatar
import pl.kaucjuz.app.ui.screens.shared.copyToClipboard
import pl.kaucjuz.app.ui.screens.shared.shareText
import pl.kaucjuz.app.ui.theme.KaucTheme
import pl.kaucjuz.app.ui.theme.parseNetworkColor
import pl.kaucjuz.app.util.Money
import pl.kaucjuz.app.util.formatDisplayDate

private val DURATIONS = listOf(1, 3, 7, 14, 30)

/** Tworzenie linku do jednego bonu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareScreen(
    voucherId: String,
    onBack: () -> Unit,
    viewModel: ShareViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = KaucTheme.colors
    val context = LocalContext.current
    val toastHost = LocalToastHostState.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(voucherId) { viewModel.load(voucherId) }

    val voucher = state.voucher
    val linkCopied = stringResource(R.string.community_toast_link_copied)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = c.tlo,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { KaucTopBar(title = stringResource(R.string.screen_share), onBack = onBack) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when {
                voucher == null -> {
                    if (!state.loading) InfoText(stringResource(R.string.share_not_found))
                }
                !voucher.isOwn -> {
                    VoucherSummary(state)
                    InfoText(stringResource(R.string.share_foreign))
                }
                else -> {
                    VoucherSummary(state)

                    KaucCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.share_duration_title),
                            color = c.tusz,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            DURATIONS.forEach { d ->
                                FilterChip(
                                    selected = state.days == d,
                                    onClick = { viewModel.setDays(d) },
                                    enabled = state.url == null && !state.creating,
                                    label = { Text(pluralStringResource(R.plurals.share_duration_days, d, d)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = c.mieta,
                                        selectedLabelColor = c.zielenTekst,
                                    ),
                                )
                            }
                        }
                    }

                    InfoText(stringResource(R.string.share_note))

                    (state.error ?: if (state.networkError) stringResource(R.string.share_error_network) else null)?.let {
                        Text(it, color = c.koralTekst, style = MaterialTheme.typography.bodyMedium)
                    }

                    val url = state.url
                    if (url == null) {
                        GradientButton(
                            text = stringResource(R.string.share_create_link),
                            onClick = viewModel::create,
                            modifier = Modifier.fillMaxWidth(),
                            loading = state.creating,
                            enabled = !state.creating,
                        )
                    } else {
                        KaucCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(R.string.share_link_ready),
                                color = c.tusz,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(url, color = c.zielenTekst, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(12.dp))
                            GradientButton(
                                text = stringResource(R.string.share_share),
                                onClick = {
                                    shareText(
                                        context,
                                        context.getString(R.string.community_link_share_text, url),
                                        context.getString(R.string.community_share_chooser),
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(8.dp))
                            GradientButton(
                                text = stringResource(R.string.share_copy),
                                onClick = {
                                    copyToClipboard(context, "link", url)
                                    scope.launch { toastHost.showSnackbar(linkCopied) }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                variant = ButtonVariant.Soft,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun InfoText(text: String) {
    Text(text = text, color = KaucTheme.colors.pom, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun VoucherSummary(state: ShareUiState) {
    val v = state.voucher ?: return
    val c = KaucTheme.colors
    KaucCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NetworkAvatar(
                letter = state.network?.letter ?: "?",
                color = parseNetworkColor(state.network?.color),
                size = 44.dp,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = state.network?.name.orEmpty(),
                    color = c.pom,
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(
                    text = Money.format(v.amountGr),
                    color = c.tusz,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    text = stringResource(R.string.share_voucher_expiry, formatDisplayDate(v.expiry)),
                    color = c.pom,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}
