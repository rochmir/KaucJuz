package pl.kaucjuz.app.ui.screens.voucherform

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import pl.kaucjuz.app.R
import pl.kaucjuz.app.data.recognition.VoucherField
import pl.kaucjuz.app.domain.model.CodeKind
import pl.kaucjuz.app.ui.components.CircleIconButton
import pl.kaucjuz.app.ui.components.GradientButton
import pl.kaucjuz.app.ui.components.KaucTextField
import pl.kaucjuz.app.ui.components.KaucTopBar
import pl.kaucjuz.app.ui.components.LocalToastHostState
import pl.kaucjuz.app.ui.components.NetworkAvatar
import pl.kaucjuz.app.ui.rememberAppHaptics
import pl.kaucjuz.app.ui.screens.voucher.TwoOptionToggle
import pl.kaucjuz.app.ui.theme.KaucShapes
import pl.kaucjuz.app.ui.theme.KaucTheme
import pl.kaucjuz.app.ui.theme.Lato
import pl.kaucjuz.app.ui.theme.kaucShadow
import pl.kaucjuz.app.ui.theme.parseNetworkColor
import pl.kaucjuz.app.util.Dates
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoucherFormScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: VoucherFormViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = KaucTheme.colors
    val appHaptics = rememberAppHaptics()
    val toastHost = LocalToastHostState.current
    val coroutineScope = rememberCoroutineScope()

    var showNetworkSheet by remember { mutableStateOf(false) }
    var showExpiryPicker by remember { mutableStateOf(false) }
    var showIssueDatePicker by remember { mutableStateOf(false) }

    var showDetails by rememberSaveable { mutableStateOf(state.isEditMode) }
    // Niepewny odczyt w ukrytych polach sam je pokazuje; po poprawce sekcja zostaje otwarta.
    val needsReview = state.uncertainFields.any { it in DETAIL_FIELDS }
    LaunchedEffect(needsReview) { if (needsReview) showDetails = true }

    val toastSaved = stringResource(R.string.voucher_form_toast_saved)
    val pageTitle = if (state.isEditMode) "Edytuj bon" else stringResource(R.string.voucher_form_title)
    val saveButtonText = if (state.isEditMode) "Zapisz zmiany" else stringResource(R.string.voucher_form_save)

    Scaffold(
        topBar = {
            KaucTopBar(
                title = pageTitle,
                onBack = onBack,
            )
        },
        // Zapis zawsze pod ręką: przyklejony na dole, nad klawiaturą
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.tlo)
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                if (!state.generalError.isNullOrBlank()) {
                    Text(
                        text = state.generalError!!,
                        color = c.koralTekst,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .semantics { liveRegion = LiveRegionMode.Polite }
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                    )
                }
                GradientButton(
                    text = saveButtonText,
                    loading = state.isSaving || state.isSavePending,
                    onClick = {
                        viewModel.saveVoucher(
                            onSuccess = {
                                appHaptics.confirm()
                                coroutineScope.launch {
                                    toastHost.showSnackbar(toastSaved)
                                }
                                onSaved()
                            },
                            onError = {
                                appHaptics.reject()
                            },
                        )
                    },
                )
            }
        },
        containerColor = c.tlo,
        modifier = modifier.fillMaxSize(),
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Baner skanu - tylko dla nowego bonu (nie w trybie edycji)
            if (!state.isEditMode && state.isScanAttempted) {
                if (state.isScanSuccess) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(c.mieta)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = c.zielenTekst,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = buildAnnotatedString {
                                withStyle(
                                    SpanStyle(
                                        color = c.zielenTekst,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                ) {
                                    append(stringResource(R.string.voucher_form_scanned_success_title))
                                }
                                withStyle(
                                    SpanStyle(
                                        color = c.tusz,
                                        fontWeight = FontWeight.Normal,
                                    ),
                                ) {
                                    append(
                                        stringResource(
                                            when {
                                                state.isReadingPhoto -> R.string.voucher_form_scanned_success_reading_desc
                                                state.isFilledFromPhoto -> R.string.voucher_form_scanned_success_filled_desc
                                                else -> R.string.voucher_form_scanned_success_desc
                                            },
                                        ),
                                    )
                                }
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(c.sloncTlo)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = c.sloncTekst,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(
                                when {
                                    state.isReadingPhoto -> R.string.voucher_form_scanned_failed_reading
                                    state.isFilledFromPhoto -> R.string.voucher_form_scanned_failed_filled
                                    else -> R.string.voucher_form_scanned_failed
                                },
                            ),
                            color = c.sloncTekst,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                }
            }

            // 1. Pole: Sieć (opcjonalnie)
            val networkCardModifier = Modifier
                .fillMaxWidth()
                .kaucShadow(KaucShapes.Field)
                .clip(KaucShapes.Field)
                .background(c.pow)
                .clickable(role = Role.Button) { showNetworkSheet = true }
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp)

            Box(modifier = networkCardModifier) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Sieć (opcjonalnie)",
                            color = c.pom,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (state.selectedNetwork != null) {
                            NetworkAvatar(
                                letter = state.selectedNetwork!!.letter,
                                color = parseNetworkColor(state.selectedNetwork!!.color),
                                size = 28.dp,
                            )
                            Text(
                                text = state.selectedNetwork!!.name,
                                color = c.tusz,
                                style = TextStyle(
                                    fontFamily = Lato,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_cancel),
                                tint = c.pom,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable { viewModel.selectNetwork(null) },
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.voucher_form_select_network),
                                color = c.pom.copy(alpha = 0.65f),
                                style = TextStyle(
                                    fontFamily = Lato,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = c.pom,
                        )
                    }
                    if (state.selectedNetwork != null && VoucherField.NETWORK in state.uncertainFields) {
                        UncertainHint()
                    }
                }
            }

            // 2. Pole: Kwota (opcjonalnie)
            KaucTextField(
                label = "Kwota (opcjonalnie)",
                value = state.amountText,
                onValueChange = viewModel::updateAmount,
                error = state.amountError,
                placeholder = stringResource(R.string.voucher_form_field_amount_placeholder),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
            if (VoucherField.AMOUNT in state.uncertainFields) {
                UncertainHint()
            }

            // 3. Pole: Termin ważności (opcjonalnie)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Termin ważności (opcjonalnie)",
                    color = c.pom,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(start = 4.dp),
                )
                TwoOptionToggle(
                    firstLabel = "Data",
                    secondLabel = "Liczba dni",
                    secondSelected = state.isDaysMode,
                    onSelect = viewModel::setDaysMode,
                )

                if (!state.isDaysMode) {
                    val isExpiryEmpty = state.expiryIso.isBlank()
                    val expiryCardModifier = Modifier
                        .fillMaxWidth()
                        .kaucShadow(KaucShapes.Field)
                        .clip(KaucShapes.Field)
                        .background(c.pow)
                        .clickable(role = Role.Button) { showExpiryPicker = true }
                        .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp)

                    Box(modifier = expiryCardModifier) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                if (!isExpiryEmpty) {
                                    Text(
                                        text = Dates.formatDisplayDate(state.expiryIso),
                                        color = c.tusz,
                                        style = TextStyle(
                                            fontFamily = Lato,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 20.sp,
                                        ),
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.action_cancel),
                                        tint = c.pom,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clickable { viewModel.updateExpiry("") },
                                    )
                                } else {
                                    Text(
                                        text = stringResource(R.string.voucher_form_field_expiry_placeholder),
                                        color = c.pom.copy(alpha = 0.65f),
                                        style = TextStyle(
                                            fontFamily = Lato,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 20.sp,
                                        ),
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Event,
                                        contentDescription = null,
                                        tint = c.pom,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Tryb Liczba dni: pole liczbowe N (1–3650)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        KaucTextField(
                            label = "Liczba dni (1–3650)",
                            value = state.daysText,
                            onValueChange = viewModel::updateDaysCount,
                            error = state.daysError,
                            placeholder = "np. 30",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                        if (state.expiryIso.isNotBlank()) {
                            Text(
                                text = "Ważny do: ${Dates.formatDisplayDate(state.expiryIso)} (licząc od ${state.issueDateIso.ifBlank { null }?.let(Dates::formatDisplayDate) ?: "dzisiaj"})",
                                color = c.pom,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(start = 4.dp),
                            )
                        }
                    }
                }
                if (state.isExpiryPast) {
                    Text(
                        text = stringResource(R.string.voucher_form_expiry_past_warning),
                        color = c.sloncTekst,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
                if (VoucherField.EXPIRY in state.uncertainFields) {
                    UncertainHint()
                }
            }

            // 5. Pole: Kod bonu (WYMAGANY) + wybór typu kodu
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                KaucTextField(
                    label = stringResource(R.string.voucher_form_field_code),
                    value = state.code,
                    onValueChange = viewModel::updateCode,
                    error = state.codeError,
                    placeholder = stringResource(R.string.voucher_form_field_code_placeholder),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                )

                // Przełącznik Kreskowy / QR - tylko przy ręcznym wpisie
                if (!state.isCodeFromScan) {
                    TwoOptionToggle(
                        firstLabel = stringResource(R.string.voucher_form_code_kind_barcode),
                        secondLabel = stringResource(R.string.voucher_form_code_kind_qr),
                        secondSelected = state.codeKind == CodeKind.QR,
                        onSelect = { qr -> viewModel.selectCodeKind(if (qr) CodeKind.QR else CodeKind.BARCODE) },
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }

            // Osobisty / Rodzinny - tylko gdy użytkownik jest w grupie
            if (state.inGroup) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.voucher_form_field_visibility),
                        color = c.pom,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                    TwoOptionToggle(
                        firstLabel = stringResource(R.string.voucher_visibility_personal),
                        secondLabel = stringResource(R.string.voucher_visibility_family),
                        secondSelected = state.family,
                        onSelect = viewModel::selectFamily,
                    )
                }
            }

            // Pola, których zwykle nie trzeba ruszać
            DetailsHeader(state = state, expanded = showDetails, onClick = { showDetails = !showDetails })
            AnimatedVisibility(visible = showDetails) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // 4. Pole: Data wydania (opcjonalnie)
                    val isIssueDateEmpty = state.issueDateIso.isBlank()
                    val issueDateCardModifier = Modifier
                        .fillMaxWidth()
                        .kaucShadow(KaucShapes.Field)
                        .clip(KaucShapes.Field)
                        .background(c.pow)
                        .clickable(role = Role.Button) { showIssueDatePicker = true }
                        .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp)

                    Box(modifier = issueDateCardModifier) {
                        Column {
                            Text(
                                text = stringResource(R.string.voucher_form_field_issue_date),
                                color = c.pom,
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                if (!isIssueDateEmpty) {
                                    Text(
                                        text = Dates.formatDisplayDate(state.issueDateIso),
                                        color = c.tusz,
                                        style = TextStyle(
                                            fontFamily = Lato,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 20.sp,
                                        ),
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.action_cancel),
                                        tint = c.pom,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clickable { viewModel.updateIssueDate("") },
                                    )
                                } else {
                                    Text(
                                        text = stringResource(R.string.voucher_form_field_issue_date_placeholder),
                                        color = c.pom.copy(alpha = 0.65f),
                                        style = TextStyle(
                                            fontFamily = Lato,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 20.sp,
                                        ),
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Event,
                                        contentDescription = null,
                                        tint = c.pom,
                                    )
                                }
                            }
                            if (VoucherField.ISSUE_DATE in state.uncertainFields) {
                                UncertainHint()
                            }
                        }
                    }

                    // 6. Opakowania (opcjonalnie)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.packages_title),
                            color = c.pom,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PackageField(R.string.packages_cans, state.cansText, viewModel::updateCans, Modifier.weight(1f))
                            PackageField(R.string.packages_bottles, state.bottlesText, viewModel::updateBottles, Modifier.weight(1f))
                        }
                        PackageField(R.string.packages_other, state.otherText, viewModel::updateOtherPackages)
                        Text(
                            text = stringResource(R.string.voucher_form_packages_other_hint),
                            color = c.pom,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                        state.packagesTotal?.let { total ->
                            Text(
                                text = stringResource(R.string.voucher_form_packages_total, total),
                                color = c.tusz,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(start = 4.dp),
                            )
                        }
                        if (VoucherField.PACKAGES in state.uncertainFields) {
                            UncertainHint()
                        }
                    }

                    // 7. Ważność tylko w placówce wydania i jej adres
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .kaucShadow(KaucShapes.Field)
                                .clip(KaucShapes.Field)
                                .background(c.pow)
                                .toggleable(value = state.storeOnly, role = Role.Switch, onValueChange = viewModel::setStoreOnly)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.voucher_form_store_only),
                                color = c.tusz,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.weight(1f),
                            )
                            Switch(
                                checked = state.storeOnly,
                                onCheckedChange = null,
                                colors = SwitchDefaults.colors(checkedTrackColor = c.zielen),
                            )
                        }
                        if (VoucherField.STORE_ONLY in state.uncertainFields) {
                            UncertainHint()
                        }
                    }

                    if (state.storeOnly || state.address.isNotBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            KaucTextField(
                                label = stringResource(R.string.voucher_form_field_address),
                                value = state.address,
                                onValueChange = viewModel::updateAddress,
                                warning = state.storeOnly && state.address.isBlank(),
                                placeholder = stringResource(R.string.voucher_form_field_address_placeholder),
                            )
                            if (state.storeOnly && state.selectedNetwork?.onlyIssuingStore == true) {
                                Text(
                                    text = stringResource(R.string.voucher_form_address_desc),
                                    color = c.pom,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(start = 4.dp),
                                )
                            }
                            if (VoucherField.ADDRESS in state.uncertainFields) {
                                UncertainHint()
                            }
                        }
                    }
                }
            }
        }
    }

    // ModalBottomSheet wyboru sieci sklepów
    if (showNetworkSheet) {
        val sheetState = rememberModalBottomSheetState()
        ModalBottomSheet(
            onDismissRequest = { showNetworkSheet = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            containerColor = c.pow,
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 32.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.voucher_form_sheet_title),
                        color = c.tusz,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    CircleIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_cancel),
                        size = 32.dp,
                        onClick = { showNetworkSheet = false },
                    )
                }

                HorizontalDivider(color = c.linia, thickness = 1.dp)

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(state.networks, key = { it.id }) { net ->
                        val isSelected = state.selectedNetwork?.id == net.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    viewModel.selectNetwork(net)
                                    showNetworkSheet = false
                                }
                                .background(if (isSelected) c.mieta else Color.Transparent)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            NetworkAvatar(
                                letter = net.letter,
                                color = parseNetworkColor(net.color),
                                size = 40.dp,
                            )
                            Text(
                                text = net.name,
                                color = if (isSelected) c.zielenTekst else c.tusz,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = c.zielenTekst,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // DatePicker dla terminu ważności
    if (showExpiryPicker) {
        KaucDatePickerDialog(
            initialDateIso = state.expiryIso,
            onDateSelected = { viewModel.updateExpiry(it) },
            onDismiss = { showExpiryPicker = false },
        )
    }

    // DatePicker dla daty wydania
    if (showIssueDatePicker) {
        KaucDatePickerDialog(
            initialDateIso = state.issueDateIso,
            onDateSelected = { viewModel.updateIssueDate(it) },
            onDismiss = { showIssueDatePicker = false },
        )
    }
}

