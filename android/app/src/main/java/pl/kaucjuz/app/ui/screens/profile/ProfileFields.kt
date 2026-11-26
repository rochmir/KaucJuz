package pl.kaucjuz.app.ui.screens.profile

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.kaucjuz.app.R
import pl.kaucjuz.app.domain.model.Gender
import pl.kaucjuz.app.domain.model.UserProfile
import pl.kaucjuz.app.ui.components.KaucTextField
import pl.kaucjuz.app.ui.theme.KaucShapes
import pl.kaucjuz.app.ui.theme.KaucTheme
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Stan pól profilu (Imię, Nazwisko, Płeć, Data urodzenia) razem z błędami jako identyfikatory stringów. */
data class ProfileFormState(
    val firstName: String = "",
    val lastName: String = "",
    val gender: Gender? = null,
    val birthDate: LocalDate? = null,
    @StringRes val firstNameError: Int? = null,
    @StringRes val lastNameError: Int? = null,
    @StringRes val genderError: Int? = null,
    @StringRes val birthDateError: Int? = null,
) {
    val hasErrors: Boolean
        get() = firstNameError != null || lastNameError != null || genderError != null || birthDateError != null

    /** Zwraca profil, jeśli wszystkie pola są wypełnione (bez sprawdzania reguł). */
    fun toProfileOrNull(): UserProfile? {
        val g = gender ?: return null
        val b = birthDate ?: return null
        return UserProfile(
            firstName = firstName.trim(),
            lastName = lastName.trim(),
            gender = g,
            birthDate = b.toString(),
        )
    }

    /** Waliduje wszystkie pola i zwraca stan z ustawionymi błędami. */
    fun validated(today: LocalDate = LocalDate.now()): ProfileFormState {
        val birth = birthDate
        val birthError = when {
            birth == null -> R.string.profile_error_birth_required
            birth.isAfter(today) -> R.string.profile_error_birth_future
            Period.between(birth, today).years > 120 -> R.string.profile_error_birth_too_old
            Period.between(birth, today).years < 13 -> R.string.profile_error_too_young
            else -> null
        }
        return copy(
            firstNameError = if (firstName.trim().length in 1..50) null else R.string.profile_error_first_name,
            lastNameError = if (lastName.trim().length in 1..50) null else R.string.profile_error_last_name,
            genderError = if (gender == null) R.string.profile_error_gender else null,
            birthDateError = birthError,
        )
    }

    companion object {
        fun fromProfile(profile: UserProfile?): ProfileFormState {
            if (profile == null) return ProfileFormState()
            return ProfileFormState(
                firstName = profile.firstName,
                lastName = profile.lastName,
                gender = profile.gender,
                birthDate = runCatching { LocalDate.parse(profile.birthDate) }.getOrNull(),
            )
        }
    }
}

private val DisplayDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

@StringRes
private fun Gender.labelRes(): Int = when (this) {
    Gender.FEMALE -> R.string.profile_gender_female
    Gender.MALE -> R.string.profile_gender_male
    Gender.OTHER -> R.string.profile_gender_other
    Gender.UNDISCLOSED -> R.string.profile_gender_undisclosed
}

/**
 * Wspólny zestaw pól profilu: Imię, Nazwisko, Płeć (wybór kafelkowy) i Data urodzenia (DatePickerDialog).
 * Nie zawiera przycisku zapisu; układa pola w kolumnie z odstępami 16 dp.
 */
