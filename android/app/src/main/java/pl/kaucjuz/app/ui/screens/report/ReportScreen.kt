package pl.kaucjuz.app.ui.screens.report

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.kaucjuz.app.R
import pl.kaucjuz.app.data.repository.AttachmentValidationError
import pl.kaucjuz.app.data.repository.Report
import pl.kaucjuz.app.data.repository.ReportRepository
import pl.kaucjuz.app.data.repository.ReportStatus
import pl.kaucjuz.app.data.repository.ReportType
import pl.kaucjuz.app.data.repository.formatAttachmentSize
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
import java.util.Locale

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

/** „Zgłoś problem lub pomysł”: typ, treść (do 2000 znaków), załączniki, wysyłka i krótka lista moich zgłoszeń. */
@Composable
fun ReportScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReportViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = KaucTheme.colors
    val formLocked = state.sending || state.pendingReportId != null

    val attachmentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(ReportRepository.MAX_ATTACHMENTS),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.onAttachmentsPicked(uris.map { it.toString() })
        }
    }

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
                .windowInsetsPadding(WindowInsets.navigationBars)
                .imePadding()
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
                            enabled = !formLocked,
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
                    enabled = !formLocked,
                    placeholder = stringResource(R.string.report_text_hint),
                )

                Spacer(Modifier.height(14.dp))
                AttachmentsSection(
                    state = state,
                    onPickClick = {
                        attachmentPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                        )
                    },
                    onRemoveClick = viewModel::removeAttachment,
                    onDismissFeedback = viewModel::dismissAttachmentFeedback,
                )

                val progress = state.uploadProgress
                if (state.sending && progress != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.report_attachment_progress, progress.current, progress.total),
                        color = c.tusz,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = {
                            if (progress.total > 0) progress.current.toFloat() / progress.total.toFloat() else 0f
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(KaucShapes.Pill),
                        color = c.zielen,
                        trackColor = c.linia,
                    )
                }

                if (state.pendingReportId != null && !state.sending) {
                    Spacer(Modifier.height(12.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(KaucShapes.Button)
                            .background(c.sloncTlo)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.report_attachment_partial_banner),
                            color = c.sloncTekst,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        when (val e = state.error) {
                            ReportError.Network -> ErrorText(stringResource(R.string.report_error_network), topPadding = false)
                            is ReportError.Server -> ErrorText(e.message, topPadding = false)
                            null -> Unit
                        }
                    }
                } else {
                    when (val e = state.error) {
                        ReportError.Network -> ErrorText(stringResource(R.string.report_error_network))
                        is ReportError.Server -> ErrorText(e.message)
                        null -> Unit
                    }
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

                if (state.pendingReportId != null && !state.sending) {
                    GradientButton(
                        text = stringResource(R.string.report_attachment_retry),
                        onClick = viewModel::send,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = state.attachments.any { it.uploadState !is AttachmentUploadState.Uploaded },
                    )
                    Spacer(Modifier.height(6.dp))
                    TextButton(
                        onClick = viewModel::finishWithoutFailedAttachments,
                        modifier = Modifier
                            .fillMaxWidth()
                            .sizeIn(minHeight = 48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.report_attachment_skip_remaining),
                            color = c.pom,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                } else {
                    val sendLabel = if (state.sending && progress != null) {
                        stringResource(R.string.report_attachment_progress_short, progress.current, progress.total)
                    } else {
                        stringResource(R.string.report_send)
                    }
                    GradientButton(
                        text = sendLabel,
                        onClick = viewModel::send,
                        modifier = Modifier.fillMaxWidth(),
                        loading = state.sending,
                        enabled = state.text.isNotBlank() && !state.sending && !state.inspectingAttachments,
                    )
                }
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
private fun AttachmentsSection(
    state: ReportUiState,
    onPickClick: () -> Unit,
    onRemoveClick: (String) -> Unit,
    onDismissFeedback: () -> Unit,
) {
    val c = KaucTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(
                    R.string.report_attachment_section_title,
                    state.attachments.size,
                    ReportRepository.MAX_ATTACHMENTS,
                ),
                color = c.tusz,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = stringResource(R.string.report_attachment_formats_hint),
                color = c.pom,
                style = MaterialTheme.typography.labelMedium,
            )
        }

        if (state.attachments.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.attachments.forEach { item ->
                    AttachmentRow(
                        item = item,
                        showPendingAsFailedNotice = state.pendingReportId != null,
                        canRemove = !state.sending && item.uploadState !is AttachmentUploadState.Uploaded,
                        onRemove = { onRemoveClick(item.uriString) },
                    )
                }
            }
        }

        val feedback = state.attachmentFeedback
        if (feedback != null) {
            AttachmentFeedbackBanner(
                feedback = feedback,
                onDismiss = onDismissFeedback,
            )
        }

        if (state.pendingReportId == null) {
            GradientButton(
                text = stringResource(R.string.report_attachment_add),
                onClick = onPickClick,
                modifier = Modifier.fillMaxWidth(),
                variant = ButtonVariant.Soft,
                icon = Icons.Outlined.AttachFile,
                loading = state.inspectingAttachments,
                enabled = !state.sending &&
                    !state.inspectingAttachments &&
                    state.attachments.size < ReportRepository.MAX_ATTACHMENTS,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = c.pom,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(16.dp),
                )
                Text(
                    text = stringResource(R.string.report_attachment_voucher_warning),
                    color = c.pom,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun AttachmentRow(
    item: ReportAttachmentItem,
    showPendingAsFailedNotice: Boolean,
    canRemove: Boolean,
    onRemove: () -> Unit,
) {
    val c = KaucTheme.colors
    val isVideo = item.mimeType == "video/mp4"
    val typeShort = item.mimeType.substringAfter('/').uppercase(Locale.ROOT)
    val rowBg = if (item.uploadState is AttachmentUploadState.Failed) c.koralTlo else c.tlo

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(KaucShapes.Button)
            .background(rowBg)
            .padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(c.linia),
            contentAlignment = Alignment.Center,
        ) {
            if (item.thumbnail != null) {
                Image(
                    bitmap = item.thumbnail,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (isVideo) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.65f))
                            .padding(2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Videocam,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            } else {
                Icon(
                    imageVector = if (isVideo) Icons.Outlined.Videocam else Icons.Outlined.Image,
                    contentDescription = null,
                    tint = c.pom,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        Spacer(Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                color = c.tusz,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${formatAttachmentSize(item.sizeBytes)} • $typeShort",
                color = c.pom,
                style = MaterialTheme.typography.labelMedium,
            )
            when (val status = item.uploadState) {
                AttachmentUploadState.Pending -> if (showPendingAsFailedNotice) {
                    Text(
                        text = stringResource(R.string.report_attachment_status_pending),
                        color = c.sloncTekst,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                AttachmentUploadState.Uploading -> Text(
                    text = stringResource(R.string.report_attachment_status_uploading),
                    color = c.blekitTekst,
                    style = MaterialTheme.typography.labelMedium,
                )
                AttachmentUploadState.Uploaded -> Text(
                    text = stringResource(R.string.report_attachment_status_uploaded),
                    color = c.zielenTekst,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                is AttachmentUploadState.Failed -> {
                    val reason = when (status.error) {
                        ReportError.Network -> stringResource(R.string.report_error_network)
                        is ReportError.Server -> status.error.message
                    }
                    Text(
                        text = stringResource(R.string.report_attachment_status_failed, reason),
                        color = c.koralTekst,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        when {
            item.uploadState is AttachmentUploadState.Uploaded -> {
                Box(
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = stringResource(R.string.report_attachment_status_uploaded),
                        tint = c.zielenTekst,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            item.uploadState is AttachmentUploadState.Uploading -> {
                Box(
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = c.zielen,
                        strokeWidth = 2.5.dp,
                    )
                }
            }
            canRemove -> {
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.report_attachment_remove, item.name),
                        tint = c.pom,
                    )
                }
            }
        }
    }
}

@Composable
private fun AttachmentFeedbackBanner(
    feedback: AttachmentFeedbackUi,
    onDismiss: () -> Unit,
) {
    val c = KaucTheme.colors
    val hasErrors = feedback.rejected.isNotEmpty()
    val bg = if (hasErrors) c.koralTlo else c.sloncTlo
    val fg = if (hasErrors) c.koralTekst else c.sloncTekst

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(KaucShapes.Button)
            .background(bg)
            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            feedback.rejected.forEach { rejected ->
                val msg = when (rejected.error) {
                    AttachmentValidationError.HEIC_UNSUPPORTED ->
                        stringResource(R.string.report_attachment_error_heic, rejected.name)
                    AttachmentValidationError.UNSUPPORTED_TYPE ->
                        stringResource(R.string.report_attachment_error_type, rejected.name)
                    AttachmentValidationError.EMPTY_FILE ->
                        stringResource(R.string.report_attachment_error_empty, rejected.name)
                    AttachmentValidationError.TOO_LARGE ->
                        stringResource(R.string.report_attachment_error_too_large, rejected.name)
                    AttachmentValidationError.UNREADABLE ->
                        stringResource(R.string.report_attachment_error_unreadable, rejected.name)
                }
                Text(
                    text = msg,
                    color = fg,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (feedback.skippedLimitCount > 0) {
                Text(
                    text = pluralStringResource(
                        R.plurals.report_attachment_error_limit,
                        feedback.skippedLimitCount,
                        ReportRepository.MAX_ATTACHMENTS,
                        feedback.skippedLimitCount,
                    ),
                    color = fg,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.report_attachment_dismiss_feedback),
                tint = fg,
            )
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
