package pl.kaucjuz.app.ui.screens.report

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.kaucjuz.app.data.remote.ApiErrorType
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.repository.AttachmentValidationError
import pl.kaucjuz.app.data.repository.RejectedAttachment
import pl.kaucjuz.app.data.repository.Report
import pl.kaucjuz.app.data.repository.ReportRepository
import pl.kaucjuz.app.data.repository.ReportType
import javax.inject.Inject

/** Błąd do pokazania pod formularzem: konkretny tekst serwera albo brak sieci. */
sealed interface ReportError {
    data object Network : ReportError
    data class Server(val message: String) : ReportError
}

sealed interface AttachmentUploadState {
    data object Pending : AttachmentUploadState
    data object Uploading : AttachmentUploadState
    data object Uploaded : AttachmentUploadState
    data class Failed(val error: ReportError) : AttachmentUploadState
}

data class ReportAttachmentItem(
    val uriString: String,
    val name: String,
    val sizeBytes: Long,
    val mimeType: String,
    val thumbnail: ImageBitmap? = null,
    val uploadState: AttachmentUploadState = AttachmentUploadState.Pending,
)

data class AttachmentFeedbackUi(
    val rejected: List<RejectedAttachment> = emptyList(),
    val skippedLimitCount: Int = 0,
)

data class UploadProgress(
    val current: Int,
    val total: Int,
)

data class ReportUiState(
    val type: ReportType = ReportType.BUG,
    val text: String = "",
    val attachments: List<ReportAttachmentItem> = emptyList(),
    val attachmentFeedback: AttachmentFeedbackUi? = null,
    val inspectingAttachments: Boolean = false,
    val sending: Boolean = false,
    val uploadProgress: UploadProgress? = null,
    val pendingReportId: String? = null,
    val sent: Boolean = false,
    val error: ReportError? = null,
    val reports: List<Report> = emptyList(),
    val listLoading: Boolean = true,
    val listError: ReportError? = null,
)

