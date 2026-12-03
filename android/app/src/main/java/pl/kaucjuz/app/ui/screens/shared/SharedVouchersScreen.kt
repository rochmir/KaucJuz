package pl.kaucjuz.app.ui.screens.shared

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import pl.kaucjuz.app.ui.theme.KaucShapes
import pl.kaucjuz.app.ui.theme.KaucTheme
import pl.kaucjuz.app.ui.theme.parseNetworkColor
import pl.kaucjuz.app.util.Dates
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

private val validUntilFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

private val StringSetSaver: Saver<Set<String>, String> = Saver(
    save = { it.joinToString("\n") },
    restore = { if (it.isEmpty()) emptySet() else it.split("\n").toSet() },
)

private data class RevokeTarget(
    val voucherId: String,
    val entry: VoucherShareEntryUi,
)

/** Udostępnione bony: jeden wiersz/karta na bon, po rozwinięciu lista udostępnień z akcjami. */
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
    var expandedVoucherIds by rememberSaveable(stateSaver = StringSetSaver) {
        mutableStateOf(emptySet())
    }
    var revokeTarget by remember { mutableStateOf<RevokeTarget?>(null) }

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
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.navigationBars),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.items.isEmpty()) {
                    item(key = "empty") {
                        KaucCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(R.string.shared_vouchers_empty),
                                color = c.pom,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
                items(state.items, key = { it.voucherId }) { item ->
                    val expanded = item.voucherId in expandedVoucherIds
                    SharedVoucherCard(
                        item = item,
                        expanded = expanded,
                        busy = state.isBusy,
                        onToggle = {
                            expandedVoucherIds = if (expanded) {
                                expandedVoucherIds - item.voucherId
                            } else {
                                expandedVoucherIds + item.voucherId
                            }
                        },
                        onCopy = { url ->
                            copyToClipboard(context, "link", url)
                            viewModel.toast(R.string.community_toast_link_copied)
                        },
                        onShare = { url ->
                            shareText(
                                context,
                                context.getString(R.string.community_link_share_text, url),
                                context.getString(R.string.community_share_chooser),
                            )
                        },
                        onRevoke = { entry ->
                            revokeTarget = RevokeTarget(voucherId = item.voucherId, entry = entry)
                        },
                    )
                }
            }
        }
    }

    revokeTarget?.let { target ->
        if (target.entry.shareVoucherCount > 1) {
            MultiVoucherRevokeDialog(
                voucherCount = target.entry.shareVoucherCount,
                busy = state.isBusy,
                onRemoveSingle = {
                    viewModel.removeVoucher(target.entry.share.id, target.voucherId)
                    revokeTarget = null
                },
                onRevokeAll = {
                    viewModel.revoke(target.entry.share.id)
                    revokeTarget = null
                },
                onDismiss = { revokeTarget = null },
            )
        } else {
            AlertDialog(
                onDismissRequest = { revokeTarget = null },
                shape = KaucShapes.Card,
                containerColor = c.pow,
                text = { Text(stringResource(R.string.community_revoke_confirm), color = c.tusz) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            viewModel.revoke(target.entry.share.id)
                            revokeTarget = null
                        },
                        enabled = !state.isBusy,
                    ) { Text(stringResource(R.string.community_link_revoke), color = c.koralTekst) }
                },
                dismissButton = {
                    TextButton(onClick = { revokeTarget = null }) {
                        Text(stringResource(R.string.community_cancel), color = c.pom)
                    }
                },
            )
        }
    }
}

