package pl.kaucjuz.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val LocalKaucColors = staticCompositionLocalOf { LightKaucColors }

/** Dostęp do własnych tokenów: `KaucTheme.colors.zielen`. */
object KaucTheme {
    val colors: KaucColors
        @Composable
        @ReadOnlyComposable
        get() = LocalKaucColors.current
}

/** Gradient 135° zielen -> turkus (--grad). */
val KaucGradient: Brush
    get() = Brush.linearGradient(listOf(Color(0xFF16D67A), Color(0xFF0FC7A0)))

/** Miękki cień kart (--cien). */
@Composable
fun Modifier.kaucShadow(shape: Shape = RoundedCornerShape(20.dp), elevation: Dp = 6.dp): Modifier {
    val c = KaucTheme.colors
    return shadow(
        elevation = elevation,
        shape = shape,
        clip = false,
        ambientColor = c.cien,
        spotColor = c.cien,
    )
}

private fun KaucColors.toScheme(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = zielen,
        onPrimary = ink,
        primaryContainer = mieta,
        onPrimaryContainer = zielenTekst,
        inversePrimary = zielen,
        secondary = turkus,
        onSecondary = ink,
        secondaryContainer = mieta,
        onSecondaryContainer = zielenTekst,
        tertiary = slonce,
        onTertiary = ink,
        tertiaryContainer = sloncTlo,
        onTertiaryContainer = sloncTekst,
        background = tlo,
        onBackground = tusz,
        surface = pow,
        onSurface = tusz,
        surfaceVariant = linia,
        onSurfaceVariant = pom,
        surfaceTint = zielen,
        inverseSurface = tusz,
        inverseOnSurface = pow,
        error = koral,
        onError = Color.White,
        errorContainer = koralTlo,
        onErrorContainer = koralTekst,
        outline = pom,
        outlineVariant = linia,
        scrim = Color.Black,
        surfaceBright = pow,
        surfaceDim = tlo,
        surfaceContainerLowest = pow,
        surfaceContainerLow = pow,
        surfaceContainer = pow,
        surfaceContainerHigh = pow,
        surfaceContainerHighest = linia,
    )
}

@Composable
fun KaucJuzTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkKaucColors else LightKaucColors
    CompositionLocalProvider(LocalKaucColors provides colors) {
        MaterialTheme(
            colorScheme = colors.toScheme(),
            typography = KaucTypography,
            shapes = KaucMaterialShapes,
            content = content,
        )
    }
}
