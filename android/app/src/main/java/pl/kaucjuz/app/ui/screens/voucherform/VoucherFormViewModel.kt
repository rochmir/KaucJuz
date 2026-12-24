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
import kotlinx.coroutines.withTimeoutOrNull
import pl.kaucjuz.app.data.recognition.PackageCounts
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
    val packages = photo.packages?.takeIf { VoucherField.PACKAGES !in touchedFields }?.let {
        PackageCounts(
            cans = it.cans?.takeIf { n -> n in 0..MAX_PACKAGES },
            bottles = it.bottles?.takeIf { n -> n in 0..MAX_PACKAGES },
            other = it.other?.takeIf { n -> n in 0..MAX_PACKAGES },
        )
    }?.takeIf { it != PackageCounts() }
    // brak informacji na zdjęciu nie wyłącza przełącznika: decyduje wtedy sieć
    val onlyHere = photo.storeOnly && VoucherField.STORE_ONLY !in touchedFields
    val storeSwitchOn = onlyHere || (storeOnlyChoice ?: ((network ?: selectedNetwork)?.onlyIssuingStore == true))
    val photoAddress = photo.address?.take(MAX_ADDRESS)
        ?.takeIf { it.isNotBlank() && storeSwitchOn && VoucherField.ADDRESS !in touchedFields }
    val photoDays = photo.expiryDays.takeIf { expiry != null }
    val days = photoDays ?: daysText.toIntOrNull()?.takeIf { isDaysMode && it in 1..3650 }
    val newExpiry = when {
        photoDays != null -> calculateExpiryFromDays(photoDays, issueDate ?: issueDateIso)
        expiry != null -> expiry
        days != null && issueDate != null -> calculateExpiryFromDays(days, issueDate)
        else -> expiryIso
    }
    val filled = buildSet {
        if (network != null) add(VoucherField.NETWORK)
        if (amount != null) add(VoucherField.AMOUNT)
        if (issueDate != null) add(VoucherField.ISSUE_DATE)
        if (expiry != null) add(VoucherField.EXPIRY)
        if (packages != null) add(VoucherField.PACKAGES)
        if (onlyHere) add(VoucherField.STORE_ONLY)
        if (photoAddress != null) add(VoucherField.ADDRESS)
    }
    return read.copy(
        selectedNetwork = network ?: selectedNetwork,
        amountText = if (amount != null) Money.formatInput(amount) else amountText,
        amountGr = amount ?: amountGr,
        issueDateIso = issueDate ?: issueDateIso,
        expiryIso = newExpiry,
        isDaysMode = photoDays != null || isDaysMode,
        daysText = photoDays?.toString() ?: daysText,
        cansText = if (packages != null) packages.cans?.toString().orEmpty() else cansText,
        bottlesText = if (packages != null) packages.bottles?.toString().orEmpty() else bottlesText,
        otherText = if (packages != null) packages.other?.toString().orEmpty() else otherText,
        storeOnlyChoice = if (onlyHere) true else storeOnlyChoice,
        address = photoAddress ?: address,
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
    val issueDateIso: String = "",
    val code: String = "",
    val codeError: String? = null,
    val codeKind: CodeKind = CodeKind.BARCODE,
    // true, gdy kod pochodzi ze skanera (rodzaj ustalony automatycznie, bez przełącznika)
    val isCodeFromScan: Boolean = false,
    val inGroup: Boolean = false,
    val family: Boolean = false,
    val address: String = "",
    val cansText: String = "",
    val bottlesText: String = "",
    val otherText: String = "",
    // null = przełącznik „tylko w tej placówce” idzie za ustawieniem sieci
    val storeOnlyChoice: Boolean? = null,
    val isScanAttempted: Boolean = false,
    val isScanSuccess: Boolean = false,
    val isSaving: Boolean = false,
    // „Zapisz” naciśnięte przed końcem odczytu zdjęcia; zapis ruszy sam po odczycie
    val isSavePending: Boolean = false,
    val generalError: String? = null,
    // true, gdy choć jedno pole wypełniono ze zdjęcia
    val isFilledFromPhoto: Boolean = false,
    val uncertainFields: Set<VoucherField> = emptySet(),
    // pola zmienione przez użytkownika; późniejszy odczyt ze zdjęcia ich nie nadpisuje
    val touchedFields: Set<VoucherField> = emptySet(),
    val isReadingPhoto: Boolean = false,
) {
    val isExpiryPast: Boolean get() = (Dates.daysUntil(expiryIso) ?: 0) < 0
    val storeOnly: Boolean get() = storeOnlyChoice ?: (selectedNetwork?.onlyIssuingStore == true)
    val packages: PackageCounts
        get() = PackageCounts(cansText.toIntOrNull(), bottlesText.toIntOrNull(), otherText.toIntOrNull())

    /** Suma wyliczana (nigdzie niezapisywana); null, gdy nie podano żadnego licznika. */
    val packagesTotal: Int?
        get() = listOfNotNull(packages.cans, packages.bottles, packages.other).takeIf { it.isNotEmpty() }?.sum()
}

