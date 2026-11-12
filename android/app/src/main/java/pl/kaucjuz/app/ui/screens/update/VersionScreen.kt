package pl.kaucjuz.app.ui.screens.update

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.kaucjuz.app.BuildConfig
import pl.kaucjuz.app.R
import pl.kaucjuz.app.data.update.ApkInstaller
import pl.kaucjuz.app.data.update.InstallStart
import pl.kaucjuz.app.ui.components.ButtonVariant
import pl.kaucjuz.app.ui.components.GradientButton
import pl.kaucjuz.app.ui.components.KaucCard
import pl.kaucjuz.app.ui.components.KaucTopBar
import pl.kaucjuz.app.ui.components.LocalToastHostState
import pl.kaucjuz.app.ui.theme.KaucShapes
import pl.kaucjuz.app.ui.theme.KaucTheme
import java.io.File

/** Ekran „Wersja”: numer wersji, ręczne sprawdzenie, pobranie i instalacja aktualizacji. */
@Composable
fun VersionScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: VersionViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = KaucTheme.colors
    val context = LocalContext.current
    val toastHost = LocalToastHostState.current
    val needsPermissionMsg = stringResource(R.string.update_needs_permission)
    val installFailedMsg = stringResource(R.string.update_install_failed)

    suspend fun install(file: File) {
        when (ApkInstaller.install(context, file)) {
            InstallStart.STARTED -> Unit
            InstallStart.NEEDS_PERMISSION -> toastHost.showSnackbar(needsPermissionMsg)
            InstallStart.FAILED -> toastHost.showSnackbar(installFailedMsg)
        }
    }

    // Po zakończeniu pobierania od razu uruchamiamy instalację.
    var wasDownloading by remember { mutableStateOf(false) }
    LaunchedEffect(state.downloading) {
        val file = state.downloadedFile
        if (wasDownloading && !state.downloading && file != null) install(file)
        wasDownloading = state.downloading
    }
    var installTap by remember { mutableStateOf(0) }
    LaunchedEffect(installTap) {
        val file = state.downloadedFile
        if (installTap > 0 && file != null) install(file)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = c.tlo,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { KaucTopBar(title = stringResource(R.string.version_title), onBack = onBack) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            KaucCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.version_installed),
                    color = c.pom,
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(
                    text = stringResource(R.string.version_installed_value, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                    color = c.tusz,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(12.dp))
                GradientButton(
                    text = stringResource(R.string.version_check),
                    onClick = viewModel::check,
                    modifier = Modifier.fillMaxWidth(),
                    variant = ButtonVariant.Soft,
                    loading = state.check == CheckStatus.CHECKING,
                    enabled = state.check != CheckStatus.CHECKING && !state.downloading,
                )
                when (state.check) {
                    CheckStatus.UP_TO_DATE -> {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.version_up_to_date),
                            color = c.zielenTekst,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    CheckStatus.FAILED -> {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.version_check_failed),
                            color = c.koralTekst,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    else -> Unit
                }
            }

            val release = state.release
            if (release != null) {
                KaucCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.version_available),
                        color = c.pom,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Text(
                        text = stringResource(R.string.version_available_value, release.name),
                        color = c.tusz,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    if (release.sizeBytes > 0) {
                        Text(
                            text = stringResource(R.string.version_size, release.sizeBytes / 1_048_576.0),
                            color = c.pom,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    if (release.critical) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.update_banner_critical),
                            color = c.sloncTekst,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(KaucShapes.Button)
                                .background(c.sloncTlo)
                                .padding(12.dp),
                        )
                    }
                    if (release.notes.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.version_notes),
                            color = c.pom,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Text(
                            text = release.notes,
                            color = c.tusz,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    if (state.downloading) {
                        LinearProgressIndicator(
                            progress = { state.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(KaucShapes.Pill),
                            color = c.zielen,
                            trackColor = c.linia,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.version_downloading, (state.progress * 100).toInt()),
                            color = c.pom,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    } else {
                        val ready = state.downloadedFile != null
                        GradientButton(
                            text = stringResource(if (ready) R.string.version_install else R.string.version_update),
                            onClick = { if (ready) installTap++ else viewModel.download() },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    when (state.downloadError) {
                        DownloadError.FAILED -> ErrorText(stringResource(R.string.version_download_failed))
                        DownloadError.HASH -> ErrorText(stringResource(R.string.version_hash_failed))
                        DownloadError.NONE -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorText(text: String) {
    Spacer(Modifier.height(10.dp))
    Text(text = text, color = KaucTheme.colors.koralTekst, style = MaterialTheme.typography.bodyMedium)
}
