package pl.kaucjuz.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.kaucjuz.app.ui.theme.KaucShapes
import pl.kaucjuz.app.ui.theme.KaucTheme
import pl.kaucjuz.app.ui.theme.Lato
import pl.kaucjuz.app.ui.theme.kaucShadow

/**
 * Pole formularza jak .d-pole: cała karta jako BasicTextField z etykietą, wartością,
 * opcjonalnym trailing i błędem rysowanymi w decorationBox.
 * [warning] = wariant „uwaga” (żółty), [error] = komunikat błędu pod wartością.
 */
@Composable
fun KaucTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    warning: Boolean = false,
    error: String? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
    placeholder: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = KaucTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = KaucShapes.Field

    val bg = if (warning) c.sloncTlo else c.pow
    val labelColor = when {
        error != null -> c.koralTekst
        warning -> c.sloncTekst
        else -> c.pom
    }

    var cardModifier = modifier.fillMaxWidth()
    if (!warning) cardModifier = cardModifier.kaucShadow(shape)
    cardModifier = cardModifier.clip(shape).background(bg)
    if (focused) cardModifier = cardModifier.border(3.dp, c.zielen, shape)
    if (error != null) {
        cardModifier = cardModifier.border(2.dp, c.koral, shape)
        cardModifier = cardModifier.semantics { error(error) }
    }

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = cardModifier,
        enabled = enabled,
        readOnly = readOnly,
        singleLine = singleLine,
        textStyle = valueStyle(c.tusz),
        cursorBrush = SolidColor(c.zielen),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        interactionSource = interaction,
        decorationBox = { innerTextField ->
            Column(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp)
            ) {
                Text(label, color = labelColor, style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f).padding(vertical = 2.dp)) {
                        if (value.isEmpty() && placeholder != null) {
                            Text(
                                placeholder,
                                color = c.pom.copy(alpha = 0.6f),
                                style = valueStyle(c.pom),
                            )
                        }
                        innerTextField()
                    }
                    trailing?.invoke()
                }
                if (error != null) {
                    Text(
                        error,
                        color = c.koralTekst,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    )
}

private fun valueStyle(color: androidx.compose.ui.graphics.Color) = TextStyle(
    fontFamily = Lato,
    fontWeight = FontWeight.Bold,
    fontSize = 20.sp,
    color = color,
)
