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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.kaucjuz.app.R
import pl.kaucjuz.app.ui.components.ButtonVariant
import pl.kaucjuz.app.ui.components.GradientButton
import pl.kaucjuz.app.ui.components.KaucCard
import pl.kaucjuz.app.ui.components.KaucTopBar
import pl.kaucjuz.app.ui.components.LocalToastHostState
import pl.kaucjuz.app.ui.components.NetworkAvatar
import pl.kaucjuz.app.ui.theme.KaucTheme
import pl.kaucjuz.app.ui.theme.parseNetworkColor
import pl.kaucjuz.app.util.Dates
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

private val validUntilFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

/** Udostępnione bony: lista aktywnych linków z bonami, ważnością i akcjami (kopiuj / udostępnij / unieważnij). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedVouchersScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SharedVouchersViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = KaucTheme.colors
    val context = LocalContext.current
    val toastHost = LocalToastHostState.current
    var revokeTarget by remember { mutableStateOf<ShareItemUi?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResume() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { e ->
            toastHost.showSnackbar(
                when (e) {
                    is SharedVouchersEvent.Message -> context.getString(e.resId)
                    is SharedVouchersEvent.Text -> e.text
                },
            )
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = c.tlo,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { KaucTopBar(title = stringResource(R.string.community_shared_title), onBack = onBack) },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.refresh() },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.items.isEmpty()) {
                    item(key = "empty") {
                        KaucCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(R.string.community_links_empty),
                                color = c.pom,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
                items(state.items, key = { it.share.id }) { item ->
                    ShareCard(
                        item = item,
                        busy = state.isBusy,
                        onCopy = {
                            copyToClipboard(context, "link", item.share.url)
                            viewModel.toast(R.string.community_toast_link_copied)
                        },
                        onShare = {
                            shareText(
                                context,
                                context.getString(R.string.community_link_share_text, item.share.url),
                                context.getString(R.string.community_share_chooser),
                            )
                        },
                        onRevoke = { revokeTarget = item },
                    )
                }
            }
        }
    }

    revokeTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { revokeTarget = null },
            text = { Text(stringResource(R.string.community_revoke_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.revoke(target.share.id)
                        revokeTarget = null
                    },
                    enabled = !state.isBusy,
                ) { Text(stringResource(R.string.community_link_revoke), color = c.koralTekst) }
            },
            dismissButton = {
                TextButton(onClick = { revokeTarget = null }) { Text(stringResource(R.string.community_cancel)) }
            },
        )
    }
}

@Composable
private fun ShareCard(
    item: ShareItemUi,
    busy: Boolean,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onRevoke: () -> Unit,
) {
    val c = KaucTheme.colors
    val now = System.currentTimeMillis()
    val days = TimeUnit.MILLISECONDS.toDays(item.share.expiresAt - now).toInt()
    val until = validUntilFormatter.format(Instant.ofEpochMilli(item.share.expiresAt).atZone(ZoneId.systemDefault()))
    val left = if (days <= 0) {
        stringResource(R.string.community_link_expires_today)
    } else {
        pluralStringResource(R.plurals.community_link_expires_days, days, days)
    }
    KaucCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.community_share_valid_until, until),
            color = c.tusz,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(text = left, color = c.pom, style = MaterialTheme.typography.labelMedium)
        item.recipientName?.let {
            Text(
                text = stringResource(R.string.friends_share_for, it),
                color = c.zielenTekst,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(6.dp))
        if (item.vouchers.isEmpty()) {
            Text(
                text = stringResource(R.string.community_link_vouchers, item.share.voucherIds.size),
                color = c.pom,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        item.vouchers.forEach { v ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                NetworkAvatar(letter = v.letter, color = parseNetworkColor(v.colorHex), size = 36.dp)
                Column(Modifier.weight(1f)) {
                    Text(
                        text = v.networkName,
                        color = c.tusz,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    val expiryDisplay = if (!v.expiryIso.isNullOrBlank()) {
                        stringResource(R.string.voucher_valid_until_format, Dates.formatDisplayDate(v.expiryIso))
                    } else {
                        "bez terminu"
                    }
                    Text(
                        text = expiryDisplay,
                        color = c.pom,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                Text(
                    text = v.amount,
                    color = c.tusz,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GradientButton(
                text = stringResource(R.string.community_invite_copy_link),
                onClick = onCopy,
                modifier = Modifier.weight(1f),
                variant = ButtonVariant.Soft,
            )
            GradientButton(
                text = stringResource(R.string.community_link_share),
                onClick = onShare,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
        GradientButton(
            text = stringResource(R.string.community_link_revoke),
            onClick = onRevoke,
            modifier = Modifier.fillMaxWidth(),
            variant = ButtonVariant.Ghost,
            enabled = !busy,
        )
    }
}