/** Pola pod „Więcej szczegółów”. */
private val DETAIL_FIELDS =
    setOf(VoucherField.ISSUE_DATE, VoucherField.PACKAGES, VoucherField.STORE_ONLY, VoucherField.ADDRESS)

/** Nagłówek zwijanych pól; po zwinięciu pokazuje w skrócie, co jest w środku. */
@Composable
private fun DetailsHeader(state: VoucherFormUiState, expanded: Boolean, onClick: () -> Unit) {
    val c = KaucTheme.colors
    val summary = listOfNotNull(
        state.issueDateIso.ifBlank { null }?.let { stringResource(R.string.voucher_form_summary_issued, Dates.formatDisplayDate(it)) },
        state.packagesTotal?.let { stringResource(R.string.voucher_form_summary_packages, it) },
        if (state.storeOnly) stringResource(R.string.voucher_form_summary_store_only) else null,
    ).joinToString(" · ").ifEmpty { stringResource(R.string.voucher_form_details_hint) }
    val stateText = stringResource(if (expanded) R.string.voucher_form_details_expanded else R.string.voucher_form_details_collapsed)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(KaucShapes.Field)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { stateDescription = stateText }
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.voucher_form_details),
                color = c.tusz,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
            )
            if (!expanded) {
                Text(text = summary, color = c.pom, style = MaterialTheme.typography.bodySmall)
            }
        }
        Icon(
            imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            tint = c.pom,
        )
    }
}

