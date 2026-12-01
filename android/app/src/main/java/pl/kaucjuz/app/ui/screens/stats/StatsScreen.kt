package pl.kaucjuz.app.ui.screens.stats

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.kaucjuz.app.R
import pl.kaucjuz.app.ui.components.KaucCard
import pl.kaucjuz.app.ui.components.KaucTopBar
import pl.kaucjuz.app.ui.components.bottomBarContentPadding
import pl.kaucjuz.app.ui.theme.KaucTheme
import pl.kaucjuz.app.util.Money
import java.time.Instant
import java.time.ZoneOffset

private val CHART_HEIGHT = 150.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    modifier: Modifier = Modifier,
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val c = KaucTheme.colors
    var showRangePicker by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = c.tlo,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { KaucTopBar(title = stringResource(R.string.stats_title)) },
        bottomBar = { Spacer(Modifier.height(bottomBarContentPadding())) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    StatsPeriod.MONTH to "Miesiąc", StatsPeriod.YEAR to "Rok",
                    StatsPeriod.RANGE to "Zakres", StatsPeriod.ALL to "Wszystko",
                ).forEach { (p, label) ->
                    FilterChip(
                        selected = state.period == p,
                        onClick = { if (p == StatsPeriod.RANGE) showRangePicker = true else viewModel.setPeriod(p) },
                        label = { Text(label) },
                    )
                }
            }
            if (state.period != StatsPeriod.ALL) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val arrows = state.period == StatsPeriod.MONTH || state.period == StatsPeriod.YEAR
                    if (arrows) TextButton(onClick = { viewModel.shift(-1) }) { Text("‹", color = c.tusz) }
                    Text(
                        state.periodLabel, color = c.tusz, textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f),
                    )
                    if (arrows) TextButton(onClick = { viewModel.shift(1) }) { Text("›", color = c.tusz) }
                }
            }

            SectionTitle(stringResource(R.string.stats_by_status))
            val statusLabels = mapOf(
                StatGroup.ACTIVE to stringResource(R.string.stats_status_active),
                StatGroup.USED to "Użyte",
                StatGroup.EXPIRED to "Przeterm.",
            )
            val statusColors = mapOf(StatGroup.ACTIVE to c.turkus, StatGroup.USED to c.blekit, StatGroup.EXPIRED to c.koral)
            val maxStatus = state.statusBars.maxOfOrNull { it.amountGr } ?: 0
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                state.statusBars.forEach { b ->
                    val g = StatGroup.valueOf(b.key)
                    VBar(
                        label = statusLabels.getValue(g), amount = Money.format(b.amountGr),
                        ratio = if (maxStatus > 0) b.amountGr / maxStatus.toFloat() else 0f,
                        color = statusColors.getValue(g),
                        selected = state.selectedStatus == g, dimmed = state.selectedStatus != null && state.selectedStatus != g,
                        onClick = { viewModel.toggleStatus(g) },
                    )
                }
            }

            SectionTitle(stringResource(R.string.stats_by_network))
            if (state.shopBars.isEmpty()) {
                Text(stringResource(R.string.wallet_empty_state), color = c.pom, style = MaterialTheme.typography.bodyMedium)
            } else {
                val maxShop = state.shopBars.maxOf { it.amountGr }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    state.shopBars.forEach { b ->
                        VBar(
                            label = b.label, amount = Money.format(b.amountGr),
                            ratio = if (maxShop > 0) b.amountGr / maxShop.toFloat() else 0f,
                            color = c.slonce,
                            selected = state.selectedShop == b.key, dimmed = state.selectedShop != null && state.selectedShop != b.key,
                            onClick = { viewModel.toggleShop(b.key) },
                        )
                    }
                }
            }

            DetailCard(state)
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showRangePicker) {
        val pickerState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showRangePicker = false },
            confirmButton = {
                TextButton(
                    enabled = pickerState.selectedStartDateMillis != null && pickerState.selectedEndDateMillis != null,
                    onClick = {
                        // DatePicker zwraca północ UTC wybranego dnia
                        fun day(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        viewModel.setRange(day(pickerState.selectedStartDateMillis!!), day(pickerState.selectedEndDateMillis!!))
                        showRangePicker = false
                    },
                ) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showRangePicker = false }) { Text(stringResource(R.string.action_cancel)) } },
        ) { DateRangePicker(state = pickerState, modifier = Modifier.height(480.dp)) }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text, color = KaucTheme.colors.tusz,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        modifier = Modifier.padding(start = 4.dp, top = 8.dp),
    )
}

@Composable
private fun DetailCard(state: StatsUiState) {
    val c = KaucTheme.colors
    val d = state.detail
    val title = listOfNotNull(
        state.selectedStatus?.let { s -> stringResource(
            when (s) {
                StatGroup.ACTIVE -> R.string.stats_status_active
                StatGroup.USED -> R.string.stats_status_used
                StatGroup.EXPIRED -> R.string.stats_status_expired
            },
        ) },
        state.selectedShop?.let { id -> state.shopBars.firstOrNull { it.key == id }?.label },
    ).joinToString(" · ").ifEmpty { stringResource(R.string.stats_status_all) }
    KaucCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = c.tusz, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            Text("Kwota: ${Money.format(d.amountGr)}", color = c.tusz, style = MaterialTheme.typography.bodyLarge)
            Text("Liczba bonów: ${d.count}", color = c.pom, style = MaterialTheme.typography.bodyMedium)
            if (d.count > 0) Text("Średnio: ${Money.format(d.amountGr / d.count)}", color = c.pom, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Pionowy słupek; dotknięcie zaznacza go i filtruje resztę ekranu. */
@Composable
private fun VBar(
    label: String,
    amount: String,
    ratio: Float,
    color: Color,
    selected: Boolean,
    dimmed: Boolean,
    onClick: () -> Unit,
) {
    val c = KaucTheme.colors
    val h by animateFloatAsState(ratio.coerceIn(0f, 1f), tween(400), label = "vbar")
    Column(
        modifier = Modifier
            .width(76.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) c.linia else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(amount, color = c.tusz, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Box(Modifier.width(36.dp).height(CHART_HEIGHT), contentAlignment = Alignment.BottomCenter) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(h.coerceAtLeast(0.02f))
                    .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                    .background(if (dimmed) color.copy(alpha = 0.3f) else color),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(label, color = c.pom, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}
