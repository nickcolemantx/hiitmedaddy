package com.hiitmedaddy.app.ui.live

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiitmedaddy.app.ui.components.HiitIcons
import com.hiitmedaddy.app.ui.components.rememberImageBitmap
import com.hiitmedaddy.app.ui.theme.Hiit
import com.hiitmedaddy.app.ui.theme.HiitType
import com.hiitmedaddy.app.ui.theme.PhaseColors
import com.hiitmedaddy.app.wear.WatchStatus
import com.hiitmedaddy.core.model.HrZone
import com.hiitmedaddy.core.model.IntervalStep
import com.hiitmedaddy.core.model.ceilSeconds
import com.hiitmedaddy.core.model.formatClock
import com.hiitmedaddy.core.model.formatClockCeil
import com.hiitmedaddy.core.model.formatCount
import com.hiitmedaddy.core.model.formatDistance
import com.hiitmedaddy.core.model.label
import com.hiitmedaddy.core.timer.TimerState

@Composable
fun LiveScreen(onMinimise: () -> Unit, vm: LiveViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    val st = ui.state
    val active = ui.active
    if (st == null || active == null) {
        Column(
            Modifier.fillMaxSize().background(Hiit.Background).statusBarsPadding().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("No workout running", style = HiitType.display(22), color = Hiit.Text)
            TextButton(onClick = onMinimise) { Text("Back") }
        }
        return
    }

    val type = st.phase
    val hero by animateColorAsState(PhaseColors.hero(type), tween(350), label = "hero")
    val onHero by animateColorAsState(PhaseColors.onHero(type), tween(350), label = "onHero")

    Column(
        Modifier
            .fillMaxSize()
            .background(Hiit.Background)
            .verticalScroll(rememberScrollState()),
    ) {
        Hero(st, active.preset.title, active.intervals, hero, onHero, ui.settings.volume > 0f, onMinimise)
        Stats(st, ui)
        NextCard(st.nextInterval)
        Spacer(Modifier.height(16.dp))
        Controls(
            paused = st.isPaused,
            onPrevious = vm::skipBack,
            onToggle = vm::togglePause,
            onSkip = vm::skipForward,
            onEnd = vm::end,
        )
    }
}

