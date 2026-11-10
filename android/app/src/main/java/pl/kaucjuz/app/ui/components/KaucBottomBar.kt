package pl.kaucjuz.app.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pl.kaucjuz.app.R
import pl.kaucjuz.app.ui.theme.KaucGradient
import pl.kaucjuz.app.ui.theme.KaucShapes
import pl.kaucjuz.app.ui.theme.KaucTheme

/** Pozycje dolnego paska (bez skanera, który jest wypukłym FAB-em). */
enum class BottomTab(@StringRes val label: Int, val icon: ImageVector) {
    WALLET(R.string.nav_vouchers, Icons.Rounded.ConfirmationNumber),
    STATS(R.string.nav_stats, Icons.Rounded.BarChart),
    SHARED(R.string.nav_shared, Icons.Rounded.Group),
    SETTINGS(R.string.nav_settings, Icons.Rounded.Settings),
}

private val FabSize = 60.dp
private val FabLift = 18.dp
private val BarHeight = 76.dp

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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(BarHeight)
                        .selectableGroup()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.Top,
                ) {
                    NavItem(BottomTab.WALLET, selected, onTabSelected)
                    NavItem(BottomTab.STATS, selected, onTabSelected)
                    Spacer(Modifier.size(width = FabSize + 4.dp, height = 1.dp))
                    NavItem(BottomTab.SHARED, selected, onTabSelected)
                    NavItem(BottomTab.SETTINGS, selected, onTabSelected)
                }
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
        }
        val scanLabel = stringResource(R.string.nav_scan)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(FabSize)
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
                modifier = Modifier.size(26.dp),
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
    val color: Color = if (on) c.zielenTekst else c.pom
    Column(
        modifier = Modifier
            .weight(1f)
            .height(56.dp)
            .clip(KaucShapes.Button)
            .selectable(
                selected = on,
                role = Role.Tab,
                onClick = { onTabSelected(tab) },
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.Top),
    ) {
        Icon(tab.icon, contentDescription = null, tint = color, modifier = Modifier.padding(top = 4.dp).size(24.dp))
        Text(
            text = stringResource(tab.label),
            color = color,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
