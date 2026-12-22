package com.hiitmedaddy.wear.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.pager.HorizontalPager
import androidx.wear.compose.foundation.pager.rememberPagerState
import androidx.wear.compose.material3.AnimatedPage
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.HorizontalPagerScaffold
import androidx.wear.compose.material3.HorizontalPageIndicator
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.hiitmedaddy.core.model.DistanceUnit
import com.hiitmedaddy.core.model.ceilSeconds
import com.hiitmedaddy.core.model.formatClock
import com.hiitmedaddy.core.model.formatClockCeil
import com.hiitmedaddy.core.model.formatCount
import com.hiitmedaddy.core.model.formatDistance
import com.hiitmedaddy.core.model.label
import com.hiitmedaddy.core.timer.TimerState
import com.hiitmedaddy.wear.health.Metrics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Live workout: timer page, stats page and controls page. Swipe or turn the bezel/crown to switch. */
@Composable
fun WorkoutPager(
    st: TimerState,
    metrics: Metrics,
    units: DistanceUnit,
    onToggle: () -> Unit,
    onSkip: () -> Unit,
    onPrevious: () -> Unit,
    onEnd: () -> Unit,
) {
    val pager = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    var rotary by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    HorizontalPagerScaffold(
        pagerState = pager,
        modifier = Modifier
            .onRotaryScrollEvent { e ->
                rotary += e.horizontalScrollPixels.takeIf { it != 0f } ?: e.verticalScrollPixels
                if (abs(rotary) > ROTARY_PAGE_THRESHOLD) {
                    val target = (pager.currentPage + if (rotary > 0) 1 else -1).coerceIn(0, 2)
                    rotary = 0f
                    scope.launch { pager.animateScrollToPage(target) }
                }
                true
            }
            .focusRequester(focus)
            .focusable(),
        pageIndicator = { HorizontalPageIndicator(pager, selectedColor = W.Text, unselectedColor = W.Dot) },
    ) {
        HorizontalPager(state = pager) { page ->
            AnimatedPage(pageIndex = page, pagerState = pager) {
                ScreenScaffold {
                    when (page) {
                        0 -> TimerPage(st, metrics)
                        1 -> StatsPage(st, metrics, units, onToggle, onSkip, onEnd)
                        else -> ControlsPage(st.isPaused, onToggle, onSkip, onPrevious, onEnd)
                    }
                }
            }
        }
    }
}

private const val ROTARY_PAGE_THRESHOLD = 60f

@Composable
private fun TimerPage(st: TimerState, metrics: Metrics) {
    val type = st.phase
    val color by animateColorAsState(W.phase(type), tween(300), label = "phase")
    val track by animateColorAsState(W.phaseDeep(type), tween(300), label = "track")
    val fraction = if (st.intervalDurationMs > 0) st.remainingMs.toFloat() / st.intervalDurationMs else 0f
    val animated by animateFloatAsState(fraction, tween(250), label = "ring")
    val secs = ceilSeconds(st.remainingMs)
    Box(Modifier.fillMaxSize().background(W.Black), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 8.dp.toPx()
            val inset = stroke / 2 + 2.dp.toPx()
            val arc = Size(size.width - inset * 2, size.height - inset * 2)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
            drawArc(color, -90f, 360f * animated, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 26.dp)) {
            Text(
                if (st.isPaused) "PAUSED" else type?.label?.uppercase() ?: "DONE",
                style = body(12, FontWeight.ExtraBold, spacing = 2f),
                color = W.phaseLight(type),
            )
            Text(
                st.interval?.name ?: "",
                style = body(13, FontWeight.SemiBold),
                color = W.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                if (secs >= 60) formatClock(secs) else secs.toString(),
                style = display(if (secs >= 600) 40 else if (secs >= 60) 46 else 56, spacing = -2f),
                color = W.Text,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            val counter = buildList {
                st.cycleNumber?.let { add("Cycle $it/${st.cyclesInSet}") }
                if (st.totalSets > 1) add("Set ${st.setNumber}/${st.totalSets}")
            }.joinToString(" · ")
            if (counter.isNotEmpty()) Text(counter, style = body(11, FontWeight.SemiBold), color = W.Light)
            metrics.heartRate?.let { hr ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Icon(WearIcons.Heart, contentDescription = "Heart rate", tint = W.Red, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("$hr", style = body(14, FontWeight.Bold), color = W.Text)
                }
            }
        }
    }
}

