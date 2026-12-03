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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.kaucjuz.app.R
import pl.kaucjuz.app.data.repository.normalizeFriendCode
import pl.kaucjuz.app.domain.model.Friend
import pl.kaucjuz.app.domain.model.FriendInvite
import pl.kaucjuz.app.ui.components.ButtonVariant
import pl.kaucjuz.app.ui.components.GradientButton
import pl.kaucjuz.app.ui.components.InviteMethodsPanel
import pl.kaucjuz.app.ui.components.KaucCard
import pl.kaucjuz.app.ui.components.KaucTextField
import pl.kaucjuz.app.ui.components.KaucTopBar
import pl.kaucjuz.app.ui.components.LocalToastHostState
import pl.kaucjuz.app.ui.components.NetworkAvatar
import pl.kaucjuz.app.ui.theme.KaucTheme

/** Znajomi: własny kod/QR/link zaproszenia, wpisanie cudzego kodu, lista znajomych. */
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

    var showAdd by rememberSaveable { mutableStateOf(initialCode != null) }
    var showRegenerateConfirm by remember { mutableStateOf(false) }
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
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                InviteCard(
                    invite = state.invite,
                    busy = state.isBusy,
                    onCreate = viewModel::createInvite,
                    onRequestRegenerate = { showRegenerateConfirm = true },
                    onCopyCode = { code ->
                        copyToClipboard(context, "kod", code)
                        viewModel.toast(R.string.community_toast_code_copied)
                    },
                    onCopyLink = { url ->
                        copyToClipboard(context, "link", url)
                        viewModel.toast(R.string.community_toast_link_copied)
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
    if (showRegenerateConfirm) {
        AlertDialog(
            onDismissRequest = { showRegenerateConfirm = false },
            title = { Text(stringResource(R.string.invites05_friend_regenerate_title)) },
            text = { Text(stringResource(R.string.invites05_friend_regenerate_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRegenerateConfirm = false
                        viewModel.createInvite()
                    },
                    enabled = !state.isBusy,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.invites05_friend_regenerate_confirm), color = c.koralTekst) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showRegenerateConfirm = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.community_cancel)) }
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
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.friends_remove), color = c.koralTekst) }
            },
            dismissButton = {
                TextButton(
                    onClick = { removeTarget = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.community_cancel)) }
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
    invite: FriendInvite?,
    busy: Boolean,
    onCreate: () -> Unit,
    onRequestRegenerate: () -> Unit,
    onCopyCode: (String) -> Unit,
    onCopyLink: (String) -> Unit,
    onShare: (url: String, code: String) -> Unit,
    onEnterCode: () -> Unit,
) {
    val c = KaucTheme.colors
    KaucCard(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(stringResource(R.string.friends_invite_section))
        Spacer(Modifier.height(8.dp))
        if (invite == null) {
            Text(
                text = stringResource(R.string.friends_explain),
                color = c.pom,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(10.dp))
            GradientButton(
                text = stringResource(R.string.invites05_friend_generate_code),
                onClick = onCreate,
                modifier = Modifier.fillMaxWidth(),
                loading = busy,
                enabled = !busy,
            )
        } else {
            InviteMethodsPanel(
                code = invite.code,
                url = invite.url,
                infoText = stringResource(R.string.invites05_friend_permanent_hint),
                onCopyCode = { onCopyCode(invite.code) },
                onCopyLink = { onCopyLink(invite.url) },
                onShare = { onShare(invite.url, invite.code) },
            )
            Spacer(Modifier.height(8.dp))
            GradientButton(
                text = stringResource(R.string.invites05_friend_generate_new),
                onClick = onRequestRegenerate,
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
            .padding(vertical = 4.dp),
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
        TextButton(
            onClick = onRemove,
            enabled = enabled,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.friends_remove), color = c.koralTekst)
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
    var code by rememberSaveable { mutableStateOf(normalizeFriendCode(initialCode)) }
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
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.friends_add)) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.community_cancel)) }
        },
    )
}

/** Pierwsza litera imienia do awatara (wielka); "?" gdy brak. */
internal fun friendInitial(name: String): String =
    name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
