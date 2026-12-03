package pl.kaucjuz.app.ui.screens.shared

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.kaucjuz.app.R
import pl.kaucjuz.app.data.remote.dto.SentInviteDto
import pl.kaucjuz.app.data.repository.INVITE_FRIEND
import pl.kaucjuz.app.data.repository.INVITE_GROUP
import pl.kaucjuz.app.domain.model.Friend
import pl.kaucjuz.app.domain.model.Group
import pl.kaucjuz.app.domain.model.GroupMember
import pl.kaucjuz.app.ui.components.ButtonVariant
import pl.kaucjuz.app.ui.components.GradientButton
import pl.kaucjuz.app.ui.components.InviteMethodsPanel
import pl.kaucjuz.app.ui.components.KaucCard
import pl.kaucjuz.app.ui.components.KaucTextField
import pl.kaucjuz.app.ui.components.KaucTopBar
import pl.kaucjuz.app.ui.components.LocalToastHostState
import pl.kaucjuz.app.ui.components.NetworkAvatar
import pl.kaucjuz.app.ui.theme.KaucShapes
import pl.kaucjuz.app.ui.theme.KaucTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val MAX_MEMBERS = 8

/** Ustawienia grupy rodzinnej. [initialJoinCode] (np. z deep linku) otwiera okno "Dołącz kodem" z wpisanym kodem. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupScreen(
    onBack: () -> Unit,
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
    var showJoin by rememberSaveable { mutableStateOf(initialJoinCode != null) }
    var showRename by remember { mutableStateOf(false) }
    var showLeave by remember { mutableStateOf(false) }
    var showInviteFriends by remember { mutableStateOf(false) }
    var removeTarget by remember { mutableStateOf<GroupMember?>(null) }
    var transferTarget by remember { mutableStateOf<GroupMember?>(null) }

    val friendIds = remember(state.friends) { state.friends.mapTo(HashSet()) { it.id } }
    val sentGroupInvites = remember(state.sentInvites) { sentInvitesByRecipient(state.sentInvites, INVITE_GROUP) }
    val sentFriendInvites = remember(state.sentInvites) { sentInvitesByRecipient(state.sentInvites, INVITE_FRIEND) }
    val invitableFriends = remember(state.friends, state.group) { invitableFriendsForGroup(state.friends, state.group) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = c.tlo,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { KaucTopBar(title = stringResource(R.string.community_group_title), onBack = onBack) },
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
                item(key = "group") {
                    GroupCard(
                        group = state.group,
                        userId = state.userId,
                        isAdmin = state.isAdmin,
                        busy = state.isBusy,
                        friendIds = friendIds,
                        sentFriendInvites = sentFriendInvites,
                        onCreate = { showCreate = true },
                        onJoin = { showJoin = true },
                        onRename = { showRename = true },
                        onRemove = { removeTarget = it },
                        onTransfer = { transferTarget = it },
                        onInviteFriendToFriends = viewModel::sendFriendInvite,
                        onOpenInviteFriends = {
                            viewModel.clearInviteDialogError()
                            showInviteFriends = true
                        },
                        onCreateInvite = viewModel::createInvite,
                        onRevokeInvite = viewModel::revokeInvite,
                        onCopyCode = { code ->
                            copyToClipboard(context, "kod", code)
                            viewModel.toast(R.string.community_toast_code_copied)
                        },
                        onCopyLink = { url ->
                            copyToClipboard(context, "link", url)
                            viewModel.toast(R.string.community_toast_link_copied)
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
            }
        }
    }

    // ---- Dialogi ----

    if (showInviteFriends && state.group != null && state.isAdmin) {
        val group = state.group!!
        InviteFriendToGroupDialog(
            hasFriends = state.friends.isNotEmpty(),
            invitableFriends = invitableFriends,
            sentGroupInvites = sentGroupInvites,
            isGroupFull = group.members.size >= MAX_MEMBERS,
            busy = state.isBusy,
            error = state.inviteDialogError,
            onInvite = viewModel::sendGroupInvite,
            onWithdraw = { inviteId -> viewModel.withdrawInvite(inviteId, inDialog = true) },
            onDismiss = {
                viewModel.clearInviteDialogError()
                showInviteFriends = false
            },
        )
    }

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
    friendIds: Set<String>,
    sentFriendInvites: Map<String, SentInviteDto>,
    onCreate: () -> Unit,
    onJoin: () -> Unit,
    onRename: () -> Unit,
    onRemove: (GroupMember) -> Unit,
    onTransfer: (GroupMember) -> Unit,
    onInviteFriendToFriends: (String) -> Unit,
    onOpenInviteFriends: () -> Unit,
    onCreateInvite: () -> Unit,
    onRevokeInvite: () -> Unit,
    onCopyCode: (String) -> Unit,
    onCopyLink: (String) -> Unit,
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
                TextButton(
                    onClick = onRename,
                    enabled = !busy,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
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
            val canInvite = canInviteMemberAsFriend(m.id, userId, friendIds)
            val isFriendInviteSent = m.id in sentFriendInvites
            MemberRow(
                member = m,
                isSelf = m.id == userId,
                showMenu = isAdmin && m.id != userId,
                canInviteToFriends = canInvite,
                friendInviteSent = isFriendInviteSent,
                busy = busy,
                onInviteToFriends = { onInviteFriendToFriends(m.id) },
                onRemove = { onRemove(m) },
                onTransfer = { onTransfer(m) },
            )
        }

        if (isAdmin) {
            Spacer(Modifier.height(10.dp))
            GradientButton(
                text = stringResource(R.string.invites05_invite_friend_action),
                onClick = onOpenInviteFriends,
                modifier = Modifier.fillMaxWidth(),
                variant = ButtonVariant.Soft,
                enabled = !busy,
            )

            Spacer(Modifier.height(12.dp))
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
                    text = stringResource(R.string.invites05_group_code_info),
                    color = c.pom,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(10.dp))
                GradientButton(
                    text = stringResource(R.string.invites05_group_code_generate),
                    onClick = onCreateInvite,
                    modifier = Modifier.fillMaxWidth(),
                    loading = busy,
                    enabled = !busy,
                )
            } else {
                InviteMethodsPanel(
                    code = invite.code,
                    url = invite.url,
                    infoText = stringResource(R.string.invites05_group_one_time_expires, formatDateTime(invite.expiresAt)),
                    onCopyCode = { onCopyCode(invite.code) },
                    onCopyLink = { onCopyLink(invite.url) },
                    onShare = { onShareInvite(invite.url, invite.code) },
                )
                Spacer(Modifier.height(8.dp))
                GradientButton(
                    text = stringResource(R.string.community_invite_revoke),
                    onClick = onRevokeInvite,
                    modifier = Modifier.fillMaxWidth(),
                    variant = ButtonVariant.Ghost,
                    enabled = !busy,
                )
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
    canInviteToFriends: Boolean,
    friendInviteSent: Boolean,
    busy: Boolean,
    onInviteToFriends: () -> Unit,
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
                overflow = TextOverflow.Ellipsis,
            )
            if (member.isAdmin || isSelf || (canInviteToFriends && friendInviteSent)) {
                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (member.isAdmin) Badge(stringResource(R.string.community_badge_admin), highlighted = true)
                    if (isSelf) Badge(stringResource(R.string.community_badge_you), highlighted = false)
                    if (canInviteToFriends && friendInviteSent) {
                        Badge(stringResource(R.string.invites05_sent_status), highlighted = true)
                    }
                }
            }
            if (canInviteToFriends && !friendInviteSent) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(KaucShapes.Pill)
                        .clickable(
                            enabled = !busy,
                            role = Role.Button,
                            onClick = onInviteToFriends,
                        ),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = stringResource(R.string.invites05_invite_to_friends),
                        color = if (busy) c.pom else c.zielenTekst,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .background(if (busy) c.linia else c.mieta, KaucShapes.Pill)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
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

// ---------------------------------------------------------------- Dialogi

@Composable
private fun InviteFriendToGroupDialog(
    hasFriends: Boolean,
    invitableFriends: List<Friend>,
    sentGroupInvites: Map<String, SentInviteDto>,
    isGroupFull: Boolean,
    busy: Boolean,
    error: InviteDialogError?,
    onInvite: (String) -> Unit,
    onWithdraw: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = KaucTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.invites05_invite_friend_dialog_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                error?.let { err ->
                    val errText = when (err) {
                        is InviteDialogError.Message -> stringResource(err.resId)
                        is InviteDialogError.Text -> err.text
                    }
                    Text(
                        text = errText,
                        color = c.koralTekst,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (isGroupFull) {
                    Text(
                        text = stringResource(R.string.invites05_error_group_full),
                        color = c.sloncTekst,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                when {
                    !hasFriends -> Text(
                        text = stringResource(R.string.invites05_invite_friend_empty),
                        color = c.pom,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    invitableFriends.isEmpty() -> Text(
                        text = stringResource(R.string.invites05_invite_friend_all_in_group),
                        color = c.pom,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    else -> invitableFriends.forEach { friend ->
                        val pending = sentGroupInvites[friend.id]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            NetworkAvatar(
                                letter = friendInitial(friend.name),
                                color = c.zielenTekst,
                                size = 36.dp,
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = friend.name,
                                    color = c.tusz,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (pending != null) {
                                    Text(
                                        text = stringResource(R.string.invites05_invited_status),
                                        color = c.zielenTekst,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            if (pending != null) {
                                TextButton(
                                    onClick = { onWithdraw(pending.id) },
                                    enabled = !busy,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.invites05_withdraw),
                                        color = c.koralTekst,
                                    )
                                }
                            } else {
                                TextButton(
                                    onClick = { onInvite(friend.id) },
                                    enabled = !busy && !isGroupFull,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.invites05_invite_action),
                                        color = if (!busy && !isGroupFull) c.zielenTekst else c.pom,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.archive_close)) }
        },
    )
}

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
            TextButton(
                onClick = { onConfirm(name) },
                enabled = name.isNotBlank() && !busy,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.community_cancel)) }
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
    var code by rememberSaveable { mutableStateOf(normalizeInviteCode(initialCode)) }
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
                    is InvitePreviewState.Failed -> Text(
                        preview.message ?: stringResource(R.string.community_toast_network),
                        color = KaucTheme.colors.koralTekst,
                    )
                    else -> Unit
                }
            }
        },
        confirmButton = {
            val ready = (preview as? InvitePreviewState.Ready)?.preview
            TextButton(
                onClick = { onJoin(code) },
                enabled = ready != null && !ready.full && !busy,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.community_join)) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.community_cancel)) }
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
            TextButton(
                onClick = onConfirm,
                enabled = !busy,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(confirmText, color = KaucTheme.colors.koralTekst) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.community_cancel)) }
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
