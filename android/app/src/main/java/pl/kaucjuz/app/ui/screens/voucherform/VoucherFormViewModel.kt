package pl.kaucjuz.app.ui.screens.voucherform

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.kaucjuz.app.data.recognition.PhotoScans
import pl.kaucjuz.app.data.recognition.RecognizedVoucher
import pl.kaucjuz.app.data.recognition.VoucherField
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.repository.GroupRepository
import pl.kaucjuz.app.data.repository.NetworkRepository
import pl.kaucjuz.app.data.repository.VoucherRepository
import pl.kaucjuz.app.data.training.TrainingMetadata
import pl.kaucjuz.app.domain.model.CodeKind
import pl.kaucjuz.app.domain.model.Network
import pl.kaucjuz.app.domain.model.stripSymbologyPrefix
import pl.kaucjuz.app.ui.navigation.Routes
import pl.kaucjuz.app.util.Dates
import pl.kaucjuz.app.util.Money
import java.time.LocalDate
import javax.inject.Inject

/**
 * Oblicza datę ważności na podstawie liczby dni oraz opcjonalnej daty wydania (lub dzisiejszej daty).
 * Czysta funkcja do testowania logiki formularza bez zależności od Androida.
 */
fun calculateExpiryFromDays(
    daysCount: Int?,
    issueDateIso: String?,
    today: LocalDate = LocalDate.now(),
): String {
    if (daysCount == null || daysCount !in 1..3650) return ""
    val baseDate = if (!issueDateIso.isNullOrBlank()) {
        runCatching { LocalDate.parse(issueDateIso.trim()) }.getOrNull() ?: today
    } else {
        today
    }
    return baseDate.plusDays(daysCount.toLong()).toString()
}

/**
 * Wpisuje pola odczytane ze zdjęcia, gdy odczyt skończy się już po otwarciu formularza.
 * Tego, co użytkownik zmienił (także wyczyścił), nie rusza; po naciśnięciu „Zapisz” nie zmienia nic.
 */
fun VoucherFormUiState.withPhoto(photo: RecognizedVoucher?): VoucherFormUiState {
    val read = copy(isReadingPhoto = false)
    if (photo == null || isSaving || isEditMode) return read
    val network = networks.find { it.id == photo.networkId }.takeIf { VoucherField.NETWORK !in touchedFields }
    val amount = photo.amountGr.takeIf { VoucherField.AMOUNT !in touchedFields }
    val issueDate = photo.issueDate.takeIf { VoucherField.ISSUE_DATE !in touchedFields }
    val expiry = photo.expiry.takeIf { VoucherField.EXPIRY !in touchedFields }
    val days = daysText.toIntOrNull()?.takeIf { isDaysMode && it in 1..3650 }
    val newExpiry = expiry ?: if (days != null && issueDate != null) calculateExpiryFromDays(days, issueDate) else expiryIso
    val filled = buildSet {
        if (network != null) add(VoucherField.NETWORK)
        if (amount != null) add(VoucherField.AMOUNT)
        if (issueDate != null) add(VoucherField.ISSUE_DATE)
        if (expiry != null) add(VoucherField.EXPIRY)
    }
    return read.copy(
        selectedNetwork = network ?: selectedNetwork,
        amountText = if (amount != null) Money.formatInput(amount) else amountText,
        amountGr = amount ?: amountGr,
        issueDateIso = issueDate ?: issueDateIso,
        expiryIso = newExpiry,
        isExpiryPast = if (newExpiry != expiryIso) (Dates.daysUntil(newExpiry) ?: 0) < 0 else isExpiryPast,
        isFilledFromPhoto = filled.isNotEmpty(),
        uncertainFields = photo.uncertain intersect filled,
    )
}

data class VoucherFormUiState(
    val isEditMode: Boolean = false,
    val editVoucherId: String? = null,
    val networks: List<Network> = emptyList(),
    val selectedNetwork: Network? = null,
    val amountText: String = "",
    val amountGr: Int? = null,
    val amountError: String? = null,
    val isDaysMode: Boolean = false,
    val daysText: String = "",
    val daysError: String? = null,
    val expiryIso: String = "",
    val isExpiryPast: Boolean = false,
    val issueDateIso: String = "",
    val code: String = "",
    val codeError: String? = null,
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
    // true, gdy choć jedno pole wypełniono ze zdjęcia
    val isFilledFromPhoto: Boolean = false,
    val uncertainFields: Set<VoucherField> = emptySet(),
    // pola zmienione przez użytkownika; późniejszy odczyt ze zdjęcia ich nie nadpisuje
    val touchedFields: Set<VoucherField> = emptySet(),
    val isReadingPhoto: Boolean = false,
)

