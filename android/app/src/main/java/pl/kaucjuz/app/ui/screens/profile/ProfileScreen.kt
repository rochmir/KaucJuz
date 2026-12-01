package pl.kaucjuz.app.ui.screens.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import pl.kaucjuz.app.R
import pl.kaucjuz.app.ui.components.GradientButton
import pl.kaucjuz.app.ui.components.KaucTopBar
import pl.kaucjuz.app.ui.components.LocalToastHostState
import pl.kaucjuz.app.ui.rememberAppHaptics
import pl.kaucjuz.app.ui.theme.KaucTheme

/** Tryb ekranu profilu: COMPLETE = blokujące uzupełnienie (stare konta), EDIT = edycja z Ustawień. */
enum class ProfileMode { COMPLETE, EDIT }

/**
 * Ekran profilu użytkownika. W trybie COMPLETE nie ma przycisku wstecz (a systemowy powrót jest zablokowany);
 * w trybie EDIT [onBack] steruje strzałką wstecz. [onDone] wywoływane po udanym zapisie.
 */
@Composable
fun ProfileScreen(
    mode: ProfileMode,
    onDone: () -> Unit,
    onBack: (() -> Unit)?,
    onLogout: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = KaucTheme.colors
    val focusManager = LocalFocusManager.current
    val haptics = rememberAppHaptics()
    val toastHost = LocalToastHostState.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    if (mode == ProfileMode.COMPLETE) {
        BackHandler(enabled = true) { /* ekran blokujący: brak powrotu */ }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                ProfileEvent.Saved -> {
                    haptics.confirm()
                    scope.launch { toastHost.showSnackbar(context.getString(R.string.profile_saved)) }
                    onDone()
                }
                ProfileEvent.FormInvalid -> {
                    haptics.reject()
                    scope.launch { toastHost.showSnackbar(context.getString(R.string.profile_form_errors)) }
                }
                ProfileEvent.TooYoung -> {
                    haptics.reject()
                    scope.launch { toastHost.showSnackbar(context.getString(R.string.profile_error_too_young)) }
                }
                ProfileEvent.NetworkError -> {
                    haptics.reject()
                    scope.launch { toastHost.showSnackbar(context.getString(R.string.profile_error_network)) }
                }
                is ProfileEvent.ServerError -> {
                    haptics.reject()
                    val msg = event.message.ifBlank { context.getString(R.string.profile_save_failed) }
                    scope.launch { toastHost.showSnackbar(msg) }
                }
            }
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        containerColor = c.tlo,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            KaucTopBar(
                title = stringResource(
                    if (mode == ProfileMode.COMPLETE) R.string.profile_title_complete else R.string.profile_title_edit
                ),
                onBack = if (mode == ProfileMode.EDIT) onBack else null,
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (mode == ProfileMode.COMPLETE) {
                Text(
                    text = stringResource(R.string.profile_complete_explanation),
                    color = c.pom,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            val avatar by viewModel.avatar.collectAsStateWithLifecycle(initialValue = null)
            val picker = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia(),
            ) { uri -> if (uri != null) viewModel.setAvatar(uri) }
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(96.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(c.linia)
                        .clickable {
                            picker.launch(
                                androidx.activity.result.PickVisualMediaRequest(
                                    androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly,
                                ),
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    avatar?.let {
                        androidx.compose.foundation.Image(
                            bitmap = it.asImageBitmap(), contentDescription = "Zdjęcie profilowe",
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                        )
                    } ?: androidx.compose.material3.Icon(
                        Icons.Rounded.Person, null, tint = c.pom, modifier = Modifier.size(44.dp),
                    )
                }
                Row {
                    TextButton(onClick = {
                        picker.launch(
                            androidx.activity.result.PickVisualMediaRequest(
                                androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly,
                            ),
                        )
                    }) { Text(if (avatar == null) "Dodaj zdjęcie" else "Zmień zdjęcie", color = c.zielenTekst) }
                    if (avatar != null) TextButton(onClick = viewModel::removeAvatar) { Text("Usuń", color = c.koralTekst) }
                }
                Text("Zdjęcie zostaje tylko na tym telefonie.", color = c.pom, style = MaterialTheme.typography.labelMedium)
            }

            ProfileFields(
                state = state.form,
                mode = mode,
                initialProfile = state.initialProfile,
                onFirstNameChange = viewModel::onFirstNameChange,
                onLastNameChange = viewModel::onLastNameChange,
                onGenderChange = viewModel::onGenderChange,
                onBirthDateChange = viewModel::onBirthDateChange,
                enabled = !state.saving,
            )

            GradientButton(
                text = stringResource(R.string.profile_action_save),
                loading = state.saving,
                enabled = !state.saving,
                onClick = {
                    focusManager.clearFocus()
                    viewModel.save()
                },
            )

            if (mode == ProfileMode.COMPLETE) {
                TextButton(
                    onClick = { viewModel.logout { onLogout?.invoke() } },
                    enabled = !state.saving,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.profile_action_logout), color = c.pom)
                }
            }
        }
    }
}
