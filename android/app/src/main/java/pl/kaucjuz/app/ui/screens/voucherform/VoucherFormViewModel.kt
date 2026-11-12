package pl.kaucjuz.app.ui.screens.voucherform

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.repository.GroupRepository
import pl.kaucjuz.app.data.repository.NetworkRepository
import pl.kaucjuz.app.data.repository.VoucherRepository
import pl.kaucjuz.app.data.training.TrainingMetadata
import pl.kaucjuz.app.data.training.TrainingPhotoQueue
import pl.kaucjuz.app.domain.model.CodeKind
import pl.kaucjuz.app.domain.model.Network
import pl.kaucjuz.app.ui.navigation.Routes
import pl.kaucjuz.app.util.Dates
import pl.kaucjuz.app.util.Money
import javax.inject.Inject

data class VoucherFormUiState(
    val networks: List<Network> = emptyList(),
    val selectedNetwork: Network? = null,
    val amountText: String = "",
    val amountGr: Int? = null,
    val amountError: String? = null,
    val expiryIso: String = "",
    val isExpiryPast: Boolean = false,
    val issueDateIso: String = "",
    val code: String = "",
    val codeKind: CodeKind = CodeKind.BARCODE,
    // true, gdy kod pochodzi ze skanera (rodzaj ustalony automatycznie, bez przełącznika)
    val isCodeFromScan: Boolean = false,
    val inGroup: Boolean = false,
    val family: Boolean = true,
    val address: String = "",
    val isScanAttempted: Boolean = false,
    val isScanSuccess: Boolean = false,
    val isSaving: Boolean = false,
    val generalError: String? = null,
)

@HiltViewModel
class VoucherFormViewModel @Inject constructor(
    private val voucherRepository: VoucherRepository,
    private val networkRepository: NetworkRepository,
    private val groupRepository: GroupRepository,
    private val trainingQueue: TrainingPhotoQueue,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        createInitialState(savedStateHandle)
    )
    val uiState: StateFlow<VoucherFormUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            groupRepository.group.collect { group ->
                _uiState.update { it.copy(inGroup = group != null) }
            }
        }
        viewModelScope.launch {
            networkRepository.observeActive().collect { activeNetworks ->
                _uiState.update { current ->
                    val updatedSelection = if (current.selectedNetwork != null) {
                        activeNetworks.find { it.id == current.selectedNetwork.id } ?: current.selectedNetwork
                    } else null
                    current.copy(
                        networks = activeNetworks,
                        selectedNetwork = updatedSelection,
                    )
                }
            }
        }
    }

    private fun createInitialState(savedStateHandle: SavedStateHandle): VoucherFormUiState {
        val initialCode = savedStateHandle.get<String>(Routes.ARG_CODE).orEmpty()
        val initialCodeType = savedStateHandle.get<String>(Routes.ARG_CODE_TYPE)
        val scanSuccess = savedStateHandle.get<Boolean>(Routes.ARG_SCAN_SUCCESS) ?: false
        val scanAttempted = savedStateHandle.get<Boolean>(Routes.ARG_SCAN_ATTEMPTED) ?: false

        return VoucherFormUiState(
            code = initialCode,
            codeKind = CodeKind.fromApi(initialCodeType),
            isCodeFromScan = initialCode.isNotBlank() && !initialCodeType.isNullOrBlank(),
            isScanAttempted = scanAttempted,
            isScanSuccess = scanSuccess,
        )
    }

    fun selectNetwork(network: Network) {
        _uiState.update {
            it.copy(
                selectedNetwork = network,
                generalError = null,
            )
        }
    }

    fun updateAmount(text: String) {
        val trimmed = text.trim()
        val parsed = Money.parseToGrosze(trimmed)
        val error = if (trimmed.isNotEmpty() && parsed == null) {
            "Podaj poprawną kwotę (od 0,01 zł do 500 zł)"
        } else null

        _uiState.update {
            it.copy(
                amountText = text,
                amountGr = parsed,
                amountError = error,
                generalError = null,
            )
        }
    }

    fun updateExpiry(isoDate: String) {
        val trimmed = isoDate.trim()
        val days = Dates.daysUntil(trimmed)
        val past = days != null && days < 0
        _uiState.update {
            it.copy(
                expiryIso = trimmed,
                isExpiryPast = past,
                generalError = null,
            )
        }
    }

    fun updateIssueDate(isoDate: String) {
        _uiState.update {
            it.copy(
                issueDateIso = isoDate.trim(),
                generalError = null,
            )
        }
    }

    fun updateCode(newCode: String) {
        _uiState.update { it.copy(code = newCode, generalError = null) }
    }

    /** Przełącznik Kreskowy / QR przy ręcznym wpisie. */
    fun selectCodeKind(kind: CodeKind) {
        _uiState.update { it.copy(codeKind = kind, generalError = null) }
    }

    fun selectFamily(family: Boolean) {
        _uiState.update { it.copy(family = family) }
    }

    fun updateAddress(newAddress: String) {
        if (newAddress.length <= 200) {
            _uiState.update {
                it.copy(
                    address = newAddress,
                    generalError = null,
                )
            }
        }
    }

    fun saveVoucher(
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            val state = _uiState.value

            val network = state.selectedNetwork
            if (network == null) {
                val err = "Wybierz sieć sklepów"
                _uiState.update { it.copy(generalError = err) }
                onError(err)
                return@launch
            }

            val amount = state.amountGr
            if (amount == null || amount !in 1..50000) {
                val err = "Podaj poprawną kwotę (od 0,01 zł do 500 zł)"
                _uiState.update { it.copy(generalError = err, amountError = err) }
                onError(err)
                return@launch
            }

            if (state.expiryIso.isBlank()) {
                val err = "Podaj termin ważności"
                _uiState.update { it.copy(generalError = err) }
                onError(err)
                return@launch
            }

            if (network.onlyIssuingStore && state.address.isBlank()) {
                val err = "Podaj adres placówki"
                _uiState.update { it.copy(generalError = err) }
                onError(err)
                return@launch
            }

            _uiState.update { it.copy(isSaving = true, generalError = null) }

            val result = voucherRepository.add(
                networkId = network.id,
                amountGr = amount,
                expiry = state.expiryIso,
                issueDate = state.issueDateIso.ifBlank { null },
                code = state.code.ifBlank { null },
                codeType = if (state.code.isNotBlank()) state.codeKind.apiValue else null,
                address = if (network.onlyIssuingStore) state.address.trim() else null,
                family = state.inGroup && state.family,
            )

            when (result) {
                is ApiResult.Success -> {
                    // Zdjęcie do nauki (jeśli było i zgoda włączona) wychodzi z danymi zatwierdzonymi w formularzu.
                    trainingQueue.commitPending(
                        TrainingMetadata(
                            network = network.id,
                            amountGr = amount,
                            expiry = state.expiryIso,
                            issueDate = state.issueDateIso.ifBlank { null },
                        ),
                    )
                    _uiState.update { it.copy(isSaving = false) }
                    onSuccess()
                }
                is ApiResult.Error -> {
                    _uiState.update { it.copy(isSaving = false, generalError = result.message) }
                    onError(result.message)
                }
                is ApiResult.NetworkError -> {
                    val msg = "Błąd sieci podczas zapisywania bonu"
                    _uiState.update { it.copy(isSaving = false, generalError = msg) }
                    onError(msg)
                }
            }
        }
    }

    override fun onCleared() {
        // Porzucony formularz: zdjęcie bez zatwierdzonych danych nie jest wysyłane.
        trainingQueue.discardPending()
        super.onCleared()
    }
}
