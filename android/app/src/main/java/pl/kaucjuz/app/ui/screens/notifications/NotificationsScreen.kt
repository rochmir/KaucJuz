package pl.kaucjuz.app.ui.screens.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AssignmentTurnedIn
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.GroupRemove
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.kaucjuz.app.R
import pl.kaucjuz.app.data.notifications.AppNotification
import pl.kaucjuz.app.data.repository.INVITE_GROUP
import pl.kaucjuz.app.data.repository.ReportStatus
import pl.kaucjuz.app.data.repository.ReportType
import pl.kaucjuz.app.ui.components.ButtonVariant
import pl.kaucjuz.app.ui.components.GradientButton
import pl.kaucjuz.app.ui.components.KaucCard
import pl.kaucjuz.app.ui.components.KaucTopBar
import pl.kaucjuz.app.ui.components.LocalToastHostState
import pl.kaucjuz.app.ui.theme.KaucShapes
import pl.kaucjuz.app.ui.theme.KaucTheme
import pl.kaucjuz.app.ui.theme.kaucShadow
import pl.kaucjuz.app.util.Money
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val timeOnlyFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val dateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    onBack: () -> Unit,
    onOpenReceived: () -> Unit,
    onOpenGroup: () -> Unit,
    onOpenFriends: () -> Unit,
    onOpenVersion: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenVoucher: (String) -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NotificationsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = KaucTheme.colors
    val context = LocalContext.current
    val toastHost = LocalToastHostState.current

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onResume()
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            val msg = when (event) {
                is NotificationsEvent.Message -> context.getString(event.resId)
                is NotificationsEvent.Text -> event.text
            }
            toastHost.showSnackbar(msg)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = c.tlo,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            KaucTopBar(
                title = stringResource(R.string.notifications_title),
                onBack = onBack,
                actions = {
                    if (state.unreadCount > 0) {
                        MarkAllReadButton(onClick = viewModel::markAllRead)
                    }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.navigationBars),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (state.items.isEmpty()) {
                    item(key = "empty") {
                        EmptyNotificationsCard()
                    }
                } else {
                    items(
                        items = state.items,
                        key = { it.id },
                    ) { item ->
                        NotificationCard(
                            item = item,
                            actingInviteId = state.actingInviteId,
                            onClick = {
                                viewModel.markRead(item.id)
                                when (item) {
                                    is AppNotification.PendingInvite -> {
                                        if (item.inviteType == INVITE_GROUP) onOpenGroup() else onOpenFriends()
                                    }
                                    is AppNotification.ReceivedVoucher -> onOpenReceived()
                                    is AppNotification.NewFriend -> onOpenFriends()
                                    is AppNotification.GroupMemberJoined,
                                    is AppNotification.GroupMemberLeft,
                                    is AppNotification.RemovedFromGroup,
                                    is AppNotification.BecameGroupAdmin,
                                    -> onOpenGroup()
                                    is AppNotification.AppUpdateAvailable -> onOpenVersion()
                                    is AppNotification.ReportStatusChanged,
                                    is AppNotification.ReportReply,
                                    -> onOpenReports()
                                    is AppNotification.VoucherExpiring -> onOpenVoucher(item.voucherId)
                                    is AppNotification.IncompleteProfile -> onOpenProfile()
                                }
                            },
                            onAcceptInvite = { inviteId, type -> viewModel.acceptInvite(inviteId, type) },
                            onDeclineInvite = { inviteId -> viewModel.declineInvite(inviteId) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkAllReadButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = KaucTheme.colors
    val cd = stringResource(R.string.notifications_mark_all_read)
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = cd },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .kaucShadow(CircleShape)
                .clip(CircleShape)
                .background(c.pow),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.DoneAll,
                contentDescription = null,
                tint = c.tusz,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun EmptyNotificationsCard(modifier: Modifier = Modifier) {
    val c = KaucTheme.colors
    KaucCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(c.mieta),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsNone,
                    contentDescription = null,
                    tint = c.zielenTekst,
                    modifier = Modifier.size(28.dp),
                )
            }
            Text(
                text = stringResource(R.string.notifications_empty_title),
                color = c.tusz,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.notifications_empty_desc),
                color = c.pom,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private data class NotificationVisual(
    val icon: ImageVector,
    val iconBg: Color,
    val iconFg: Color,
    val title: String,
    val body: String,
)

@Composable
private fun NotificationCard(
    item: AppNotification,
    actingInviteId: String?,
    onClick: () -> Unit,
    onAcceptInvite: (inviteId: String, type: String) -> Unit,
    onDeclineInvite: (inviteId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = KaucTheme.colors
    val visual = resolveVisual(item)
    val timeLabel = formatNotificationTime(item.timestamp)

    val cardModifier = if (item.unread) {
        modifier
            .fillMaxWidth()
            .border(1.5.dp, c.zielen.copy(alpha = 0.55f), KaucShapes.Card)
    } else {
        modifier.fillMaxWidth()
    }

    KaucCard(
        modifier = cardModifier,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(visual.iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = visual.icon,
                    contentDescription = null,
                    tint = visual.iconFg,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = visual.title,
                        color = c.tusz,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (item.unread) FontWeight.Bold else FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (item.unread) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(c.zielen),
                        )
                    }
                }
                Text(
                    text = visual.body,
                    color = c.pom,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                if (timeLabel != null) {
                    Text(
                        text = timeLabel,
                        color = c.pom,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }

        if (item is AppNotification.PendingInvite) {
            val isThisActing = actingInviteId == item.inviteId
            val anyActing = actingInviteId != null
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GradientButton(
                    text = stringResource(R.string.notifications_invite_decline),
                    onClick = { onDeclineInvite(item.inviteId) },
                    modifier = Modifier.weight(1f),
                    variant = ButtonVariant.Ghost,
                    enabled = !anyActing,
                )
                GradientButton(
                    text = stringResource(R.string.notifications_invite_accept),
                    onClick = { onAcceptInvite(item.inviteId, item.inviteType) },
                    modifier = Modifier.weight(1f),
                    variant = ButtonVariant.Primary,
                    enabled = !anyActing,
                    loading = isThisActing,
                )
            }
        }
    }
}

@Composable
private fun resolveVisual(item: AppNotification): NotificationVisual {
    val c = KaucTheme.colors
    return when (item) {
        is AppNotification.PendingInvite -> {
            val isGroup = item.inviteType == INVITE_GROUP
            NotificationVisual(
                icon = if (isGroup) Icons.Rounded.GroupAdd else Icons.Rounded.PersonAdd,
                iconBg = c.mieta,
                iconFg = c.zielenTekst,
                title = stringResource(
                    if (isGroup) R.string.notifications_invite_group_title else R.string.notifications_invite_friend_title,
                ),
                body = when {
                    isGroup && !item.groupName.isNullOrBlank() ->
                        stringResource(R.string.notifications_invite_group_body, item.senderName, item.groupName)
                    isGroup ->
                        stringResource(R.string.notifications_invite_group_body_noname, item.senderName)
                    else ->
                        stringResource(R.string.notifications_invite_friend_body, item.senderName)
                },
            )
        }
        is AppNotification.ReceivedVoucher -> NotificationVisual(
            icon = Icons.Rounded.CardGiftcard,
            iconBg = c.mieta,
            iconFg = c.zielenTekst,
            title = stringResource(R.string.notifications_received_title),
            body = pluralStringResource(
                R.plurals.notifications_received_body,
                item.voucherCount,
                item.senderName,
                item.voucherCount,
            ),
        )
        is AppNotification.NewFriend -> NotificationVisual(
            icon = Icons.Rounded.PersonAdd,
            iconBg = c.mieta,
            iconFg = c.zielenTekst,
            title = stringResource(R.string.notifications_new_friend_title),
            body = stringResource(R.string.notifications_new_friend_body, item.friendName),
        )
        is AppNotification.GroupMemberJoined -> NotificationVisual(
            icon = Icons.Rounded.GroupAdd,
            iconBg = c.mieta,
            iconFg = c.zielenTekst,
            title = stringResource(R.string.notifications_group_joined_title),
            body = stringResource(R.string.notifications_group_joined_body, item.memberName, item.groupName),
        )
        is AppNotification.GroupMemberLeft -> NotificationVisual(
            icon = Icons.Rounded.Group,
            iconBg = c.sloncTlo,
            iconFg = c.sloncTekst,
            title = stringResource(R.string.notifications_group_left_title),
            body = stringResource(R.string.notifications_group_left_body, item.memberName, item.groupName),
        )
        is AppNotification.RemovedFromGroup -> NotificationVisual(
            icon = Icons.Rounded.GroupRemove,
            iconBg = c.koralTlo,
            iconFg = c.koralTekst,
            title = stringResource(R.string.notifications_group_removed_title),
            body = stringResource(R.string.notifications_group_removed_body, item.groupName),
        )
        is AppNotification.BecameGroupAdmin -> NotificationVisual(
            icon = Icons.Rounded.AdminPanelSettings,
            iconBg = c.mieta,
            iconFg = c.zielenTekst,
            title = stringResource(R.string.notifications_group_admin_title),
            body = stringResource(R.string.notifications_group_admin_body, item.groupName),
        )
        is AppNotification.AppUpdateAvailable -> NotificationVisual(
            icon = Icons.Rounded.SystemUpdate,
            iconBg = if (item.critical) c.koralTlo else c.blekitTlo,
            iconFg = if (item.critical) c.koralTekst else c.blekitTekst,
            title = stringResource(
                if (item.critical) R.string.notifications_update_critical_title else R.string.notifications_update_title,
            ),
            body = stringResource(
                if (item.critical) R.string.notifications_update_critical_body else R.string.notifications_update_body,
                item.versionName,
            ),
        )
        is AppNotification.ReportStatusChanged -> {
            val typeLabel = stringResource(reportTypeLabelRes(item.reportType))
            val statusLabel = stringResource(reportStatusLabelRes(item.status))
            NotificationVisual(
                icon = Icons.Rounded.AssignmentTurnedIn,
                iconBg = c.blekitTlo,
                iconFg = c.blekitTekst,
                title = stringResource(R.string.notifications_report_status_title),
                body = stringResource(R.string.notifications_report_status_body, typeLabel, statusLabel),
            )
        }
        is AppNotification.ReportReply -> {
            val typeLabel = stringResource(reportTypeLabelRes(item.reportType))
            NotificationVisual(
                icon = Icons.Rounded.Forum,
                iconBg = c.blekitTlo,
                iconFg = c.blekitTekst,
                title = stringResource(R.string.notifications_report_reply_title),
                body = stringResource(R.string.notifications_report_reply_body, typeLabel, item.replyPreview),
            )
        }
        is AppNotification.VoucherExpiring -> {
            val net = item.networkName ?: stringResource(R.string.notifications_voucher_network_fallback)
            val amount = Money.format(item.amountGr)
            val days = (item.daysUntilExpiry ?: 0L).coerceAtLeast(0L).toInt()
            NotificationVisual(
                icon = Icons.Rounded.Schedule,
                iconBg = c.sloncTlo,
                iconFg = c.sloncTekst,
                title = stringResource(R.string.notifications_voucher_expiring_title),
                body = if (days == 0) {
                    stringResource(R.string.notifications_voucher_expiring_today, net, amount)
                } else {
                    pluralStringResource(R.plurals.notifications_voucher_expiring_days, days, net, amount, days)
                },
            )
        }
        is AppNotification.IncompleteProfile -> NotificationVisual(
            icon = Icons.Rounded.ManageAccounts,
            iconBg = c.sloncTlo,
            iconFg = c.sloncTekst,
            title = stringResource(R.string.notifications_profile_incomplete_title),
            body = stringResource(R.string.notifications_profile_incomplete_body),
        )
    }
}

private fun reportTypeLabelRes(type: ReportType): Int = when (type) {
    ReportType.BUG -> R.string.report_type_bug
    ReportType.IDEA -> R.string.report_type_idea
    ReportType.OTHER -> R.string.report_type_other
}

private fun reportStatusLabelRes(status: ReportStatus): Int = when (status) {
    ReportStatus.SENT -> R.string.report_status_sent
    ReportStatus.ACCEPTED -> R.string.report_status_accepted
    ReportStatus.REJECTED -> R.string.report_status_rejected
    ReportStatus.DONE -> R.string.report_status_done
}

@Composable
private fun formatNotificationTime(timestampMs: Long): String? {
    if (timestampMs <= 0L) return null
    val zone = ZoneId.systemDefault()
    val dateTime = Instant.ofEpochMilli(timestampMs).atZone(zone)
    return if (dateTime.toLocalDate() == LocalDate.now(zone)) {
        stringResource(R.string.notifications_time_today, timeOnlyFormatter.format(dateTime))
    } else {
        dateTimeFormatter.format(dateTime)
    }
}
