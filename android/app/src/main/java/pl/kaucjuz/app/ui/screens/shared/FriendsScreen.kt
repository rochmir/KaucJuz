package pl.kaucjuz.app.ui.screens.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.kaucjuz.app.R
import pl.kaucjuz.app.data.repository.normalizeFriendCode
import pl.kaucjuz.app.domain.model.Friend
import pl.kaucjuz.app.domain.model.ReceivedShare
import pl.kaucjuz.app.ui.components.ButtonVariant
import pl.kaucjuz.app.ui.components.GradientButton
import pl.kaucjuz.app.ui.components.KaucCard
import pl.kaucjuz.app.ui.components.KaucTextField
import pl.kaucjuz.app.ui.components.KaucTopBar
import pl.kaucjuz.app.ui.components.LocalToastHostState
import pl.kaucjuz.app.ui.components.NetworkAvatar
import pl.kaucjuz.app.ui.theme.KaucTheme
import pl.kaucjuz.app.ui.theme.Lato
import pl.kaucjuz.app.ui.theme.parseNetworkColor
import pl.kaucjuz.app.util.Money
import pl.kaucjuz.app.util.formatDisplayDate
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val inviteDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

/** Znajomi: własny kod/link zaproszenia, wpisanie cudzego kodu, lista znajomych, bony odebrane. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialCode: String? = null,
    viewModel: FriendsViewModel = hiltViewModel(),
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
                    is FriendsEvent.Message -> context.getString(e.resId)
                    is FriendsEvent.Text -> e.text
                },
            )
        }
    }

    var showAdd by remember { mutableStateOf(initialCode != null) }
    var removeTarget by remember { mutableStateOf<Friend?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = c.tlo,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { KaucTopBar(title = stringResource(R.string.friends_title), onBack = onBack) },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.refresh() },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.received.isNotEmpty()) {
                    KaucCard(modifier = Modifier.fillMaxWidth()) {
                        SectionTitle(stringResource(R.string.friends_received_title))
                        state.received.forEach { share ->
                            ReceivedShareBlock(
                                share = share,
                                networks = state.networks,
                                busy = state.isBusy,
                                onAdd = { voucherId -> viewModel.addReceived(share, voucherId) },
                            )
                        }
                    }
                }

                InviteCard(
                    invite = state.invite,
                    busy = state.isBusy,
                    onCreate = viewModel::createInvite,
                    onRevoke = viewModel::revokeInvite,
                    onCopy = { code ->
                        copyToClipboard(context, "kod", code)
                        viewModel.toast(R.string.community_toast_code_copied)
                    },
                    onShare = { url, code ->
                        shareText(
                            context,
                            context.getString(R.string.friends_invite_share_text, url, code),
                            context.getString(R.string.community_share_chooser),
                        )
                    },
                    onEnterCode = { showAdd = true },
                )

                KaucCard(modifier = Modifier.fillMaxWidth()) {
                    SectionTitle(stringResource(R.string.friends_list_title))
                    Spacer(Modifier.height(4.dp))
                    if (state.friends.isEmpty()) {
                        Text(
                            text = stringResource(R.string.friends_list_empty),
                            color = c.pom,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    state.friends.forEach { f ->
                        FriendRow(friend = f, enabled = !state.isBusy, onRemove = { removeTarget = f })
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddFriendDialog(
            initialCode = initialCode.orEmpty(),
            preview = state.preview,
            busy = state.isBusy,
            onCodeComplete = viewModel::previewInvite,
            onCodeChanged = viewModel::clearPreview,
            onDismiss = {
                viewModel.clearPreview()
                showAdd = false
            },
            onAdd = { code ->
                viewModel.add(code) {
                    viewModel.clearPreview()
                    showAdd = false
                }
            },
        )
    }
    removeTarget?.let { f ->
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            text = { Text(stringResource(R.string.friends_remove_confirm, f.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.remove(f.id)
                        removeTarget = null
                    },
                    enabled = !state.isBusy,
                ) { Text(stringResource(R.string.friends_remove), color = c.koralTekst) }
            },
            dismissButton = {
                TextButton(onClick = { removeTarget = null }) { Text(stringResource(R.string.community_cancel)) }
            },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        color = KaucTheme.colors.tusz,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun InviteCard(
    invite: pl.kaucjuz.app.domain.model.FriendInvite?,
    busy: Boolean,
    onCreate: () -> Unit,
    onRevoke: () -> Unit,
    onCopy: (String) -> Unit,
    onShare: (url: String, code: String) -> Unit,
    onEnterCode: () -> Unit,
) {
    val c = KaucTheme.colors
    val active = invite?.takeIf { it.expiresAt > System.currentTimeMillis() }
    KaucCard(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(stringResource(R.string.friends_invite_section))
        Spacer(Modifier.height(8.dp))
        if (active == null) {
            Text(
                text = stringResource(R.string.friends_explain),
                color = c.pom,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(10.dp))
            GradientButton(
                text = stringResource(R.string.friends_invite_create),
                onClick = onCreate,
                modifier = Modifier.fillMaxWidth(),
                loading = busy,
                enabled = !busy,
            )
        } else {
            Text(
                text = active.code,
                color = c.tusz,
                fontFamily = Lato,
                fontWeight = FontWeight.Black,
                fontSize = 36.sp,
                letterSpacing = 6.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = stringResource(R.string.community_invite_expires, formatInviteDate(active.expiresAt)),
                color = c.pom,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            GradientButton(
                text = stringResource(R.string.community_invite_share),
                onClick = { onShare(active.url, active.code) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GradientButton(
                    text = stringResource(R.string.community_invite_copy),
                    onClick = { onCopy(active.code) },
                    modifier = Modifier.weight(1f),
                    variant = ButtonVariant.Soft,
                )
                GradientButton(
                    text = stringResource(R.string.friends_invite_new),
                    onClick = onCreate,
                    modifier = Modifier.weight(1f),
                    variant = ButtonVariant.Soft,
                    enabled = !busy,
                )
            }
            Spacer(Modifier.height(8.dp))
            GradientButton(
                text = stringResource(R.string.community_invite_revoke),
                onClick = onRevoke,
                modifier = Modifier.fillMaxWidth(),
                variant = ButtonVariant.Ghost,
                enabled = !busy,
            )
        }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(c.linia),
        )
        Spacer(Modifier.height(10.dp))
        GradientButton(
            text = stringResource(R.string.friends_enter_code),
            onClick = onEnterCode,
            modifier = Modifier.fillMaxWidth(),
            variant = ButtonVariant.Soft,
        )
    }
}

@Composable
private fun FriendRow(friend: Friend, enabled: Boolean, onRemove: () -> Unit) {
    val c = KaucTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NetworkAvatar(letter = friendInitial(friend.name), color = c.zielenTekst, size = 40.dp)
        Text(
            text = friend.name,
            color = c.tusz,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onRemove, enabled = enabled) {
            Text(stringResource(R.string.friends_remove), color = c.koralTekst)
        }
    }
}

@Composable
private fun ReceivedShareBlock(
    share: ReceivedShare,
    networks: Map<String, pl.kaucjuz.app.domain.model.Network>,
    busy: Boolean,
    onAdd: (String) -> Unit,
) {
    val c = KaucTheme.colors
    Spacer(Modifier.height(8.dp))
    Text(
        text = stringResource(R.string.friends_received_from, share.fromName),
        color = c.pom,
        style = MaterialTheme.typography.labelMedium,
    )
    share.vouchers.forEach { v ->
        val n = v.networkId?.let { networks[it] }
        val netLetter = n?.letter ?: v.networkId?.take(1)?.uppercase() ?: "?"
        val netName = n?.name ?: v.networkId?.replaceFirstChar { it.uppercase() } ?: "Brak"
        val expiryDisplay = if (!v.expiry.isNullOrBlank()) {
            stringResource(R.string.voucher_valid_until_format, formatDisplayDate(v.expiry))
        } else {
            "bez terminu"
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
            )
        }
    }
}

@Composable
private fun AddFriendDialog(
    initialCode: String,
    preview: FriendPreviewState,
    busy: Boolean,
    onCodeComplete: (String) -> Unit,
    onCodeChanged: () -> Unit,
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit,
) {
    var code by remember { mutableStateOf(normalizeFriendCode(initialCode)) }
    LaunchedEffect(Unit) {
        if (code.length == 6) onCodeComplete(code)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.friends_add_title)) },
        text = {
            Column {
                KaucTextField(
                    label = stringResource(R.string.friends_code_label),
                    value = code,
                    onValueChange = { raw ->
                        val next = normalizeFriendCode(raw)
                        if (next != code) {
                            code = next
                            onCodeChanged()
                            if (next.length == 6) onCodeComplete(next)
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Ascii,
                    ),
                )
                Spacer(Modifier.height(10.dp))
                when (preview) {
                    is FriendPreviewState.Ready -> Text(
                        stringResource(R.string.friends_invites_you, preview.name),
                        fontWeight = FontWeight.Bold,
                    )
                    is FriendPreviewState.Failed -> Text(
                        preview.message ?: stringResource(R.string.community_toast_network),
                        color = KaucTheme.colors.koralTekst,
                    )
                    else -> Unit
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onAdd(code) },
                enabled = preview is FriendPreviewState.Ready && !busy,
            ) { Text(stringResource(R.string.friends_add)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.community_cancel)) }
        },
    )
}

/** Pierwsza litera imienia do awatara (wielka); "?" gdy brak. */
internal fun friendInitial(name: String): String =
    name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"

private fun formatInviteDate(epochMs: Long): String =
    inviteDateFormatter.format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()))
