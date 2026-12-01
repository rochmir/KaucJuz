package pl.kaucjuz.app.ui.screens.archive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pl.kaucjuz.app.data.repository.GroupRepository
import pl.kaucjuz.app.data.repository.NetworkRepository
import pl.kaucjuz.app.data.session.SessionStore
import pl.kaucjuz.app.data.repository.VoucherRepository
import pl.kaucjuz.app.domain.model.Network
import pl.kaucjuz.app.domain.model.Voucher
import pl.kaucjuz.app.util.Money
import javax.inject.Inject

data class ArchiveItemUi(
    val voucher: Voucher,
    val networkName: String,
    val letter: String,
    val colorHex: String?,
    val amount: String,
)

data class ArchiveUiState(
    val query: String = "",
    val items: List<ArchiveItemUi> = emptyList(),
    /** Ile bonów ukryto ponad limit listy (zawęź wyszukiwaniem). */
    val hiddenCount: Int = 0,
    val isEmpty: Boolean = true,
)

/** Archiwum: bony wykorzystane ponad godzinę temu, najnowsze na górze. */
@HiltViewModel
class ArchiveViewModel @Inject constructor(
    private val voucherRepository: VoucherRepository,
    networkRepository: NetworkRepository,
    private val groupRepository: GroupRepository,
    private val sessionStore: SessionStore,
) : ViewModel() {

    companion object {
        const val MAX_ITEMS = 50
    }

    private val query = MutableStateFlow("")

    val uiState: StateFlow<ArchiveUiState> = combine(
        voucherRepository.observeArchive(),
        networkRepository.observe(),
        query,
    ) { vouchers, networks, q ->
        val netById: Map<String, Network> = networks.associateBy { it.id }
        val all = vouchers.map { v ->
            val n = v.networkId?.let { netById[it] }
            ArchiveItemUi(
                voucher = v,
                networkName = n?.name ?: v.networkId?.replaceFirstChar { it.uppercase() } ?: "Brak",
                letter = n?.letter ?: v.networkId?.take(1)?.uppercase() ?: "?",
                colorHex = n?.color,
                amount = Money.format(v.amountGr),
            )
        }
        val needle = q.trim()
        val filtered = if (needle.isEmpty()) all else all.filter { it.networkName.contains(needle, ignoreCase = true) }
        ArchiveUiState(
            query = q,
            items = filtered.take(MAX_ITEMS),
            hiddenCount = (filtered.size - MAX_ITEMS).coerceAtLeast(0),
            isEmpty = all.isEmpty(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ArchiveUiState())

    fun onQueryChange(value: String) {
        query.value = value.take(40)
    }

    suspend fun restore(id: String): Boolean = voucherRepository.restore(id)

    /** Usuwa właściciel bonu albo admin grupy (usunięcie kasuje bon także ze statystyk). */
    fun canDelete(v: Voucher): Boolean = v.isOwn || groupRepository.isAdmin(sessionStore.currentSession?.userId)

    suspend fun delete(v: Voucher): Boolean = voucherRepository.delete(v.id, asGroupAdmin = !v.isOwn)

    fun launchSync() {
        viewModelScope.launch { voucherRepository.syncQuietly() }
    }
}
