package pl.kaucjuz.app.ui.screens.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.kaucjuz.app.data.update.AppRelease
import pl.kaucjuz.app.data.update.DownloadResult
import pl.kaucjuz.app.data.update.UpdateCheck
import pl.kaucjuz.app.data.update.UpdateRepository
import java.io.File
import javax.inject.Inject

/** Wynik ostatniego ręcznego sprawdzenia (do wyświetlenia pod przyciskiem). */
enum class CheckStatus { IDLE, CHECKING, UP_TO_DATE, FAILED }

enum class DownloadError { NONE, FAILED, HASH }

data class VersionUiState(
    val check: CheckStatus = CheckStatus.IDLE,
    val release: AppRelease? = null,
    val downloading: Boolean = false,
    val progress: Float = 0f,
    val downloadError: DownloadError = DownloadError.NONE,
    val downloadedFile: File? = null,
)

@HiltViewModel
class VersionViewModel @Inject constructor(
    private val updateRepository: UpdateRepository,
) : ViewModel() {

    private data class Local(
        val check: CheckStatus = CheckStatus.IDLE,
        val downloading: Boolean = false,
        val progress: Float = 0f,
        val error: DownloadError = DownloadError.NONE,
    )

    private val local = MutableStateFlow(Local())
    private var downloadJob: Job? = null

    val uiState: StateFlow<VersionUiState> = combine(
        updateRepository.available,
        updateRepository.downloaded,
        local,
    ) { release, file, l ->
        VersionUiState(
            check = l.check,
            release = release,
            downloading = l.downloading,
            progress = l.progress,
            downloadError = l.error,
            downloadedFile = if (release != null) file else null,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), VersionUiState())

    /** Ręczne sprawdzenie - zawsze pyta serwer. */
    fun check() {
        if (local.value.check == CheckStatus.CHECKING) return
        viewModelScope.launch {
            local.update { it.copy(check = CheckStatus.CHECKING, error = DownloadError.NONE) }
            val status = when (updateRepository.check(force = true)) {
                is UpdateCheck.Available -> CheckStatus.IDLE
                UpdateCheck.UpToDate -> CheckStatus.UP_TO_DATE
                else -> CheckStatus.FAILED
            }
            local.update { it.copy(check = status) }
        }
    }

    fun download() {
        val release = updateRepository.available.value ?: return
        if (local.value.downloading) return
        downloadJob = viewModelScope.launch {
            local.update { it.copy(downloading = true, progress = 0f, error = DownloadError.NONE) }
            val result = updateRepository.download(release) { p -> local.update { it.copy(progress = p) } }
            local.update {
                it.copy(
                    downloading = false,
                    error = when (result) {
                        is DownloadResult.Done -> DownloadError.NONE
                        DownloadResult.HashMismatch -> DownloadError.HASH
                        DownloadResult.Failed -> DownloadError.FAILED
                    },
                )
            }
        }
    }
}
