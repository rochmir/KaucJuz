package pl.kaucjuz.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import pl.kaucjuz.app.ui.theme.KaucGradient
import pl.kaucjuz.app.ui.theme.KaucShapes
import pl.kaucjuz.app.ui.theme.KaucTheme
import pl.kaucjuz.app.ui.theme.kaucShadow

/** Wariant przycisku: główny (gradient), miękki (niebieski), duch (biała karta). */
enum class ButtonVariant { Primary, Soft, Ghost }

/** Przycisk jak .d-btn z demo: gradient 135° zielen -> turkus, tekst w kolorze tuszu. */
@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val c = KaucTheme.colors
    val shape = KaucShapes.Button
    val active = enabled || loading

    val contentColor: Color = when {
        !active -> c.pom
        variant == ButtonVariant.Primary -> c.ink
        variant == ButtonVariant.Soft -> c.blekitTekst
        else -> c.tusz
    }

    var base = modifier.fillMaxWidth()
    base = when {
        !active -> base.clip(shape).background(c.linia)
        variant == ButtonVariant.Primary -> base
            .shadow(
                elevation = 8.dp,
                shape = shape,
                clip = false,
                ambientColor = c.turkus,
                spotColor = c.turkus,
            )
            .clip(shape)
            .background(KaucGradient)
        variant == ButtonVariant.Soft -> base.clip(shape).background(c.blekitTlo)
        else -> base.kaucShadow(shape).clip(shape).background(c.pow)
    }

    Row(
        modifier = base
            .clickable(enabled = enabled && !loading, role = Role.Button, onClick = onClick)
            .sizeIn(minHeight = 52.dp)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = contentColor,
                strokeWidth = 2.5.dp,
            )
        } else if (icon != null) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
        }
        Text(text = text, color = contentColor, style = MaterialTheme.typography.labelLarge)
    }
}
