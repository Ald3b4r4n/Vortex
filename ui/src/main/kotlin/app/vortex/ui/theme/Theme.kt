package app.vortex.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.vortex.core.TorrentState

object Brand {
    val Violet = Color(0xFF7C3AED)
    val VioletLight = Color(0xFFA78BFA)
    val Indigo = Color(0xFF4F46E5)
    val Cyan = Color(0xFF06B6D4)
    val CyanLight = Color(0xFF22D3EE)
    val Green = Color(0xFF10B981)
    val Amber = Color(0xFFF59E0B)
    val Red = Color(0xFFEF4444)
    val Slate = Color(0xFF64748B)

    val gradient = Brush.linearGradient(listOf(Violet, Indigo, Cyan))
    val progressGradient = Brush.horizontalGradient(listOf(Violet, Indigo, CyanLight))
}

@Immutable
data class VortexColors(
    val isDark: Boolean,
    val card: Color,
    val cardBorder: Color,
    val muted: Color,
    val track: Color,
    val heroText: Color,
)

val LocalVortexColors = staticCompositionLocalOf {
    VortexColors(true, Color.Black, Color.Black, Color.Gray, Color.DarkGray, Color.White)
}

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF8B5CF6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2E1B5E),
    onPrimaryContainer = Color(0xFFE9DDFF),
    secondary = Brand.CyanLight,
    onSecondary = Color(0xFF00222A),
    secondaryContainer = Color(0xFF0E3A45),
    onSecondaryContainer = Color(0xFFCFF7FF),
    tertiary = Color(0xFFF472B6),
    background = Color(0xFF0A0D18),
    onBackground = Color(0xFFE7E9F3),
    surface = Color(0xFF0F1322),
    onSurface = Color(0xFFE7E9F3),
    surfaceVariant = Color(0xFF1A2035),
    onSurfaceVariant = Color(0xFFA6ADC8),
    surfaceContainer = Color(0xFF141A2D),
    surfaceContainerHigh = Color(0xFF1A2138),
    surfaceContainerHighest = Color(0xFF222A44),
    outline = Color(0xFF3A4361),
    outlineVariant = Color(0xFF262E48),
    error = Color(0xFFF87171),
    onError = Color(0xFF2B0000),
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF6D28D9),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE4FF),
    onPrimaryContainer = Color(0xFF2A0C63),
    secondary = Color(0xFF0891B2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5F6FD),
    onSecondaryContainer = Color(0xFF003543),
    tertiary = Color(0xFFDB2777),
    background = Color(0xFFF4F5FB),
    onBackground = Color(0xFF151827),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF151827),
    surfaceVariant = Color(0xFFECEEF7),
    onSurfaceVariant = Color(0xFF555C78),
    surfaceContainer = Color(0xFFF0F1F8),
    surfaceContainerHigh = Color(0xFFE9EBF5),
    surfaceContainerHighest = Color(0xFFE2E5F1),
    outline = Color(0xFFC3C7DA),
    outlineVariant = Color(0xFFE0E3EF),
    error = Color(0xFFDC2626),
    onError = Color.White,
)

private val base = Typography()
private val VortexTypography = Typography(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    labelMedium = base.labelMedium.copy(fontWeight = FontWeight.Medium),
    bodySmall = base.bodySmall,
)

@Composable
fun VortexTheme(dark: Boolean, content: @Composable () -> Unit) {
    val scheme = if (dark) DarkScheme else LightScheme
    val extra = if (dark) {
        VortexColors(true, Color(0xFF121729), Color(0xFF20283F), Color(0xFF8F97B3), Color(0xFF232B45), Color.White)
    } else {
        VortexColors(false, Color.White, Color(0xFFE3E6F2), Color(0xFF6B7290), Color(0xFFE6E8F2), Color.White)
    }
    CompositionLocalProvider(LocalVortexColors provides extra) {
        MaterialTheme(colorScheme = scheme, typography = VortexTypography, content = content)
    }
}

fun TorrentState.color(): Color = when (this) {
    TorrentState.DOWNLOADING -> Brand.CyanLight
    TorrentState.METADATA, TorrentState.CHECKING -> Brand.VioletLight
    TorrentState.QUEUED -> Brand.Slate
    TorrentState.SEEDING, TorrentState.COMPLETED -> Brand.Green
    TorrentState.PAUSED -> Brand.Amber
    TorrentState.ERROR -> Brand.Red
}

fun TorrentState.label(): String = when (this) {
    TorrentState.METADATA -> "Buscando metadados"
    TorrentState.CHECKING -> "Verificando"
    TorrentState.QUEUED -> "Na fila"
    TorrentState.DOWNLOADING -> "Baixando"
    TorrentState.SEEDING -> "Semeando"
    TorrentState.COMPLETED -> "Concluído"
    TorrentState.PAUSED -> "Pausado"
    TorrentState.ERROR -> "Erro"
}

val MonoNumbers = TextStyle(fontFeatureSettings = "tnum")
