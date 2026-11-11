package pl.kaucjuz.app.ui.screens.voucher

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.kaucjuz.app.R
import pl.kaucjuz.app.ui.theme.KaucShapes
import pl.kaucjuz.app.ui.theme.KaucTheme
import pl.kaucjuz.app.ui.theme.kaucShadow

/** Mała etykieta „Rodzinny” przy bonach widocznych dla grupy. */
@Composable
fun FamilyChip(modifier: Modifier = Modifier) {
    val c = KaucTheme.colors
    Row(
        modifier = modifier
            .clip(KaucShapes.Pill)
            .background(c.mieta)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Group,
            contentDescription = null,
            tint = c.zielenTekst,
            modifier = Modifier.size(11.dp),
        )
        Text(
            text = stringResource(R.string.voucher_family_chip),
            color = c.zielenTekst,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(start = 3.dp),
        )
    }
}

/** Dwuopcjowy przełącznik (segmented) w stylu aplikacji. */
@Composable
fun TwoOptionToggle(
    firstLabel: String,
    secondLabel: String,
    secondSelected: Boolean,
    onSelect: (second: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = KaucTheme.colors
    Row(
        modifier = modifier
            .clip(KaucShapes.Pill)
            .background(c.tlo)
            .padding(4.dp),
    ) {
        ToggleSegment(firstLabel, !secondSelected, { onSelect(false) }, Modifier.weight(1f))
        ToggleSegment(secondLabel, secondSelected, { onSelect(true) }, Modifier.weight(1f))
    }
}

@Composable
private fun ToggleSegment(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = KaucTheme.colors
    var m = modifier.clickable(role = Role.RadioButton, onClick = onClick)
    if (selected) m = m.kaucShadow(KaucShapes.Pill)
    m = m
        .clip(KaucShapes.Pill)
        .background(if (selected) c.pow else androidx.compose.ui.graphics.Color.Transparent)
        .padding(vertical = 8.dp)
    Box(modifier = m, contentAlignment = Alignment.Center) {
        Text(
            text = label,
            color = if (selected) c.tusz else c.pom,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
        )
    }
}
