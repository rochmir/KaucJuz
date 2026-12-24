package pl.kaucjuz.app.ui.screens.addshared

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.kaucjuz.app.data.remote.ApiErrorType
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.repository.FriendRepository
import pl.kaucjuz.app.data.repository.GroupRepository
import pl.kaucjuz.app.data.repository.ShareRepository
import pl.kaucjuz.app.data.repository.VoucherRepository
import pl.kaucjuz.app.domain.model.SharedLinkVoucher
import pl.kaucjuz.app.ui.navigation.Routes
import javax.inject.Inject

enum class AddSharedError { INACTIVE, ALREADY_ADDED, NOT_FOUND, OFFLINE, OTHER }

data class AddSharedUiState(
    val loading: Boolean = true,
    val voucher: SharedLinkVoucher? = null,
    val vouchers: List<SharedLinkVoucher> = emptyList(),
    val isMultiple: Boolean = false,
    /** Błąd ładowania podglądu (ekran bez możliwości dodania). */
    val loadError: AddSharedError? = null,
    val loadErrorMessage: String? = null,
    val inGroup: Boolean = false,
    val family: Boolean = false,
    val adding: Boolean = false,
    /** Błąd dodawania (komunikat pod przyciskiem). */
    val addError: AddSharedError? = null,
    val addErrorMessage: String? = null,
)

@HiltViewModel
class AddSharedViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val shareRepository: ShareRepository,
    private val voucherRepository: VoucherRepository,
    private val groupRepository: GroupRepository,
    private val friendRepository: FriendRepository,
) : ViewModel() {

    private val token: String = savedStateHandle.get<String>(Routes.ARG_TOKEN).orEmpty()
    private val bonId: String = savedStateHandle.get<String>(Routes.ARG_BON_ID).orEmpty()

    private val _uiState = MutableStateFlow(AddSharedUiState(inGroup = groupRepository.group.value != null))
    val uiState: StateFlow<AddSharedUiState> = _uiState.asStateFlow()

    private val _added = Channel<String>(Channel.BUFFERED)
    /** Id nowo utworzonego bonu. */
    val added: Flow<String> = _added.receiveAsFlow()

    private val _multiAdded = Channel<Int>(Channel.BUFFERED)
    /** Liczba pomyślnie dodanych bonów (dla wielu bonów). */
    val multiAdded: Flow<Int> = _multiAdded.receiveAsFlow()

    init {
        viewModelScope.launch {
            groupRepository.group.collect { g -> _uiState.update { it.copy(inGroup = g != null) } }
        }
        viewModelScope.launch { groupRepository.refresh() }
        load()
    }

    private fun mapError(result: ApiResult<*>): Pair<AddSharedError, String?> = when (result) {
        is ApiResult.NetworkError -> AddSharedError.OFFLINE to null
        is ApiResult.Error -> when (result.type) {
            ApiErrorType.LINK_INACTIVE -> AddSharedError.INACTIVE to null
            ApiErrorType.ALREADY_ADDED -> AddSharedError.ALREADY_ADDED to null
            ApiErrorType.NOT_FOUND -> AddSharedError.NOT_FOUND to null
            else -> AddSharedError.OTHER to result.message
        }
        else -> AddSharedError.OTHER to null
    }

    fun load() {
        _uiState.update { it.copy(loading = true, loadError = null, loadErrorMessage = null) }
        viewModelScope.launch {
            when (val result = shareRepository.preview(token)) {
                is ApiResult.Success -> {
                    val all = result.data.vouchers
                    val showMultiple = all.size > 1 || (bonId.isBlank() && all.isNotEmpty())
                    if (showMultiple) {
                        _uiState.update {
                            it.copy(
                                loading = false,
                                vouchers = all,
                                voucher = null,
                                isMultiple = true,
                            )
                        }
                    } else {
                        val single = if (bonId.isNotBlank()) all.firstOrNull { it.id == bonId } else all.firstOrNull()
                        _uiState.update {
                            if (single == null) it.copy(loading = false, loadError = AddSharedError.NOT_FOUND)
                            else it.copy(loading = false, voucher = single, vouchers = listOf(single), isMultiple = false)
                        }
                    }
                }
                else -> {
                    val (err, msg) = mapError(result)
                    _uiState.update { it.copy(loading = false, loadError = err, loadErrorMessage = msg) }
                }
            }
        }
    }

    fun setFamily(family: Boolean) = _uiState.update { it.copy(family = family) }

    fun add() {
        val state = _uiState.value
        val v = state.voucher ?: return
        if (state.adding || v.used) return
        _uiState.update { it.copy(adding = true, addError = null, addErrorMessage = null) }
        viewModelScope.launch {
            val family = state.inGroup && state.family
            when (val result = voucherRepository.addFromShareLink(token, v.id, family)) {
                is ApiResult.Success -> {
                    friendRepository.refreshReceived(force = true)
                    _uiState.update { it.copy(adding = false) }
                    _added.send(result.data)
                }
                else -> {
                    val (err, msg) = mapError(result)
                    _uiState.update { it.copy(adding = false, addError = err, addErrorMessage = msg) }
                }
            }
        }
    }

    fun addAll() {
        val state = _uiState.value
        if (state.adding || state.vouchers.isEmpty()) return
        val toAdd = state.vouchers.filter { !it.used }
        if (toAdd.isEmpty()) return

        _uiState.update { it.copy(adding = true, addError = null, addErrorMessage = null) }
        viewModelScope.launch {
            val family = state.inGroup && state.family
            var addedCount = 0
            for (v in toAdd) {
                when (voucherRepository.addFromShareLink(token, v.id, family)) {
                    is ApiResult.Success -> addedCount++
                    else -> Unit
                }
            }
            if (addedCount > 0) {
                friendRepository.refreshReceived(force = true)
            }
            _uiState.update { it.copy(adding = false) }
            _multiAdded.send(addedCount)
        }
    }
}
