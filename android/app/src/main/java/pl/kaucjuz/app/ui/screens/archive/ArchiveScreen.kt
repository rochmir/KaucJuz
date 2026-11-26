package pl.kaucjuz.app.ui.screens.archive

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import pl.kaucjuz.app.R
import pl.kaucjuz.app.ui.components.KaucCard
import pl.kaucjuz.app.ui.components.KaucTextField
import pl.kaucjuz.app.ui.components.KaucTopBar
import pl.kaucjuz.app.ui.components.LocalToastHostState
import pl.kaucjuz.app.ui.components.NetworkAvatar
import pl.kaucjuz.app.ui.theme.KaucShapes
import pl.kaucjuz.app.ui.theme.KaucTheme
import pl.kaucjuz.app.ui.theme.parseNetworkColor
import pl.kaucjuz.app.util.Dates
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val usedFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

private fun formatUsedAt(ms: Long?): String =
    if (ms == null) "—" else usedFormatter.format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))

/** Archiwum wykorzystanych bonów (starszych niż godzina od oznaczenia). */
@Composable
fun ArchiveScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ArchiveViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = KaucTheme.colors
    val toastHost = LocalToastHostState.current
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf<ArchiveItemUi?>(null) }
    var deleteTarget by remember { mutableStateOf<ArchiveItemUi?>(null) }
    val restoredMsg = stringResource(R.string.voucher_toast_restored)
    val deletedMsg = stringResource(R.string.voucher_toast_deleted)

    LaunchedEffect(Unit) { viewModel.launchSync() }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = c.tlo,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { KaucTopBar(title = stringResource(R.string.archive_title), onBack = onBack) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "info") {
                Text(
                    text = stringResource(R.string.archive_info),
                    color = c.pom,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (!state.isEmpty) {
                item(key = "search") {
                    KaucTextField(
                        label = stringResource(R.string.archive_search_label),
                        value = state.query,
                        onValueChange = viewModel::onQueryChange,
                        placeholder = stringResource(R.string.archive_search_hint),
                    )
                }
            }
            if (state.items.isEmpty()) {
                item(key = "empty") {
                    KaucCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(
                                if (state.isEmpty) R.string.archive_empty else R.string.archive_no_results,
                            ),
                            color = c.pom,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
            items(state.items, key = { it.voucher.id }) { item ->
                KaucCard(modifier = Modifier.fillMaxWidth(), onClick = { selected = item }) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        NetworkAvatar(
                            letter = item.letter,
                            color = parseNetworkColor(item.colorHex),
                            size = 40.dp,
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = item.networkName,
                                color = c.tusz,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                            Text(
                                text = stringResource(R.string.archive_used_at, formatUsedAt(item.voucher.usedAt)),
                                color = c.pom,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        Text(
                            text = item.amount,
                            color = c.pom,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            if (state.hiddenCount > 0) {
                item(key = "more") {
                    Text(
                        text = stringResource(R.string.archive_more_hint, state.hiddenCount),
                        color = c.pom,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }

    // Szczegóły tylko do odczytu (bez kodu) + przywrócenie / usunięcie dla własnych bonów.
    selected?.let { item ->
        val v = item.voucher
        AlertDialog(
            onDismissRequest = { selected = null },
            shape = KaucShapes.Card,
            containerColor = c.pow,
            title = {
                Text(item.networkName, color = c.tusz, style = MaterialTheme.typography.headlineSmall)
            },
            text = {
                Column {
                    DetailRow(stringResource(R.string.archive_row_amount), item.amount)
                    HorizontalDivider(color = c.linia)
                    DetailRow(
                        stringResource(R.string.archive_row_valid_until),
                        if (!v.expiry.isNullOrBlank()) Dates.formatDisplayDate(v.expiry) else "bez terminu",
                    )
                    HorizontalDivider(color = c.linia)
                    DetailRow(stringResource(R.string.archive_row_used), formatUsedAt(v.usedAt))
                    if (!v.issueDate.isNullOrBlank()) {
                        HorizontalDivider(color = c.linia)
                        DetailRow(
                            stringResource(R.string.voucher_row_issue_date),
                            Dates.formatDisplayDate(v.issueDate),
                        )
                    }
                    if (!v.address.isNullOrBlank()) {
                        HorizontalDivider(color = c.linia)
                        DetailRow(stringResource(R.string.archive_row_address), v.address)
                    }
                    if (!v.isOwn && !v.ownerName.isNullOrBlank()) {
                        HorizontalDivider(color = c.linia)
                        DetailRow(stringResource(R.string.archive_row_owner), v.ownerName)
                    }
                }
            },
            confirmButton = {
                if (v.isOwn) {
                    TextButton(
                        onClick = {
                            selected = null
                            scope.launch {
                                if (viewModel.restore(v.id)) toastHost.showSnackbar(restoredMsg)
                            }
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.voucher_settings_restore),
                            color = c.zielenTekst,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                } else {
                    TextButton(onClick = { selected = null }) {
                        Text(stringResource(R.string.archive_close), color = c.pom)
                    }
                }
            },
            dismissButton = {
                if (v.isOwn) {
                    TextButton(
                        onClick = {
                            deleteTarget = item
                            selected = null
                        },
                    ) {
                        Text(stringResource(R.string.voucher_delete_confirm), color = c.koralTekst)
                    }
                }
            },
        )
    }

    deleteTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            shape = KaucShapes.Card,
            containerColor = c.pow,
            title = {
                Text(
                    stringResource(R.string.voucher_delete_dialog_title),
                    color = c.tusz,
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Text(
                    stringResource(R.string.voucher_delete_dialog_message),
                    color = c.pom,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteTarget = null
                        scope.launch {
                            if (viewModel.delete(item.voucher.id)) toastHost.showSnackbar(deletedMsg)
                        }
                    },
                ) {
                    Text(
                        stringResource(R.string.voucher_delete_confirm),
                        color = c.koralTekst,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(stringResource(R.string.action_cancel), color = c.pom)
                }
            },
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val c = KaucTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, color = c.pom, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = value,
            color = c.tusz,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
        )
    }
}
