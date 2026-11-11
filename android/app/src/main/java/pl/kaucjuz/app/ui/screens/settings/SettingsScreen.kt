package pl.kaucjuz.app.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.kaucjuz.app.BuildConfig
import pl.kaucjuz.app.R
import pl.kaucjuz.app.ui.components.bottomBarContentPadding
import pl.kaucjuz.app.ui.components.KaucTextField
import pl.kaucjuz.app.ui.components.KaucTopBar
import pl.kaucjuz.app.ui.theme.KaucShapes
import pl.kaucjuz.app.ui.theme.KaucTheme
import pl.kaucjuz.app.ui.theme.kaucShadow

private const val PRIVACY_POLICY_URL = "https://kaucjuz.pl/prywatnosc.html"

/**
 * Ekran ustawień aplikacji z kartą konta, wierszami akcji i sekcją „O aplikacji”.
 */
@Composable
fun SettingsScreen(
    onLoggedOut: () -> Unit,
    onEditProfile: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val userEmail by viewModel.userEmail.collectAsStateWithLifecycle()
    val userName by viewModel.userName.collectAsStateWithLifecycle()
    val c = KaucTheme.colors
    val uriHandler = LocalUriHandler.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = c.tlo,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            KaucTopBar(title = stringResource(R.string.screen_settings))
        },
        bottomBar = { Spacer(Modifier.height(bottomBarContentPadding())) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Karta konta z awatarem i adresem e-mail
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .kaucShadow(KaucShapes.Card)
                    .clip(KaucShapes.Card)
                    .background(c.pow)
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(c.mieta),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = c.zielenTekst,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_profile_section),
                            color = c.pom,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Text(
                            text = userName.ifEmpty { userEmail.ifEmpty { "—" } },
                            color = c.tusz,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (userName.isNotEmpty()) {
                            Text(
                                text = userEmail,
                                color = c.pom,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Karta akcji konta (Wyloguj się / Usuń konto)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .kaucShadow(KaucShapes.Card)
                    .clip(KaucShapes.Card)
                    .background(c.pow),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsRow(
                        title = stringResource(R.string.settings_edit_profile),
                        icon = Icons.Rounded.Person,
                        onClick = onEditProfile,
                    )
                    HorizontalDivider(color = c.linia, thickness = 1.dp)
                    SettingsRow(
                        title = stringResource(R.string.settings_logout),
                        icon = Icons.AutoMirrored.Rounded.Logout,
                        onClick = viewModel::openLogoutDialog,
                    )
                    HorizontalDivider(color = c.linia, thickness = 1.dp)
                    SettingsRow(
                        title = stringResource(R.string.settings_delete_account),
                        icon = Icons.Rounded.DeleteForever,
                        tint = c.koralTekst,
                        onClick = viewModel::openDeleteDialog,
                    )
                }
            }

            // Sekcja „O aplikacji”
            Text(
                text = stringResource(R.string.settings_about_section),
                color = c.pom,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp),
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .kaucShadow(KaucShapes.Card)
                    .clip(KaucShapes.Card)
                    .background(c.pow),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Wersja aplikacji
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = c.pom,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                            color = c.tusz,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    HorizontalDivider(color = c.linia, thickness = 1.dp)
                    // Polityka prywatności
                    SettingsRow(
                        title = stringResource(R.string.settings_privacy_policy),
                        icon = Icons.Rounded.PrivacyTip,
                        trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                        onClick = { uriHandler.openUri(PRIVACY_POLICY_URL) },
                    )
                }
            }

            // Odstęp dolny nad paskiem
            Spacer(Modifier.height(16.dp))
        }
    }

    // Dialog potwierdzenia wylogowania
    if (state.showLogoutDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissLogoutDialog,
            shape = KaucShapes.Card,
            containerColor = c.pow,
            title = {
                Text(
                    text = stringResource(R.string.settings_logout_title),
                    color = c.tusz,
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.settings_logout_message),
                    color = c.pom,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.confirmLogout(onLoggedOut) },
                    enabled = !state.isLoggingOut,
                ) {
                    if (state.isLoggingOut) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Text(
                            text = stringResource(R.string.settings_logout_confirm),
                            color = c.koralTekst,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissLogoutDialog,
                    enabled = !state.isLoggingOut,
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = c.pom,
                    )
                }
            },
        )
    }

    // Dialog usunięcia konta
    if (state.showDeleteDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissDeleteDialog,
            shape = KaucShapes.Card,
            containerColor = c.pow,
            title = {
                Text(
                    text = stringResource(R.string.settings_delete_title),
                    color = c.koralTekst,
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.settings_delete_message),
                        color = c.pom,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    KaucTextField(
                        label = stringResource(R.string.field_password),
                        value = state.deletePassword,
                        onValueChange = viewModel::onDeletePasswordChange,
                        placeholder = "••••••••",
                        error = state.deleteError,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.confirmDeleteAccount(onLoggedOut) },
                    enabled = !state.isDeleting,
                ) {
                    if (state.isDeleting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Text(
                            text = stringResource(R.string.settings_delete_confirm),
                            color = c.koralTekst,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissDeleteDialog,
                    enabled = !state.isDeleting,
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = c.pom,
                    )
                }
            },
        )
    }
}

@Composable
private fun SettingsRow(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: androidx.compose.ui.graphics.Color? = null,
    trailingIcon: ImageVector? = null,
) {
    val c = KaucTheme.colors
    val contentColor = tint ?: c.tusz
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = title,
            color = contentColor,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.weight(1f),
        )
        if (trailingIcon != null) {
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = c.pom,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
