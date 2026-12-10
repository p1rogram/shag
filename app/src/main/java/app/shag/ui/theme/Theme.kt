package app.shag.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.shag.R

/** Цвета макета «Шаг»: графит + вольт-лайм. */
@Immutable
data class ShagColors(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val line: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val accentText: Color,
    val ring: Color,
    val ringTrack: Color,
    val tick: Color,
    val barMet: Color,
    val barIdle: Color,
    val barFuture: Color,
    val goalLine: Color,
    val cta: Color,
    val onCta: Color,
    val ctaIcon: Color,
    val chipBg: Color,
    val chipText: Color,
    val halo: Color,
    val stop: Color,
    val stopHalo: Color,
    val lane: Color,
    val navBg: Color,
)

val DarkShag = ShagColors(
    bg = Color(0xFF0E0F0C),
    surface = Color(0xFF181A15),
    surface2 = Color(0xFF22251E),
    line = Color(0xFF2E3228),
    text = Color(0xFFF2F4EC),
    muted = Color(0xFF9AA08F),
    accent = Color(0xFFC8F135),
    onAccent = Color(0xFF0E0F0C),
    accentText = Color(0xFFC8F135),
    ring = Color(0xFFC8F135),
    ringTrack = Color(0xFF1D201A),
    tick = Color(0xFF2E3228),
    barMet = Color(0xFF6E8520),
    barIdle = Color(0xFF3A3F33),
    barFuture = Color(0xFF22251E),
    goalLine = Color(0xFF4A4F43),
    cta = Color(0xFFC8F135),
    onCta = Color(0xFF0E0F0C),
    ctaIcon = Color(0xFF0E0F0C),
    chipBg = Color(0xFF22251E),
    chipText = Color(0xFFC8F135),
    halo = Color(0xFF1A1D14),
    stop = Color(0xFFFF7A3D),
    stopHalo = Color(0xFF2A1810),
    lane = Color(0xFF171913),
    navBg = Color(0xFF0E0F0C),
)

val LightShag = ShagColors(
    bg = Color(0xFFF3F4EF),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFE8EADF),
    line = Color(0xFFD9DCCF),
    text = Color(0xFF121410),
    muted = Color(0xFF5E6456),
    accent = Color(0xFFC8F135),
    onAccent = Color(0xFF121410),
    accentText = Color(0xFF3A5000),
    ring = Color(0xFF9BC21A),
    ringTrack = Color(0xFFE4E6DC),
    tick = Color(0xFFC9CDBE),
    barMet = Color(0xFFC4DB7A),
    barIdle = Color(0xFFD9DCCF),
    barFuture = Color(0xFFECEEE5),
    goalLine = Color(0xFFB5BAA8),
    cta = Color(0xFF121410),
    onCta = Color(0xFFF3F4EF),
    ctaIcon = Color(0xFFC8F135),
    chipBg = Color(0xFFE4F5B0),
    chipText = Color(0xFF3A5000),
    halo = Color(0xFFE4F5B0),
    stop = Color(0xFFF2602A),
    stopHalo = Color(0xFFFBE1D6),
    lane = Color(0xFFE9EBE3),
    navBg = Color(0xFFFFFFFF),
)

val Unbounded = FontFamily(
    Font(R.font.unbounded_medium, FontWeight.Medium),
    Font(R.font.unbounded_bold, FontWeight.Bold),
    Font(R.font.unbounded_extrabold, FontWeight.ExtraBold),
)

val Golos = FontFamily(
    Font(R.font.golos_regular, FontWeight.Normal),
    Font(R.font.golos_medium, FontWeight.Medium),
    Font(R.font.golos_semibold, FontWeight.SemiBold),
)

private fun TextStyle.golos() = copy(fontFamily = Golos)

private val ShagTypography = Typography().run {
    Typography(
        displayLarge = displayLarge.golos(), displayMedium = displayMedium.golos(), displaySmall = displaySmall.golos(),
        headlineLarge = headlineLarge.golos(), headlineMedium = headlineMedium.golos(), headlineSmall = headlineSmall.golos(),
        titleLarge = titleLarge.golos(), titleMedium = titleMedium.golos(), titleSmall = titleSmall.golos(),
        bodyLarge = bodyLarge.golos(), bodyMedium = bodyMedium.golos(), bodySmall = bodySmall.golos(),
        labelLarge = labelLarge.golos(), labelMedium = labelMedium.golos(), labelSmall = labelSmall.golos(),
    )
}

val LocalShagColors = staticCompositionLocalOf { DarkShag }

object Shag {
    val colors: ShagColors
        @Composable get() = LocalShagColors.current
}

@Composable
fun ShagTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val c = if (dark) DarkShag else LightShag
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.accent, onPrimary = c.onAccent, background = c.bg, onBackground = c.text,
            surface = c.surface, onSurface = c.text, onSurfaceVariant = c.muted, outline = c.line,
            surfaceContainerHigh = c.surface, surfaceContainerHighest = c.surface2,
        )
    } else {
        lightColorScheme(
            primary = c.text, onPrimary = c.bg, background = c.bg, onBackground = c.text,
            surface = c.surface, onSurface = c.text, onSurfaceVariant = c.muted, outline = c.line,
            surfaceContainerHigh = c.surface, surfaceContainerHighest = c.surface2,
        )
    }
    CompositionLocalProvider(LocalShagColors provides c) {
        MaterialTheme(colorScheme = scheme, typography = ShagTypography, content = content)
    }
}
