package pl.kaucjuz.app.ui.screens.wallet

import androidx.compose.runtime.remember
import androidx.compose.material3.ripple
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import pl.kaucjuz.app.ui.screens.voucher.FamilyChip
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.kaucjuz.app.R
import pl.kaucjuz.app.domain.model.VoucherStatus
import pl.kaucjuz.app.ui.components.CircleIconButton
import pl.kaucjuz.app.ui.components.GradientButton
import pl.kaucjuz.app.ui.components.bottomBarContentPadding
import pl.kaucjuz.app.ui.components.NetworkAvatar
import pl.kaucjuz.app.ui.components.StatusBadge
import pl.kaucjuz.app.ui.theme.KaucGradient
import pl.kaucjuz.app.ui.theme.KaucShapes
import pl.kaucjuz.app.ui.theme.KaucTheme
import pl.kaucjuz.app.ui.theme.Lato
import pl.kaucjuz.app.ui.theme.kaucShadow
import pl.kaucjuz.app.ui.theme.parseNetworkColor
import pl.kaucjuz.app.util.Money

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletScreen(
    onOpenVoucher: (String) -> Unit,
    onOpenSettings: () -> Unit = {},
    onShareMultiple: (List<String>) -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    initialFilter: String? = null,
    onFilterConsumed: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: WalletViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val unreadNotificationsCount by viewModel.unreadNotificationsCount.collectAsStateWithLifecycle()
    val c = KaucTheme.colors

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onResume()
    }

    // Filtr przekazany argumentem (stosowany raz na zmianę wartości)
    LaunchedEffect(initialFilter) {
        if (initialFilter != null) {
            viewModel.selectFilter(initialFilter)
            onFilterConsumed()
        }
    }

    // Odświeżanie w tle co 15 s, gdy ekran jest widoczny (RESUMED)
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(Unit) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                delay(15_000L)
                viewModel.syncQuietly()
            }
        }
    }

    BackHandler(enabled = state.isSelectionMode) {
        viewModel.exitSelectionMode()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = c.tlo,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (state.isSelectionMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .height(54.dp)
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    CircleIconButton(
                        icon = Icons.Default.Close,
                        contentDescription = "Wyjdź z trybu zaznaczania",
                        onClick = viewModel::exitSelectionMode,
                    )
                    val count = state.selectedVoucherIds.size
                    val sumText = Money.format(state.selectedSumGr)
                    Text(
                        text = "$count zaznaczone · $sumText",
                        color = c.tusz,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .height(56.dp)
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Image(
                        painter = painterResource(R.drawable.logo_kaucjuz),
                        contentDescription = stringResource(R.string.app_name),
                        modifier = Modifier.height(36.dp),
                    )
                    val avatar by viewModel.avatar.collectAsStateWithLifecycle(initialValue = null)
                    val avatarBmp = avatar
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        NotificationsBellButton(
                            unreadCount = unreadNotificationsCount,
                            onClick = onOpenNotifications,
                        )
                        if (avatarBmp == null) {
                            val settingsCd = stringResource(R.string.screen_settings)
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button, onClick = onOpenSettings)
                                    .semantics { contentDescription = settingsCd },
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
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = c.tusz,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button, onClick = onOpenSettings),
                                contentAlignment = Alignment.Center,
                            ) {
                                androidx.compose.foundation.Image(
                                    bitmap = avatarBmp.asImageBitmap(),
                                    contentDescription = stringResource(R.string.screen_settings),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape),
                                )
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (state.isSelectionMode) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                        .padding(bottom = bottomBarContentPadding()),
                ) {
                    val count = state.selectedVoucherIds.size
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.useSelected(toArchive = false) },
                            modifier = Modifier.weight(1f),
                            enabled = count > 0,
                        ) { Text("Wykorzystaj") }
                        OutlinedButton(
                            onClick = { viewModel.useSelected(toArchive = true) },
                            modifier = Modifier.weight(1f),
                            enabled = count > 0,
                        ) { Text("Do archiwum") }
                    }
                    Spacer(Modifier.height(8.dp))
                    GradientButton(
                        text = "Udostępnij ($count)",
                        onClick = {
                            val ids = state.selectedVoucherIds.toList()
                            viewModel.exitSelectionMode()
                            onShareMultiple(ids)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = count > 0 && state.selectedAllOwn,
                    )
                }
            } else {
                Spacer(Modifier.height(bottomBarContentPadding()))
            }
        },
    ) { paddingValues ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Karta Hero .d-hero
                item(key = "hero") {
                    WalletHero(sums = state.sums)
                }

                // Pigułki filtra sieci .d-pills
                item(key = "pills") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterPill(
                            label = stringResource(R.string.wallet_filter_all),
                            selected = state.selectedFilter == "wszystkie",
                            onClick = { viewModel.selectFilter("wszystkie") },
                        )
                        for (net in state.availableNetworks) {
                            FilterPill(
                                label = net.name,
                                selected = state.selectedFilter == net.id,
                                onClick = { viewModel.selectFilter(net.id) },
                            )
                        }
                    }
                }

                // Sekcja „Najbliższy termin ważności” / „data ↑”
                item(key = "section_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Text(
                            text = stringResource(R.string.wallet_section_nearest_expiry),
                            color = c.tusz,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(R.string.wallet_sort_date_asc),
                            color = c.pom,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }

                // Pusty stan lub lista bonów
                if (state.isEmpty) {
                    item(key = "empty_state") {
                        Text(
                            text = stringResource(R.string.wallet_empty_state),
                            color = c.pom,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp, horizontal = 16.dp),
                        )
                    }
                } else {
                    items(
                        items = state.vouchers,
                        key = { it.voucher.id },
                    ) { item ->
                        val isSelected = item.voucher.id in state.selectedVoucherIds
                        VoucherRow(
                            item = item,
                            isSelected = isSelected,
                            isSelectionMode = state.isSelectionMode,
                            onClick = {
                                if (state.isSelectionMode) {
                                    if (!item.voucher.used && item.voucher.status != VoucherStatus.EXPIRED) {
                                        viewModel.toggleSelection(item.voucher.id)
                                    }
                                } else {
                                    onOpenVoucher(item.voucher.id)
                                }
                            },
                            onLongClick = {
                                if (!item.voucher.used && item.voucher.status != VoucherStatus.EXPIRED) {
                                    if (state.isSelectionMode) {
                                        viewModel.toggleSelection(item.voucher.id)
                                    } else {
                                        viewModel.enterSelectionMode(item.voucher.id)
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WalletHero(sums: WalletSums, modifier: Modifier = Modifier) {
    val c = KaucTheme.colors
    val heroShape = RoundedCornerShape(24.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = heroShape,
                clip = false,
                ambientColor = c.turkus,
                spotColor = c.turkus,
            )
            .clip(heroShape)
            .background(KaucGradient),
    ) {
        // Znak wodny ic_petla w prawym górnym rogu
        Image(
            painter = painterResource(R.drawable.ic_petla),
            contentDescription = null,
            colorFilter = ColorFilter.tint(c.ink),
            modifier = Modifier
                .size(170.dp)
                .align(Alignment.TopEnd)
                .offset(x = 26.dp, y = (-18).dp)
                .alpha(0.13f),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 16.dp),
        ) {
            Text(
                text = stringResource(R.string.wallet_active_funds),
                color = c.ink,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
            )
            val zl = sums.activeGr / 100
            val gr = kotlin.math.abs(sums.activeGr % 100)
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
            ) {
                Text(
                    text = "%d,%02d".format(zl, gr),
                    color = c.ink,
                    style = TextStyle(
                        fontFamily = Lato,
                        fontWeight = FontWeight.Black,
                        fontSize = 42.sp,
                        lineHeight = 46.sp,
                    ),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.wallet_currency_zl),
                    color = c.ink,
                    style = TextStyle(
                        fontFamily = Lato,
                        fontWeight = FontWeight.Black,
                        fontSize = 22.sp,
                    ),
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }

            // Trzy kafelki .d-stats
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatCard(
                    title = stringResource(R.string.wallet_total),
                    amount = Money.format(sums.totalGr),
                    icon = Icons.Rounded.ConfirmationNumber,
                    modifier = Modifier.weight(1f),
                )
                StatCard(
                    title = stringResource(R.string.wallet_used),
                    amount = Money.format(sums.usedGr),
                    icon = Icons.Rounded.Payments,
                    modifier = Modifier.weight(1f),
                )
                StatCard(
                    title = stringResource(R.string.wallet_expired),
                    amount = Money.format(sums.expiredGr),
                    icon = Icons.Rounded.Warning,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun StatCard(
    title: String,
    amount: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    val c = KaucTheme.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.62f))
            .padding(horizontal = 8.dp, vertical = 7.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = c.ink,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = title,
                    color = c.ink,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    maxLines = 1,
                )
            }
            Text(
                text = amount,
                color = c.ink,
                style = TextStyle(
                    fontFamily = Lato,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp,
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = KaucTheme.colors
    val shape = KaucShapes.Pill
    val bg = if (selected) c.tusz else c.pow
    val fg = if (selected) c.pow else c.tusz

    var boxModifier = modifier
        .clickable(role = Role.RadioButton, onClick = onClick)
    if (!selected) {
        boxModifier = boxModifier.kaucShadow(shape)
    }
    boxModifier = boxModifier
        .clip(shape)
        .background(bg)
        .padding(horizontal = 14.dp, vertical = 8.dp)

    Box(modifier = boxModifier, contentAlignment = Alignment.Center) {
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VoucherRow(
    item: VoucherItemUi,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = KaucTheme.colors
    val networkName = item.network?.name ?: item.voucher.networkId?.replaceFirstChar { it.uppercase() } ?: "Brak"
    val networkLetter = item.network?.letter ?: item.voucher.networkId?.take(1)?.uppercase() ?: "?"
    val networkColor = parseNetworkColor(item.network?.color)

    val expiryText = if (item.voucher.expiry.isNullOrBlank()) {
        "bez terminu"
    } else if (item.voucher.status == VoucherStatus.EXPIRING && item.daysUntilExpiry != null) {
        stringResource(R.string.wallet_expiring_days_format, item.formattedExpiry, item.daysUntilExpiry)
    } else {
        stringResource(R.string.wallet_expiry_format, item.formattedExpiry)
    }

    val statusText = stringResource(
        when (item.voucher.status) {
            VoucherStatus.ACTIVE -> R.string.status_active
            VoucherStatus.EXPIRING -> R.string.status_expiring
            VoucherStatus.EXPIRED -> R.string.status_expired
            VoucherStatus.USED -> R.string.status_used
        }
    )
    val accessibilityDesc = "$networkName, ${item.formattedAmount}, $expiryText, $statusText"

    val shape = KaucShapes.Card
    var boxModifier = modifier
        .fillMaxWidth()
        .kaucShadow(shape)
        .clip(shape)
        .background(c.pow)

    if (isSelected) {
        boxModifier = boxModifier.border(2.dp, c.zielen, shape)
    }

    boxModifier = boxModifier
        .combinedClickable(
            role = Role.Button,
            onClick = onClick,
            onLongClick = onLongClick,
        )
        .semantics { contentDescription = accessibilityDesc }
        .then(if (item.isFaded) Modifier.alpha(0.62f) else Modifier)
        .padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)

    Box(modifier = boxModifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier.size(44.dp),
                contentAlignment = Alignment.Center,
            ) {
                NetworkAvatar(
                    letter = networkLetter,
                    color = networkColor,
                    size = 44.dp,
                )
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(c.zielen.copy(alpha = 0.88f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = networkName,
                        color = c.tusz,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                    )
                    if (item.voucher.family) {
                        FamilyChip()
                    }
                    if (item.voucher.syncError != null) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = stringResource(R.string.wallet_sync_error_badge),
                            tint = c.koralTekst,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
                Text(
                    text = expiryText,
                    color = c.pom,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                )
                if (!item.voucher.isOwn && !item.voucher.ownerName.isNullOrBlank()) {
                    Text(
                        text = stringResource(R.string.voucher_owner_from_format, item.voucher.ownerName),
                        color = c.pom,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = item.formattedAmount,
                    color = c.tusz,
                    style = TextStyle(
                        fontFamily = Lato,
                        fontWeight = FontWeight.Black,
                        fontSize = 20.sp,
                        textDecoration = if (item.isFaded) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                )
                StatusBadge(status = item.voucher.status)
            }
        }
    }
}

@Composable
private fun NotificationsBellButton(
    unreadCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = KaucTheme.colors
    val desc = if (unreadCount > 0) {
        stringResource(R.string.notifications_bell_unread_cd, unreadCount)
    } else {
        stringResource(R.string.notifications_bell_cd)
    }
    Box(
        modifier = modifier
            .size(48.dp)
            // bez przycinania do koła - licznik wystaje poza ikonę
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 24.dp),
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = desc },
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
                imageVector = Icons.Rounded.Notifications,
                contentDescription = null,
                tint = c.tusz,
                modifier = Modifier.size(23.dp),
            )
        }
        if (unreadCount > 0) {
            val badgeText = if (unreadCount > 99) "99+" else unreadCount.toString()
            val badgeBg = c.koralTekst
            val badgeFg = if (c.isDark) c.ink else Color.White
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                    .border(1.5.dp, c.tlo, CircleShape)
                    .clip(CircleShape)
                    .background(badgeBg)
                    .padding(horizontal = 5.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = badgeText,
                    color = badgeFg,
                    style = TextStyle(
                        fontFamily = Lato,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}
