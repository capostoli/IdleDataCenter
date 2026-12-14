package com.idledatacenter.app.ui.theme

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
import com.idledatacenter.app.R

/** The lab is always dark: a server room at night, lit by status LEDs. */
object Palette {
    val Background = Color(0xFF0A0E1A)
    val Surface = Color(0xFF121829)
    val SurfaceHigh = Color(0xFF1B2440)
    val Outline = Color(0xFF27314F)
    val Disabled = Color(0xFF222B45)

    /** Parameters and progress. */
    val Teal = Color(0xFF4FE3C1)
    val TealDeep = Color(0xFF1C6E61)
    /** Anything that costs parameters. */
    val Amber = Color(0xFFFFC857)
    val AmberDeep = Color(0xFFFF8A3D)
    /** Citations and shipping models. */
    val Violet = Color(0xFFB69CFF)
    val Red = Color(0xFFFF6B7A)

    val Text = Color(0xFFE8ECF8)
    val TextDim = Color(0xFF8D97B5)
    val TextOnAccent = Color(0xFF0A0E1A)
}

private val LabColors = darkColorScheme(
    primary = Palette.Teal,
    onPrimary = Palette.TextOnAccent,
    secondary = Palette.Amber,
    onSecondary = Palette.TextOnAccent,
    tertiary = Palette.Violet,
    onTertiary = Palette.TextOnAccent,
    background = Palette.Background,
    onBackground = Palette.Text,
    surface = Palette.Surface,
    onSurface = Palette.Text,
    surfaceVariant = Palette.SurfaceHigh,
    onSurfaceVariant = Palette.TextDim,
    outline = Palette.Outline,
    error = Palette.Red,
    onError = Palette.TextOnAccent,
)

/** Space Grotesk (SIL Open Font License 1.1): a technical grotesque with real tabular figures. */
val SpaceGrotesk = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.space_grotesk, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.space_grotesk, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.space_grotesk, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
    // The font stops at 700; Black maps onto its heaviest cut.
    Font(R.font.space_grotesk, FontWeight.Black, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

private val LabTypography: Typography = Typography().let { base ->
    fun TextStyle.grotesk() = copy(fontFamily = SpaceGrotesk)
    base.copy(
        displayLarge = base.displayLarge.grotesk(),
        displayMedium = base.displayMedium.grotesk(),
        displaySmall = base.displaySmall.grotesk(),
        headlineLarge = base.headlineLarge.grotesk(),
        headlineMedium = base.headlineMedium.grotesk(),
        headlineSmall = base.headlineSmall.grotesk(),
        titleLarge = base.titleLarge.grotesk(),
        titleMedium = base.titleMedium.grotesk(),
        titleSmall = base.titleSmall.grotesk(),
        bodyLarge = base.bodyLarge.grotesk(),
        bodyMedium = base.bodyMedium.grotesk(),
        bodySmall = base.bodySmall.grotesk(),
        labelLarge = base.labelLarge.grotesk(),
        labelMedium = base.labelMedium.grotesk(),
        labelSmall = base.labelSmall.grotesk(),
    )
}

/** Fixed-width digits so counters do not jitter as they tick up. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

@Composable
fun IdleDataCenterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LabColors,
        typography = LabTypography,
        content = content,
    )
}
