package app.vortex.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.vortex.core.TorrentState
import app.vortex.ui.theme.Brand
import app.vortex.ui.theme.LocalVortexColors
import app.vortex.ui.theme.MonoNumbers
import app.vortex.ui.theme.color
import app.vortex.ui.theme.label

/** Desenha a marca do Vortex (espiral + seta), a mesma geometria do ícone do app. */
private fun DrawScope.vortexMark(color: Color, rotation: Float) {
    val s = size.minDimension
    val c = Offset(size.width / 2, size.height / 2)
    val arcs = listOf(
        Triple(0.345f, 0.062f, 1f) to -100f,
        Triple(0.255f, 0.056f, 0.88f) to 20f,
        Triple(0.165f, 0.050f, 0.75f) to 140f,
    )
    arcs.forEachIndexed { i, (spec, start) ->
        val (r, w, alpha) = spec
        val radius = (r - w / 2) * s
        val spin = rotation * (1f + i * 0.35f)
        drawArc(
            color = color.copy(alpha = color.alpha * alpha),
            startAngle = start + spin,
            sweepAngle = 235f,
            useCenter = false,
            topLeft = Offset(c.x - radius, c.y - radius),
            size = Size(radius * 2, radius * 2),
            style = Stroke(width = w * s, cap = StrokeCap.Round),
        )
    }
    val w = 0.052f * s
    val top = c.y - 0.075f * s
    val bottom = c.y + 0.07f * s
    val head = 0.062f * s
    drawLine(color, Offset(c.x, top), Offset(c.x, bottom), w, StrokeCap.Round)
    drawLine(color, Offset(c.x - head, bottom - head), Offset(c.x, bottom), w, StrokeCap.Round)
    drawLine(color, Offset(c.x + head, bottom - head), Offset(c.x, bottom), w, StrokeCap.Round)
}

@Composable
fun VortexLogo(size: Dp, modifier: Modifier = Modifier, spinning: Boolean = false) {
    val rotation = if (spinning) {
        val t = rememberInfiniteTransition(label = "spin")
        t.animateFloat(0f, 360f, infiniteRepeatable(tween(6_000, easing = LinearEasing)), label = "rot").value
    } else {
        0f
    }
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.24f))
            .background(Brand.gradient),
    ) {
        Canvas(Modifier.matchParentSize()) { vortexMark(Color.White, rotation) }
    }
}

/** Marca sem fundo (para estados vazios e cartões). */
@Composable
fun VortexMark(size: Dp, color: Color, modifier: Modifier = Modifier, spinning: Boolean = false) {
    val rotation = if (spinning) {
        val t = rememberInfiniteTransition(label = "spin")
        t.animateFloat(0f, 360f, infiniteRepeatable(tween(8_000, easing = LinearEasing)), label = "rot").value
    } else {
        0f
    }
    Canvas(modifier.size(size)) { vortexMark(color, rotation) }
}

/** Barra de progresso com gradiente da marca e animação suave. */
@Composable
fun GradientProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
    state: TorrentState? = null,
    indeterminate: Boolean = false,
) {
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), tween(600), label = "progress")
    val track = LocalVortexColors.current.track
    val brush: Brush = when (state) {
        TorrentState.SEEDING, TorrentState.COMPLETED -> Brush.horizontalGradient(listOf(Brand.Green, Color(0xFF34D399)))
        TorrentState.PAUSED -> Brush.horizontalGradient(listOf(Brand.Amber, Color(0xFFFBBF24)))
        TorrentState.ERROR -> Brush.horizontalGradient(listOf(Brand.Red, Color(0xFFF87171)))
        TorrentState.QUEUED -> Brush.horizontalGradient(listOf(Brand.Slate, Color(0xFF94A3B8)))
        else -> Brand.progressGradient
    }
    val shimmer = if (indeterminate) {
        val t = rememberInfiniteTransition(label = "indet")
        t.animateFloat(-0.4f, 1.1f, infiniteRepeatable(tween(1_400, easing = LinearEasing), RepeatMode.Restart), label = "x").value
    } else {
        0f
    }
    Canvas(modifier.fillMaxWidth().height(height)) {
        val r = CornerRadius(size.height / 2, size.height / 2)
        drawRoundRect(track, cornerRadius = r)
        if (indeterminate) {
            val w = size.width * 0.35f
            val x = size.width * shimmer
            drawRoundRect(
                brush = brush,
                topLeft = Offset(x.coerceAtLeast(0f), 0f),
                size = Size((w + minOf(0f, x)).coerceIn(0f, size.width - x.coerceAtLeast(0f)), size.height),
                cornerRadius = r,
            )
        } else if (animated > 0f) {
            drawRoundRect(brush = brush, size = Size(maxOf(size.height, size.width * animated), size.height), cornerRadius = r)
        }
    }
}

/** Anel de progresso grande para a tela de detalhes. */
@Composable
fun ProgressRing(progress: Float, state: TorrentState, size: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), tween(700), label = "ring")
    val track = LocalVortexColors.current.track
    val colors = when (state) {
        TorrentState.SEEDING, TorrentState.COMPLETED -> listOf(Brand.Green, Color(0xFF34D399), Brand.Green)
        TorrentState.PAUSED -> listOf(Brand.Amber, Color(0xFFFBBF24), Brand.Amber)
        TorrentState.ERROR -> listOf(Brand.Red, Color(0xFFF87171), Brand.Red)
        else -> listOf(Brand.Violet, Brand.CyanLight, Brand.Violet)
    }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = this.size.minDimension * 0.085f
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            rotate(-90f) {
                drawArc(
                    brush = Brush.sweepGradient(colors),
                    startAngle = 0f,
                    sweepAngle = 360f * animated,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
        content()
    }
}

@Composable
fun StateChip(state: TorrentState, modifier: Modifier = Modifier) {
    val c = state.color()
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(c.copy(alpha = 0.14f))
            .padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(c))
        Spacer(Modifier.width(6.dp))
        Text(state.label(), style = MaterialTheme.typography.labelMedium, color = c, maxLines = 1)
    }
}

@Composable
fun Metric(icon: ImageVector, text: String, tint: Color, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(15.dp), tint = tint)
        Spacer(Modifier.width(4.dp))
        Text(
            text,
            style = MaterialTheme.typography.labelMedium.merge(MonoNumbers),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
fun VortexCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val v = LocalVortexColors.current
    Box(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(v.card)
            .border(1.dp, v.cardBorder, RoundedCornerShape(20.dp)),
    ) { content() }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier.padding(start = 4.dp, bottom = 8.dp, top = 4.dp),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, accent: Color? = null) {
    val v = LocalVortexColors.current
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = v.muted, maxLines = 1)
        Text(
            value,
            style = MaterialTheme.typography.titleSmall.merge(MonoNumbers),
            color = accent ?: MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
