package com.hiitmedaddy.app.ui.detail

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hiitmedaddy.app.ui.theme.Hiit
import com.hiitmedaddy.app.ui.theme.HiitType
import com.hiitmedaddy.app.ui.theme.PhaseColors
import com.hiitmedaddy.core.model.HrSample
import com.hiitmedaddy.core.model.MAX_SAMPLE_GAP_MS
import com.hiitmedaddy.core.model.PhaseSegment
import com.hiitmedaddy.core.model.formatClock
import com.hiitmedaddy.core.model.hrSummary
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Heart rate over time with each performed interval drawn as a coloured band behind the line
 * (work = warm, rest = cool). Gaps longer than [MAX_SAMPLE_GAP_MS] break the line.
 */
@Composable
fun HrChart(
    segments: List<PhaseSegment>,
    samples: List<HrSample>,
    startMs: Long,
    endMs: Long,
    modifier: Modifier = Modifier,
    height: Dp = 180.dp,
) {
    val range = remember(samples) { yRange(samples) }
    val span = (endMs - startMs).coerceAtLeast(1)
    val summary = remember(samples) { samples.hrSummary() }
    Column(modifier) {
        Row {
            Column(
                Modifier.width(28.dp).height(height),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                listOf(range.last, (range.first + range.last) / 2, range.first).forEach {
                    Text("$it", style = HiitType.body(11), color = Hiit.TextMuted, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth().padding(end = 4.dp))
                }
            }
            Box(
                Modifier
                    .weight(1f)
                    .height(height)
                    .clip(RoundedCornerShape(8.dp))
                    .semantics {
                        contentDescription = if (summary.avg != null) {
                            "Heart rate chart. Average ${summary.avg} bpm, max ${summary.max} bpm, over ${segments.size} intervals."
                        } else "Interval chart. No heart-rate data."
                    },
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    fun x(t: Long) = ((t - startMs).toFloat() / span) * size.width
                    fun y(bpm: Int) = size.height * (1f - (bpm - range.first).toFloat() / (range.last - range.first))

                    // Interval bands
                    segments.forEach { seg ->
                        val x0 = x(seg.startMs).coerceIn(0f, size.width)
                        val x1 = x(seg.endMs).coerceIn(0f, size.width)
                        if (x1 > x0) drawRect(PhaseColors.band(seg.type), Offset(x0, 0f), Size(x1 - x0, size.height))
                    }
                    // Grid
                    val grid = Hiit.TextMuted.copy(alpha = 0.15f)
                    listOf(0f, 0.5f, 1f).forEach { f ->
                        val yy = size.height * f
                        drawLine(grid, Offset(0f, yy), Offset(size.width, yy), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                    }
                    // HR line
                    if (samples.size >= 2) {
                        val path = Path()
                        var previous: HrSample? = null
                        samples.sortedBy { it.timestampMs }.forEach { s ->
                            val px = x(s.timestampMs)
                            val py = y(s.bpm.coerceIn(range.first, range.last))
                            val p = previous
                            if (p == null || s.timestampMs - p.timestampMs > MAX_SAMPLE_GAP_MS) path.moveTo(px, py) else path.lineTo(px, py)
                            previous = s
                        }
                        drawPath(path, Hiit.Text, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
                if (samples.isEmpty()) {
                    Text(
                        "No heart-rate data",
                        style = HiitType.body(13),
                        color = Hiit.TextMuted,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 28.dp, top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            val totalSec = (span / 1000).toInt()
            (0..4).forEach { i -> Text(formatClock(totalSec * i / 4), style = HiitType.body(11), color = Hiit.TextMuted) }
        }
    }
}

/** Y axis from the data, rounded to 20 bpm, at least 100–180 like the mockup. */
private fun yRange(samples: List<HrSample>): IntRange {
    if (samples.isEmpty()) return 100..180
    val lo = minOf(100, samples.minOf { it.bpm } - 5)
    val hi = maxOf(180, samples.maxOf { it.bpm } + 5)
    val low = (floor(lo / 20.0) * 20).toInt().coerceAtLeast(40)
    var high = (ceil(hi / 20.0) * 20).toInt()
    if ((high - low) % 40 != 0) high += 20 // keep the middle label on a round number
    return low..high
}
