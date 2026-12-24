package pl.kaucjuz.app.ui.screens.voucher

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.google.zxing.BarcodeFormat
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import pl.kaucjuz.app.R
import pl.kaucjuz.app.domain.model.VoucherStatus
import pl.kaucjuz.app.domain.model.stripSymbologyPrefix
import pl.kaucjuz.app.ui.components.ButtonVariant
import pl.kaucjuz.app.ui.components.CircleIconButton
import pl.kaucjuz.app.ui.components.DissolvingContent
import pl.kaucjuz.app.ui.components.GradientButton
import pl.kaucjuz.app.ui.components.KaucTopBar
import pl.kaucjuz.app.ui.components.LocalToastHostState
import pl.kaucjuz.app.ui.components.NetworkAvatar
import pl.kaucjuz.app.ui.components.StatusBadge
import pl.kaucjuz.app.ui.theme.KaucShapes
import pl.kaucjuz.app.ui.theme.KaucTheme
import pl.kaucjuz.app.ui.theme.Lato
import pl.kaucjuz.app.ui.theme.kaucShadow
import pl.kaucjuz.app.ui.theme.parseNetworkColor
import pl.kaucjuz.app.util.Dates
import pl.kaucjuz.app.util.Money
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoucherScreen(
    voucherId: String,
    onBack: () -> Unit,
    onShare: (String) -> Unit,
    onUsedNavigate: (networkFilter: String?) -> Unit,
    onEdit: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: VoucherViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = KaucTheme.colors
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val toastHost = LocalToastHostState.current

    LaunchedEffect(voucherId) {
        viewModel.setVoucherId(voucherId)
    }

    var showSettingsSheet by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }

    // Rozjaśnienie ekranu: ustawienie maksymalnej jasności (1f) i przywrócenie w onDispose
    DisposableEffect(Unit) {
        val activity = context.findActivity()
        val window = activity?.window
        val oldBrightness = window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        if (window != null) {
            val lp = WindowManager.LayoutParams().apply {
                copyFrom(window.attributes)
                screenBrightness = 1f
            }
            window.attributes = lp
        }
        onDispose {
            if (window != null) {
                val lp = WindowManager.LayoutParams().apply {
                    copyFrom(window.attributes)
                    screenBrightness = oldBrightness
                }
                window.attributes = lp
            }
        }
    }

    // Odświeżanie w tle co 15 s (co 10 s dla bonu udostępnionego), gdy ekran jest widoczny (RESUMED)
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(state.isShared) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                delay(if (state.isShared) 10_000L else 15_000L)
                viewModel.syncQuietly()
            }
        }
    }

    val toastMarkedUsed = stringResource(R.string.voucher_toast_marked_used)
    val toastRestored = stringResource(R.string.voucher_toast_restored)
    val toastDeleted = stringResource(R.string.voucher_toast_deleted)
    val toastVisibility = stringResource(R.string.voucher_toast_visibility_changed)

    val voucher = state.voucher
    val isOwn = voucher?.isOwn ?: true

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = c.tlo,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            KaucTopBar(
                title = stringResource(R.string.voucher_title),
                onBack = onBack,
                actions = {
                    if (isOwn) {
                        CircleIconButton(
                            icon = Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.voucher_action_share),
                            onClick = { onShare(voucherId) },
                        )
                        CircleIconButton(
                            icon = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.voucher_action_settings),
                            onClick = { showSettingsSheet = true },
                        )
                    }
                },
            )
        },
    ) { paddingValues ->
        if (voucher == null && state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = c.zielen)
            }
            return@Scaffold
        }

        if (voucher == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.voucher_no_code),
                    color = c.pom,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            return@Scaffold
        }

        val networkName = state.network?.name ?: voucher.networkId?.replaceFirstChar { it.uppercase() } ?: "Brak"
        val networkLetter = state.network?.letter ?: voucher.networkId?.take(1)?.uppercase() ?: "?"
        val networkColor = parseNetworkColor(state.network?.color)
        val expiryText = if (!voucher.expiry.isNullOrBlank()) {
            stringResource(R.string.voucher_valid_until_format, Dates.formatDisplayDate(voucher.expiry))
        } else {
            "bez terminu"
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Nagłówek .d-glowa
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .kaucShadow(RoundedCornerShape(24.dp))
                    .clip(RoundedCornerShape(24.dp))
                    .background(c.pow)
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NetworkAvatar(
                        letter = networkLetter,
                        color = networkColor,
                        size = 44.dp,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = networkName,
                            color = c.tusz,
                            style = TextStyle(
                                fontFamily = Lato,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                            ),
                        )
                        if (!voucher.isOwn || voucher.family) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (!voucher.isOwn && !voucher.ownerName.isNullOrBlank()) {
                                    Text(
                                        text = stringResource(R.string.voucher_owner_from_format, voucher.ownerName),
                                        color = c.pom,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                    )
                                }
                                if (voucher.family) FamilyChip()
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Event,
                                contentDescription = null,
                                tint = c.pom,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = expiryText,
                                color = c.pom,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            )
                        }
                    }
                    Text(
                        text = Money.format(voucher.amountGr),
                        color = c.tusz,
                        style = TextStyle(
                            fontFamily = Lato,
                            fontWeight = FontWeight.Black,
                            fontSize = 27.sp,
                        ),
                    )
                }
            }

            // Sekcja kodu .d-kod
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .kaucShadow(RoundedCornerShape(24.dp))
                    .clip(RoundedCornerShape(24.dp))
                    .background(c.pow)
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Obszar z kodem .d-obszar (ZAWSZE na białym tle)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .padding(horizontal = 8.dp, vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val format = BarcodeGenerator.formatFor(voucher.codeKind)
                        val cleanCode = voucher.code?.let { stripSymbologyPrefix(it) }
                        val barcodeState by produceState<BarcodeResult>(
                            initialValue = BarcodeResult.Loading,
                            key1 = cleanCode,
                            key2 = format,
                        ) {
                            if (cleanCode.isNullOrBlank()) {
                                value = BarcodeResult.Empty
                            } else {
                                val width = if (format == BarcodeFormat.QR_CODE) 512 else 640
                                val height = if (format == BarcodeFormat.QR_CODE) 512 else 180
                                value = BarcodeGenerator.generate(cleanCode, format, width, height)
                            }
                        }

                        // Po wykorzystaniu kod płynnie blednie, a na nim pojawia się napis „WYKORZYSTANY”
                        DissolvingContent(
                            dissolved = voucher.used,
                            modifier = Modifier.fillMaxWidth(),
                            overlay = {
                                Text(
                                    text = stringResource(R.string.voucher_used_overlay),
                                    color = Color(0xFF3D4F47),
                                    style = TextStyle(
                                        fontFamily = Lato,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 18.sp,
                                    ),
                                )
                            },
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                when (val res = barcodeState) {
                                    is BarcodeResult.Loading -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(if (state.isQrMode) 180.dp else 92.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            CircularProgressIndicator(
                                                color = Color(0xFF16D67A),
                                                strokeWidth = 2.5.dp,
                                                modifier = Modifier.size(28.dp),
                                            )
                                        }
                                    }
                                    is BarcodeResult.Empty -> {
                                        Text(
                                            text = stringResource(R.string.voucher_no_code),
                                            color = Color(0xFF587066),
                                            style = MaterialTheme.typography.bodyMedium,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 24.dp),
                                        )
                                    }
                                    is BarcodeResult.Error -> {
                                        Text(
                                            text = res.message,
                                            color = Color(0xFFC4202B),
                                            style = MaterialTheme.typography.bodySmall,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 24.dp),
                                        )
                                    }
                                    is BarcodeResult.Success -> {
                                        Image(
                                            bitmap = res.bitmap,
                                            contentDescription = null,
                                            filterQuality = FilterQuality.None,
                                            modifier = if (state.isQrMode) {
                                                Modifier.size(180.dp)
                                            } else {
                                                Modifier
                                                    .fillMaxWidth(0.92f)
                                                    .height(92.dp)
                                            },
                                        )
                                        if (!cleanCode.isNullOrBlank()) {
                                            Text(
                                                text = cleanCode,
                                                color = Color.Black,
                                                style = TextStyle(
                                                    fontFamily = FontFamily.Monospace,
                                                    letterSpacing = 3.sp,
                                                    fontSize = 14.sp,
                                                    textAlign = TextAlign.Center,
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 6.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Informacja o placówce: „tylko tutaj” zależy od flagi (stare bony: od sieci), sam adres bez zastrzeżeń
                    val storeOnly = voucher.storeOnly ?: (state.network?.onlyIssuingStore == true)
                    val address = voucher.address?.takeIf { it.isNotBlank() }
                    if (storeOnly || address != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, start = 4.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Storefront,
                                contentDescription = null,
                                tint = c.pom,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = when {
                                    address == null -> stringResource(R.string.voucher_store_only_no_address)
                                    storeOnly -> stringResource(R.string.voucher_store_only, address)
                                    else -> stringResource(R.string.voucher_store_address, address)
                                },
                                color = c.pom,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }

            // Wiersze informacyjne .d-wiersze
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .kaucShadow(KaucShapes.Card)
                    .clip(KaucShapes.Card)
                    .background(c.pow)
                    .padding(horizontal = 18.dp, vertical = 4.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Status
                    InfoRow(
                        label = stringResource(R.string.voucher_row_status),
                        trailing = { StatusBadge(status = voucher.status) },
                    )
                    // Data wydania (jeśli jest)
                    if (!voucher.issueDate.isNullOrBlank()) {
                        HorizontalDivider(color = c.linia, thickness = 1.dp)
                        InfoRow(
                            label = stringResource(R.string.voucher_row_issue_date),
                            value = Dates.formatDisplayDate(voucher.issueDate),
                        )
                    }
                    // Opakowania (tylko podane liczniki; „Razem”, gdy jest ich więcej niż jeden)
                    val split = voucher.cans != null || voucher.bottles != null
                    val otherLabel = if (split) R.string.packages_other else R.string.packages_title
                    val packages = listOf(
                        R.string.packages_cans to voucher.cans,
                        R.string.packages_bottles to voucher.bottles,
                        otherLabel to voucher.otherPackages,
                    ).mapNotNull { (label, count) -> count?.let { label to it } }
                    val total = if (packages.size > 1) {
                        listOf(R.string.packages_total to packages.sumOf { it.second })
                    } else {
                        emptyList()
                    }
                    (packages + total).forEach { (label, count) ->
                        HorizontalDivider(color = c.linia, thickness = 1.dp)
                        InfoRow(label = stringResource(label), value = count.toString())
                    }
                    // Widoczność (Osobisty / Rodzinny) - tylko właściciel w grupie
                    if (isOwn && state.inGroup) {
                        HorizontalDivider(color = c.linia, thickness = 1.dp)
                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                            Text(
                                text = stringResource(R.string.voucher_row_visibility),
                                color = c.pom,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                            TwoOptionToggle(
                                firstLabel = stringResource(R.string.voucher_visibility_personal),
                                secondLabel = stringResource(R.string.voucher_visibility_family),
                                secondSelected = voucher.family,
                                onSelect = { family ->
                                    if (family != voucher.family) {
                                        coroutineScope.launch {
                                            if (viewModel.setFamily(family)) toastHost.showSnackbar(toastVisibility)
                                        }
                                    }
                                },
                            )
                        }
                    }
                    // Dodano
                    HorizontalDivider(color = c.linia, thickness = 1.dp)
                    InfoRow(
                        label = stringResource(R.string.voucher_row_created),
                        value = formatEpochMillis(voucher.createdAt),
                    )
                }
            }

            // Suwak lub nieaktywny przycisk
            val isInactive = voucher.used || voucher.status == VoucherStatus.EXPIRED
            if (isInactive) {
                val label = if (voucher.used) {
                    stringResource(R.string.voucher_slider_btn_used)
                } else {
                    stringResource(R.string.voucher_slider_btn_expired)
                }
                GradientButton(
                    text = label,
                    icon = Icons.Rounded.CheckCircle,
                    enabled = false,
                    onClick = {},
                )
            } else {
                VoucherSlider(
                    onConfirmed = {
                        coroutineScope.launch {
                            val result = viewModel.markUsed()
                            if (result != null) {
                                toastHost.showSnackbar(toastMarkedUsed)
                                delay(1000L)
                                onUsedNavigate(result.networkFilter)
                            }
                        }
                    },
                )
            }

            // Przycisk „Udostępnij bon” - tylko właściciel
            if (isOwn) {
                GradientButton(
                    text = stringResource(R.string.voucher_share_button),
                    variant = ButtonVariant.Soft,
                    icon = Icons.Rounded.Share,
                    onClick = { onShare(voucherId) },
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    // Dolny arkusz ustawień bonu (ModalBottomSheet)
    if (showSettingsSheet && voucher != null && voucher.isOwn) {
        val sheetState = rememberModalBottomSheetState()
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            containerColor = c.pow,
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.voucher_settings_sheet_title),
                        color = c.tusz,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                    )
                    CircleIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_cancel),
                        size = 36.dp,
                        onClick = { showSettingsSheet = false },
                    )
                }

                // Opcja: Edytuj szczegóły (tylko dla własnych bonów, isOwn)
                HorizontalDivider(color = c.linia, thickness = 1.dp)
                SheetActionRow(
                    title = "Edytuj szczegóły",
                    subtitle = "Sieć, kwota, termin ważności i kod",
                    icon = Icons.Rounded.Edit,
                    onClick = {
                        showSettingsSheet = false
                        onEdit(voucherId)
                    },
                )

                // Opcja: Przywróć jako niewykorzystany (aktywna tylko gdy voucher.used)
                HorizontalDivider(color = c.linia, thickness = 1.dp)
                SheetActionRow(
                    title = stringResource(R.string.voucher_settings_restore),
                    subtitle = if (!voucher.used) stringResource(R.string.voucher_settings_restore_disabled_desc) else null,
                    icon = Icons.Rounded.Edit,
                    enabled = voucher.used,
                    onClick = {
                        showSettingsSheet = false
                        coroutineScope.launch {
                            viewModel.restore()
                            toastHost.showSnackbar(toastRestored)
                        }
                    },
                )

                // Opcja: Usuń bon (koral)
                HorizontalDivider(color = c.linia, thickness = 1.dp)
                SheetActionRow(
                    title = stringResource(R.string.voucher_settings_delete),
                    icon = Icons.Rounded.DeleteForever,
                    color = c.koralTekst,
                    onClick = {
                        showSettingsSheet = false
                        showDeleteConfirmDialog = true
                    },
                )
            }
        }
    }

    // Dialog potwierdzenia usunięcia bonu
    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            shape = KaucShapes.Card,
            containerColor = c.pow,
            title = {
                Text(
                    text = stringResource(R.string.voucher_delete_dialog_title),
                    color = c.koralTekst,
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.voucher_delete_dialog_message),
                    color = c.pom,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmDialog = false
                        coroutineScope.launch {
                            if (viewModel.delete()) {
                                toastHost.showSnackbar(toastDeleted)
                                onBack()
                            }
                        }
                    },
                ) {
                    Text(
                        text = stringResource(R.string.voucher_delete_confirm),
                        color = c.koralTekst,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = c.pom,
                    )
                }
            },
        )
    }
}

@Composable
private fun InfoRow(
    label: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = KaucTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, color = c.pom, style = MaterialTheme.typography.bodyMedium)
        if (value != null) {
            Text(
                text = value,
                color = c.tusz,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            )
        } else trailing?.invoke()
    }
}

@Composable
private fun SheetActionRow(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
    color: Color? = null,
) {
    val c = KaucTheme.colors
    val contentColor = when {
        !enabled -> c.pom.copy(alpha = 0.55f)
        color != null -> color
        else -> c.tusz
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(22.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                color = contentColor,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp),
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = c.pom,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                )
            }
        }
    }
}

private fun Context.findActivity(): Activity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun formatEpochMillis(millis: Long): String {
    if (millis <= 0L) return "—"
    return try {
        val instant = Instant.ofEpochMilli(millis)
        val localDate = instant.atZone(ZoneId.systemDefault()).toLocalDate()
        localDate.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
    } catch (_: Exception) {
        "—"
    }
}
