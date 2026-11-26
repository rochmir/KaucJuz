package pl.kaucjuz.app.ui.screens.share

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import pl.kaucjuz.app.domain.model.Friend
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

fun shareScreenTitle(count: Int): String = when {
    count <= 1 -> "Udostępnij bon"
    count % 10 in 2..4 && (count % 100 !in 12..14) -> "Udostępnij $count bony"
    else -> "Udostępnij $count bonów"
}

@Composable
fun ShareScreen(
    voucherId: String,
    onBack: () -> Unit,
    viewModel: ShareViewModel = hiltViewModel(),
) = ShareScreen(voucherIds = listOf(voucherId), onBack = onBack, viewModel = viewModel)

/** Tworzenie linku do jednego lub wielu bonów. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareScreen(
    voucherIds: List<String>,
    onBack: () -> Unit,
    viewModel: ShareViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = KaucTheme.colors
    val context = LocalContext.current
    val toastHost = LocalToastHostState.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(voucherIds) { viewModel.load(voucherIds) }
    val sentText = stringResource(R.string.friends_toast_sent)
    LaunchedEffect(Unit) {
        viewModel.sent.collect { name ->
            toastHost.showSnackbar(sentText.format(name))
            onBack()
        }
    }

    val linkCopied = stringResource(R.string.community_toast_link_copied)
    val title = if (state.isMultiple) shareScreenTitle(state.vouchers.size) else stringResource(R.string.screen_share)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = c.tlo,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { KaucTopBar(title = title, onBack = onBack) },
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
                state.vouchers.isEmpty() -> {
                    if (!state.loading) InfoText(stringResource(R.string.share_not_found))
                }
                state.vouchers.any { !it.isOwn } -> {
                    if (state.isMultiple) {
                        MultipleVouchersSummary(state)
                    } else {
                        VoucherSummary(state)
                    }
                    InfoText(stringResource(R.string.share_foreign))
                }
                else -> {
                    if (state.isMultiple) {
                        MultipleVouchersSummary(state)
                        InfoText("Jeden link do wszystkich zaznaczonych bonów. Odbiorca zobaczy ich kody i może dodać je wszystkie naraz.")
                    } else {
                        VoucherSummary(state)
                    }

                    if (state.friends.isNotEmpty()) {
                        FriendsRow(
                            friends = state.friends,
                            selectedId = state.selectedFriendId,
                            enabled = !state.creating,
                            onToggle = viewModel::toggleFriend,
                        )
                    }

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

                    if (!state.isMultiple) {
                        InfoText(stringResource(R.string.share_note))
                    }

                    (state.error ?: if (state.networkError) stringResource(R.string.share_error_network) else null)?.let {
                        Text(it, color = c.koralTekst, style = MaterialTheme.typography.bodyMedium)
                    }

                    val url = state.url
                    val friend = state.selectedFriend
                    if (url == null) {
                        GradientButton(
                            text = if (friend == null) {
                                stringResource(R.string.share_create_link)
                            } else {
                                stringResource(R.string.friends_send_button, friend.name)
                            },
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
private fun FriendsRow(
    friends: List<Friend>,
    selectedId: String?,
    enabled: Boolean,
    onToggle: (String) -> Unit,
) {
    val c = KaucTheme.colors
    Column {
        Text(
            text = stringResource(R.string.friends_send_title),
            color = c.pom,
            style = MaterialTheme.typography.labelMedium,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            friends.forEach { f ->
                val selected = f.id == selectedId
                Column(
                    modifier = Modifier
                        .width(64.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(enabled = enabled) { onToggle(f.id) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .border(
                                BorderStroke(3.dp, if (selected) c.tusz else androidx.compose.ui.graphics.Color.Transparent),
                                CircleShape,
                            )
                            .padding(3.dp),
                    ) {
                        NetworkAvatar(
                            letter = f.name.trim().firstOrNull()?.toString() ?: "?",
                            color = c.zielenTekst,
                            size = 48.dp,
                        )
                    }
                    Text(
                        text = f.name,
                        color = if (selected) c.tusz else c.pom,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoText(text: String) {
    Text(text = text, color = KaucTheme.colors.pom, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun MultipleVouchersSummary(state: ShareUiState) {
    val c = KaucTheme.colors
    val count = state.vouchers.size
    val countText = when {
        count == 1 -> "1 bon"
        count % 10 in 2..4 && (count % 100 !in 12..14) -> "$count bony"
        else -> "$count bonów"
    }
    val sumText = Money.format(state.totalAmountGr)
    val networksMap = state.networks.associateBy { it.id }

    KaucCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "$countText · $sumText",
                color = c.tusz,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.vouchers.forEach { v ->
                    val net = v.networkId?.let { networksMap[it] }
                    val networkName = net?.name ?: v.networkId?.replaceFirstChar { it.uppercase() } ?: "Brak"
                    val networkLetter = net?.letter ?: v.networkId?.take(1)?.uppercase() ?: "?"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        NetworkAvatar(
                            letter = networkLetter,
                            color = parseNetworkColor(net?.color),
                            size = 32.dp,
                        )
                        Text(
                            text = networkName,
                            color = c.pom,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = Money.format(v.amountGr),
                            color = c.tusz,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VoucherSummary(state: ShareUiState) {
    val v = state.voucher ?: return
    val c = KaucTheme.colors
    val networkName = state.network?.name ?: v.networkId?.replaceFirstChar { it.uppercase() } ?: "Brak"
    val networkLetter = state.network?.letter ?: v.networkId?.take(1)?.uppercase() ?: "?"
    val expiryText = if (!v.expiry.isNullOrBlank()) formatDisplayDate(v.expiry) else "bez terminu"
    KaucCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NetworkAvatar(
                letter = networkLetter,
                color = parseNetworkColor(state.network?.color),
                size = 44.dp,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = networkName,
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
                    text = stringResource(R.string.share_voucher_expiry, expiryText),
                    color = c.pom,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}
