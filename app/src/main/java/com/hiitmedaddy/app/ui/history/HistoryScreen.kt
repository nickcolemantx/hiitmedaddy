package com.hiitmedaddy.app.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hiitmedaddy.app.ui.components.Dot
import com.hiitmedaddy.app.ui.components.EmptyState
import com.hiitmedaddy.app.ui.components.SectionLabel
import com.hiitmedaddy.app.ui.components.StatBlock
import com.hiitmedaddy.app.ui.dayRange
import com.hiitmedaddy.app.ui.relativeDay
import com.hiitmedaddy.app.ui.startOfDayMs
import com.hiitmedaddy.app.ui.theme.Hiit
import com.hiitmedaddy.app.ui.theme.HiitType
import com.hiitmedaddy.app.ui.toLocalDate
import com.hiitmedaddy.core.model.DistanceUnit
import com.hiitmedaddy.core.model.PeriodTotals
import com.hiitmedaddy.core.model.Workout
import com.hiitmedaddy.core.model.formatClock
import com.hiitmedaddy.core.model.formatCount
import com.hiitmedaddy.core.model.formatDistance
import com.hiitmedaddy.core.model.label
import com.hiitmedaddy.core.model.periodTotals
import com.hiitmedaddy.data.SettingsRepository
import com.hiitmedaddy.data.WorkoutRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject

enum class Period(val label: String, val days: Long?) {
    ALL("All", null),
    WEEK("7 days", 7),
    MONTH("30 days", 30),
}

data class DayBar(val label: String, val minutes: Int)

data class HistoryUi(
    val loaded: Boolean = false,
    val workouts: List<Workout> = emptyList(),
    val week: PeriodTotals = PeriodTotals(0, 0, null),
    val weekRange: String = "",
    val days: List<DayBar> = emptyList(),
    val period: Period = Period.ALL,
    val presetFilter: String? = null,
    val presetTitles: List<String> = emptyList(),
    val units: DistanceUnit = DistanceUnit.KM,
)

@HiltViewModel
class HistoryViewModel @Inject constructor(
    workouts: WorkoutRepository,
    settings: SettingsRepository,
) : ViewModel() {
    private val period = MutableStateFlow(Period.ALL)
    private val preset = MutableStateFlow<String?>(null)

    val ui: StateFlow<HistoryUi> = combine(workouts.workouts, settings.settings, period, preset) { all, s, p, title ->
        val today = LocalDate.now()
        val weekStart = today.minusDays(6)
        val lastWeek = all.filter { it.startMs >= startOfDayMs(weekStart) }
        val days = (0..6).map { i ->
            val d = weekStart.plusDays(i.toLong())
            DayBar(
                label = d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                minutes = (lastWeek.filter { it.startMs.toLocalDate() == d }.sumOf { it.activeMs } / 60_000).toInt(),
            )
        }
        val filtered = all
            .filter { w -> p.days == null || w.startMs >= startOfDayMs(today.minusDays(p.days - 1)) }
            .filter { w -> title == null || w.presetSnapshot.title == title }
        HistoryUi(
            loaded = true,
            workouts = filtered,
            week = lastWeek.periodTotals(),
            weekRange = dayRange(weekStart, today),
            days = days,
            period = p,
            presetFilter = title,
            presetTitles = all.map { it.presetSnapshot.title }.distinct(),
            units = s.units,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUi())

    fun setPeriod(p: Period) {
        period.value = p
    }

    fun setPreset(title: String?) {
        preset.value = if (preset.value == title) null else title
    }
}

@Composable
fun HistoryScreen(onOpen: (Long) -> Unit, vm: HistoryViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LazyColumn(
        Modifier.fillMaxSize().background(Hiit.Background).statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item(key = "title") {
            Text("History", style = HiitType.display(28), color = Hiit.Text, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 12.dp))
        }
        item(key = "week") { WeekCard(ui) }
        item(key = "filters") { Filters(ui, vm::setPeriod, vm::setPreset) }
        items(ui.workouts, key = { it.id }) { w ->
            WorkoutItem(w, ui.units, onClick = { onOpen(w.id) }, modifier = Modifier.padding(horizontal = 20.dp, vertical = 5.dp))
        }
        if (ui.loaded && ui.workouts.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    "No workouts yet",
                    if (ui.period != Period.ALL || ui.presetFilter != null) "Nothing matches these filters." else "Finish a workout and it shows up here with heart-rate charts.",
                )
            }
        }
    }
}