@HiltViewModel
class ReportViewModel @Inject constructor(
    private val repository: ReportRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ReportUiState())
    val uiState: StateFlow<ReportUiState> = _state.asStateFlow()

    init {
        loadList()
    }

    fun selectType(type: ReportType) {
        val s = _state.value
        if (s.sending || s.pendingReportId != null) return
        _state.update { it.copy(type = type) }
    }

    fun onTextChange(value: String) {
        val s = _state.value
        if (s.sending || s.pendingReportId != null) return
        _state.update { it.copy(text = value.take(ReportRepository.MAX_TEXT), sent = false, error = null) }
    }

    fun onAttachmentsPicked(uriStrings: List<String>) {
        val s = _state.value
        if (uriStrings.isEmpty() || s.sending || s.pendingReportId != null || s.inspectingAttachments) return
        val existingUris = s.attachments.map { it.uriString }.toSet()
        val uniqueNew = uriStrings.distinct().filterNot { it in existingUris }
        if (uniqueNew.isEmpty()) return

        if (s.attachments.size >= ReportRepository.MAX_ATTACHMENTS) {
            _state.update {
                it.copy(attachmentFeedback = AttachmentFeedbackUi(skippedLimitCount = uniqueNew.size))
            }
            return
        }

        viewModelScope.launch {
            _state.update {
                it.copy(
                    inspectingAttachments = true,
                    attachmentFeedback = null,
                    sent = false,
                    error = null,
                )
            }
            val batch = repository.inspectAttachments(uniqueNew, existingCount = _state.value.attachments.size)
            _state.update { current ->
                val currentUris = current.attachments.map { it.uriString }.toSet()
                val freeSlots = (ReportRepository.MAX_ATTACHMENTS - current.attachments.size).coerceAtLeast(0)
                val newItems = batch.accepted
                    .filterNot { it.uriString in currentUris }
                    .take(freeSlots)
                    .map {
                        ReportAttachmentItem(
                            uriString = it.uriString,
                            name = it.name,
                            sizeBytes = it.sizeBytes,
                            mimeType = it.mimeType,
                            thumbnail = it.thumbnail,
                        )
                    }
                val extraOverflow = (batch.accepted.size - newItems.size).coerceAtLeast(0)
                val totalSkipped = batch.skippedLimitCount + extraOverflow
                val feedback = if (batch.rejected.isNotEmpty() || totalSkipped > 0) {
                    AttachmentFeedbackUi(rejected = batch.rejected, skippedLimitCount = totalSkipped)
                } else {
                    null
                }
                current.copy(
                    attachments = current.attachments + newItems,
                    attachmentFeedback = feedback,
                    inspectingAttachments = false,
                )
            }
        }
    }

    fun removeAttachment(uriString: String) {
        val s = _state.value
        if (s.sending) return
        val updated = s.attachments.filterNot { it.uriString == uriString }
        if (s.pendingReportId != null && updated.none { it.uploadState !is AttachmentUploadState.Uploaded }) {
            _state.update {
                it.copy(
                    attachments = emptyList(),
                    pendingReportId = null,
                    text = "",
                    sent = true,
                    error = null,
                    uploadProgress = null,
                    attachmentFeedback = null,
                )
            }
        } else {
            _state.update { it.copy(attachments = updated, attachmentFeedback = null) }
        }
    }

    fun dismissAttachmentFeedback() {
        _state.update { it.copy(attachmentFeedback = null) }
    }

    fun finishWithoutFailedAttachments() {
        val s = _state.value
        if (s.sending || s.pendingReportId == null) return
        _state.update {
            it.copy(
                attachments = emptyList(),
                pendingReportId = null,
                text = "",
                sent = true,
                error = null,
                uploadProgress = null,
                attachmentFeedback = null,
            )
        }
    }

    fun send() {
        val s = _state.value
        if (s.sending || s.inspectingAttachments) return
        if (s.pendingReportId == null && s.text.isBlank()) return
        if (s.pendingReportId != null && s.attachments.none { it.uploadState !is AttachmentUploadState.Uploaded }) return

        viewModelScope.launch {
            _state.update {
                it.copy(
                    sending = true,
                    error = null,
                    sent = false,
                    uploadProgress = null,
                    attachmentFeedback = null,
                )
            }

            // Rozmiar i typ sprawdzamy przed wysłaniem (zarówno nowego zgłoszenia, jak i przy ponowieniu).
            val pendingBeforeSend = _state.value.attachments.filter { it.uploadState !is AttachmentUploadState.Uploaded }
            if (pendingBeforeSend.isNotEmpty()) {
                val invalidMap = mutableMapOf<String, AttachmentValidationError>()
                for (item in pendingBeforeSend) {
                    val err = repository.validateAttachmentBeforeSend(item.uriString, item.mimeType)
                    if (err != null) {
                        invalidMap[item.uriString] = err
                    }
                }
                if (invalidMap.isNotEmpty()) {
                    val firstError = invalidMap.values.first().defaultMessage
                    _state.update { current ->
                        current.copy(
                            sending = false,
                            error = ReportError.Server(firstError),
                            attachments = current.attachments.map { item ->
                                val err = invalidMap[item.uriString]
                                if (err != null) {
                                    item.copy(uploadState = AttachmentUploadState.Failed(ReportError.Server(err.defaultMessage)))
                                } else {
                                    item
                                }
                            },
                        )
                    }
                    return@launch
                }
            }

            val reportId = s.pendingReportId ?: when (val r = repository.send(s.type, s.text)) {
                is ApiResult.Success -> {
                    val createdId = r.data.id
                    loadList()
                    if (_state.value.attachments.isEmpty()) {
                        _state.update {
                            it.copy(
                                sending = false,
                                sent = true,
                                text = "",
                                pendingReportId = null,
                                uploadProgress = null,
                            )
                        }
                        return@launch
                    }
                    _state.update { it.copy(pendingReportId = createdId) }
                    createdId
                }
                is ApiResult.Error -> {
                    _state.update {
                        it.copy(sending = false, error = ReportError.Server(r.message.ifBlank { r.type.defaultMessage }))
                    }
                    return@launch
                }
                is ApiResult.NetworkError -> {
                    _state.update { it.copy(sending = false, error = ReportError.Network) }
                    return@launch
                }
            }

            val toUpload = _state.value.attachments.filter { it.uploadState !is AttachmentUploadState.Uploaded }
            val total = toUpload.size
            for ((index, item) in toUpload.withIndex()) {
                _state.update { current ->
                    current.copy(
                        uploadProgress = UploadProgress(current = index + 1, total = total),
                        attachments = current.attachments.map {
                            if (it.uriString == item.uriString) {
                                it.copy(uploadState = AttachmentUploadState.Uploading)
                            } else {
                                it
                            }
                        },
                    )
                }

                when (val up = repository.uploadAttachment(reportId, item.uriString, item.mimeType)) {
                    is ApiResult.Success -> {
                        _state.update { current ->
                            current.copy(
                                attachments = current.attachments.map {
                                    if (it.uriString == item.uriString) {
                                        it.copy(uploadState = AttachmentUploadState.Uploaded)
                                    } else {
                                        it
                                    }
                                },
                            )
                        }
                    }
                    is ApiResult.Error -> {
                        val err = ReportError.Server(up.message.ifBlank { up.type.defaultMessage })
                        _state.update { current ->
                            current.copy(
                                sending = false,
                                uploadProgress = null,
                                error = err,
                                attachments = current.attachments.map {
                                    if (it.uriString == item.uriString) {
                                        it.copy(uploadState = AttachmentUploadState.Failed(err))
                                    } else {
                                        it
                                    }
                                },
                            )
                        }
                        return@launch
                    }
                    is ApiResult.NetworkError -> {
                        val err = ReportError.Network
                        _state.update { current ->
                            current.copy(
                                sending = false,
                                uploadProgress = null,
                                error = err,
                                attachments = current.attachments.map {
                                    if (it.uriString == item.uriString) {
                                        it.copy(uploadState = AttachmentUploadState.Failed(err))
                                    } else {
                                        it
                                    }
                                },
                            )
                        }
                        return@launch
                    }
                }
            }

            _state.update {
                it.copy(
                    sending = false,
                    sent = true,
                    text = "",
                    attachments = emptyList(),
                    pendingReportId = null,
                    uploadProgress = null,
                    error = null,
                    attachmentFeedback = null,
                )
            }
        }
    }

    fun loadList() {
        viewModelScope.launch {
            _state.update { it.copy(listLoading = true, listError = null) }
            when (val r = repository.mine()) {
                is ApiResult.Success -> _state.update { it.copy(listLoading = false, reports = r.data) }
                is ApiResult.Error -> _state.update {
                    // 401 obsługuje globalnie AuthInterceptor (wylogowanie); tu tylko komunikat.
                    val msg = if (r.type == ApiErrorType.UNAUTHORIZED) ApiErrorType.UNAUTHORIZED.defaultMessage else r.message
                    it.copy(listLoading = false, listError = ReportError.Server(msg))
                }
                is ApiResult.NetworkError -> _state.update { it.copy(listLoading = false, listError = ReportError.Network) }
            }
        }
    }
}
