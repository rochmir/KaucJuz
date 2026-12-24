package pl.kaucjuz.app.ui.screens.share

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.kaucjuz.app.data.remote.ApiResult
import pl.kaucjuz.app.data.repository.FriendRepository
import pl.kaucjuz.app.data.repository.NetworkRepository
import pl.kaucjuz.app.data.repository.ShareRepository
import pl.kaucjuz.app.data.repository.VoucherRepository
import pl.kaucjuz.app.domain.model.Friend
import pl.kaucjuz.app.domain.model.Network
import pl.kaucjuz.app.domain.model.Voucher
import javax.inject.Inject

enum class ShareAction { LINK, FRIEND }

/** Zaznaczenie znajomego: dotknięcie zaznacza, ponowne dotknięcie tego samego odznacza. */
fun toggleFriendSelection(current: String?, tapped: String): String? = if (current == tapped) null else tapped

/** Bez zaznaczonego znajomego - link; z zaznaczonym - wysyłka w aplikacji (bez okna systemowego). */
fun shareActionFor(selectedFriendId: String?): ShareAction =
    if (selectedFriendId == null) ShareAction.LINK else ShareAction.FRIEND

data class ShareUiState(
    val loading: Boolean = true,
    val vouchers: List<Voucher> = emptyList(),
    val voucher: Voucher? = vouchers.firstOrNull(),
    val networks: List<Network> = emptyList(),
    val network: Network? = null,
    val days: Int = 7,
    val creating: Boolean = false,
    val url: String? = null,
    /** Komunikat bledu (juz po polsku) albo null. */
    val error: String? = null,
    val networkError: Boolean = false,
    val friends: List<Friend> = emptyList(),
    val selectedFriendId: String? = null,
) {
    val selectedFriend: Friend? get() = friends.firstOrNull { it.id == selectedFriendId }
    val isMultiple: Boolean get() = vouchers.size > 1
    val totalAmountGr: Int get() = vouchers.mapNotNull { it.amountGr }.sum()
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ShareViewModel @Inject constructor(
    private val voucherRepository: VoucherRepository,
    private val networkRepository: NetworkRepository,
    private val shareRepository: ShareRepository,
    private val friendRepository: FriendRepository,
) : ViewModel() {

    private data class Local(
        val voucherIds: List<String> = emptyList(),
        val days: Int = 7,
        val creating: Boolean = false,
        val url: String? = null,
        val error: String? = null,
        val networkError: Boolean = false,
        val selectedFriendId: String? = null,
    )

    private val local = MutableStateFlow(Local())

    val uiState: StateFlow<ShareUiState> = combine(
        local,
        local.map { it.voucherIds }.distinctUntilChanged().flatMapLatest { ids ->
            if (ids.isEmpty()) flowOf(emptyList())
            else voucherRepository.observeVouchers().map { all ->
                val map = all.associateBy { it.id }
                ids.mapNotNull { map[it] }
            }
        },
        networkRepository.observe(),
        friendRepository.friends,
    ) { l, vouchers, networks, friends ->
        val voucher = vouchers.firstOrNull()
        ShareUiState(
            loading = l.voucherIds.isEmpty() || (vouchers.isEmpty() && l.voucherIds.isNotEmpty()),
            vouchers = vouchers,
            voucher = voucher,
            networks = networks,
            network = voucher?.networkId?.let { netId -> networks.find { it.id == netId } },
            days = l.days,
            creating = l.creating,
            url = l.url,
            error = l.error,
            networkError = l.networkError,
            friends = friends,
            selectedFriendId = l.selectedFriendId?.takeIf { id -> friends.any { it.id == id } },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ShareUiState())

    private val sentChannel = Channel<String>(Channel.BUFFERED)

    /** Imię znajomego, do którego właśnie wysłano bon. */
    val sent = sentChannel.receiveAsFlow()

    private val linkChannel = Channel<String>(Channel.BUFFERED)

    /** Świeżo utworzony link; ekran od razu otwiera okno udostępniania. */
    val linkCreated = linkChannel.receiveAsFlow()

    init {
        viewModelScope.launch { friendRepository.refresh() }
    }

    fun toggleFriend(id: String) {
        if (local.value.creating) return
        local.update { it.copy(selectedFriendId = toggleFriendSelection(it.selectedFriendId, id)) }
    }

    fun load(voucherId: String) = load(listOf(voucherId))

    fun load(voucherIds: List<String>) {
        local.update { if (it.voucherIds == voucherIds) it else Local(voucherIds = voucherIds) }
    }

    fun setDays(days: Int) {
        local.update { it.copy(days = days) }
    }

    fun create() {
        val s = local.value
        val ids = s.voucherIds
        if (ids.isEmpty() || s.creating) return
        val friend = friendRepository.friends.value.firstOrNull { it.id == s.selectedFriendId }
        val action = shareActionFor(friend?.id)
        viewModelScope.launch {
            local.update { it.copy(creating = true, error = null, networkError = false) }
            val r = shareRepository.create(ids, s.days, friendId = friend?.id)
            if (r is ApiResult.Success && action == ShareAction.FRIEND && friend != null) {
                friendRepository.markSent(friend.id)
                sentChannel.trySend(friend.name)
            }
            if (r is ApiResult.Success && action == ShareAction.LINK) linkChannel.trySend(r.data.url)
            local.update {
                when (r) {
                    // Wysyłka znajomemu nie pokazuje linku do udostępnienia systemowego.
                    is ApiResult.Success -> it.copy(creating = false, url = if (action == ShareAction.LINK) r.data.url else null)
                    is ApiResult.Error -> it.copy(creating = false, error = r.message.ifBlank { r.type.defaultMessage })
                    is ApiResult.NetworkError -> it.copy(creating = false, error = null, networkError = true)
                }
            }
        }
    }
}
