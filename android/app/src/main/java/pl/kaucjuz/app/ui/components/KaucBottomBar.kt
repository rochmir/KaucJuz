package pl.kaucjuz.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.lerp
import kotlin.math.roundToInt
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.updateTransition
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

/** Rozmiar przycisku skanera po zamianie w migawkę. */
val ScanShutterSize = 72.dp

/** Łącznik skaner - dolny pasek: gdzie ma wjechać przycisk i co robi jako migawka. */
class ScanShutter {
    /** Środek miejsca migawki liczony od dołu ekranu w px; 0 = jeszcze nieznany. */
    var centerAboveBottom by mutableFloatStateOf(0f)
    var enabled by mutableStateOf(true)
    var onClick: () -> Unit = {}
}

/**
 * Dolny pasek jak .d-nav: zaokrąglony u góry, 4 pozycje i wypukły gradientowy FAB skanera
 * pośrodku z 5 dp obwódką w kolorze tła. Cień w górę przez delikatny gradient (drawBehind).
 * Zakładki z selectableGroup i równymi wagami.
 */
@Composable
fun KaucBottomBar(
    selected: BottomTab?, // null = otwarty skaner: pigułka siedzi pod przyciskiem skanowania
    onTabSelected: (BottomTab) -> Unit,
    onScan: () -> Unit,
    shutter: ScanShutter,
    modifier: Modifier = Modifier,
) {
    val c = KaucTheme.colors
    val scanning = selected == null
    // migawką jest tylko wtedy, gdy skaner zmierzył dla niej miejsce
    val isShutter = scanning && shutter.centerAboveBottom > 0f
    // ostatnie znane miejsce - droga powrotna potrzebuje go także po zniknięciu skanera
    var shutterCenter by remember { mutableFloatStateOf(0f) }
    SideEffect { if (shutter.centerAboveBottom > 0f) shutterCenter = shutter.centerAboveBottom }
    // 0 = przycisk skanera w pasku, 1 = migawka na ekranie skanera (ta sama droga w obie strony)
    val morph by animateFloatAsState(
        targetValue = if (isShutter) 1f else 0f,
        animationSpec = tween(300, easing = FastOutSlowInEasing),
        label = "scanMorph",
    )
    val pill = updateTransition(selected, label = "pill")
    // 0 = pigułka na pasku, 1 = wsiąknięta w przycisk skanera
    val sink by pill.animateFloat(
        transitionSpec = {
            if (targetState == null) tween(180, delayMillis = 180) else tween(220, delayMillis = 150)
        },
        label = "pillSink",
    ) { if (it == null) 1f else 0f }
    var barHeightPx by remember { mutableIntStateOf(0) }
    // 0..1: jak blisko środka paska (przycisku skanowania) jest teraz przesuwająca się pigułka
    var fabBoost by remember { mutableFloatStateOf(0f) }
    // Zewnętrzny kontener obejmuje też wystającą część FAB-a, żeby cała była klikalna.
    Box(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(top = FabLift).onSizeChanged { barHeightPx = it.height }) {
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

                    fun pillX(tab: BottomTab?) = when (tab) {
                        null -> maxWidth / 2 - 28.dp
                        BottomTab.WALLET -> itemWidth * 0.5f - 28.dp
                        BottomTab.STATS -> itemWidth * 1.5f - 28.dp
                        BottomTab.SHARED -> itemWidth * 2.5f + fabSpacerWidth - 28.dp
                        BottomTab.SETTINGS -> itemWidth * 3.5f + fabSpacerWidth - 28.dp
                    }

                    val animatedPillX by pill.animateDp(
                        transitionSpec = {
                            when {
                                targetState == null -> tween(300, easing = FastOutSlowInEasing)
                                // najpierw wyłania się z przycisku, potem jedzie przez zakładki do celu
                                initialState == null -> tween(400, delayMillis = 300, easing = FastOutSlowInEasing)
                                else -> spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                )
                            }
                        },
                        label = "bottomBarPillX",
                    ) { pillX(it) }

                    SideEffect {
                        val pillCenter = animatedPillX + 28.dp
                        val dist = kotlin.math.abs((pillCenter - maxWidth / 2).value)
                        fabBoost = (1f - dist / (itemWidth.value * 1.3f)).coerceIn(0f, 1f) * (1f - sink)
                    }

                    // Jedna pigułka rysowana pod rzędem ikon, płynnie przesuwająca się ze spring
                    Box(
                        modifier = Modifier
                            .offset(x = animatedPillX, y = 8.dp)
                            .size(width = 56.dp, height = 30.dp)
                            .graphicsLayer {
                                alpha = 1f - sink
                                scaleX = 1f - 0.7f * sink
                                scaleY = scaleX
                                translationY = -20.dp.toPx() * sink
                            }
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
        val scanLabel = stringResource(if (isShutter) R.string.scan_shutter_label else R.string.nav_scan)
        val fabSize = lerp(FabSize, ScanShutterSize, morph)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset {
                    // droga od środka FAB-a w pasku do środka miejsca migawki
                    val fabCenter = barHeightPx + FabLift.toPx() - FabSize.toPx() / 2
                    val travel = (shutterCenter - fabCenter).coerceAtLeast(0f)
                    val grow = (fabSize - FabSize).toPx() / 2
                    IntOffset(0, -(travel * morph + grow).roundToInt())
                }
                .size(fabSize)
                // delikatne „podskoczenie” z powiększeniem, gdy pigułka przejeżdża pod przyciskiem
                .graphicsLayer {
                    val k = fabBoost * (1f - morph)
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
                .border(5.dp * (1f - morph), if (morph < 1f) c.tlo else Color.Transparent, CircleShape)
                .clip(CircleShape)
                .background(KaucGradient)
                .clickable(
                    role = Role.Button,
                    enabled = !isShutter || shutter.enabled,
                    onClick = { if (isShutter) shutter.onClick() else if (!scanning) onScan() },
                ),
            contentAlignment = Alignment.Center,
        ) {
            // ikona skanera obraca się i zanika, w jej miejsce wchodzi aparat
            Icon(
                imageVector = Icons.Rounded.QrCodeScanner,
                contentDescription = null,
                tint = c.ink,
                modifier = Modifier.size(24.dp).graphicsLayer {
                    alpha = 1f - morph
                    rotationZ = 90f * morph
                    scaleX = 1f - 0.4f * morph
                    scaleY = scaleX
                },
            )
            Icon(
                imageVector = Icons.Rounded.PhotoCamera,
                contentDescription = scanLabel,
                tint = c.ink,
                modifier = Modifier.size(34.dp).graphicsLayer {
                    alpha = morph
                    rotationZ = -90f * (1f - morph)
                    scaleX = 0.6f + 0.4f * morph
                    scaleY = scaleX
                },
            )
        }
    }
}

@Composable
private fun RowScope.NavItem(
    tab: BottomTab,
    selected: BottomTab?,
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