@Composable
private fun StatsPage(
    st: TimerState,
    metrics: Metrics,
    units: DistanceUnit,
    onToggle: () -> Unit,
    onSkip: () -> Unit,
    onEnd: () -> Unit,
) {
    val type = st.phase
    Column(
        Modifier.fillMaxSize().background(W.Black),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "${if (st.isPaused) "PAUSED" else type?.label?.uppercase() ?: "DONE"} · ${formatClockCeil(st.remainingMs)}",
            style = body(12, FontWeight.Bold),
            color = W.phaseLight(type),
            modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(W.phaseDeep(type)).padding(horizontal = 10.dp, vertical = 3.dp),
        )
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Metric(metrics.heartRate?.toString() ?: "–", "bpm", 26, W.Heart)
            Metric(formatClock((st.elapsedMs / 1000).toInt()), "elapsed", 26)
        }
        Row(Modifier.padding(top = 6.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Metric(formatCount(metrics.steps), "steps", 20)
            Metric(formatDistance(metrics.distanceMeters, units), "${units.label()} (est.)", 20)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RoundIcon(if (st.isPaused) WearIcons.Play else WearIcons.Pause, if (st.isPaused) "Resume" else "Pause", W.Text, W.Black, onToggle)
            RoundIcon(WearIcons.Next, "Skip interval", W.Control, W.Text, onSkip)
            EndButton(onEnd, 40.dp)
        }
    }
}

@Composable
private fun ControlsPage(
    paused: Boolean,
    onToggle: () -> Unit,
    onSkip: () -> Unit,
    onPrevious: () -> Unit,
    onEnd: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(W.Black),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RoundIcon(WearIcons.Previous, "Previous interval", W.Control, W.Text, onPrevious)
            RoundIcon(if (paused) WearIcons.Play else WearIcons.Pause, if (paused) "Resume" else "Pause", W.Orange, W.OnOrange, onToggle, 60.dp)
            RoundIcon(WearIcons.Next, "Skip interval", W.Control, W.Text, onSkip)
        }
        Spacer(Modifier.height(12.dp))
        EndButton(onEnd, 44.dp, withLabel = true)
    }
}

@Composable
private fun Metric(value: String, label: String, size: Int, color: Color = W.Text) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(64.dp)) {
        Text(value, style = display(size), color = color, maxLines = 1)
        Text(label, style = body(10), color = W.Muted, maxLines = 1)
    }
}

@Composable
private fun RoundIcon(icon: ImageVector, label: String, bg: Color, fg: Color, onClick: () -> Unit, size: Dp = 40.dp) {
    FilledIconButton(
        onClick = onClick,
        modifier = Modifier.size(size),
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = bg, contentColor = fg),
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(size * 0.45f))
    }
}

/** Ending needs a second tap within 3 s, so a stray touch mid-burpee doesn't stop the workout. */
@Composable
private fun EndButton(onEnd: () -> Unit, size: Dp, withLabel: Boolean = false) {
    var armed by remember { mutableStateOf(false) }
    LaunchedEffect(armed) {
        if (armed) {
            delay(3_000)
            armed = false
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        RoundIcon(
            WearIcons.Stop,
            if (armed) "Tap again to end workout" else "End workout",
            if (armed) W.Red else W.RedDeep,
            if (armed) W.Black else W.Heart,
            { if (armed) onEnd() else armed = true },
            size,
        )
        if (withLabel || armed) {
            Text(if (armed) "Tap again to end" else "End", style = body(10, FontWeight.SemiBold), color = if (armed) W.Red else W.Muted, modifier = Modifier.padding(top = 2.dp))
        }
    }
}