/** Jeden licznik opakowań (0–1000, pusty = nie podano). */
@Composable
private fun PackageField(
    @StringRes label: Int,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    KaucTextField(
        label = stringResource(label),
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        error = if ((value.toIntOrNull() ?: 0) > MAX_PACKAGES) stringResource(R.string.voucher_form_packages_error) else null,
        placeholder = "–",
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

/** Podpowiedź przy polu, którego odczyt ze zdjęcia jest niepewny. */
@Composable
private fun UncertainHint() {
    val c = KaucTheme.colors
    Text(
        text = stringResource(R.string.voucher_form_uncertain),
        color = c.sloncTekst,
        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
        modifier = Modifier
            .padding(top = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(c.sloncTlo)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KaucDatePickerDialog(
    initialDateIso: String,
    onDateSelected: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val initialMillis = remember(initialDateIso) {
        if (initialDateIso.isNotBlank()) {
            try {
                LocalDate.parse(initialDateIso.trim())
                    .atStartOfDay(ZoneOffset.UTC)
                    .toInstant()
                    .toEpochMilli()
            } catch (_: Exception) {
                null
            }
        } else null
    }

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialMillis,
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = datePickerState.selectedDateMillis
                    if (millis != null) {
                        val localDate = Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                        onDateSelected(localDate.toString())
                    }
                    onDismiss()
                },
            ) {
                Text(
                    text = "Wybierz",
                    color = KaucTheme.colors.zielenTekst,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    color = KaucTheme.colors.pom,
                )
            }
        },
    ) {
        DatePicker(state = datePickerState)
    }
}
