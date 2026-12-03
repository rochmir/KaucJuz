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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoveToInbox
import androidx.compose.material.icons.rounded.People
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.kaucjuz.app.R
import pl.kaucjuz.app.ui.components.KaucCard
import pl.kaucjuz.app.ui.components.KaucTopBar
import pl.kaucjuz.app.ui.components.LocalToastHostState
import pl.kaucjuz.app.ui.components.bottomBarContentPadding
import pl.kaucjuz.app.ui.theme.KaucTheme

/**
 * Zakładka Społeczność: kafelki prowadzące do grupy rodzinnej, udostępnionych bonów,
 * znajomych oraz otrzymanych bonów.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedScreen(
    onOpenGroup: () -> Unit,
    onOpenFriends: () -> Unit,
    onOpenShares: () -> Unit,
    onOpenReceived: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CommunityViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = KaucTheme.colors
    val toastHost = LocalToastHostState.current

    val context = LocalContext.current

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResume() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { e ->
            toastHost.showSnackbar(
                when (e) {
                    is CommunityEvent.Message -> context.getString(e.resId)
                    is CommunityEvent.Text -> e.text
                },
            )
        }
    }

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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CommunityTile(
                        icon = Icons.Rounded.Group,
                        title = stringResource(R.string.community_group_title),
                        subtitle = state.group?.name ?: stringResource(R.string.community_tile_group_none),
                        onClick = onOpenGroup,
                        modifier = Modifier.weight(1f),
                    )
                    CommunityTile(
                        icon = Icons.Rounded.Link,
                        title = stringResource(R.string.community_shared_title),
                        subtitle = if (state.sharedVoucherCount == 0) {
                            stringResource(R.string.shared_tile_none)
                        } else {
                            pluralStringResource(
                                R.plurals.shared_tile_vouchers_active,
                                state.sharedVoucherCount,
                                state.sharedVoucherCount,
                            )
                        },
                        onClick = onOpenShares,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CommunityTile(
                        icon = Icons.Rounded.People,
                        title = stringResource(R.string.friends_title),
                        subtitle = if (state.friendCount == 0) {
                            stringResource(R.string.friends_tile_none)
                        } else {
                            pluralStringResource(R.plurals.friends_tile_count, state.friendCount, state.friendCount)
                        },
                        onClick = onOpenFriends,
                        modifier = Modifier.weight(1f),
                    )
                    CommunityTile(
                        icon = Icons.Rounded.MoveToInbox,
                        title = stringResource(R.string.received_title),
                        subtitle = if (state.receivedCount == 0) {
                            stringResource(R.string.received_tile_none)
                        } else {
                            pluralStringResource(
                                R.plurals.received_tile_waiting,
                                state.receivedCount,
                                state.receivedCount,
                            )
                        },
                        onClick = onOpenReceived,
                        modifier = Modifier.weight(1f),
                        badge = state.receivedCount,
                    )
                }
            }
        }
    }
}

private val CommunityTileHeight = 156.dp

@Composable
private fun CommunityTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: Int = 0,
) {
    val c = KaucTheme.colors
    KaucCard(
        modifier = modifier.height(CommunityTileHeight),
        onClick = onClick,
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(c.mieta),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = c.zielenTekst, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.weight(1f))
            if (badge > 0) {
                Text(
                    text = badge.toString(),
                    color = if (c.isDark) c.ink else Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .background(c.koralTekst, CircleShape)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = title,
            color = c.tusz,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            color = c.pom,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
