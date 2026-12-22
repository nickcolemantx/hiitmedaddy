package com.hiitmedaddy.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.hiitmedaddy.app.R
import com.hiitmedaddy.core.model.PhaseType

/** Colours from the mockups: black background, orange = work, blue = rest. */
object Hiit {
    val Background = Color(0xFF0B0B0D)
    val Surface = Color(0xFF17171B)
    val SurfaceRaised = Color(0xFF1A1A1F)
    val Bar = Color(0xFF121215)
    val Border = Color(0xFF222228)
    val Divider = Color(0xFF1E1E23)
    val Outline = Color(0xFF3A3A42)
    val InputBorder = Color(0xFF2A2A31)
    val Control = Color(0xFF222228)
    val ControlDark = Color(0xFF1E1E23)

    val Text = Color(0xFFF4F4F5)
    val TextSoft = Color(0xFFD4D4D8)
    val TextMuted = Color(0xFFA1A1AA)
    val TextFaint = Color(0xFF8B8B94)
    val TextLight = Color(0xFFC4C4CC)

    val Orange = Color(0xFFFF7A1A)
    val OrangeLight = Color(0xFFFF8A33)
    val OrangeDeep = Color(0xFF3A1E0A)
    val OnOrange = Color(0xFF140A02)

    val Blue = Color(0xFF3BA3FF)
    val BlueLight = Color(0xFF5BB4FF)
    val BluePale = Color(0xFF8FCBFF)
    val BlueDeep = Color(0xFF0C2236)
    val OnBlue = Color(0xFF02101C)

    val Lavender = Color(0xFFC9B8FF)
    val LavenderDeep = Color(0xFF241E38)

    val Green = Color(0xFF5BD69B)
    val GreenLight = Color(0xFF6FE0A8)
    val GreenPale = Color(0xFF7EE2AE)
    val GreenDeep = Color(0xFF10261C)
    val GreenChip = Color(0xFF14201A)

    val Red = Color(0xFFFF5A5F)
    val Heart = Color(0xFFFF6B70)
    val RedDeep = Color(0xFF3A1214)
    val Yellow = Color(0xFFFFC24A)
}

/** Fixed per-phase colours, the same on phone, watch and history charts. */
object PhaseColors {
    /** Live-screen hero background. */
    fun hero(type: PhaseType?): Color = when (type) {
        PhaseType.WORK -> Hiit.Orange
        PhaseType.REST -> Hiit.Blue
        PhaseType.REST_BETWEEN_SETS -> Hiit.Lavender
        PhaseType.COOL_DOWN -> Hiit.Green
        PhaseType.PREPARE, null -> Hiit.TextLight
    }

    fun onHero(type: PhaseType?): Color = when (type) {
        PhaseType.WORK -> Hiit.OnOrange
        PhaseType.REST -> Hiit.OnBlue
        PhaseType.REST_BETWEEN_SETS -> Color(0xFF120A26)
        PhaseType.COOL_DOWN -> Color(0xFF04170D)
        PhaseType.PREPARE, null -> Hiit.Background
    }

    /** Icon tile background in the builder lists. */
    fun tile(type: PhaseType): Color = when (type) {
        PhaseType.WORK -> Hiit.OrangeDeep
        PhaseType.REST -> Hiit.BlueDeep
        PhaseType.REST_BETWEEN_SETS -> Hiit.LavenderDeep
        PhaseType.COOL_DOWN -> Hiit.GreenDeep
        PhaseType.PREPARE -> Hiit.Control
    }

    /** Icon tint, chart bars, accents. */
    fun accent(type: PhaseType): Color = when (type) {
        PhaseType.WORK -> Hiit.OrangeLight
        PhaseType.REST -> Hiit.BlueLight
        PhaseType.REST_BETWEEN_SETS -> Hiit.Lavender
        PhaseType.COOL_DOWN -> Hiit.GreenLight
        PhaseType.PREPARE -> Hiit.TextLight
    }

    /** Translucent band behind the HR chart. */
    fun band(type: PhaseType): Color = when (type) {
        PhaseType.WORK -> Hiit.Orange.copy(alpha = 0.24f)
        PhaseType.REST -> Hiit.Blue.copy(alpha = 0.20f)
        PhaseType.REST_BETWEEN_SETS -> Hiit.Lavender.copy(alpha = 0.18f)
        PhaseType.COOL_DOWN -> Hiit.Green.copy(alpha = 0.16f)
        PhaseType.PREPARE -> Hiit.TextMuted.copy(alpha = 0.12f)
    }
}

private fun variable(res: Int, weight: Int) =
    Font(res, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

val Inter = FontFamily(
    variable(R.font.inter, 400),
    variable(R.font.inter, 500),
    variable(R.font.inter, 600),
    variable(R.font.inter, 700),
    variable(R.font.inter, 800),
)

val SpaceGrotesk = FontFamily(
    variable(R.font.space_grotesk, 400),
    variable(R.font.space_grotesk, 500),
    variable(R.font.space_grotesk, 600),
    variable(R.font.space_grotesk, 700),
)

/** Display numbers and headings use Space Grotesk, everything else Inter. */
object HiitType {
    fun display(size: Int, weight: FontWeight = FontWeight.Bold, letterSpacing: Float = 0f) = TextStyle(
        fontFamily = SpaceGrotesk,
        fontWeight = weight,
        fontSize = size.sp,
        letterSpacing = letterSpacing.sp,
    )

    fun body(size: Int, weight: FontWeight = FontWeight.Normal, letterSpacing: Float = 0f) = TextStyle(
        fontFamily = Inter,
        fontWeight = weight,
        fontSize = size.sp,
        letterSpacing = letterSpacing.sp,
    )
}

private val colors = darkColorScheme(
    primary = Hiit.Orange,
    onPrimary = Hiit.OnOrange,
    secondary = Hiit.Blue,
    onSecondary = Hiit.OnBlue,
    tertiary = Hiit.Lavender,
    background = Hiit.Background,
    onBackground = Hiit.Text,
    surface = Hiit.Surface,
    onSurface = Hiit.Text,
    surfaceVariant = Hiit.SurfaceRaised,
    onSurfaceVariant = Hiit.TextMuted,
    surfaceContainer = Hiit.Surface,
    surfaceContainerHigh = Hiit.SurfaceRaised,
    surfaceContainerHighest = Hiit.Control,
    surfaceContainerLow = Hiit.Bar,
    outline = Hiit.Outline,
    outlineVariant = Hiit.Border,
    error = Hiit.Red,
    inverseSurface = Hiit.Text,
    inverseOnSurface = Hiit.Background,
)

private val base = Typography()

private val typography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = SpaceGrotesk),
    displayMedium = base.displayMedium.copy(fontFamily = SpaceGrotesk),
    displaySmall = base.displaySmall.copy(fontFamily = SpaceGrotesk),
    headlineLarge = base.headlineLarge.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
    headlineMedium = base.headlineMedium.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold),
    headlineSmall = base.headlineSmall.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.copy(fontFamily = Inter),
    bodyMedium = base.bodyMedium.copy(fontFamily = Inter),
    bodySmall = base.bodySmall.copy(fontFamily = Inter),
    labelLarge = base.labelLarge.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold),
    labelMedium = base.labelMedium.copy(fontFamily = Inter),
    labelSmall = base.labelSmall.copy(fontFamily = Inter),
)

@Composable
fun HiitTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
}