const val MAX_PACKAGES = 1000
private const val MAX_ADDRESS = 200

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
                // bez listy sieci (pierwsze uruchomienie offline) reszta pól i zapis nie mogą czekać w nieskończoność
                withTimeoutOrNull(3_000) { uiState.first { it.networks.isNotEmpty() } }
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
                            current.copy(
                                isEditMode = true,
                                editVoucherId = editVoucherId,
                                selectedNetwork = net ?: current.selectedNetwork,
                                amountText = amountStr,
                                amountGr = voucher.amountGr,
                                expiryIso = exp,
                                issueDateIso = voucher.issueDate.orEmpty(),
                                code = voucher.code?.let { stripSymbologyPrefix(it) }.orEmpty(),
                                codeKind = voucher.codeKind,
                                family = voucher.family,
                                address = voucher.address.orEmpty(),
                                cansText = voucher.cans?.toString().orEmpty(),
                                bottlesText = voucher.bottles?.toString().orEmpty(),
                                otherText = voucher.otherPackages?.toString().orEmpty(),
                                storeOnlyChoice = voucher.storeOnly,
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
                // nieruszone „nie” idzie za nową siecią; „tak” (ze zdjęcia, zapisane) i wybór użytkownika zostają
                storeOnlyChoice = if (VoucherField.STORE_ONLY in it.touchedFields) {
                    it.storeOnlyChoice
                } else {
                    it.storeOnlyChoice?.takeIf { on -> on }
                },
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
                generalError = null,
            )
        }
    }

    fun updateExpiry(isoDate: String) {
        val trimmed = isoDate.trim()
        _uiState.update {
            it.copy(
                uncertainFields = it.uncertainFields - VoucherField.EXPIRY,
                touchedFields = it.touchedFields + VoucherField.EXPIRY,
                expiryIso = trimmed,
                // wybrana data unieważnia wpisaną wcześniej liczbę dni
                daysText = "",
                daysError = null,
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

    fun updateCans(text: String) = updatePackages { it.copy(cansText = digits(text)) }

    fun updateBottles(text: String) = updatePackages { it.copy(bottlesText = digits(text)) }

    fun updateOtherPackages(text: String) = updatePackages { it.copy(otherText = digits(text)) }

    private fun digits(text: String) = text.filter { it.isDigit() }.take(4)

    private fun updatePackages(change: (VoucherFormUiState) -> VoucherFormUiState) {
        _uiState.update {
            change(it).copy(
                uncertainFields = it.uncertainFields - VoucherField.PACKAGES,
                touchedFields = it.touchedFields + VoucherField.PACKAGES,
                generalError = null,
            )
        }
    }

    fun setStoreOnly(storeOnly: Boolean) {
        _uiState.update {
            it.copy(
                storeOnlyChoice = storeOnly,
                uncertainFields = it.uncertainFields - VoucherField.STORE_ONLY,
                touchedFields = it.touchedFields + VoucherField.STORE_ONLY,
                generalError = null,
            )
        }
    }

    fun updateAddress(newAddress: String) {
        if (newAddress.length <= MAX_ADDRESS) {
            _uiState.update {
                it.copy(
                    uncertainFields = it.uncertainFields - VoucherField.ADDRESS,
                    touchedFields = it.touchedFields + VoucherField.ADDRESS,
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
        if (_uiState.value.isSaving || _uiState.value.isSavePending) return
        viewModelScope.launch {
            // Brak kodu zgłaszamy od razu; na resztę danych ze zdjęcia czekamy.
            if (_uiState.value.isReadingPhoto && stripSymbologyPrefix(_uiState.value.code).isNotBlank()) {
                _uiState.update { it.copy(isSavePending = true, generalError = null) }
                uiState.first { !it.isReadingPhoto }
                _uiState.update { it.copy(isSavePending = false) }
            }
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
            val packages = state.packages
            if (listOfNotNull(packages.cans, packages.bottles, packages.other).any { it > MAX_PACKAGES }) {
                val err = "Liczba opakowań może wynosić od 0 do 1000"
                _uiState.update { it.copy(generalError = err) }
                onError(err)
                return@launch
            }

            val storeOnly = state.storeOnly
            _uiState.update { it.copy(isSaving = true, generalError = null) }

            val expiry = state.expiryIso.ifBlank { null }
            val issueDate = state.issueDateIso.ifBlank { null }
            val address = state.address.trim().ifBlank { null }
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
                    packages = packages,
                    storeOnly = storeOnly,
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
                    packages = packages,
                    storeOnly = storeOnly,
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
                                    packages = packages,
                                    address = address,
                                    storeOnly = storeOnly,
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
