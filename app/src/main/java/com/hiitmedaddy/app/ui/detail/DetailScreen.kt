package com.hiitmedaddy.app.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiitmedaddy.app.ui.components.ConfirmDialog
import com.hiitmedaddy.app.ui.components.EmptyState
import com.hiitmedaddy.app.ui.components.HiitIcons
import com.hiitmedaddy.app.ui.components.StatBlock
import com.hiitmedaddy.app.ui.fullDateTime
import com.hiitmedaddy.app.ui.theme.Hiit
import com.hiitmedaddy.app.ui.theme.HiitType
import com.hiitmedaddy.core.model.HrZone
import com.hiitmedaddy.core.model.PhaseType
import com.hiitmedaddy.core.model.SegmentStats
import com.hiitmedaddy.core.model.formatCalories
import com.hiitmedaddy.core.model.formatClock
import com.hiitmedaddy.core.model.formatCount
import com.hiitmedaddy.core.model.formatDistance
import com.hiitmedaddy.core.model.label
import kotlin.math.roundToInt

@Composable
fun DetailScreen(onBack: () -> Unit, vm: DetailViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Hiit.Background).statusBarsPadding()) {
        val detail = ui.detail
        Row(Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(HiitIcons.Back, "Back", tint = Hiit.Text) }
            Column(Modifier.weight(1f).padding(start = 2.dp)) {
                Text(detail?.workout?.presetSnapshot?.title ?: "", style = HiitType.display(22), color = Hiit.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (detail != null) {
                    val status = if (detail.workout.completed) "" else " • Ended early"
                    Text(fullDateTime(detail.workout.startMs) + status, style = HiitType.body(13), color = Hiit.TextMuted)
                }
            }
            if (detail != null) {
                IconButton(onClick = { confirmDelete = true }) { Icon(HiitIcons.Trash, "Delete workout", tint = Hiit.TextMuted, modifier = Modifier.size(22.dp)) }
            }
        }
        if (ui.loaded && detail == null) {
            EmptyState("Workout not found", "It may have been deleted.")
            return@Column
        }
        if (detail != null) WorkoutReport(ui, Modifier.verticalScroll(rememberScrollState()))
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete workout?",
            message = "This removes it from your history.",
            confirmLabel = "Delete",
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                vm.delete(onBack)
            },
        )
    }
}

/** Stats, HR chart, zones and per-interval tables. Used by the detail and summary screens. */
@Composable
fun WorkoutReport(ui: DetailUi, modifier: Modifier = Modifier) {
    val detail = ui.detail ?: return
    val w = detail.workout
    val units = ui.settings.units
    Column(modifier.padding(bottom = 24.dp)) {
        Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StatBlock(formatClock((w.activeMs / 1000).toInt()), "Time", Modifier.weight(1f))
            StatBlock(w.avgHr?.toString() ?: "–", "Avg HR", Modifier.weight(1f), valueColor = Hiit.OrangeLight)
            StatBlock(w.maxHr?.toString() ?: "–", "Max HR", Modifier.weight(1f), valueColor = Hiit.Red)
            StatBlock(formatCount(w.steps), "Steps", Modifier.weight(1f))
        }
        Row(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StatBlock(formatDistance(w.distanceMeters, units), "${units.label()} (est.)", Modifier.weight(1f), valueSize = 16)
            StatBlock(formatCalories(w.calories), "kcal", Modifier.weight(1f), valueSize = 16)
            StatBlock("${detail.segments.count { it.type == PhaseType.WORK && !it.skipped }}", "Work done", Modifier.weight(1f), valueSize = 16)
            StatBlock("${detail.segments.count { it.skipped }}", "Skipped", Modifier.weight(1f), valueSize = 16)
        }

        Column(
            Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Hiit.Surface)
                .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 12.dp),
        ) {
            Row(Modifier.padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Heart rate by interval", style = HiitType.body(15, FontWeight.SemiBold), color = Hiit.Text, modifier = Modifier.weight(1f))
                Legend(Hiit.Orange, "Work")
                Spacer(Modifier.width(10.dp))
                Legend(Hiit.Blue, "Rest")
            }
            HrChart(detail.segments, detail.hrSamples, w.startMs, w.endMs)
        }

        if (detail.hrSamples.isNotEmpty()) {
            ZoneBar(ui.zones, Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp))
        }

        IntervalGrid("Work intervals", ui.workStats, Hiit.Orange, Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp))
        if (ui.restStats.isNotEmpty()) {
            IntervalGrid("Rest intervals", ui.restStats, Hiit.Blue, Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp))
        }
        Text(
            "Avg / max bpm for each interval" + if (detail.stepSamples.isNotEmpty()) " · steps on the right" else "",
            style = HiitType.body(12),
            color = Hiit.TextMuted,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp),
        )
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Text(label, style = HiitType.body(11), color = Hiit.TextLight)
    }
}

@Composable
private fun ZoneBar(zones: Map<HrZone, Long>, modifier: Modifier) {
    val total = zones.values.sum().coerceAtLeast(1)
    Column(modifier) {
        Text("Time in zones", style = HiitType.body(15, FontWeight.SemiBold), color = Hiit.Text, modifier = Modifier.padding(bottom = 8.dp))
        Row(
            Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            HrZone.entries.forEach { z ->
                val ms = zones[z] ?: 0
                if (ms > 0) Box(Modifier.weight(ms.toFloat()).fillMaxHeight().background(Color(z.color)))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            HrZone.entries.forEach { z ->
                val pct = ((zones[z] ?: 0) * 100.0 / total).roundToInt()
                Text("Z${z.number} $pct%", style = HiitType.body(11), color = Hiit.TextMuted)
            }
        }
    }
}

@Composable
private fun IntervalGrid(title: String, stats: List<SegmentStats>, barColor: Color, modifier: Modifier) {
    if (stats.isEmpty()) return
    val maxHr = (stats.mapNotNull { it.maxHr }.maxOrNull() ?: 180).coerceAtLeast(120)
    Column(modifier) {
        Text(title, style = HiitType.body(15, FontWeight.SemiBold), color = Hiit.Text, modifier = Modifier.padding(bottom = 4.dp))
        stats.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                pair.forEachIndexed { i, s ->
                    IntervalCell(s, barColor, maxHr, Modifier.weight(1f))
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun IntervalCell(s: SegmentStats, barColor: Color, maxHr: Int, modifier: Modifier) {
    Column(modifier) {
        Row(Modifier.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val label = s.segment.cycle?.toString() ?: "${s.segment.index + 1}"
            Text(label, style = HiitType.body(13, FontWeight.SemiBold), color = if (s.segment.skipped) Hiit.TextFaint else Hiit.TextMuted, modifier = Modifier.width(20.dp))
            Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Hiit.InputBorder)) {
                val pct = ((s.avgHr ?: 0) - 100).coerceAtLeast(0).toFloat() / (maxHr - 100).coerceAtLeast(1)
                Box(Modifier.fillMaxWidth(pct.coerceIn(0f, 1f)).fillMaxHeight().background(if (s.segment.skipped) barColor.copy(alpha = 0.4f) else barColor))
            }
            Text(
                if (s.avgHr != null) "${s.avgHr} / ${s.maxHr}" else if (s.steps != null) "${s.steps} st" else formatClock((s.segment.durationMs / 1000).toInt()),
                style = HiitType.body(13, FontWeight.SemiBold),
                color = Hiit.Text,
                textAlign = TextAlign.End,
                modifier = Modifier.width(64.dp),
                maxLines = 1,
            )
        }
        HorizontalDivider(color = Hiit.Divider)
    }
}
