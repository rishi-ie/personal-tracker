package app.mosaic.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.mosaic.core.Metric
import app.mosaic.core.ThemeMode
import app.mosaic.ui.resources.Res
import app.mosaic.ui.resources.mumbrane_sans_medium
import app.mosaic.ui.resources.mumbrane_sans_regular
import app.mosaic.ui.resources.mumbrane_sans_semibold
import org.jetbrains.compose.resources.Font

@Immutable
data class MosaicColors(
    val isDark: Boolean,
    val bg: Color,
    val card: Color,
    val raised: Color,
    val text: Color,
    val dim: Color,
    val faint: Color,
    val line: Color,
    val accent: Color,
    val onAccent: Color,
    val habits: Color,
    val water: Color,
    val food: Color,
    val sleep: Color,
    val weight: Color,
    val activity: Color,
    val bad: Color,
) {
    /** Heatmap cell colour for level 0..4. */
    fun heat(hue: Color, level: Int): Color = when (level) {
        0 -> raised
        1 -> lerp(raised, hue, 0.30f)
        2 -> lerp(raised, hue, 0.52f)
        3 -> lerp(raised, hue, 0.76f)
        else -> hue
    }

    fun of(metric: Metric): Color = when (metric) {
        Metric.Overall, is Metric.Goal -> accent
        Metric.Habits, is Metric.OneHabit -> habits
        Metric.Water -> water
        Metric.Food -> food
        Metric.Sleep -> sleep
        Metric.Weight -> weight
        Metric.Activity -> activity
    }
}

fun darkColors(accent: Color) = MosaicColors(
    isDark = true,
    bg = Color(0xFF000000),
    card = Color(0xFF0E0E10),
    raised = Color(0xFF1C1C1F),
    text = Color(0xFFF4F4F2),
    dim = Color(0xFFF4F4F2).copy(alpha = 0.60f),
    faint = Color(0xFFF4F4F2).copy(alpha = 0.32f),
    line = Color(0xFFFFFFFF).copy(alpha = 0.08f),
    accent = accent,
    onAccent = if (accent.luminanceApprox() > 0.5f) Color.Black else Color.White,
    habits = Color(0xFF5FD38D),
    water = Color(0xFF5AB8FF),
    food = Color(0xFFFFB547),
    sleep = Color(0xFF8C8CFF),
    weight = Color(0xFF4FD1C5),
    activity = Color(0xFFFF6B9A),
    bad = Color(0xFFFF6B6B),
)

fun lightColors(accent: Color): MosaicColors {
    // A very light accent (lime, white) would vanish on white, so darken it for light mode.
    val a = if (accent.luminanceApprox() > 0.7f) lerp(accent, Color.Black, 0.45f) else accent
    return MosaicColors(
        isDark = false,
        bg = Color(0xFFF6F6F4),
        card = Color(0xFFFFFFFF),
        raised = Color(0xFFEDEDEA),
        text = Color(0xFF111112),
        dim = Color(0xFF111112).copy(alpha = 0.58f),
        faint = Color(0xFF111112).copy(alpha = 0.30f),
        line = Color(0xFF000000).copy(alpha = 0.07f),
        accent = a,
        onAccent = if (a.luminanceApprox() > 0.5f) Color.Black else Color.White,
        habits = Color(0xFF2FA866),
        water = Color(0xFF2F8FDB),
        food = Color(0xFFD98A12),
        sleep = Color(0xFF6060E0),
        weight = Color(0xFF1FA99C),
        activity = Color(0xFFE0457A),
        bad = Color(0xFFE04848),
    )
}

private fun Color.luminanceApprox(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

@Immutable
data class MosaicType(
    val display: TextStyle,
    val number: TextStyle,
    val title: TextStyle,
    val headline: TextStyle,
    val body: TextStyle,
    val label: TextStyle,
    val caption: TextStyle,
    val sans: FontFamily,
)

@Composable
private fun rememberType(): MosaicType {
    val sans = FontFamily(
        Font(Res.font.mumbrane_sans_regular, FontWeight.Normal),
        Font(Res.font.mumbrane_sans_medium, FontWeight.Medium),
        Font(Res.font.mumbrane_sans_semibold, FontWeight.SemiBold),
    )
    val tnum = "tnum"
    return MosaicType(
        display = TextStyle(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = 52.sp, lineHeight = 56.sp, letterSpacing = (-2.0).sp, fontFeatureSettings = tnum),
        number = TextStyle(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 32.sp, letterSpacing = (-0.9).sp, fontFeatureSettings = tnum),
        title = TextStyle(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.9).sp),
        headline = TextStyle(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp),
        body = TextStyle(fontFamily = sans, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp),
        label = TextStyle(fontFamily = sans, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp, fontFeatureSettings = tnum),
        caption = TextStyle(fontFamily = sans, fontWeight = FontWeight.Normal, fontSize = 12.5.sp, lineHeight = 16.sp, fontFeatureSettings = tnum),
        sans = sans,
    )
}