@Composable
private fun WeekCard(ui: HistoryUi) {
    Column(
        Modifier
            .padding(start = 20.dp, end = 20.dp, bottom = 14.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Hiit.Surface)
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Last 7 days", Modifier.weight(1f))
            Text(ui.weekRange, style = HiitType.body(13), color = Hiit.TextMuted)
        }
        Row(Modifier.padding(top = 10.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatBlock("${ui.week.workouts}", "Workouts", Modifier.weight(1f), valueSize = 24)
            StatBlock("${ui.week.totalActiveMs / 60_000}m", "Total time", Modifier.weight(1f), valueSize = 24)
            StatBlock(ui.week.avgHr?.toString() ?: "–", "Avg HR", Modifier.weight(1f), valueColor = Hiit.OrangeLight, valueSize = 24)
        }
        val maxMinutes = (ui.days.maxOfOrNull { it.minutes } ?: 0).coerceAtLeast(1)
        Row(
            Modifier.fillMaxWidth().height(64.dp).semantics { contentDescription = "Minutes per day: " + ui.days.joinToString { "${it.label} ${it.minutes}" } },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            ui.days.forEach { d ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    val h = if (d.minutes > 0) (6 + 34f * d.minutes / maxMinutes).dp else 4.dp
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(h)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (d.minutes > 0) Hiit.Orange else Hiit.InputBorder),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(d.label, style = HiitType.body(11), color = Hiit.TextMuted)
                }
            }
        }
    }
}

@Composable
private fun Filters(ui: HistoryUi, onPeriod: (Period) -> Unit, onPreset: (String?) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val colors = FilterChipDefaults.filterChipColors(
            containerColor = Hiit.SurfaceRaised,
            labelColor = Hiit.TextLight,
            selectedContainerColor = Hiit.OrangeDeep,
            selectedLabelColor = Hiit.OrangeLight,
        )
        Period.entries.forEach { p ->
            FilterChip(selected = ui.period == p, onClick = { onPeriod(p) }, label = { Text(p.label) }, colors = colors, border = null)
        }
        if (ui.presetTitles.size > 1) {
            ui.presetTitles.forEach { t ->
                FilterChip(selected = ui.presetFilter == t, onClick = { onPreset(t) }, label = { Text(t) }, colors = colors, border = null)
            }
        }
    }
}

@Composable
private fun WorkoutItem(w: Workout, units: DistanceUnit, onClick: () -> Unit, modifier: Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Hiit.Surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Dot(Color(w.presetSnapshot.accentColor), size = 10.dp)
            Text(w.presetSnapshot.title, style = HiitType.body(16, FontWeight.SemiBold), color = Hiit.Text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(relativeDay(w.startMs), style = HiitType.body(13), color = Hiit.TextMuted)
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            val style = HiitType.body(13)
            Text(formatClock((w.activeMs / 1000).toInt()), style = style, color = Hiit.TextLight)
            Text("♥ ${w.avgHr ?: "–"}", style = style, color = Hiit.OrangeLight)
            Text("${formatCount(w.steps)} steps", style = style, color = Hiit.TextLight)
            Text("${formatDistance(w.distanceMeters, units)} ${units.label()}", style = style, color = Hiit.TextLight)
            if (!w.completed) Text("Ended early", style = style, color = Hiit.TextFaint)
        }
    }
}
