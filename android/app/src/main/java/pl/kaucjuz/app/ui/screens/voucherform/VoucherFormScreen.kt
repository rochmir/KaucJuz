package pl.kaucjuz.app.ui.screens.voucherform

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import pl.kaucjuz.app.ui.components.CircleIconButton
import pl.kaucjuz.app.ui.components.GradientButton
import pl.kaucjuz.app.ui.components.KaucTextField
import pl.kaucjuz.app.ui.components.KaucTopBar
import pl.kaucjuz.app.ui.components.LocalToastHostState
import pl.kaucjuz.app.ui.components.NetworkAvatar
import pl.kaucjuz.app.ui.rememberAppHaptics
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

    val toastSaved = stringResource(R.string.voucher_form_toast_saved)

    Scaffold(
        topBar = {
            KaucTopBar(
                title = stringResource(R.string.voucher_form_title),
                onBack = onBack,
            )
        },
        containerColor = c.tlo,
        modifier = modifier.fillMaxSize(),
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Baner .d-skanowano: gdy skanowano bon
            if (state.isScanAttempted) {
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
                                    append(stringResource(R.string.voucher_form_scanned_success_desc))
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
                            text = stringResource(R.string.voucher_form_scanned_failed),
                            color = c.sloncTekst,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                }
            }

            // 1. Pole: Sieć sklepów (.d-pole / .d-pole.uwaga)
            val isNetworkEmpty = state.selectedNetwork == null
            val networkBg = if (isNetworkEmpty) c.sloncTlo else c.pow
            val networkLabelColor = if (isNetworkEmpty) c.sloncTekst else c.pom
            var networkCardModifier = Modifier.fillMaxWidth()
            if (!isNetworkEmpty) networkCardModifier = networkCardModifier.kaucShadow(KaucShapes.Field)
            networkCardModifier = networkCardModifier
                .clip(KaucShapes.Field)
                .background(networkBg)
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
                            text = stringResource(R.string.voucher_form_field_network),
                            color = networkLabelColor,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        if (isNetworkEmpty) {
                            SprawdzBadge()
                        }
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
                            tint = if (isNetworkEmpty) c.sloncTekst else c.pom,
                        )
                    }
                }
            }

            // 2. Pole: Kwota (zł)
            val isAmountEmpty = state.amountText.trim().isEmpty()
            KaucTextField(
                label = stringResource(R.string.voucher_form_field_amount),
                value = state.amountText,
                onValueChange = viewModel::updateAmount,
                warning = isAmountEmpty,
                error = state.amountError,
                placeholder = stringResource(R.string.voucher_form_field_amount_placeholder),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                trailing = {
                    if (isAmountEmpty) {
                        SprawdzBadge()
                    }
                },
            )

            // 3. Pole: Termin ważności
            val isExpiryEmpty = state.expiryIso.isBlank()
            val expiryBg = if (isExpiryEmpty) c.sloncTlo else c.pow
            val expiryLabelColor = if (isExpiryEmpty) c.sloncTekst else c.pom
            var expiryCardModifier = Modifier.fillMaxWidth()
            if (!isExpiryEmpty) expiryCardModifier = expiryCardModifier.kaucShadow(KaucShapes.Field)
            expiryCardModifier = expiryCardModifier
                .clip(KaucShapes.Field)
                .background(expiryBg)
                .clickable(role = Role.Button) { showExpiryPicker = true }
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp)

            Box(modifier = expiryCardModifier) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.voucher_form_field_expiry),
                            color = expiryLabelColor,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        if (isExpiryEmpty) {
                            SprawdzBadge()
                        }
                    }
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
                        }
                        Icon(
                            imageVector = Icons.Rounded.Event,
                            contentDescription = null,
                            tint = if (isExpiryEmpty) c.sloncTekst else c.pom,
                        )
                    }
                    if (state.isExpiryPast) {
                        Text(
                            text = stringResource(R.string.voucher_form_expiry_past_warning),
                            color = c.sloncTekst,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }

            // 4. Pole: Data wydania (opcjonalnie)
            val isIssueDateEmpty = state.issueDateIso.isBlank()
            var issueDateCardModifier = Modifier.fillMaxWidth().kaucShadow(KaucShapes.Field)
            issueDateCardModifier = issueDateCardModifier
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
                }
            }

            // 5. Pole: Kod bonu + wybór typu kodu
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                KaucTextField(
                    label = stringResource(R.string.voucher_form_field_code),
                    value = state.code,
                    onValueChange = viewModel::updateCode,
                    placeholder = stringResource(R.string.voucher_form_field_code_placeholder),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                )

                // Pigułki wyboru typu kodu (EAN-13, Code 128, QR, Inny)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val currentType = state.codeType
                    CodeTypePill(
                        label = stringResource(R.string.voucher_form_code_type_ean13),
                        selected = currentType == "EAN_13",
                        onClick = { viewModel.selectCodeType("EAN_13") },
                    )
                    CodeTypePill(
                        label = stringResource(R.string.voucher_form_code_type_code128),
                        selected = currentType == "CODE_128",
                        onClick = { viewModel.selectCodeType("CODE_128") },
                    )
                    CodeTypePill(
                        label = stringResource(R.string.voucher_form_code_type_qr),
                        selected = currentType == "QR_CODE",
                        onClick = { viewModel.selectCodeType("QR_CODE") },
                    )
                    CodeTypePill(
                        label = stringResource(R.string.voucher_form_code_type_other),
                        selected = currentType !in setOf("EAN_13", "CODE_128", "QR_CODE"),
                        onClick = { viewModel.selectCodeType("CODE_128") },
                    )
                }
            }

            // 6. Pole: Adres placówki (tylko gdy sieć ma onlyIssuingStore == true)
            if (state.selectedNetwork?.onlyIssuingStore == true) {
                val isAddressEmpty = state.address.isBlank()
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    KaucTextField(
                        label = stringResource(R.string.voucher_form_field_address),
                        value = state.address,
                        onValueChange = viewModel::updateAddress,
                        warning = isAddressEmpty,
                        placeholder = stringResource(R.string.voucher_form_field_address_placeholder),
                        trailing = {
                            if (isAddressEmpty) {
                                SprawdzBadge()
                            }
                        },
                    )
                    Text(
                        text = stringResource(R.string.voucher_form_address_desc),
                        color = c.pom,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Przycisk „Zapisz bon”
            GradientButton(
                text = stringResource(R.string.voucher_form_save),
                loading = state.isSaving,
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

            // Komunikat błędu pod przyciskiem
            if (!state.generalError.isNullOrBlank()) {
                Text(
                    text = state.generalError!!,
                    color = c.koralTekst,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                )
            }

            Spacer(Modifier.height(20.dp))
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

@Composable
private fun SprawdzBadge(modifier: Modifier = Modifier) {
    val c = KaucTheme.colors
    Box(
        modifier = modifier
            .clip(KaucShapes.Pill)
            .background(c.pow)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.voucher_form_badge_check),
            color = c.sloncTekst,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
            ),
        )
    }
}

@Composable
private fun CodeTypePill(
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
