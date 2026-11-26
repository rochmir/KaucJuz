package pl.kaucjuz.app.ui.screens.addshared

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.kaucjuz.app.R
import pl.kaucjuz.app.domain.model.CodeKind
import pl.kaucjuz.app.domain.model.SharedLinkVoucher
import pl.kaucjuz.app.ui.components.ButtonVariant
import pl.kaucjuz.app.ui.components.GradientButton
import pl.kaucjuz.app.ui.components.KaucTopBar
import pl.kaucjuz.app.ui.components.NetworkAvatar
import pl.kaucjuz.app.ui.screens.voucher.TwoOptionToggle
import pl.kaucjuz.app.ui.theme.KaucShapes
import pl.kaucjuz.app.ui.theme.KaucTheme
import pl.kaucjuz.app.ui.theme.kaucShadow
import pl.kaucjuz.app.ui.theme.parseNetworkColor
import pl.kaucjuz.app.util.Dates
import pl.kaucjuz.app.util.formatGrosze

/** Ekran dodania bonu z linku udostepnienia (https://kaucjuz.pl/dodaj/TOKEN/BON lub /dodaj/TOKEN). */
@Composable
fun AddSharedScreen(
    onBack: () -> Unit,
    onAdded: (newVoucherId: String) -> Unit,
    onMultiAdded: (count: Int) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: AddSharedViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = KaucTheme.colors

    LaunchedEffect(Unit) { viewModel.added.collect { onAdded(it) } }
    LaunchedEffect(Unit) { viewModel.multiAdded.collect { onMultiAdded(it) } }

    val msgInactive = stringResource(R.string.add_shared_error_inactive)
    val msgAlready = stringResource(R.string.add_shared_error_already)
    val msgNotFound = stringResource(R.string.add_shared_error_not_found)
    val msgOffline = stringResource(R.string.add_shared_error_offline)
    val msgOther = stringResource(R.string.error_network)
    fun errorText(err: AddSharedError, message: String?): String = when (err) {
        AddSharedError.INACTIVE -> msgInactive
        AddSharedError.ALREADY_ADDED -> msgAlready
        AddSharedError.NOT_FOUND -> msgNotFound
        AddSharedError.OFFLINE -> msgOffline
        AddSharedError.OTHER -> message ?: msgOther
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = c.tlo,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { KaucTopBar(title = stringResource(R.string.add_shared_title), onBack = onBack) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val voucher = state.voucher
            val loadError = state.loadError
            when {
                state.loading -> Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) { CircularProgressIndicator() }

                loadError != null -> {
                    Text(
                        text = errorText(loadError, state.loadErrorMessage),
                        color = c.koralTekst,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (loadError == AddSharedError.OFFLINE || loadError == AddSharedError.OTHER) {
                        GradientButton(
                            text = stringResource(R.string.add_shared_retry),
                            onClick = viewModel::load,
                            modifier = Modifier.fillMaxWidth(),
                            variant = ButtonVariant.Soft,
                        )
                    }
                }

                state.isMultiple -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        state.vouchers.forEach { v ->
                            SharedVoucherCard(voucher = v)
                        }
                    }

                    val availableCount = state.vouchers.count { !it.used }
                    if (availableCount == 0) {
                        Text(
                            text = stringResource(R.string.add_shared_used_info),
                            color = c.pom,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    } else {
                        if (state.inGroup) {
                            TwoOptionToggle(
                                firstLabel = stringResource(R.string.add_shared_personal),
                                secondLabel = stringResource(R.string.add_shared_family),
                                secondSelected = state.family,
                                onSelect = viewModel::setFamily,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        state.addError?.let {
                            Text(
                                text = errorText(it, state.addErrorMessage),
                                color = c.koralTekst,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        GradientButton(
                            text = "Dodaj wszystkie ($availableCount)",
                            onClick = viewModel::addAll,
                            modifier = Modifier.fillMaxWidth(),
                            loading = state.adding,
                            enabled = !state.adding,
                        )
                    }
                }

                voucher != null -> {
                    SharedVoucherCard(voucher = voucher)

                    if (voucher.used) {
                        Text(
                            text = stringResource(R.string.add_shared_used_info),
                            color = c.pom,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    } else {
                        if (state.inGroup) {
                            TwoOptionToggle(
                                firstLabel = stringResource(R.string.add_shared_personal),
                                secondLabel = stringResource(R.string.add_shared_family),
                                secondSelected = state.family,
                                onSelect = viewModel::setFamily,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        state.addError?.let {
                            Text(
                                text = errorText(it, state.addErrorMessage),
                                color = c.koralTekst,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        GradientButton(
                            text = stringResource(R.string.add_shared_button),
                            onClick = viewModel::add,
                            modifier = Modifier.fillMaxWidth(),
                            loading = state.adding,
                            enabled = !state.adding,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SharedVoucherCard(
    voucher: SharedLinkVoucher,
    modifier: Modifier = Modifier,
) {
    val c = KaucTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .kaucShadow(KaucShapes.Card)
            .clip(KaucShapes.Card)
            .background(c.pow)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NetworkAvatar(
                letter = voucher.networkLetter,
                color = parseNetworkColor(voucher.networkColor),
                size = 48.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = voucher.networkName,
                    color = c.tusz,
                    style = MaterialTheme.typography.titleMedium,
                )
                val expiryDisplay = if (!voucher.expiry.isNullOrBlank()) {
                    stringResource(
                        R.string.add_shared_valid_until,
                        Dates.formatDisplayDate(voucher.expiry),
                    )
                } else {
                    "bez terminu"
                }
                Text(
                    text = expiryDisplay,
                    color = c.pom,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Text(
                text = formatGrosze(voucher.amountGr),
                color = c.tusz,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(
            text = stringResource(
                if (voucher.codeKind == CodeKind.QR) R.string.add_shared_code_qr
                else R.string.add_shared_code_barcode
            ),
            color = c.pom,
            style = MaterialTheme.typography.bodyMedium,
        )
        val address = voucher.address
        if (!address.isNullOrBlank()) {
            Text(
                text = address,
                color = c.pom,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