val LocalColors = staticCompositionLocalOf { darkColors(Color(DefaultAccent)) }
val LocalType = staticCompositionLocalOf<MosaicType> { error("MosaicTheme missing") }
val LocalMotion = staticCompositionLocalOf { true }

object M {
    val c: MosaicColors @Composable get() = LocalColors.current
    val t: MosaicType @Composable get() = LocalType.current
    /** false when the user turned on "reduce motion". */
    val motion: Boolean @Composable get() = LocalMotion.current
}

@Composable
fun MosaicTheme(mode: ThemeMode, accent: Long, reduceMotion: Boolean, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val a = Color(accent)
    val colors = if (dark) darkColors(a) else lightColors(a)
    val type = rememberType()
    val scheme = if (dark) darkColorScheme(
        primary = colors.accent, onPrimary = colors.onAccent, background = colors.bg, onBackground = colors.text,
        surface = colors.card, onSurface = colors.text, surfaceVariant = colors.raised, onSurfaceVariant = colors.dim,
        surfaceContainerHigh = colors.card, surfaceContainerHighest = colors.raised, surfaceContainerLow = colors.card,
        surfaceContainer = colors.card, outline = colors.faint, secondaryContainer = colors.raised,
        onSecondaryContainer = colors.text, tertiaryContainer = colors.raised, primaryContainer = colors.raised,
        onPrimaryContainer = colors.text,
    ) else lightColorScheme(
        primary = colors.accent, onPrimary = colors.onAccent, background = colors.bg, onBackground = colors.text,
        surface = colors.card, onSurface = colors.text, surfaceVariant = colors.raised, onSurfaceVariant = colors.dim,
        surfaceContainerHigh = colors.card, surfaceContainerHighest = colors.raised, surfaceContainerLow = colors.card,
        surfaceContainer = colors.card, outline = colors.faint, secondaryContainer = colors.raised,
        onSecondaryContainer = colors.text, tertiaryContainer = colors.raised, primaryContainer = colors.raised,
        onPrimaryContainer = colors.text,
    )
    val m3Type = MaterialTheme.typography.let { t ->
        t.copy(
            bodyLarge = t.bodyLarge.copy(fontFamily = type.sans),
            bodyMedium = t.bodyMedium.copy(fontFamily = type.sans),
            bodySmall = t.bodySmall.copy(fontFamily = type.sans),
            labelLarge = t.labelLarge.copy(fontFamily = type.sans),
            labelMedium = t.labelMedium.copy(fontFamily = type.sans),
            labelSmall = t.labelSmall.copy(fontFamily = type.sans),
            titleLarge = t.titleLarge.copy(fontFamily = type.sans),
            titleMedium = t.titleMedium.copy(fontFamily = type.sans),
            headlineSmall = t.headlineSmall.copy(fontFamily = type.sans),
            displayLarge = t.displayLarge.copy(fontFamily = type.sans),
            displayMedium = t.displayMedium.copy(fontFamily = type.sans),
        )
    }
    CompositionLocalProvider(LocalColors provides colors, LocalType provides type, LocalMotion provides !reduceMotion) {
        MaterialTheme(colorScheme = scheme, typography = m3Type, content = content)
    }
}

const val DefaultAccent: Long = 0xFFFF6A3D

val Accents: List<Pair<String, Long>> = listOf(
    "Ember" to 0xFFFF6A3D,
    "Iris" to 0xFF7C7CFF,
    "Sky" to 0xFF5AB8FF,
    "Rose" to 0xFFFF5C8A,
    "Lime" to 0xFFC8F560,
    "White" to 0xFFF4F4F2,
)
