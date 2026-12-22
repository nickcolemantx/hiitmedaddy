package com.hiitmedaddy.wear.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TextButton
import com.hiitmedaddy.core.model.DistanceUnit
import com.hiitmedaddy.core.model.formatClock
import com.hiitmedaddy.core.model.formatCount
import com.hiitmedaddy.core.model.formatDistance
import com.hiitmedaddy.core.model.label
import com.hiitmedaddy.wear.workout.WatchSummary

/** A few icons from the mockups' 24×24 paths. */
object WearIcons {
    private fun fill(vararg paths: String) = ImageVector.Builder("i", 24.dp, 24.dp, 24f, 24f).apply {
        paths.forEach { addPath(pathData = addPathNodes(it), fill = SolidColor(Color.Black)) }
    }.build()

    val Play by lazy { fill("M7 4.5v15a1 1 0 0 0 1.5.86l12-7.5a1 1 0 0 0 0-1.72l-12-7.5A1 1 0 0 0 7 4.5z") }
    val Pause by lazy { fill("M7 4h4v16H7zM13 4h4v16h-4z") }
    val Next by lazy { fill("M16 5h2v14h-2zM4 5.5v13a1 1 0 0 0 1.5.86L15 13.7a1 1 0 0 0 0-1.72L5.5 6.64A1 1 0 0 0 4 5.5z") }
    val Previous by lazy { fill("M6 5h2v14H6zM20 5.5v13a1 1 0 0 1-1.5.86L9 13.7a1 1 0 0 1 0-1.72l9.5-5.66A1 1 0 0 1 20 5.5z") }
    val Stop by lazy { fill("M7 6h10a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1z") }
    val Heart by lazy { fill("M12 21s-7.5-4.6-9.5-9.3C1 8.2 3.3 4.5 7 4.5c2 0 3.6 1.1 5 3 1.4-1.9 3-3 5-3 3.7 0 6 3.7 4.5 7.2C19.5 16.4 12 21 12 21z") }
}

/** Watch: pick workout (synced from the phone). */
@Composable
fun PickerScreen(
    presets: List<WatchPresetItem>,
    phoneConnected: Boolean,
    workoutRunning: Boolean,
    onStart: (WatchPresetItem) -> Unit,
    onResume: () -> Unit,
) {
    val listState = rememberTransformingLazyColumnState()
    ScreenScaffold(scrollState = listState) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxSize().background(W.Black),
        ) {
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                    Text(
                        buildAnnotatedString {
                            append("Hiit Me ")
                            withStyle(SpanStyle(color = W.Orange)) { append("Up") }
                        },
                        style = display(16),
                        color = W.Text,
                    )
                    Text(
                        if (phoneConnected) "Phone connected" else "Phone not connected",
                        style = body(11),
                        color = if (phoneConnected) W.GreenPale else W.Muted,
                    )
                }
            }
            if (workoutRunning) {
                item {
                    Button(
                        onClick = onResume,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = W.Green, contentColor = W.Black),
                        label = { Text("Workout running", style = body(14, FontWeight.Bold)) },
                        secondaryLabel = { Text("Tap to return", style = body(11, FontWeight.SemiBold)) },
                    )
                }
            }
            items(presets.size) { i ->
                val item = presets[i]
                val first = i == 0
                Button(
                    onClick = { onStart(item) },
                    enabled = !workoutRunning,
                    modifier = Modifier.fillMaxWidth(),
                    colors = if (first) {
                        ButtonDefaults.buttonColors(containerColor = W.Orange, contentColor = W.OnOrange, secondaryContentColor = W.OnOrange, iconColor = W.OnOrange)
                    } else {
                        ButtonDefaults.buttonColors(containerColor = W.Card, contentColor = W.Text, secondaryContentColor = W.Muted)
                    },
                    icon = {
                        if (first) {
                            Icon(WearIcons.Play, contentDescription = null, modifier = Modifier.size(18.dp))
                        } else {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(Color(item.preset.accentColor)))
                        }
                    },
                    label = {
                        Text(item.preset.title, style = body(14, if (first) FontWeight.Bold else FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    secondaryLabel = { Text(item.meta, style = body(11, FontWeight.SemiBold), maxLines = 1) },
                )
            }
        }
    }
}

@Composable
fun SummaryScreen(summary: WatchSummary, units: DistanceUnit, onDone: () -> Unit) {
    val listState = rememberTransformingLazyColumnState()
    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            EdgeButton(onClick = onDone, colors = ButtonDefaults.buttonColors(containerColor = W.Orange, contentColor = W.OnOrange)) {
                Text("Done", style = body(14, FontWeight.Bold))
            }
        },
    ) { padding ->
        TransformingLazyColumn(state = listState, contentPadding = padding, modifier = Modifier.fillMaxSize()) {
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (summary.completed) "WORKOUT COMPLETE" else "WORKOUT ENDED",
                        style = body(11, FontWeight.Bold, spacing = 1.5f),
                        color = W.OrangeLight,
                    )
                    Text(summary.title, style = display(16), color = W.Text, textAlign = TextAlign.Center, maxLines = 2)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally), modifier = Modifier.fillMaxWidth()) {
                    Stat(formatClock((summary.activeMs / 1000).toInt()), "time")
                    Stat(summary.avgHr?.toString() ?: "–", "avg bpm", W.Heart)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally), modifier = Modifier.fillMaxWidth()) {
                    Stat(formatCount(summary.steps), "steps")
                    Stat(formatDistance(summary.distanceMeters, units), "${units.label()} (est.)")
                }
            }
            item {
                Text(
                    if (summary.sentToPhone) "Saved to your phone" else "Saves to your phone when it's connected",
                    style = body(11),
                    color = if (summary.sentToPhone) W.GreenPale else W.Muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String, color: Color = W.Text) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(72.dp)) {
        Text(value, style = display(20), color = color, maxLines = 1)
        Text(label, style = body(10), color = W.Muted, maxLines = 1)
    }
}

/** Explains the sensor permissions before asking. */
@Composable
fun PermissionScreen(onAllow: () -> Unit, onSkip: () -> Unit) {
    val listState = rememberTransformingLazyColumnState()
    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            EdgeButton(onClick = onAllow, colors = ButtonDefaults.buttonColors(containerColor = W.Orange, contentColor = W.OnOrange)) {
                Text("Allow", style = body(14, FontWeight.Bold))
            }
        },
    ) { padding ->
        TransformingLazyColumn(state = listState, contentPadding = padding, modifier = Modifier.fillMaxSize()) {
            item { Text("Sensors", style = display(16), color = W.Text, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
            item { Explain("Heart rate: shown live and charted over your intervals.") }
            item { Explain("Physical activity: counts steps to estimate distance. No GPS, no location.") }
            item { Explain("Notifications: keeps the workout on your watch face.") }
            item {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextButton(onClick = onSkip) { Text("Timer only", style = body(12), color = W.Muted) }
                }
            }
        }
    }
}

@Composable
private fun Explain(text: String) {
    Text(text, style = body(12), color = W.Light, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp))
}

/** The phone opened us to follow a workout and its start message hasn't arrived yet. */
@Composable
fun WaitingScreen(onCancel: () -> Unit) {
    ScreenScaffold {
        Column(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Canvas(Modifier.size(24.dp)) { drawCircle(W.Orange) }
            Spacer(Modifier.height(10.dp))
            Text("Starting from your phone…", style = body(13, FontWeight.SemiBold), color = W.Text, textAlign = TextAlign.Center)
            TextButton(onClick = onCancel) { Text("Cancel", style = body(12), color = W.Muted) }
        }
    }
}
