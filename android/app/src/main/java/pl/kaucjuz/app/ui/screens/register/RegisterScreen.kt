package pl.kaucjuz.app.ui.screens.register

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.kaucjuz.app.R
import pl.kaucjuz.app.ui.components.GradientButton
import pl.kaucjuz.app.ui.components.KaucTextField
import pl.kaucjuz.app.ui.components.KaucTopBar
import pl.kaucjuz.app.ui.rememberAppHaptics
import pl.kaucjuz.app.ui.screens.auth.AuthEvent
import pl.kaucjuz.app.ui.screens.auth.AuthViewModel
import pl.kaucjuz.app.ui.screens.profile.ProfileFields
import pl.kaucjuz.app.ui.theme.KaucGradient
import pl.kaucjuz.app.ui.theme.KaucShapes
import pl.kaucjuz.app.ui.theme.KaucTheme

/**
 * Ekran rejestracji konta w stylu motywu „obieg”.
 */
@Composable
fun RegisterScreen(
    onBack: () -> Unit,
    onRegistered: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = KaucTheme.colors
    val focusManager = LocalFocusManager.current
    val haptics = rememberAppHaptics()

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is AuthEvent.Success -> {
                    haptics.confirm()
                    onRegistered()
                }
                is AuthEvent.Error -> {
                    haptics.reject()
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
                title = stringResource(R.string.screen_register),
                onBack = onBack,
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Logo KaucJuż
                Image(
                    painter = painterResource(R.drawable.logo_kaucjuz),
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier
                        .padding(top = 4.dp, bottom = 4.dp)
                        .size(width = 150.dp, height = 50.dp),
                )

                // Karta hero w stylu .d-hero
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(KaucGradient)
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_petla),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(c.ink),
                        modifier = Modifier
                            .size(130.dp)
                            .align(Alignment.TopEnd)
                            .offset(x = 24.dp, y = (-20).dp)
                            .alpha(0.13f),
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.auth_hero_title),
                            color = c.ink,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = stringResource(R.string.auth_hero_subtitle),
                            color = c.ink.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                // Pole e-mail
                KaucTextField(
                    label = stringResource(R.string.field_email),
                    value = state.email,
                    onValueChange = viewModel::onEmailChange,
                    placeholder = "jan.kowalski@poczta.pl",
                    error = state.emailError,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                    ),
                )

                // Pole hasło
                KaucTextField(
                    label = stringResource(R.string.field_password),
                    value = state.haslo,
                    onValueChange = viewModel::onHasloChange,
                    placeholder = "••••••••",
                    error = state.hasloError,
                    visualTransformation = if (state.pokazHaslo) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Next,
                    ),
                    trailing = {
                        IconButton(onClick = viewModel::togglePokazHaslo) {
                            Icon(
                                imageVector = if (state.pokazHaslo) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = stringResource(
                                    if (state.pokazHaslo) R.string.action_hide_password else R.string.action_show_password
                                ),
                                tint = c.pom,
                            )
                        }
                    },
                )

                // Pole powtórz hasło
                KaucTextField(
                    label = stringResource(R.string.field_password_confirm),
                    value = state.haslo2,
                    onValueChange = viewModel::onHaslo2Change,
                    placeholder = "••••••••",
                    error = state.haslo2Error,
                    visualTransformation = if (state.pokazHaslo) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Next,
                    ),
                    trailing = {
                        IconButton(onClick = viewModel::togglePokazHaslo) {
                            Icon(
                                imageVector = if (state.pokazHaslo) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = stringResource(
                                    if (state.pokazHaslo) R.string.action_hide_password else R.string.action_show_password
                                ),
                                tint = c.pom,
                            )
                        }
                    },
                )

                // Dane profilu: imię, nazwisko, płeć, data urodzenia
                ProfileFields(
                    state = state.profile,
                    onFirstNameChange = viewModel::onFirstNameChange,
                    onLastNameChange = viewModel::onLastNameChange,
                    onGenderChange = viewModel::onGenderChange,
                    onBirthDateChange = viewModel::onBirthDateChange,
                    enabled = !state.ladowanie,
                )

                // Ogólny błąd
                if (state.bladOgolny != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(KaucShapes.Button)
                            .background(c.koralTlo)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = state.bladOgolny!!,
                            color = c.koralTekst,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                // Przycisk "Załóż konto"
                GradientButton(
                    text = stringResource(R.string.action_register),
                    loading = state.ladowanie,
                    enabled = !state.ladowanie,
                    onClick = {
                        focusManager.clearFocus()
                        viewModel.register()
                    },
                )

                // Link powrotu do logowania
                Row(
                    modifier = Modifier
                        .clickable(role = Role.Button, onClick = onBack)
                        .padding(vertical = 8.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.auth_has_account_prefix),
                        color = c.pom,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = stringResource(R.string.auth_login_link),
                        color = c.zielenTekst,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }

                // Krótka nota bezpieczeństwa
                Text(
                    text = stringResource(R.string.auth_security_note),
                    color = c.pom,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
        }
    }
}
