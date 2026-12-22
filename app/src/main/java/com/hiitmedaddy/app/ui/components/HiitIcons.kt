package com.hiitmedaddy.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.hiitmedaddy.core.model.PhaseType

/** Icons drawn from the mockups' 24×24 SVG paths. Tint them with `Icon(tint = …)`. */
object HiitIcons {

    private fun stroke(name: String, vararg paths: String, width: Float = 2f): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach {
                addPath(
                    pathData = addPathNodes(it),
                    fill = null,
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = width,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    private fun fill(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach { addPath(pathData = addPathNodes(it), fill = SolidColor(Color.Black)) }
        }.build()

    val Settings by lazy {
        stroke(
            "settings",
            "M12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6z",
            "M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z",
        )
    }
    val Headphones by lazy {
        stroke("headphones", "M3 18v-6a9 9 0 0 1 18 0v6", "M21 19a2 2 0 0 1-2 2h-1v-6h3zM3 19a2 2 0 0 0 2 2h1v-6H3z")
    }
    val Play by lazy { fill("play", "M7 4.5v15a1 1 0 0 0 1.5.86l12-7.5a1 1 0 0 0 0-1.72l-12-7.5A1 1 0 0 0 7 4.5z") }
    val Pause by lazy { fill("pause", "M7 4h4v16H7zM13 4h4v16h-4z") }
    val SkipNext by lazy { fill("next", "M16 5h2v14h-2zM4 5.5v13a1 1 0 0 0 1.5.86L15 13.7a1 1 0 0 0 0-1.72L5.5 6.64A1 1 0 0 0 4 5.5z") }
    val SkipPrevious by lazy { fill("prev", "M6 5h2v14H6zM20 5.5v13a1 1 0 0 1-1.5.86L9 13.7a1 1 0 0 1 0-1.72l9.5-5.66A1 1 0 0 1 20 5.5z") }
    val Stop by lazy { fill("stop", "M7 6h10a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1z") }
    val Plus by lazy { stroke("plus", "M12 5v14M5 12h14", width = 2.5f) }
    val Close by lazy { stroke("close", "M6 6l12 12M18 6L6 18") }
    val Check by lazy { stroke("check", "M5 12l5 5L20 7", width = 2.5f) }
    val Eye by lazy { stroke("eye", "M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z", "M12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6z") }
    val Customize by lazy { stroke("customize", "M4 6h16M4 12h10M4 18h6") }
    val ChevronUp by lazy { stroke("up", "M6 15l6-6 6 6", width = 2.5f) }
    val ChevronDown by lazy { stroke("down", "M6 9l6 6 6-6", width = 2.5f) }
    val Back by lazy { stroke("back", "M15 18l-6-6 6-6", width = 2.2f) }
    val ScrollTop by lazy { stroke("top", "M5 4h14M12 20V9M7 13l5-5 5 5", width = 2.5f) }
    val More by lazy { fill("more", "M12 5.5a1.5 1.5 0 1 0 0 3 1.5 1.5 0 0 0 0-3zM12 10.5a1.5 1.5 0 1 0 0 3 1.5 1.5 0 0 0 0-3zM12 15.5a1.5 1.5 0 1 0 0 3 1.5 1.5 0 0 0 0-3z") }
    val Heart by lazy { fill("heart", "M12 21s-7.5-4.6-9.5-9.3C1 8.2 3.3 4.5 7 4.5c2 0 3.6 1.1 5 3 1.4-1.9 3-3 5-3 3.7 0 6 3.7 4.5 7.2C19.5 16.4 12 21 12 21z") }
    val Workouts by lazy { stroke("workouts", "M6.5 6.5l11 11M21 21l-1-1M3 3l1 1M18 22l4-4M2 6l4-4M3 10l7-7M14 21l7-7") }
    val History by lazy { stroke("history", "M3 12h4l3-8 4 16 3-8h4") }
    val Profile by lazy { stroke("profile", "M12 4a4 4 0 1 0 0 8 4 4 0 0 0 0-8z", "M4 21a8 8 0 0 1 16 0") }
    val Trash by lazy { stroke("trash", "M3 6h18M8 6V4h8v2M19 6l-1 14H6L5 6M10 11v6M14 11v6") }
    val Image by lazy { stroke("image", "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z", "M8.5 7a1.5 1.5 0 1 0 0 3 1.5 1.5 0 0 0 0-3z", "M21 15l-5-5L5 21") }
    val Camera by lazy { stroke("camera", "M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z", "M12 9a4 4 0 1 0 0 8 4 4 0 0 0 0-8z") }
    val Copy by lazy { stroke("copy", "M9 9h11v11H9z", "M5 15H4V4h11v1") }
    val Edit by lazy { stroke("edit", "M12 20h9M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z") }
    val Watch by lazy { stroke("watch", "M12 7a5 5 0 1 0 0 10 5 5 0 0 0 0-10z", "M12 9.5V12l1.5 1.5", "M9 7l.6-4h4.8l.6 4M9 17l.6 4h4.8l.6-4") }
    val Bell by lazy { stroke("bell", "M18 8a6 6 0 0 0-12 0c0 7-3 9-3 9h18s-3-2-3-9", "M13.7 21a2 2 0 0 1-3.4 0") }
    val Volume by lazy { stroke("volume", "M11 5L6 9H2v6h4l5 4z", "M15.5 8.5a5 5 0 0 1 0 7M19 5a10 10 0 0 1 0 14") }
    val Footsteps by lazy { stroke("steps", "M7 16c-2 0-3-1.5-3-4s1-6 3-6 3 3 3 5-1 5-3 5zM5 18h4", "M17 12c2 0 3-1.5 3-4s-1-6-3-6-3 3-3 5 1 5 3 5zM15 14h4") }
    val Timer by lazy { stroke("timer", "M12 8v4l2 2M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18z") }

    // Interval types (builder rows and custom-interval tiles)
    val Prepare by lazy { stroke("prepare", "M12 8v4l2 2M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18z") }
    val Work by lazy { stroke("work", "M13 2L4 14h7l-1 8 9-12h-7z") }
    val Rest by lazy { stroke("rest", "M18 8h1a4 4 0 0 1 0 8h-1M3 8h14v9a4 4 0 0 1-4 4H7a4 4 0 0 1-4-4z") }
    val RestBetweenSets by lazy { stroke("rbs", "M5 11V7a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2v4M3 11h18v5H3zM5 16v3M19 16v3") }
    val CoolDown by lazy { stroke("cooldown", "M12 2v20M4.9 4.9l14.2 14.2M2 12h20M4.9 19.1L19.1 4.9") }
    val Cycles by lazy { stroke("cycles", "M17 2l4 4-4 4M3 11V9a3 3 0 0 1 3-3h15M7 22l-4-4 4-4M21 13v2a3 3 0 0 1-3 3H3") }
    val Sets by lazy { stroke("sets", "M3 12a9 9 0 1 0 3-6.7L3 8M3 3v5h5") }

    fun forType(type: PhaseType): ImageVector = when (type) {
        PhaseType.PREPARE -> Prepare
        PhaseType.WORK -> Work
        PhaseType.REST -> Rest
        PhaseType.REST_BETWEEN_SETS -> RestBetweenSets
        PhaseType.COOL_DOWN -> CoolDown
    }
}
