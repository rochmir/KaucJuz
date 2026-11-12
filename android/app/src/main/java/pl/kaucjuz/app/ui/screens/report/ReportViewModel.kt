package pl.kaucjuz.app.ui.screens.report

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
import pl.kaucjuz.app.data.repository.Report
import pl.kaucjuz.app.data.repository.ReportRepository
import pl.kaucjuz.app.data.repository.ReportType
import javax.inject.Inject

/** Błąd do pokazania pod formularzem: konkretny tekst serwera albo brak sieci. */
sealed interface ReportError {
    data object Network : ReportError
    data class Server(val message: String) : ReportError
}

data class ReportUiState(
    val type: ReportType = ReportType.BUG,
    val text: String = "",
    val sending: Boolean = false,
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

    fun selectType(type: ReportType) = _state.update { it.copy(type = type) }

    fun onTextChange(value: String) =
        _state.update { it.copy(text = value.take(ReportRepository.MAX_TEXT), sent = false, error = null) }

    fun send() {
        val s = _state.value
        if (s.sending || s.text.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(sending = true, error = null, sent = false) }
            when (val r = repository.send(s.type, s.text)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(sending = false, sent = true, text = "") }
                    loadList()
                }
                is ApiResult.Error -> _state.update {
                    it.copy(sending = false, error = ReportError.Server(r.message.ifBlank { r.type.defaultMessage }))
                }
                is ApiResult.NetworkError -> _state.update { it.copy(sending = false, error = ReportError.Network) }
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
