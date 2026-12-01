package pl.kaucjuz.app.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pl.kaucjuz.app.R
import pl.kaucjuz.app.ui.theme.KaucGradient
import pl.kaucjuz.app.ui.theme.KaucShapes
import pl.kaucjuz.app.ui.theme.KaucTheme

/** Pozycje dolnego paska (bez skanera, który jest wypukłym FAB-em). Kolejność = kierunek animacji ekranów. */
enum class BottomTab(
    @StringRes val label: Int,
    val icon: ImageVector,
    val iconSelected: ImageVector,
) {
    WALLET(R.string.nav_vouchers, Icons.Outlined.ConfirmationNumber, Icons.Filled.ConfirmationNumber),
    STATS(R.string.nav_stats, Icons.Outlined.BarChart, Icons.Filled.BarChart),
    SHARED(R.string.nav_shared, Icons.Outlined.Groups, Icons.Filled.Groups),
    SETTINGS(R.string.nav_settings, Icons.Outlined.Settings, Icons.Filled.Settings),
}

private val FabSize = 56.dp
private val FabLift = 14.dp
private val BarHeight = 64.dp

/** Wysokość paska z wystającym FAB-em i paskiem nawigacji systemu - dolny margines treści ekranów. */
@Composable
fun bottomBarContentPadding(): Dp =
    BarHeight + FabLift + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

/**
 * Dolny pasek jak .d-nav: zaokrąglony u góry, 4 pozycje i wypukły gradientowy FAB skanera
 * pośrodku z 5 dp obwódką w kolorze tła. Cień w górę przez delikatny gradient (drawBehind).
 * Zakładki z selectableGroup i równymi wagami.
 */
@Composable
fun KaucBottomBar(
    selected: BottomTab,
    onTabSelected: (BottomTab) -> Unit,
    onScan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = KaucTheme.colors
    // 0..1: jak blisko środka paska (przycisku skanowania) jest teraz przesuwająca się pigułka
    var fabBoost by remember { mutableFloatStateOf(0f) }
    // Zewnętrzny kontener obejmuje też wystającą część FAB-a, żeby cała była klikalna.
    Box(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(top = FabLift)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        val shadowPx = 12.dp.toPx()
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.Transparent, c.tusz.copy(alpha = 0.06f)),
                                startY = -shadowPx,
                                endY = 0f,
                            ),
                            topLeft = Offset(0f, -shadowPx),
                            size = Size(size.width, shadowPx),
                        )
                    }
                    .clip(KaucShapes.BottomBar)
                    .background(c.pow),
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(BarHeight)
                        .padding(horizontal = 6.dp),
                ) {
                    val fabSpacerWidth = FabSize + 4.dp
                    val itemWidth = (maxWidth - fabSpacerWidth) / 4

                    val targetPillX = when (selected) {
                        BottomTab.WALLET -> itemWidth * 0.5f - 28.dp
                        BottomTab.STATS -> itemWidth * 1.5f - 28.dp
                        BottomTab.SHARED -> itemWidth * 2.5f + fabSpacerWidth - 28.dp
                        BottomTab.SETTINGS -> itemWidth * 3.5f + fabSpacerWidth - 28.dp
                    }

                    val animatedPillX by animateDpAsState(
                        targetValue = targetPillX,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                        label = "bottomBarPillX",
                    )

                    SideEffect {
                        val pillCenter = animatedPillX + 28.dp
                        val dist = kotlin.math.abs((pillCenter - maxWidth / 2).value)
                        fabBoost = (1f - dist / (itemWidth.value * 1.3f)).coerceIn(0f, 1f)
                    }

                    // Jedna pigułka rysowana pod rzędem ikon, płynnie przesuwająca się ze spring
                    Box(
                        modifier = Modifier
                            .offset(x = animatedPillX, y = 8.dp)
                            .size(width = 56.dp, height = 30.dp)
                            .clip(CircleShape)
                            .background(c.mieta),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .selectableGroup(),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NavItem(BottomTab.WALLET, selected, onTabSelected)
                        NavItem(BottomTab.STATS, selected, onTabSelected)
                        Spacer(Modifier.size(width = fabSpacerWidth, height = 1.dp))
                        NavItem(BottomTab.SHARED, selected, onTabSelected)
                        NavItem(BottomTab.SETTINGS, selected, onTabSelected)
                    }
                }
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
        }
        val scanLabel = stringResource(R.string.nav_scan)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(FabSize)
                // delikatne „podskoczenie” z powiększeniem, gdy pigułka przejeżdża pod przyciskiem
                .graphicsLayer {
                    val k = fabBoost
                    scaleX = 1f + 0.14f * k
                    scaleY = 1f + 0.14f * k
                    translationY = -5.dp.toPx() * k
                }
                .shadow(
                    elevation = 10.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = c.turkus,
                    spotColor = c.turkus,
                )
                .border(5.dp, c.tlo, CircleShape)
                .clip(CircleShape)
                .background(KaucGradient)
                .clickable(role = Role.Button, onClick = onScan),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.QrCodeScanner,
                contentDescription = scanLabel,
                tint = c.ink,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun RowScope.NavItem(
    tab: BottomTab,
    selected: BottomTab,
    onTabSelected: (BottomTab) -> Unit,
) {
    val c = KaucTheme.colors
    val on = tab == selected
    val color by animateColorAsState(if (on) c.zielenTekst else c.pom, tween(200), label = "navColor")
    Column(
        modifier = Modifier
            .weight(1f)
            .height(BarHeight)
            .selectable(
                selected = on,
                role = Role.Tab,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onTabSelected(tab) },
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Box(
            modifier = Modifier.size(width = 56.dp, height = 30.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (on) tab.iconSelected else tab.icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(24.dp),
            )
        }
        Text(
            text = stringResource(tab.label),
            color = color,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
