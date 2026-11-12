package pl.kaucjuz.app.ui.screens.report

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.kaucjuz.app.R
import pl.kaucjuz.app.data.repository.Report
import pl.kaucjuz.app.data.repository.ReportRepository
import pl.kaucjuz.app.data.repository.ReportStatus
import pl.kaucjuz.app.data.repository.ReportType
import pl.kaucjuz.app.ui.components.ButtonVariant
import pl.kaucjuz.app.ui.components.GradientButton
import pl.kaucjuz.app.ui.components.KaucCard
import pl.kaucjuz.app.ui.components.KaucTextField
import pl.kaucjuz.app.ui.components.KaucTopBar
import pl.kaucjuz.app.ui.theme.KaucShapes
import pl.kaucjuz.app.ui.theme.KaucTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

private fun typeLabel(type: ReportType): Int = when (type) {
    ReportType.BUG -> R.string.report_type_bug
    ReportType.IDEA -> R.string.report_type_idea
    ReportType.OTHER -> R.string.report_type_other
}

private fun statusLabel(status: ReportStatus): Int = when (status) {
    ReportStatus.SENT -> R.string.report_status_sent
    ReportStatus.ACCEPTED -> R.string.report_status_accepted
    ReportStatus.REJECTED -> R.string.report_status_rejected
    ReportStatus.DONE -> R.string.report_status_done
}

/** „Zgłoś problem lub pomysł”: typ, treść (do 2000 znaków), wysyłka i krótka lista moich zgłoszeń. */
@Composable
fun ReportScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReportViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = KaucTheme.colors

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = c.tlo,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { KaucTopBar(title = stringResource(R.string.report_title), onBack = onBack) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            KaucCard(modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportType.entries.forEach { type ->
                        FilterChip(
                            selected = state.type == type,
                            onClick = { viewModel.selectType(type) },
                            enabled = !state.sending,
                            label = { Text(stringResource(typeLabel(type))) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = c.mieta,
                                selectedLabelColor = c.zielenTekst,
                            ),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                KaucTextField(
                    label = stringResource(R.string.report_text_label, state.text.length, ReportRepository.MAX_TEXT),
                    value = state.text,
                    onValueChange = viewModel::onTextChange,
                    modifier = Modifier.heightIn(min = 140.dp),
                    singleLine = false,
                    enabled = !state.sending,
                    placeholder = stringResource(R.string.report_text_hint),
                )
                when (val e = state.error) {
                    ReportError.Network -> ErrorText(stringResource(R.string.report_error_network))
                    is ReportError.Server -> ErrorText(e.message)
                    null -> Unit
                }
                if (state.sent) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.report_sent),
                        color = c.zielenTekst,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(Modifier.height(12.dp))
                GradientButton(
                    text = stringResource(R.string.report_send),
                    onClick = viewModel::send,
                    modifier = Modifier.fillMaxWidth(),
                    loading = state.sending,
                    enabled = state.text.isNotBlank() && !state.sending,
                )
            }

            Text(
                text = stringResource(R.string.report_mine),
                color = c.pom,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp),
            )
            when {
                state.listLoading && state.reports.isEmpty() -> {
                    CircularProgressIndicator(
                        color = c.zielen,
                        modifier = Modifier.padding(8.dp),
                    )
                }
                state.listError != null && state.reports.isEmpty() -> {
                    KaucCard(modifier = Modifier.fillMaxWidth()) {
                        ErrorText(
                            when (val e = state.listError) {
                                is ReportError.Server -> e.message
                                else -> stringResource(R.string.report_error_network)
                            },
                            topPadding = false,
                        )
                        Spacer(Modifier.height(10.dp))
                        GradientButton(
                            text = stringResource(R.string.add_shared_retry),
                            onClick = viewModel::loadList,
                            modifier = Modifier.fillMaxWidth(),
                            variant = ButtonVariant.Soft,
                        )
                    }
                }
                state.reports.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.report_empty),
                        color = c.pom,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
                else -> state.reports.forEach { ReportCard(it) }
            }
        }
    }
}

@Composable
private fun ReportCard(report: Report) {
    val c = KaucTheme.colors
    val (bg, fg) = when (report.status) {
        ReportStatus.SENT -> c.linia to c.pom
        ReportStatus.ACCEPTED -> c.blekitTlo to c.blekitTekst
        ReportStatus.REJECTED -> c.koralTlo to c.koralTekst
        ReportStatus.DONE -> c.mieta to c.zielenTekst
    }
    KaucCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(typeLabel(report.type)),
                    color = c.tusz,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = dateFormatter.format(Instant.ofEpochMilli(report.createdAt).atZone(ZoneId.systemDefault())),
                    color = c.pom,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            StatusPill(stringResource(statusLabel(report.status)), bg, fg)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = report.text,
            color = c.tusz,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 6,
        )
        if (report.reply != null) {
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(KaucShapes.Button)
                    .background(c.tlo)
                    .padding(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.report_reply),
                    color = c.pom,
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(
                    text = report.reply,
                    color = c.tusz,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun StatusPill(text: String, bg: Color, fg: Color) {
    Text(
        text = text,
        color = fg,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier
            .clip(KaucShapes.Pill)
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

@Composable
private fun ErrorText(text: String, topPadding: Boolean = true) {
    if (topPadding) Spacer(Modifier.height(10.dp))
    Text(text = text, color = KaucTheme.colors.koralTekst, style = MaterialTheme.typography.bodyMedium)
}
