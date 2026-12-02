package app.maximus.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.maximus.R

@Composable
fun Hairline(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier, color = MaterialTheme.colorScheme.outlineVariant)
}

/** Keeps existing callers of the old divider working with the current theme. */
@Deprecated("Use Hairline for section dividers.", ReplaceWith("Hairline(modifier)"))
@Suppress("UNUSED_PARAMETER")
@Composable
fun SteelRule(modifier: Modifier = Modifier, lozenge: Boolean = true) {
    Hairline(modifier)
}

enum class Glyph { BACK, GEAR, PULSE, LOCK, PLUS, CHEVRON_LEFT, CHEVRON_RIGHT, STAR, STAR_FILLED, EYE, COPY, SHIELD, SEND, STOP, HISTORY, TRASH, REFRESH, PIN, CHIP,
    TODAY, CALENDAR, BOWL, BOOK, BAG, CHECK, BARBELL, CALCULATOR, FLASK, DICE
}

/** Small line icons drawn on a 24-unit grid (no icon library needed). */
@Composable
fun GlyphIcon(glyph: Glyph, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.onSurface, size: Dp = 22.dp) {
    Canvas(modifier = modifier.size(size)) {
        val u = this.size.minDimension / 24f
        val stroke = Stroke(width = 1.7f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(vararg pts: Float, closed: Boolean = false) = Path().apply {
            moveTo(pts[0] * u, pts[1] * u)
            var i = 2
            while (i < pts.size) { lineTo(pts[i] * u, pts[i + 1] * u); i += 2 }
            if (closed) close()
        }
        when (glyph) {
            Glyph.BACK, Glyph.CHEVRON_LEFT -> drawPath(p(15f, 5f, 8f, 12f, 15f, 19f), tint, style = stroke)
            Glyph.CHEVRON_RIGHT -> drawPath(p(9f, 5f, 16f, 12f, 9f, 19f), tint, style = stroke)
            Glyph.PLUS -> { drawPath(p(12f, 5f, 12f, 19f), tint, style = stroke); drawPath(p(5f, 12f, 19f, 12f), tint, style = stroke) }
            Glyph.PULSE -> drawPath(p(3f, 13f, 7.5f, 13f, 10f, 6f, 14f, 18f, 16.5f, 11f, 21f, 11f), tint, style = stroke)
            Glyph.TODAY -> {
                drawCircle(tint, 9f * u, Offset(12f * u, 12f * u), style = stroke)
                drawCircle(tint, 4f * u, Offset(12f * u, 12f * u), style = stroke)
            }
            Glyph.CALENDAR -> {
                drawPath(p(3f, 6f, 21f, 6f, 21f, 21f, 3f, 21f, closed = true), tint, style = stroke)
                drawPath(p(3f, 10f, 21f, 10f), tint, style = stroke)
                drawPath(p(8f, 3f, 8f, 8f), tint, style = stroke)
                drawPath(p(16f, 3f, 16f, 8f), tint, style = stroke)
            }
            Glyph.BOWL -> {
                drawPath(Path().apply {
                    moveTo(3f * u, 11f * u); lineTo(21f * u, 11f * u)
                    cubicTo(20f * u, 21f * u, 4f * u, 21f * u, 3f * u, 11f * u)
                }, tint, style = stroke)
                drawPath(p(9f, 21f, 15f, 21f), tint, style = stroke)
                drawPath(p(9f, 7f, 11f, 3f), tint, style = stroke)
                drawPath(p(14f, 7f, 16f, 3f), tint, style = stroke)
            }
            Glyph.BOOK -> {
                drawPath(p(5f, 3f, 20f, 3f, 20f, 21f, 5f, 21f, closed = true), tint, style = stroke)
                drawPath(p(9f, 8f, 16f, 8f), tint, style = stroke)
                drawPath(p(9f, 13f, 16f, 13f), tint, style = stroke)
            }
            Glyph.BAG -> {
                drawPath(p(5f, 8f, 19f, 8f, 21f, 21f, 3f, 21f, closed = true), tint, style = stroke)
                drawPath(Path().apply {
                    moveTo(9f * u, 10f * u); lineTo(9f * u, 6f * u)
                    cubicTo(9f * u, 2f * u, 15f * u, 2f * u, 15f * u, 6f * u)
                    lineTo(15f * u, 10f * u)
                }, tint, style = stroke)
            }
            Glyph.CHECK -> drawPath(p(4f, 12f, 9f, 17f, 20f, 6f), tint, style = stroke)
            Glyph.BARBELL -> {
                drawPath(p(2f, 12f, 22f, 12f), tint, style = stroke)
                for (x in listOf(5f, 8f, 16f, 19f)) drawPath(p(x, 7f, x, 17f), tint, style = stroke)
            }
            Glyph.CALCULATOR -> {
                drawPath(p(5f, 3f, 19f, 3f, 19f, 21f, 5f, 21f, closed = true), tint, style = stroke)
                drawPath(p(8f, 8f, 16f, 8f), tint, style = stroke)
                for (x in listOf(9f, 15f)) for (y in listOf(13f, 17f)) {
                    drawCircle(tint, 0.9f * u, Offset(x * u, y * u))
                }
            }
            Glyph.FLASK -> {
                drawPath(p(9f, 3f, 15f, 3f), tint, style = stroke)
                drawPath(p(10f, 3f, 10f, 10f, 4f, 20f, 20f, 20f, 14f, 10f, 14f, 3f), tint, style = stroke)
                drawPath(p(7f, 15f, 17f, 15f), tint, style = stroke)
            }
            Glyph.DICE -> {
                drawRoundRect(
                    tint, Offset(4f * u, 4f * u), androidx.compose.ui.geometry.Size(16f * u, 16f * u),
                    androidx.compose.ui.geometry.CornerRadius(3f * u), style = stroke
                )
                for (point in listOf(8f to 8f, 12f to 12f, 16f to 16f)) {
                    drawCircle(tint, 1f * u, Offset(point.first * u, point.second * u))
                }
            }
            Glyph.GEAR -> {
                drawCircle(tint, radius = 3.2f * u, center = Offset(12f * u, 12f * u), style = stroke)
                for (k in 0 until 8) {
                    val a = Math.toRadians(k * 45.0)
                    val c = Math.cos(a).toFloat(); val s = Math.sin(a).toFloat()
                    drawLine(tint, Offset((12f + 6.2f * c) * u, (12f + 6.2f * s) * u), Offset((12f + 8.6f * c) * u, (12f + 8.6f * s) * u), strokeWidth = 2.2f * u, cap = StrokeCap.Round)
                }
                drawCircle(tint, radius = 6.2f * u, center = Offset(12f * u, 12f * u), style = stroke)
            }
            Glyph.LOCK -> {
                drawPath(p(6f, 11f, 18f, 11f, 18f, 20f, 6f, 20f, closed = true), tint, style = stroke)
                drawPath(Path().apply {
                    moveTo(8.5f * u, 11f * u); lineTo(8.5f * u, 8f * u)
                    cubicTo(8.5f * u, 3.5f * u, 15.5f * u, 3.5f * u, 15.5f * u, 8f * u); lineTo(15.5f * u, 11f * u)
                }, tint, style = stroke)
            }
            Glyph.STAR, Glyph.STAR_FILLED -> {
                val pts = FloatArray(20)
                for (k in 0 until 10) {
                    val r = if (k % 2 == 0) 8.5f else 3.6f
                    val a = Math.toRadians(-90.0 + k * 36.0)
                    pts[2 * k] = 12f + r * Math.cos(a).toFloat(); pts[2 * k + 1] = 12.5f + r * Math.sin(a).toFloat()
                }
                val path = p(*pts, closed = true)
                if (glyph == Glyph.STAR_FILLED) drawPath(path, tint) else drawPath(path, tint, style = stroke)
            }
            Glyph.EYE -> {
                drawPath(Path().apply {
                    moveTo(2.5f * u, 12f * u); cubicTo(7f * u, 5f * u, 17f * u, 5f * u, 21.5f * u, 12f * u)
                    cubicTo(17f * u, 19f * u, 7f * u, 19f * u, 2.5f * u, 12f * u); close()
                }, tint, style = stroke)
                drawCircle(tint, radius = 2.8f * u, center = Offset(12f * u, 12f * u), style = stroke)
            }
            Glyph.SHIELD -> {
                // Heater shield: flat chief, sides curving to a point; a pale (vertical band) as charge.
                val shield = Path().apply {
                    moveTo(4f * u, 3f * u); lineTo(20f * u, 3f * u); lineTo(20f * u, 11f * u)
                    cubicTo(20f * u, 16.5f * u, 16.5f * u, 20f * u, 12f * u, 22f * u)
                    cubicTo(7.5f * u, 20f * u, 4f * u, 16.5f * u, 4f * u, 11f * u); close()
                }
                drawPath(shield, tint, style = stroke)
                drawLine(tint, Offset(12f * u, 3.5f * u), Offset(12f * u, 21.3f * u), strokeWidth = 1.7f * u)
                drawLine(tint, Offset(4.5f * u, 9f * u), Offset(19.5f * u, 9f * u), strokeWidth = 1.7f * u)
            }
            Glyph.COPY -> {
                drawPath(p(8f, 8f, 19f, 8f, 19f, 20f, 8f, 20f, closed = true), tint, style = stroke)
                drawPath(p(5f, 16f, 5f, 4f, 15f, 4f), tint, style = stroke)
            }
            Glyph.SEND -> {
                // Lance head pointing up: the send action of the chat.
                drawPath(p(12f, 3f, 18.5f, 12f, 14f, 12f, 14f, 21f, 10f, 21f, 10f, 12f, 5.5f, 12f, closed = true), tint)
            }
            Glyph.STOP -> drawRoundRect(tint, topLeft = Offset(6.5f * u, 6.5f * u), size = androidx.compose.ui.geometry.Size(11f * u, 11f * u),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.2f * u))
            Glyph.HISTORY -> {
                drawPath(p(4f, 7f, 20f, 7f), tint, style = stroke)
                drawPath(p(4f, 12f, 20f, 12f), tint, style = stroke)
                drawPath(p(4f, 17f, 14f, 17f), tint, style = stroke)
            }
            Glyph.TRASH -> {
                drawPath(p(4.5f, 6.5f, 19.5f, 6.5f), tint, style = stroke)
                drawPath(p(9.5f, 6.5f, 9.5f, 4f, 14.5f, 4f, 14.5f, 6.5f), tint, style = stroke)
                drawPath(p(6.5f, 6.5f, 7.5f, 20f, 16.5f, 20f, 17.5f, 6.5f), tint, style = stroke)
            }
            Glyph.REFRESH -> {
                drawArc(tint, startAngle = -60f, sweepAngle = 290f, useCenter = false, topLeft = Offset(5f * u, 5f * u),
                    size = androidx.compose.ui.geometry.Size(14f * u, 14f * u), style = stroke)
                drawPath(p(15.5f, 3.5f, 16.5f, 7.6f, 12.4f, 8.4f), tint, style = stroke)
            }
            Glyph.PIN -> {
                drawPath(p(9f, 4f, 15f, 4f, 14f, 10f, 17f, 13.5f, 7f, 13.5f, 10f, 10f, closed = true), tint, style = stroke)
                drawPath(p(12f, 13.5f, 12f, 20.5f), tint, style = stroke)
            }
            Glyph.CHIP -> {
                drawPath(p(7f, 7f, 17f, 7f, 17f, 17f, 7f, 17f, closed = true), tint, style = stroke)
                drawPath(p(10f, 10f, 14f, 10f, 14f, 14f, 10f, 14f, closed = true), tint)
                for (k in 0 until 3) {
                    val o = 9.5f + 2.5f * k
                    drawPath(p(o, 3.5f, o, 7f), tint, style = stroke); drawPath(p(o, 17f, o, 20.5f), tint, style = stroke)
                    drawPath(p(3.5f, o, 7f, o), tint, style = stroke); drawPath(p(17f, o, 20.5f, o), tint, style = stroke)
                }
            }
        }
    }
}

@Composable
fun GlyphButton(glyph: Glyph, description: String, onClick: () -> Unit, tint: Color = MaterialTheme.colorScheme.onSurface, enabled: Boolean = true) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.semantics { contentDescription = description }) {
        GlyphIcon(glyph, tint = if (enabled) tint else tint.copy(alpha = 0.38f))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaximusTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    onTitleClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Column {
        TopAppBar(
            title = {
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = if (onTitleClick != null) Modifier.clickable(onClick = onTitleClick) else Modifier
                )
            },
            navigationIcon = {
                if (onBack != null) GlyphButton(Glyph.BACK, stringResource(R.string.nav_back), onBack, tint = MaterialTheme.colorScheme.primary)
            },
            actions = actions,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                titleContentColor = MaterialTheme.colorScheme.primary
            )
        )
        Hairline()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlateCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier.fillMaxWidth(), colors = colors, border = border) { content() }
    } else {
        Card(modifier = modifier.fillMaxWidth(), colors = colors, border = border) { content() }
    }
}

@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
