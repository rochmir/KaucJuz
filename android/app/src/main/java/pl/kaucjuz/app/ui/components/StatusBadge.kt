package pl.kaucjuz.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import pl.kaucjuz.app.R
import pl.kaucjuz.app.domain.model.VoucherStatus
import pl.kaucjuz.app.ui.theme.KaucShapes
import pl.kaucjuz.app.ui.theme.KaucTheme

/** Pigułka statusu: kolor + ikona + słowo (nigdy sam kolor), jak BADGE w demo.js. */
@Composable
fun StatusBadge(status: VoucherStatus, modifier: Modifier = Modifier) {
    val c = KaucTheme.colors
    val bg: Color
    val fg: Color
    val icon: ImageVector
    val label: Int
    when (status) {
        VoucherStatus.ACTIVE -> { bg = c.mieta; fg = c.zielenTekst; icon = Icons.Rounded.CheckCircle; label = R.string.status_active }
        VoucherStatus.EXPIRING -> { bg = c.sloncTlo; fg = c.sloncTekst; icon = Icons.Rounded.Schedule; label = R.string.status_expiring }
        VoucherStatus.EXPIRED -> { bg = c.koralTlo; fg = c.koralTekst; icon = Icons.Rounded.Warning; label = R.string.status_expired }
        VoucherStatus.USED -> { bg = c.linia; fg = c.pom; icon = Icons.Rounded.CheckCircle; label = R.string.status_used }
    }
    Row(
        modifier = modifier
            .clip(KaucShapes.Pill)
            .background(bg)
            .padding(start = 7.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
        Text(stringResource(label), color = fg, style = MaterialTheme.typography.labelMedium)
    }
}