@Composable
fun ProfileFields(
    state: ProfileFormState,
    onFirstNameChange: (String) -> Unit,
    onLastNameChange: (String) -> Unit,
    onGenderChange: (Gender) -> Unit,
    onBirthDateChange: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    mode: ProfileMode = ProfileMode.EDIT,
    initialProfile: UserProfile? = null,
) {
    val c = KaucTheme.colors
    val isEdit = mode == ProfileMode.EDIT
    val firstNameLocked = isEdit && !initialProfile?.firstName.isNullOrBlank()
    val genderLocked = isEdit && initialProfile?.gender != null
    val birthDateLocked = isEdit && !initialProfile?.birthDate.isNullOrBlank()
    val anyLocked = firstNameLocked || genderLocked || birthDateLocked

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (isEdit && anyLocked) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = c.pom,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Imienia, daty urodzenia i płci nie można zmienić",
                    color = c.pom,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                )
            }
        }

        KaucTextField(
            label = stringResource(R.string.profile_field_first_name),
            value = state.firstName,
            onValueChange = onFirstNameChange,
            error = state.firstNameError?.let { stringResource(it) },
            enabled = enabled && !firstNameLocked,
            trailing = if (firstNameLocked) {
                {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = c.pom,
                        modifier = Modifier.size(18.dp),
                    )
                }
            } else null,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next,
            ),
        )
        KaucTextField(
            label = stringResource(R.string.profile_field_last_name),
            value = state.lastName,
            onValueChange = onLastNameChange,
            error = state.lastNameError?.let { stringResource(it) },
            enabled = enabled,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next,
            ),
        )
        GenderChoice(
            selected = state.gender,
            error = state.genderError?.let { stringResource(it) },
            enabled = enabled && !genderLocked,
            locked = genderLocked,
            onSelect = onGenderChange,
        )
        BirthDateField(
            value = state.birthDate,
            error = state.birthDateError?.let { stringResource(it) },
            enabled = enabled && !birthDateLocked,
            locked = birthDateLocked,
            onPick = onBirthDateChange,
        )
    }
}

@Composable
private fun GenderChoice(
    selected: Gender?,
    error: String?,
    enabled: Boolean,
    locked: Boolean = false,
    onSelect: (Gender) -> Unit,
) {
    val c = KaucTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(start = 4.dp),
        ) {
            Text(
                text = stringResource(R.string.profile_field_gender),
                color = if (error != null) c.koralTekst else c.pom,
                style = MaterialTheme.typography.labelMedium,
            )
            if (locked) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = c.pom,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Gender.entries.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowItems.forEach { gender ->
                    val isSelected = gender == selected
                    val shape = KaucShapes.Button
                    val itemBg = if (isSelected) c.mieta else c.pow
                    val itemBorder = if (isSelected) c.zielen else c.linia
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(shape)
                            .background(itemBg)
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = itemBorder,
                                shape = shape,
                            )
                            .then(if (locked) Modifier.alpha(0.6f) else Modifier)
                            .clickable(enabled = enabled && !locked, role = Role.RadioButton) { onSelect(gender) }
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(gender.labelRes()),
                            color = if (isSelected) c.zielenTekst else c.tusz,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            ),
                        )
                    }
                }
            }
        }
        if (error != null) {
            Text(
                text = error,
                color = c.koralTekst,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BirthDateField(
    value: LocalDate?,
    error: String?,
    enabled: Boolean,
    locked: Boolean = false,
    onPick: (LocalDate) -> Unit,
) {
    val c = KaucTheme.colors
    var showPicker by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxWidth()) {
        KaucTextField(
            label = stringResource(R.string.profile_field_birth_date),
            value = value?.format(DisplayDateFormatter).orEmpty(),
            onValueChange = {},
            readOnly = true,
            enabled = enabled && !locked,
            error = error,
            placeholder = stringResource(R.string.profile_birth_date_placeholder),
            trailing = {
                Icon(
                    imageVector = if (locked) Icons.Default.Lock else Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = c.pom,
                    modifier = if (locked) Modifier.size(18.dp) else Modifier.size(24.dp),
                )
            },
        )
        // Przezroczysta warstwa przechwytująca kliknięcia (pole tylko do odczytu).
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable(
                    enabled = enabled && !locked,
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.profile_pick_date),
                ) { showPicker = true },
        )
    }

    if (showPicker) {
        val todayUtcMillis = remember {
            LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = value?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
            // bez wybranej daty kalendarz startuje 25 lat wstecz zamiast na dzisiejszym miesiącu
            initialDisplayedMonthMillis = (value ?: LocalDate.now().minusYears(25).withDayOfMonth(1))
                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            yearRange = 1900..LocalDate.now().year,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= todayUtcMillis
            },
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            onPick(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                        }
                        showPicker = false
                    },
                    enabled = pickerState.selectedDateMillis != null,
                ) { Text(stringResource(R.string.profile_date_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text(stringResource(R.string.profile_date_cancel)) }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}
