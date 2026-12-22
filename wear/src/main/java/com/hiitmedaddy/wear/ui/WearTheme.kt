package com.hiitmedaddy.wear.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme
import com.hiitmedaddy.core.model.PhaseType
import com.hiitmedaddy.wear.R

/** Same colours as the phone: black, orange = work, blue = rest. */
object W {
    val Black = Color(0xFF000000)
    val Text = Color(0xFFF4F4F5)
    val Muted = Color(0xFFA1A1AA)
    val Light = Color(0xFFC4C4CC)
    val Card = Color(0xFF1C1C21)
    val Control = Color(0xFF26262B)
    val Dot = Color(0xFF55555C)
    val Orange = Color(0xFFFF7A1A)
    val OrangeLight = Color(0xFFFF8A33)
    val OrangeDeep = Color(0xFF2A1608)
    val OnOrange = Color(0xFF140A02)
    val Blue = Color(0xFF3BA3FF)
    val BlueLight = Color(0xFF5BB4FF)
    val BlueDeep = Color(0xFF0A1C2C)
    val Lavender = Color(0xFFC9B8FF)
    val LavenderDeep = Color(0xFF1E1830)
    val Green = Color(0xFF5BD69B)
    val GreenPale = Color(0xFF7EE2AE)
    val GreenDeep = Color(0xFF0C1F16)
    val Heart = Color(0xFFFF6B70)
    val Red = Color(0xFFFF5A5F)
    val RedDeep = Color(0xFF3A1214)

    fun phase(type: PhaseType?): Color = when (type) {
        PhaseType.WORK -> Orange
        PhaseType.REST -> Blue
        PhaseType.REST_BETWEEN_SETS -> Lavender
        PhaseType.COOL_DOWN -> Green
        PhaseType.PREPARE, null -> Light
    }

    fun phaseLight(type: PhaseType?): Color = when (type) {
        PhaseType.WORK -> OrangeLight
        PhaseType.REST -> BlueLight
        PhaseType.REST_BETWEEN_SETS -> Lavender
        PhaseType.COOL_DOWN -> GreenPale
        PhaseType.PREPARE, null -> Light
    }

    fun phaseDeep(type: PhaseType?): Color = when (type) {
        PhaseType.WORK -> OrangeDeep
        PhaseType.REST -> BlueDeep
        PhaseType.REST_BETWEEN_SETS -> LavenderDeep
        PhaseType.COOL_DOWN -> GreenDeep
        PhaseType.PREPARE, null -> Control
    }
}

private fun variable(res: Int, weight: Int) =
    Font(res, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

val Inter = FontFamily(variable(R.font.inter, 400), variable(R.font.inter, 500), variable(R.font.inter, 600), variable(R.font.inter, 700), variable(R.font.inter, 800))
val SpaceGrotesk = FontFamily(variable(R.font.space_grotesk, 500), variable(R.font.space_grotesk, 600), variable(R.font.space_grotesk, 700))

fun display(size: Int, weight: FontWeight = FontWeight.Bold, spacing: Float = 0f) =
    TextStyle(fontFamily = SpaceGrotesk, fontWeight = weight, fontSize = size.sp, letterSpacing = spacing.sp)

fun body(size: Int, weight: FontWeight = FontWeight.Normal, spacing: Float = 0f) =
    TextStyle(fontFamily = Inter, fontWeight = weight, fontSize = size.sp, letterSpacing = spacing.sp)

@Composable
fun HiitWearTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ColorScheme(
            primary = W.Orange,
            onPrimary = W.OnOrange,
            primaryContainer = W.OrangeDeep,
            onPrimaryContainer = W.OrangeLight,
            secondary = W.Blue,
            background = W.Black,
            onBackground = W.Text,
            onSurface = W.Text,
            onSurfaceVariant = W.Muted,
            surfaceContainer = W.Card,
            surfaceContainerLow = W.Card,
            surfaceContainerHigh = W.Control,
            error = W.Red,
        ),
        content = content,
    )
}