@Composable
private fun SharedVoucherCard(
    item: SharedVoucherGroupUi,
    expanded: Boolean,
    busy: Boolean,
    onToggle: () -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
    onRevoke: (VoucherShareEntryUi) -> Unit,
) {
    val c = KaucTheme.colors
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "expandArrow",
    )
    val expiryDisplay = if (!item.expiryIso.isNullOrBlank()) {
        stringResource(R.string.voucher_valid_until_format, Dates.formatDisplayDate(item.expiryIso))
    } else {
        stringResource(R.string.shared_no_expiry)
    }

    KaucCard(modifier = Modifier.fillMaxWidth(), contentPadding = 0.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .sizeIn(minHeight = 64.dp)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NetworkAvatar(letter = item.letter, color = parseNetworkColor(item.colorHex), size = 40.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.networkName,
                    color = c.tusz,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = expiryDisplay,
                    color = c.pom,
                    style = MaterialTheme.typography.labelMedium,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = pluralStringResource(
                        R.plurals.shared_voucher_shares_count,
                        item.shares.size,
                        item.shares.size,
                    ),
                    color = c.zielenTekst,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = item.amount,
                color = c.tusz,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = stringResource(
                    if (expanded) R.string.shared_collapse else R.string.shared_expand,
                ),
                tint = c.pom,
                modifier = Modifier.rotate(arrowRotation),
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            ) {
                item.shares.forEachIndexed { index, entry ->
                    if (index > 0) Spacer(Modifier.height(12.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(c.linia),
                    )
                    Spacer(Modifier.height(12.dp))
                    ShareEntryBlock(
                        entry = entry,
                        busy = busy,
                        onCopy = { onCopy(entry.share.url) },
                        onShare = { onShare(entry.share.url) },
                        onRevoke = { onRevoke(entry) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ShareEntryBlock(
    entry: VoucherShareEntryUi,
    busy: Boolean,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onRevoke: () -> Unit,
) {
    val c = KaucTheme.colors
    val now = System.currentTimeMillis()
    val days = TimeUnit.MILLISECONDS.toDays(entry.share.expiresAt - now).toInt()
    val until = validUntilFormatter.format(
        Instant.ofEpochMilli(entry.share.expiresAt).atZone(ZoneId.systemDefault()),
    )
    val left = if (days <= 0) {
        stringResource(R.string.community_link_expires_today)
    } else {
        pluralStringResource(R.plurals.community_link_expires_days, days, days)
    }
    val recipientLabel = entry.recipientName?.let {
        stringResource(R.string.friends_share_for, it)
    } ?: stringResource(R.string.shared_entry_link)

    Text(
        text = recipientLabel,
        color = if (entry.recipientName != null) c.zielenTekst else c.tusz,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
    )
    Spacer(Modifier.height(2.dp))
    Text(
        text = stringResource(R.string.community_share_valid_until, until),
        color = c.pom,
        style = MaterialTheme.typography.labelMedium,
    )
    Text(
        text = left,
        color = c.pom,
        style = MaterialTheme.typography.labelMedium,
    )
    if (entry.shareVoucherCount > 1) {
        Spacer(Modifier.height(2.dp))
        Text(
            text = pluralStringResource(
                R.plurals.shared_bundle_info,
                entry.shareVoucherCount,
                entry.shareVoucherCount,
            ),
            color = c.pom,
            style = MaterialTheme.typography.labelSmall,
        )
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

@Composable
private fun MultiVoucherRevokeDialog(
    voucherCount: Int,
    busy: Boolean,
    onRemoveSingle: () -> Unit,
    onRevokeAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = KaucTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = KaucShapes.Card,
        containerColor = c.pow,
        title = {
            Text(
                text = stringResource(R.string.shared_revoke_multi_title),
                color = c.tusz,
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = pluralStringResource(
                        R.plurals.shared_revoke_multi_message,
                        voucherCount,
                        voucherCount,
                    ),
                    color = c.pom,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(4.dp))
                GradientButton(
                    text = stringResource(R.string.shared_revoke_only_this),
                    onClick = onRemoveSingle,
                    modifier = Modifier.fillMaxWidth(),
                    variant = ButtonVariant.Soft,
                    enabled = !busy,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(KaucShapes.Button)
                        .background(if (busy) c.linia else c.koralTlo)
                        .clickable(enabled = !busy, role = Role.Button, onClick = onRevokeAll)
                        .sizeIn(minHeight = 52.dp)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = pluralStringResource(
                            R.plurals.shared_revoke_whole_share,
                            voucherCount,
                            voucherCount,
                        ),
                        color = if (busy) c.pom else c.koralTekst,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.community_cancel), color = c.pom)
            }
        },
    )
}