@HiltViewModel
class VoucherFormViewModel @Inject constructor(
    private val voucherRepository: VoucherRepository,
    private val networkRepository: NetworkRepository,
    private val groupRepository: GroupRepository,
    private val photoScans: PhotoScans,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val editVoucherId: String? = savedStateHandle.get<String>(Routes.ARG_VOUCHER_ID)
    private val scanId: String? = savedStateHandle.get<String>(Routes.ARG_SCAN_ID)
    private var pendingNetworkId: String? = null
    private var loadedInitialVoucher = false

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
                    } else if (pendingNetworkId != null) {
                        activeNetworks.find { it.id == pendingNetworkId }
                    } else null

                    current.copy(
                        networks = activeNetworks,
                        selectedNetwork = updatedSelection,
                    )
                }
            }
        }

        if (scanId != null) {
            viewModelScope.launch {
                val photo = photoScans.result(scanId)
                uiState.first { it.networks.isNotEmpty() }
                _uiState.update { it.withPhoto(photo) }
            }
        }

        if (!editVoucherId.isNullOrEmpty()) {
            viewModelScope.launch {
                voucherRepository.observeVoucher(editVoucherId).collect { voucher ->
                    if (voucher != null && !loadedInitialVoucher) {
                        loadedInitialVoucher = true
                        pendingNetworkId = voucher.networkId
                        _uiState.update { current ->
                            val net = current.networks.find { it.id == voucher.networkId }
                            val amountStr = Money.formatInput(voucher.amountGr)
                            val exp = voucher.expiry.orEmpty()
                            val past = if (exp.isNotBlank()) (Dates.daysUntil(exp) ?: 0) < 0 else false
                            current.copy(
                                isEditMode = true,
                                editVoucherId = editVoucherId,
                                selectedNetwork = net ?: current.selectedNetwork,
                                amountText = amountStr,
                                amountGr = voucher.amountGr,
                                expiryIso = exp,
                                isExpiryPast = past,
                                issueDateIso = voucher.issueDate.orEmpty(),
                                code = voucher.code?.let { stripSymbologyPrefix(it) }.orEmpty(),
                                codeKind = voucher.codeKind,
                                family = voucher.family,
                                address = voucher.address.orEmpty(),
                                isScanAttempted = false,
                                isScanSuccess = false,
                            )
                        }
                    }
                }
            }
        }
    }

    private fun createInitialState(savedStateHandle: SavedStateHandle): VoucherFormUiState {
        val initialCode = savedStateHandle.get<String>(Routes.ARG_CODE).orEmpty()
        val initialCodeType = savedStateHandle.get<String>(Routes.ARG_CODE_TYPE)
        val scanSuccess = savedStateHandle.get<Boolean>(Routes.ARG_SCAN_SUCCESS) ?: false
        val scanAttempted = savedStateHandle.get<Boolean>(Routes.ARG_SCAN_ATTEMPTED) ?: false
        val vId = savedStateHandle.get<String>(Routes.ARG_VOUCHER_ID)
        val isEdit = !vId.isNullOrEmpty()

        return VoucherFormUiState(
            isReadingPhoto = !isEdit && scanId != null,
            isEditMode = isEdit,
            editVoucherId = vId,
            code = initialCode,
            codeKind = CodeKind.fromApi(initialCodeType),
            isCodeFromScan = initialCode.isNotBlank() && !initialCodeType.isNullOrBlank(),
            isScanAttempted = if (isEdit) false else scanAttempted,
            isScanSuccess = if (isEdit) false else scanSuccess,
        )
    }

    fun selectNetwork(network: Network?) {
        // Ręczny wybór (także wyczyszczenie) wygrywa z siecią edytowanego bonu.
        pendingNetworkId = null
        _uiState.update {
            it.copy(
                uncertainFields = it.uncertainFields - VoucherField.NETWORK,
                touchedFields = it.touchedFields + VoucherField.NETWORK,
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
                uncertainFields = it.uncertainFields - VoucherField.AMOUNT,
                touchedFields = it.touchedFields + VoucherField.AMOUNT,
                amountText = text,
                amountGr = parsed,
                amountError = error,
                generalError = null,
            )
        }
    }

    fun setDaysMode(isDays: Boolean) {
        _uiState.update { current ->
            current.copy(
                isDaysMode = isDays,
                touchedFields = current.touchedFields + VoucherField.EXPIRY,
                generalError = null,
            )
        }
    }

    fun updateDaysCount(text: String) {
        val digits = text.filter { it.isDigit() }.take(4)
        val count = digits.toIntOrNull()
        val error = if (digits.isNotEmpty() && (count == null || count !in 1..3650)) {
            "Podaj liczbę dni od 1 do 3650"
        } else null

        _uiState.update { current ->
            val newExpiry = if (count != null && count in 1..3650) {
                calculateExpiryFromDays(count, current.issueDateIso)
            } else if (digits.isEmpty()) {
                ""
            } else {
                current.expiryIso
            }
            current.copy(
                uncertainFields = current.uncertainFields - VoucherField.EXPIRY,
                touchedFields = current.touchedFields + VoucherField.EXPIRY,
                daysText = digits,
                daysError = error,
                expiryIso = newExpiry,
                isExpiryPast = false,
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
                uncertainFields = it.uncertainFields - VoucherField.EXPIRY,
                touchedFields = it.touchedFields + VoucherField.EXPIRY,
                expiryIso = trimmed,
                isExpiryPast = past,
                generalError = null,
            )
        }
    }

    fun updateIssueDate(isoDate: String) {
        val trimmed = isoDate.trim()
        _uiState.update { current ->
            val newExpiry = if (current.isDaysMode && current.daysText.isNotBlank()) {
                val count = current.daysText.toIntOrNull()
                if (count != null && count in 1..3650) {
                    calculateExpiryFromDays(count, trimmed)
                } else current.expiryIso
            } else current.expiryIso

            val changed = buildSet {
                add(VoucherField.ISSUE_DATE)
                // w trybie „liczba dni” zmiana daty wydania przelicza też termin
                if (newExpiry != current.expiryIso) add(VoucherField.EXPIRY)
            }
            current.copy(
                uncertainFields = current.uncertainFields - changed,
                touchedFields = current.touchedFields + changed,
                issueDateIso = trimmed,
                expiryIso = newExpiry,
                generalError = null,
            )
        }
    }

    fun updateCode(newCode: String) {
        _uiState.update { it.copy(code = newCode, codeError = null, generalError = null) }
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

            val cleanCode = stripSymbologyPrefix(state.code)
            if (cleanCode.isBlank()) {
                val err = "Podaj kod bonu"
                _uiState.update { it.copy(generalError = err, codeError = err) }
                onError(err)
                return@launch
            }

            val amount = state.amountGr
            if (state.amountText.trim().isNotEmpty() && (amount == null || amount !in 1..50000)) {
                val err = "Podaj poprawną kwotę (od 0,01 zł do 500 zł)"
                _uiState.update { it.copy(generalError = err, amountError = err) }
                onError(err)
                return@launch
            }

            val network = state.selectedNetwork
            if (network != null && network.onlyIssuingStore && state.address.isBlank()) {
                val err = "Podaj adres placówki"
                _uiState.update { it.copy(generalError = err) }
                onError(err)
                return@launch
            }

            _uiState.update { it.copy(isSaving = true, generalError = null) }

            val expiry = state.expiryIso.ifBlank { null }
            val issueDate = state.issueDateIso.ifBlank { null }
            val address = if (network?.onlyIssuingStore == true) state.address.trim() else state.address.trim().ifBlank { null }
            val codeType = state.codeKind.apiValue

            if (state.isEditMode && state.editVoucherId != null) {
                val result = voucherRepository.update(
                    id = state.editVoucherId,
                    networkId = network?.id,
                    amountGr = amount,
                    expiry = expiry,
                    issueDate = issueDate,
                    code = cleanCode,
                    codeType = codeType,
                    address = address,
                    family = state.inGroup && state.family,
                )

                when (result) {
                    is ApiResult.Success -> {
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
            } else {
                val result = voucherRepository.add(
                    networkId = network?.id,
                    amountGr = amount,
                    expiry = expiry,
                    issueDate = issueDate,
                    code = cleanCode,
                    codeType = codeType,
                    address = address,
                    family = state.inGroup && state.family,
                )

                when (result) {
                    is ApiResult.Success -> {
                        // Zdjęcie do nauki (jeśli było i zgoda włączona) wychodzi tylko dla nowego bonu.
                        if (scanId != null) {
                            photoScans.commit(
                                scanId,
                                TrainingMetadata(
                                    network = network?.id ?: "",
                                    amountGr = amount ?: 0,
                                    expiry = expiry ?: "",
                                    issueDate = issueDate,
                                ),
                            )
                        }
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
    }

    override fun onCleared() {
        // Porzucony formularz: zdjęcie bez zatwierdzonych danych nie jest wysyłane.
        photoScans.discard(scanId)
        super.onCleared()
    }
}
