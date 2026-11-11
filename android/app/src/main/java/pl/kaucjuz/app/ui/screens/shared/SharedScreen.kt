package pl.kaucjuz.app.ui.screens.shared

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.clickable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.kaucjuz.app.R
import pl.kaucjuz.app.domain.model.Group
import pl.kaucjuz.app.domain.model.GroupMember
import pl.kaucjuz.app.domain.model.Share
import pl.kaucjuz.app.ui.components.ButtonVariant
import pl.kaucjuz.app.ui.components.GradientButton
import pl.kaucjuz.app.ui.components.KaucCard
import pl.kaucjuz.app.ui.components.KaucTextField
import pl.kaucjuz.app.ui.components.KaucTopBar
import pl.kaucjuz.app.ui.components.LocalToastHostState
import pl.kaucjuz.app.ui.components.NetworkAvatar
import pl.kaucjuz.app.ui.components.bottomBarContentPadding
import pl.kaucjuz.app.ui.theme.KaucTheme
import pl.kaucjuz.app.ui.theme.Lato
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

private const val MAX_MEMBERS = 8

/** Zakładka Społeczność. [initialJoinCode] (np. z deep linku) otwiera okno "Dołącz kodem" z wpisanym kodem. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedScreen(
    modifier: Modifier = Modifier,
    initialJoinCode: String? = null,
    viewModel: CommunityViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = KaucTheme.colors
    val context = LocalContext.current
    val toastHost = LocalToastHostState.current

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResume() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { e ->
            val text = when (e) {
                is CommunityEvent.Message -> context.getString(e.resId)
                is CommunityEvent.Text -> e.text
            }
            toastHost.showSnackbar(text)
        }
    }

    var showCreate by remember { mutableStateOf(false) }
    var showJoin by remember { mutableStateOf(initialJoinCode != null) }
    var showRename by remember { mutableStateOf(false) }
    var showLeave by remember { mutableStateOf(false) }
    var removeTarget by remember { mutableStateOf<GroupMember?>(null) }
    var transferTarget by remember { mutableStateOf<GroupMember?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = c.tlo,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { KaucTopBar(title = stringResource(R.string.screen_shared)) },
        bottomBar = { Spacer(Modifier.height(bottomBarContentPadding())) },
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
                item(key = "group") {
                    GroupCard(
                        group = state.group,
                        userId = state.userId,
                        isAdmin = state.isAdmin,
                        busy = state.isBusy,
                        onCreate = { showCreate = true },
                        onJoin = { showJoin = true },
                        onRename = { showRename = true },
                        onRemove = { removeTarget = it },
                        onTransfer = { transferTarget = it },
                        onCreateInvite = viewModel::createInvite,
                        onRevokeInvite = viewModel::revokeInvite,
                        onCopyCode = { code ->
                            copyToClipboard(context, "kod", code)
                            viewModel.toast(R.string.community_toast_code_copied)
                        },
                        onShareInvite = { url, code ->
                            shareText(
                                context,
                                context.getString(R.string.community_invite_share_text, url, code),
                                context.getString(R.string.community_share_chooser),
                            )
                        },
                        onLeave = { showLeave = true },
                    )
                }
                item(key = "links") {
                    LinksCard(
                        shares = state.shares,
                        onShare = { s ->
                            shareText(
                                context,
                                context.getString(R.string.community_link_share_text, s.url),
                                context.getString(R.string.community_share_chooser),
                            )
                        },
                        onRevoke = { viewModel.revokeShare(it.id) },
                    )
                }
                item(key = "training") {
                    TrainingCard(
                        enabled = state.trainingEnabled,
                        onToggle = viewModel::onTrainingToggle,
                    )
                }
            }
        }
    }

    // ---- Dialogi ----

    if (showCreate) {
        NameDialog(
            title = stringResource(R.string.community_create_group_title),
            initial = "",
            confirmText = stringResource(R.string.community_create),
            busy = state.isBusy,
            onDismiss = { showCreate = false },
            onConfirm = { name -> viewModel.createGroup(name) { showCreate = false } },
        )
    }
    if (showRename) {
        NameDialog(
            title = stringResource(R.string.community_rename_title),
            initial = state.group?.name.orEmpty(),
            confirmText = stringResource(R.string.community_save),
            busy = state.isBusy,
            onDismiss = { showRename = false },
            onConfirm = { name -> viewModel.rename(name) { showRename = false } },
        )
    }
    if (showJoin) {
        JoinDialog(
            initialCode = initialJoinCode.orEmpty(),
            preview = state.preview,
            busy = state.isBusy,
            onCodeComplete = viewModel::previewInvite,
            onCodeChanged = viewModel::clearPreview,
            onDismiss = {
                viewModel.clearPreview()
                showJoin = false
            },
            onJoin = { code ->
                viewModel.join(code) {
                    viewModel.clearPreview()
                    showJoin = false
                }
            },
        )
    }
    removeTarget?.let { m ->
        ConfirmDialog(
            busy = state.isBusy,
            text = stringResource(R.string.community_remove_confirm, memberName(m)),
            confirmText = stringResource(R.string.community_remove_member),
            onDismiss = { removeTarget = null },
            onConfirm = {
                viewModel.removeMember(m.id)
                removeTarget = null
            },
        )
    }
    transferTarget?.let { m ->
        ConfirmDialog(
            busy = state.isBusy,
            text = stringResource(R.string.community_transfer_confirm, memberName(m)),
            confirmText = stringResource(R.string.community_transfer_admin),
            onDismiss = { transferTarget = null },
            onConfirm = {
                viewModel.transferAdmin(m.id)
                transferTarget = null
            },
        )
    }
    if (showLeave) {
        val groupName = state.group?.name.orEmpty()
        val base = stringResource(R.string.community_leave_confirm, groupName)
        val text = if (state.isAdmin) base + "\n\n" + stringResource(R.string.community_leave_admin_warning) else base
        ConfirmDialog(
            busy = state.isBusy,
            text = text,
            confirmText = stringResource(R.string.community_leave),
            onDismiss = { showLeave = false },
            onConfirm = {
                showLeave = false
                viewModel.leave {}
            },
        )
    }
    if (state.showTrainingConsent) {
        TrainingConsentDialog(
            onDismiss = viewModel::dismissTrainingConsent,
            onConfirm = viewModel::confirmTrainingConsent,
        )
    }
}

// ---------------------------------------------------------------- Grupa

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
private fun GroupCard(
    group: Group?,
    userId: String?,
    isAdmin: Boolean,
    busy: Boolean,
    onCreate: () -> Unit,
    onJoin: () -> Unit,
    onRename: () -> Unit,
    onRemove: (GroupMember) -> Unit,
    onTransfer: (GroupMember) -> Unit,
    onCreateInvite: () -> Unit,
    onRevokeInvite: () -> Unit,
    onCopyCode: (String) -> Unit,
    onShareInvite: (url: String, code: String) -> Unit,
    onLeave: () -> Unit,
) {
    val c = KaucTheme.colors
    KaucCard(modifier = Modifier.fillMaxWidth()) {
        if (group == null) {
            SectionTitle(stringResource(R.string.community_group_title))
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.community_group_explain),
                color = c.pom,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(14.dp))
            GradientButton(
                text = stringResource(R.string.community_create_group),
                onClick = onCreate,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            GradientButton(
                text = stringResource(R.string.community_join_with_code),
                onClick = onJoin,
                modifier = Modifier.fillMaxWidth(),
                variant = ButtonVariant.Soft,
            )
            return@KaucCard
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.community_group_title),
                    color = c.pom,
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(
                    text = group.name,
                    color = c.tusz,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (isAdmin) {
                TextButton(onClick = onRename, enabled = !busy) {
                    Text(stringResource(R.string.community_rename), color = c.zielenTekst)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.community_members_info, group.members.size, MAX_MEMBERS),
            color = c.pom,
            style = MaterialTheme.typography.labelMedium,
        )
        Spacer(Modifier.height(4.dp))
        group.members.forEach { m ->
            MemberRow(
                member = m,
                isSelf = m.id == userId,
                showMenu = isAdmin && m.id != userId,
                onRemove = { onRemove(m) },
                onTransfer = { onTransfer(m) },
            )
        }

        if (isAdmin) {
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(c.linia),
            )
            Spacer(Modifier.height(10.dp))
            SectionTitle(stringResource(R.string.community_invite_section))
            Spacer(Modifier.height(8.dp))
            val invite = group.invite?.takeIf { it.expiresAt > System.currentTimeMillis() }
            if (invite == null) {
                Text(
                    text = stringResource(R.string.community_invite_none),
                    color = c.pom,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(10.dp))
                GradientButton(
                    text = stringResource(R.string.community_invite_create),
                    onClick = onCreateInvite,
                    modifier = Modifier.fillMaxWidth(),
                    loading = busy,
                    enabled = !busy,
                )
            } else {
                Text(
                    text = invite.code,
                    color = c.tusz,
                    fontFamily = Lato,
                    fontWeight = FontWeight.Black,
                    fontSize = 36.sp,
                    letterSpacing = 6.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.community_invite_expires, formatDateTime(invite.expiresAt)),
                    color = c.pom,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                GradientButton(
                    text = stringResource(R.string.community_invite_share),
                    onClick = { onShareInvite(invite.url, invite.code) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GradientButton(
                        text = stringResource(R.string.community_invite_copy),
                        onClick = { onCopyCode(invite.code) },
                        modifier = Modifier.weight(1f),
                        variant = ButtonVariant.Soft,
                    )
                    GradientButton(
                        text = stringResource(R.string.community_invite_revoke),
                        onClick = onRevokeInvite,
                        modifier = Modifier.weight(1f),
                        variant = ButtonVariant.Ghost,
                        enabled = !busy,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        GradientButton(
            text = stringResource(R.string.community_leave),
            onClick = onLeave,
            modifier = Modifier.fillMaxWidth(),
            variant = ButtonVariant.Ghost,
            enabled = !busy,
        )
    }
}

private fun memberName(m: GroupMember): String = "${m.firstName} ${m.lastName}".trim()

@Composable
private fun MemberRow(
    member: GroupMember,
    isSelf: Boolean,
    showMenu: Boolean,
    onRemove: () -> Unit,
    onTransfer: () -> Unit,
) {
    val c = KaucTheme.colors
    val initials = listOf(member.firstName, member.lastName)
        .mapNotNull { it.firstOrNull()?.uppercaseChar()?.toString() }
        .joinToString("")
        .ifEmpty { "?" }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NetworkAvatar(letter = initials, color = c.zielenTekst, size = 40.dp)
        Column(Modifier.weight(1f)) {
            Text(
                text = memberName(member),
                color = c.tusz,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (member.isAdmin) Badge(stringResource(R.string.community_badge_admin), highlighted = true)
                if (isSelf) Badge(stringResource(R.string.community_badge_you), highlighted = false)
            }
        }
        if (showMenu) {
            var open by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { open = true }) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.community_member_menu),
                        tint = c.pom,
                    )
                }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.community_remove_member)) },
                        onClick = {
                            open = false
                            onRemove()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.community_transfer_admin)) },
                        onClick = {
                            open = false
                            onTransfer()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun Badge(text: String, highlighted: Boolean) {
    val c = KaucTheme.colors
    Text(
        text = text,
        color = if (highlighted) c.zielenTekst else c.pom,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .background(if (highlighted) c.mieta else c.linia, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

// ---------------------------------------------------------------- Linki

@Composable
private fun LinksCard(
    shares: List<Share>,
    onShare: (Share) -> Unit,
    onRevoke: (Share) -> Unit,
) {
    val c = KaucTheme.colors
    KaucCard(modifier = Modifier.fillMaxWidth()) {
        SectionTitle(stringResource(R.string.community_links_title))
        Spacer(Modifier.height(8.dp))
        if (shares.isEmpty()) {
            Text(
                text = stringResource(R.string.community_links_empty),
                color = c.pom,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        shares.forEach { s ->
            val now = System.currentTimeMillis()
            val active = !s.revoked && s.expiresAt > now
            val statusText = when {
                s.revoked -> stringResource(R.string.community_link_revoked)
                s.expiresAt <= now -> stringResource(R.string.community_link_expired)
                else -> {
                    val days = TimeUnit.MILLISECONDS.toDays(s.expiresAt - now).toInt()
                    if (days <= 0) stringResource(R.string.community_link_expires_today)
                    else pluralStringResource(R.plurals.community_link_expires_days, days, days)
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .alpha(if (active) 1f else 0.5f),
            ) {
                Text(
                    text = stringResource(R.string.community_link_vouchers, s.voucherIds.size),
                    color = c.tusz,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(text = statusText, color = c.pom, style = MaterialTheme.typography.labelMedium)
                if (active) {
                    Row(
                        modifier = Modifier.padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GradientButton(
                            text = stringResource(R.string.community_link_share),
                            onClick = { onShare(s) },
                            modifier = Modifier.weight(1f),
                            variant = ButtonVariant.Soft,
                        )
                        GradientButton(
                            text = stringResource(R.string.community_link_revoke),
                            onClick = { onRevoke(s) },
                            modifier = Modifier.weight(1f),
                            variant = ButtonVariant.Ghost,
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Nauka

@Composable
private fun TrainingCard(enabled: Boolean, onToggle: (Boolean) -> Unit) {
    val c = KaucTheme.colors
    KaucCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.toggleable(
                value = enabled,
                role = Role.Switch,
                onValueChange = onToggle,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                SectionTitle(stringResource(R.string.community_training_title))
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.community_training_desc),
                    color = c.pom,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.size(12.dp))
            Switch(
                checked = enabled,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(checkedTrackColor = c.zielen),
            )
        }
    }
}

@Composable
private fun TrainingConsentDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val context = LocalContext.current
    val url = stringResource(R.string.community_privacy_url)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.community_training_dialog_title)) },
        text = {
            Column {
                Text(stringResource(R.string.community_training_dialog_text))
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.community_privacy_policy),
                    color = KaucTheme.colors.zielenTekst,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable(
                        onClickLabel = stringResource(R.string.community_privacy_open_label),
                        role = Role.Button,
                    ) {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.community_training_agree)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.community_cancel)) }
        },
    )
}

// ---------------------------------------------------------------- Dialogi

@Composable
private fun NameDialog(
    title: String,
    initial: String,
    confirmText: String,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            KaucTextField(
                label = stringResource(R.string.community_group_name),
                value = name,
                onValueChange = { name = it.take(40) },
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank() && !busy) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.community_cancel)) }
        },
    )
}

@Composable
private fun JoinDialog(
    initialCode: String,
    preview: InvitePreviewState,
    busy: Boolean,
    onCodeComplete: (String) -> Unit,
    onCodeChanged: () -> Unit,
    onDismiss: () -> Unit,
    onJoin: (String) -> Unit,
) {
    var code by remember { mutableStateOf(normalizeInviteCode(initialCode)) }
    LaunchedEffect(Unit) {
        if (code.length == 6) onCodeComplete(code)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.community_join_title)) },
        text = {
            Column {
                KaucTextField(
                    label = stringResource(R.string.community_code_label),
                    value = code,
                    onValueChange = { raw ->
                        val next = normalizeInviteCode(raw)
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
                    is InvitePreviewState.Ready -> {
                        val p = preview.preview
                        Text(
                            stringResource(R.string.community_preview_name, p.name),
                            fontWeight = FontWeight.Bold,
                        )
                        Text(stringResource(R.string.community_preview_admin, p.adminName))
                        Text(stringResource(R.string.community_preview_members, p.memberCount))
                        if (p.full) {
                            Text(
                                stringResource(R.string.community_preview_full),
                                color = KaucTheme.colors.koralTekst,
                            )
                        }
                    }
                    is InvitePreviewState.Failed -> Text(preview.message ?: stringResource(R.string.community_toast_network), color = KaucTheme.colors.koralTekst)
                    else -> Unit
                }
            }
        },
        confirmButton = {
            val ready = (preview as? InvitePreviewState.Ready)?.preview
            TextButton(
                onClick = { onJoin(code) },
                enabled = ready != null && !ready.full && !busy,
            ) { Text(stringResource(R.string.community_join)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.community_cancel)) }
        },
    )
}

@Composable
private fun ConfirmDialog(
    text: String,
    confirmText: String,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !busy) { Text(confirmText, color = KaucTheme.colors.koralTekst) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.community_cancel)) }
        },
    )
}

// ---------------------------------------------------------------- Pomocnicze

private const val CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

private fun normalizeInviteCode(raw: String): String =
    raw.uppercase().filter { it in CODE_ALPHABET }.take(6)

internal fun shareText(context: Context, text: String, chooserTitle: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching { context.startActivity(Intent.createChooser(send, chooserTitle)) }
}

internal fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
}

private val dateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

private fun formatDateTime(epochMs: Long): String =
    dateTimeFormatter.format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()))