@Composable
private fun Hero(
    st: TimerState,
    title: String,
    intervals: List<IntervalStep>,
    hero: Color,
    onHero: Color,
    bellOn: Boolean,
    onMinimise: () -> Unit,
) {
    val step = st.interval
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            .background(hero)
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 22.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onMinimise, modifier = Modifier.padding(start = 0.dp).size(44.dp)) {
                Icon(HiitIcons.ChevronDown, "Minimise", tint = onHero, modifier = Modifier.size(24.dp))
            }
            Text(
                title.uppercase(),
                style = HiitType.body(13, FontWeight.Bold, letterSpacing = 0.5f),
                color = onHero,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(HiitIcons.Headphones, contentDescription = null, tint = onHero, modifier = Modifier.size(16.dp))
                Text(if (bellOn) "Bell on" else "Muted", style = HiitType.body(13, FontWeight.SemiBold), color = onHero)
            }
        }
        ProgressSegments(intervals, st.index, onHero, Modifier.padding(top = 10.dp, bottom = 18.dp).fillMaxWidth().height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            CountdownRing(st, onHero, Modifier.size(170.dp))
            Column(Modifier.weight(1f)) {
                val image = rememberImageBitmap(step?.imageUri)
                if (image != null) {
                    Image(
                        image,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.padding(bottom = 8.dp).size(64.dp).clip(RoundedCornerShape(14.dp)),
                    )
                }
                Text(
                    if (st.isPaused) "PAUSED" else step?.type?.label?.uppercase() ?: "DONE",
                    style = HiitType.body(14, FontWeight.ExtraBold, letterSpacing = 2f),
                    color = onHero,
                )
                Text(
                    step?.name ?: "",
                    style = HiitType.display(28),
                    color = onHero,
                    modifier = Modifier.padding(vertical = 4.dp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                step?.description?.let {
                    Text(it, style = HiitType.body(14, FontWeight.Medium), color = onHero, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                val counter = buildList {
                    st.cycleNumber?.let { add("Cycle $it/${st.cyclesInSet}") }
                    if (st.totalSets > 1) add("Set ${st.setNumber}/${st.totalSets}")
                }.joinToString(" · ")
                if (counter.isNotEmpty()) {
                    Text(counter, style = HiitType.body(14, FontWeight.Bold), color = onHero, modifier = Modifier.padding(top = 12.dp))
                }
            }
        }
    }
}

@Composable
private fun ProgressSegments(intervals: List<IntervalStep>, current: Int, onHero: Color, modifier: Modifier) {
    Canvas(modifier.semantics { contentDescription = "Interval ${current + 1} of ${intervals.size}" }) {
        val total = intervals.sumOf { it.durationSec }.toFloat().coerceAtLeast(1f)
        val gap = if (intervals.size > 60) 1.dp.toPx() else 3.dp.toPx()
        val usable = size.width - gap * (intervals.size - 1).coerceAtLeast(0)
        var x = 0f
        intervals.forEachIndexed { i, s ->
            val w = (usable * s.durationSec / total).coerceAtLeast(1f)
            val color = when {
                i < current -> onHero
                i == current -> Color.White
                else -> onHero.copy(alpha = 0.22f)
            }
            drawRoundRect(color, Offset(x, 0f), Size(w, size.height), androidx.compose.ui.geometry.CornerRadius(size.height / 2))
            x += w + gap
        }
    }
}

@Composable
private fun CountdownRing(st: TimerState, onHero: Color, modifier: Modifier) {
    val fraction = if (st.intervalDurationMs > 0) st.remainingMs.toFloat() / st.intervalDurationMs else 0f
    val animated by animateFloatAsState(fraction, tween(250), label = "ring")
    val secs = ceilSeconds(st.remainingMs)
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 12.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(onHero.copy(alpha = 0.18f), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            drawArc(onHero, -90f, 360f * animated, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Text(
                if (secs >= 60) formatClock(secs) else secs.toString(),
                style = HiitType.display(if (secs >= 600) 42 else if (secs >= 60) 50 else 60, letterSpacing = -2f),
                color = onHero,
            )
            Text(if (secs >= 60) "remaining" else "seconds", style = HiitType.body(13, FontWeight.SemiBold), color = onHero)
        }
    }
}

@Composable
private fun Stats(st: TimerState, ui: LiveUi) {
    val live = ui.active?.live
    val hr = live?.heartRate
    val zone = hr?.let { HrZone.forBpm(it, ui.settings.maxHr) }
    val hasWatch = ui.watch is WatchStatus.Connected
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(HiitIcons.Heart, contentDescription = null, tint = Hiit.Red, modifier = Modifier.size(16.dp))
                    Text("Heart rate", style = HiitType.body(13), color = Hiit.TextMuted)
                }
                Text(
                    buildAnnotatedString {
                        append(hr?.toString() ?: "–")
                        withStyle(SpanStyle(fontSize = HiitType.body(14).fontSize, color = Hiit.TextMuted, fontFamily = HiitType.body(14).fontFamily)) { append(" bpm") }
                    },
                    style = HiitType.display(34),
                    color = Hiit.Text,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    when {
                        zone != null -> "Zone ${zone.number} · ${zone.label}"
                        hasWatch -> "Waiting for watch…"
                        else -> "No watch connected"
                    },
                    style = HiitType.body(12, FontWeight.SemiBold),
                    color = zone?.let { Color(it.color) } ?: Hiit.TextMuted,
                )
            }
            StatTile(Modifier.weight(1f)) {
                Text("Elapsed", style = HiitType.body(13), color = Hiit.TextMuted)
                Text(formatClock((st.elapsedMs / 1000).toInt()), style = HiitType.display(34), color = Hiit.Text, modifier = Modifier.padding(top = 4.dp))
                Text("${formatClockCeil(st.totalRemainingMs)} left", style = HiitType.body(12), color = Hiit.TextMuted)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(Modifier.weight(1f)) {
                Text("Steps", style = HiitType.body(13), color = Hiit.TextMuted)
                Text(formatCount(live?.steps), style = HiitType.display(28), color = Hiit.Text, modifier = Modifier.padding(top = 4.dp))
            }
            StatTile(Modifier.weight(1f)) {
                Text("Distance (est.)", style = HiitType.body(13), color = Hiit.TextMuted)
                Text(
                    buildAnnotatedString {
                        append(formatDistance(live?.distanceMeters, ui.settings.units))
                        withStyle(SpanStyle(fontSize = HiitType.body(14).fontSize, color = Hiit.TextMuted, fontFamily = HiitType.body(14).fontFamily)) {
                            append(" ${ui.settings.units.label()}")
                        }
                    },
                    style = HiitType.display(28),
                    color = Hiit.Text,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun StatTile(modifier: Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Hiit.Surface)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) { content() }
}

@Composable
private fun NextCard(next: IntervalStep?) {
    Row(
        Modifier
            .padding(start = 20.dp, end = 20.dp, top = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(next?.let { PhaseColors.tile(it.type) } ?: Hiit.Surface)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "NEXT",
            style = HiitType.body(12, FontWeight.Bold, letterSpacing = 1f),
            color = next?.let { PhaseColors.accent(it.type) } ?: Hiit.TextMuted,
        )
        Text(
            next?.name ?: "Finish — last interval",
            style = HiitType.body(15, FontWeight.SemiBold),
            color = Hiit.Text,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (next != null) {
            Text(formatClock(next.durationSec), style = HiitType.display(17, FontWeight.SemiBold), color = PhaseColors.accent(next.type))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Controls(
    paused: Boolean,
    onPrevious: () -> Unit,
    onToggle: () -> Unit,
    onSkip: () -> Unit,
    onEnd: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    Column(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 28.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundButton(HiitIcons.SkipPrevious, "Previous interval", 56, Hiit.ControlDark, Hiit.Text, onPrevious)
            Box(
                Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(Hiit.Text)
                    .combinedClickable(
                        onClickLabel = if (paused) "Resume" else "Pause",
                        onClick = onToggle,
                        onLongClickLabel = "End workout",
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onEnd()
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (paused) HiitIcons.Play else HiitIcons.Pause,
                    contentDescription = if (paused) "Resume" else "Pause",
                    tint = Hiit.Background,
                    modifier = Modifier.size(30.dp),
                )
            }
            RoundButton(HiitIcons.SkipNext, "Skip interval", 56, Hiit.ControlDark, Hiit.Text, onSkip)
        }
        Text("Hold pause to end workout", style = HiitType.body(12), color = Hiit.TextMuted, modifier = Modifier.padding(top = 14.dp))
    }
}

@Composable
private fun RoundButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, size: Int, bg: Color, fg: Color, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(size.dp).clip(CircleShape).background(bg),
    ) {
        Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(22.dp))
    }
}
