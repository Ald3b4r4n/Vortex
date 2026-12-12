package app.vortex.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vortex.core.TorrentState

object VortexColors {
    val Cyan = Color(0xFF22D3EE)
    val Violet = Color(0xFF7C5CFF)
    val Pink = Color(0xFFF472B6)
    val Green = Color(0xFF34D399)
    val Amber = Color(0xFFFBBF24)
    val Red = Color(0xFFF87171)
    val Slate = Color(0xFF94A3B8)
}

val VortexGradient: Brush = Brush.linearGradient(listOf(VortexColors.Cyan, VortexColors.Violet, VortexColors.Pink))
val VortexHorizontalGradient: Brush = Brush.horizontalGradient(listOf(VortexColors.Cyan, VortexColors.Violet))

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF8B6CFF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2C2163),
    onPrimaryContainer = Color(0xFFE4DCFF),
    secondary = VortexColors.Cyan,
    onSecondary = Color(0xFF00242B),
    secondaryContainer = Color(0xFF0E3A45),
    onSecondaryContainer = Color(0xFFC7F4FF),
    tertiary = VortexColors.Pink,
    background = Color(0xFF080B14),
    onBackground = Color(0xFFE6EAF2),
    surface = Color(0xFF0E1320),
    onSurface = Color(0xFFE6EAF2),
    surfaceVariant = Color(0xFF1A2133),
    onSurfaceVariant = Color(0xFF9AA5BD),
    surfaceContainerLowest = Color(0xFF070A12),
    surfaceContainerLow = Color(0xFF0D1220),
    surfaceContainer = Color(0xFF121827),
    surfaceContainerHigh = Color(0xFF182034),
    surfaceContainerHighest = Color(0xFF1F2840),
    outline = Color(0xFF2E3A55),
    outlineVariant = Color(0xFF222B42),
    error = VortexColors.Red,
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF5B3DF5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6E0FF),
    onPrimaryContainer = Color(0xFF1C0B6B),
    secondary = Color(0xFF0891B2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFF5FE),
    onSecondaryContainer = Color(0xFF003543),
    tertiary = Color(0xFFDB2777),
    background = Color(0xFFF4F6FB),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEAEEF6),
    onSurfaceVariant = Color(0xFF55607A),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8F9FD),
    surfaceContainer = Color(0xFFF1F3F9),
    surfaceContainerHigh = Color(0xFFEBEEF6),
    surfaceContainerHighest = Color(0xFFE4E8F2),
    outline = Color(0xFFCBD3E3),
    outlineVariant = Color(0xFFDDE3EE),
    error = Color(0xFFDC2626),
)

private val VortexTypography = Typography().let { t ->
    t.copy(
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = t.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

private val VortexShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val LocalIsDark = staticCompositionLocalOf { true }

@Composable
fun VortexTheme(themeMode: String, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val scheme: ColorScheme = if (dark) DarkScheme else LightScheme
    CompositionLocalProvider(LocalIsDark provides dark) {
        MaterialTheme(colorScheme = scheme, typography = VortexTypography, shapes = VortexShapes, content = content)
    }
}

fun stateColor(state: TorrentState): Color = when (state) {
    TorrentState.DOWNLOADING -> VortexColors.Cyan
    TorrentState.SEEDING, TorrentState.COMPLETED -> VortexColors.Green
    TorrentState.PAUSED -> VortexColors.Slate
    TorrentState.QUEUED -> VortexColors.Amber
    TorrentState.ERROR -> VortexColors.Red
    TorrentState.METADATA, TorrentState.CHECKING -> VortexColors.Violet
}

val MonoStyle = TextStyle(fontWeight = FontWeight.Medium)
