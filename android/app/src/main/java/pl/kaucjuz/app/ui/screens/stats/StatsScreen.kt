package pl.kaucjuz.app.ui.screens.stats

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import java.time.LocalDate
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

            SectionTitle(stringResource(R.string.stats_over_time))
            if (state.period == StatsPeriod.RANGE && state.from != null && state.to != null) {
                Text(
                    text = stringResource(R.string.stats_range_total, Money.format(state.rangeTotalGr)),
                    color = c.pom,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
            if (state.timeBars.isEmpty()) {
                Text(stringResource(R.string.wallet_empty_state), color = c.pom, style = MaterialTheme.typography.bodyMedium)
            } else {
                val scaleMaxTime = niceScaleMaxGr(state.timeBars.maxOfOrNull { it.amountGr } ?: 0)
                val (colWidth, barWidth) = timeBarDimensions(state.timeGranularity)
                val scrollable = state.timeBars.size > 12
                val compact = !scrollable && state.timeBars.size >= 8
                ChartWithScale(
                    maxScaleGr = scaleMaxTime,
                    showTopAmount = false,
                    scrollKey = state.period to state.periodLabel,
                    scrollable = scrollable,
                ) {
                    state.timeBars.forEachIndexed { index, b ->
                        val displayLabel = if (state.period == StatsPeriod.YEAR) (index + 1).toString() else b.label
                        VBar(
                            label = displayLabel,
                            a11yLabel = b.label,
                            amount = Money.format(b.amountGr),
                            ratio = b.amountGr / scaleMaxTime.toFloat(),
                            color = c.zielen,
                            selected = state.selectedTimeKey == b.key,
                            dimmed = state.selectedTimeKey != null && state.selectedTimeKey != b.key,
                            onClick = { viewModel.toggleTimeBucket(b.key) },
                            modifier = if (scrollable) Modifier else Modifier.weight(1f),
                            columnWidth = if (scrollable) colWidth else null,
                            barWidth = if (compact) 12.dp else barWidth,
                            barCorner = 6.dp,
                            showAmount = false,
                            compact = compact,
                        )
                    }
                }
            }

            SectionTitle(stringResource(R.string.stats_by_status))
            val statusLabels = mapOf(
                StatGroup.ACTIVE to stringResource(R.string.stats_status_active),
                StatGroup.USED to "Użyte",
                StatGroup.EXPIRED to "Przeterm.",
            )
            val statusColors = mapOf(StatGroup.ACTIVE to c.turkus, StatGroup.USED to c.blekit, StatGroup.EXPIRED to c.koral)
            val scaleMaxStatus = niceScaleMaxGr(state.statusBars.maxOfOrNull { it.amountGr } ?: 0)
            ChartWithScale(
                maxScaleGr = scaleMaxStatus,
                showTopAmount = true,
            ) {
                state.statusBars.forEach { b ->
                    val g = StatGroup.valueOf(b.key)
                    VBar(
                        label = statusLabels.getValue(g), amount = Money.format(b.amountGr),
                        ratio = b.amountGr / scaleMaxStatus.toFloat(),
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
                val scaleMaxShop = niceScaleMaxGr(state.shopBars.maxOf { it.amountGr })
                ChartWithScale(
                    maxScaleGr = scaleMaxShop,
                    showTopAmount = true,
                ) {
                    state.shopBars.forEach { b ->
                        VBar(
                            label = b.label, amount = Money.format(b.amountGr),
                            ratio = b.amountGr / scaleMaxShop.toFloat(),
                            color = c.slonce,
                            selected = state.selectedShop == b.key, dimmed = state.selectedShop != null && state.selectedShop != b.key,
                            onClick = { viewModel.toggleShop(b.key) },
                        )
                    }
                }
            }

            DetailCard(state)

            SectionTitle(stringResource(R.string.stats_packages_title))
            PackagesCard(state.packages)
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showRangePicker) {
        val currentYear = LocalDate.now().year
        val pickerState = rememberDateRangePickerState(yearRange = 2020..(currentYear + 5))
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
    val timeLabel = state.selectedTimeKey?.let { key ->
        state.timeBars.firstOrNull { it.key == key }?.label?.let(::cleanBarLabel)
    }
    val title = listOfNotNull(
        timeLabel,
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

/** „Moje opakowania”: same liczby z opisami (bez kodowania kolorem); każdy wiersz czytany w całości. */
@Composable
private fun PackagesCard(stats: PackageStats) {
    val c = KaucTheme.colors
    Text(
        stringResource(R.string.stats_packages_by_issue_date),
        color = c.pom,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(start = 4.dp),
    )
    if (stats.vouchers == 0) {
        Text(stringResource(R.string.stats_packages_empty), color = c.pom, style = MaterialTheme.typography.bodyMedium)
        return
    }
    KaucCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOfNotNull(
                R.string.packages_total to stats.total,
                R.string.packages_cans to stats.cans,
                R.string.packages_bottles to stats.bottles,
                (R.string.packages_other to stats.other).takeIf { stats.other > 0 },
                R.string.stats_packages_vouchers to stats.vouchers,
            ).forEach { (label, value) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {},
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(label), color = c.pom, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        value.toString(),
                        color = c.tusz,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}

private fun cleanBarLabel(label: String): String =
    label.replace("–\n", "–").replace('\n', ' ')

private fun formatScaleZl(grosze: Int): String =
    if (grosze % 100 == 0) "${grosze / 100} zł" else Money.format(grosze)

private fun timeBarDimensions(granularity: TimeGranularity): Pair<Dp, Dp> = when (granularity) {
    TimeGranularity.MONTH -> 32.dp to 14.dp
    TimeGranularity.WEEK -> 48.dp to 20.dp
    TimeGranularity.DAY -> 40.dp to 18.dp
    TimeGranularity.YEAR -> 48.dp to 22.dp
}

/** Wykres słupkowy z nieruchomą skalą kwot (0, połowa, maksimum), siatką w tle i przewijaniem poziomym. */
@Composable
private fun ChartWithScale(
    maxScaleGr: Int,
    showTopAmount: Boolean,
    scrollKey: Any? = null,
    scrollable: Boolean = true,
    bars: @Composable RowScope.() -> Unit,
) {
    val c = KaucTheme.colors
    val amountStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
    val scrollState = rememberScrollState()
    LaunchedEffect(scrollKey) { scrollState.scrollTo(0) }

    Row(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .widthIn(min = 44.dp)
                .padding(top = 6.dp, end = 6.dp),
            horizontalAlignment = Alignment.End,
        ) {
            if (showTopAmount) {
                Text("0", style = amountStyle, maxLines = 1, modifier = Modifier.alpha(0f).clearAndSetSemantics { })
                Spacer(Modifier.height(4.dp))
            }
            Box(modifier = Modifier.height(CHART_HEIGHT)) {
                Text(
                    formatScaleZl(maxScaleGr),
                    color = c.pom,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
                Text(
                    formatScaleZl(maxScaleGr / 2),
                    color = c.pom,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
                Text(
                    formatScaleZl(0),
                    color = c.pom,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.align(Alignment.BottomEnd),
                )
            }
        }

        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val gridColor = c.pom.copy(alpha = 0.25f)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
            ) {
                if (showTopAmount) {
                    Text("0", style = amountStyle, maxLines = 1, modifier = Modifier.alpha(0f).clearAndSetSemantics { })
                    Spacer(Modifier.height(4.dp))
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CHART_HEIGHT),
                ) {
                    val stroke = 1.dp.toPx()
                    val ys = listOf(stroke / 2f, size.height / 2f, size.height - stroke / 2f)
                    ys.forEach { y ->
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = stroke,
                        )
                    }
                }
            }

            val rowModifier = if (scrollable) {
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState)
                    .widthIn(min = maxWidth)
            } else {
                Modifier.fillMaxWidth()
            }
            Row(
                modifier = rowModifier,
                horizontalArrangement = Arrangement.SpaceEvenly,
                content = bars,
            )
        }
    }
}

/** Pionowy słupek z pełnowysokościowym torem; dotknięcie kolumny zaznacza go i filtruje resztę ekranu. */
@Composable
private fun VBar(
    label: String,
    amount: String,
    ratio: Float,
    color: Color,
    selected: Boolean,
    dimmed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    a11yLabel: String = label,
    columnWidth: Dp? = 76.dp,
    barWidth: Dp = 36.dp,
    barCorner: Dp = 10.dp,
    showAmount: Boolean = true,
    compact: Boolean = false,
) {
    val c = KaucTheme.colors
    val targetRatio = if (ratio > 0f) ratio.coerceIn(0.02f, 1f) else 0f
    val h by animateFloatAsState(targetRatio, tween(400), label = "vbar")
    val barDescription = stringResource(R.string.stats_bar_cd, cleanBarLabel(a11yLabel), amount)
    val trackColor = c.pom.copy(alpha = if (selected) 0.22f else 0.14f)
    val hPad = when {
        showAmount -> 4.dp
        compact -> 1.dp
        else -> 2.dp
    }

    Column(
        modifier = modifier
            .then(if (columnWidth != null) Modifier.width(columnWidth) else Modifier)
            .clip(RoundedCornerShape(if (showAmount) 14.dp else 10.dp))
            .background(if (selected) c.linia else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                this.selected = selected
                contentDescription = barDescription
            }
            .padding(vertical = 6.dp, horizontal = hPad),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (showAmount) {
            Text(
                amount,
                color = c.tusz,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                modifier = Modifier.clearAndSetSemantics { },
            )
            Spacer(Modifier.height(4.dp))
        }
        Box(
            modifier = Modifier
                .width(barWidth)
                .height(CHART_HEIGHT)
                .clip(RoundedCornerShape(barCorner))
                .background(trackColor),
            contentAlignment = Alignment.BottomCenter,
        ) {
            if (h > 0.001f) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(h)
                        .clip(RoundedCornerShape(topStart = barCorner, topEnd = barCorner))
                        .background(if (dimmed) color.copy(alpha = 0.3f) else color),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            color = c.pom,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.clearAndSetSemantics { },
        )
    }
}
