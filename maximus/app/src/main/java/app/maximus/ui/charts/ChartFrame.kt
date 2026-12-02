package app.maximus.ui.charts

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.maximus.R
import kotlin.math.hypot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Tap target in untransformed canvas pixels. Bars and heatmap cells respond across their full area. */
data class HitPoint(val x: Float, val y: Float, val label: String, val bounds: Rect? = null) {
    fun distanceTo(point: Offset): Float {
        val area = bounds ?: return hypot(x - point.x, y - point.y)
        return hypot(
            maxOf(area.left - point.x, point.x - area.right, 0f),
            maxOf(area.top - point.y, point.y - area.bottom, 0f)
        )
    }
}

class HitRegistry {
    val points = ArrayList<HitPoint>()
    fun add(x: Float, y: Float, label: String) { points += HitPoint(x, y, label) }
    fun addArea(bounds: Rect, label: String) { points += HitPoint(bounds.center.x, bounds.top, label, bounds) }
}

data class ChartColors(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val onSurface: Color,
    val grid: Color,
    val band: Color,
    val canvas: Color
)

enum class ChartKey { POINT, LINE, RECORD, FORECAST, TARGET, BAND, RING }

data class ChartLegend(val label: String, val key: ChartKey)

/** Interactive chart with tap details, pinch zoom and a PNG export of the full plot. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChartFrame(
    title: String,
    exportFileName: String,
    modifier: Modifier = Modifier,
    height: Dp = 240.dp,
    subtitle: String? = null,
    legend: List<ChartLegend> = emptyList(),
    dataKey: Any? = null,
    onDraw: DrawScope.(HitRegistry, TextMeasurer, ChartColors) -> Unit
) {
    val layer = rememberGraphicsLayer()
    val measurer = rememberTextMeasurer()
    val scheme = MaterialTheme.colorScheme
    val colors = ChartColors(
        primary = scheme.primary,
        secondary = Color(0xFF9BBBDC),
        tertiary = Color(0xFFBDD3AC),
        onSurface = scheme.onSurfaceVariant,
        grid = scheme.onSurface.copy(alpha = 0.13f),
        band = Color(0xFF9BBBDC).copy(alpha = 0.23f),
        canvas = scheme.surfaceContainerLowest
    )
    val hits = remember { HitRegistry() }
    var scale by remember(title, dataKey) { mutableFloatStateOf(1f) }
    var offset by remember(title, dataKey) { mutableStateOf(Offset.Zero) }
    var selected by remember(title, dataKey) { mutableStateOf<HitPoint?>(null) }
    var exportFailed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val tapRadiusPx = with(LocalDensity.current) { 26.dp.toPx() }
    val filename = exportFileName.removeSuffix(".png") + ".png"

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null) {
            scope.launch {
                exportFailed = false
                try {
                    val bitmap = layer.toImageBitmap().asAndroidBitmap()
                    exportFailed = withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri, "wt")?.use {
                            !bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                        } ?: true
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    exportFailed = true
                }
            }
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
        border = BorderStroke(1.dp, scheme.outlineVariant)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                TextButton(onClick = { exporter.launch(filename) }) { Text(stringResource(R.string.chart_export_png)) }
            }

            Box(
                Modifier.fillMaxWidth().height(height).clip(MaterialTheme.shapes.medium).clipToBounds()
                    .pointerInput(title, dataKey) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                val fingers = event.changes.count { it.pressed }
                                if (fingers >= 2 || scale > 1f) {
                                    val newScale = (scale * event.calculateZoom()).coerceIn(1f, 10f)
                                    val centroid = event.calculateCentroid(useCurrent = false)
                                    val anchor = if (centroid.x.isFinite() && centroid.y.isFinite()) centroid else Offset.Zero
                                    val raw = anchor - (anchor - offset) * (newScale / scale) + event.calculatePan()
                                    val w = size.width.toFloat()
                                    val h = size.height.toFloat()
                                    offset = Offset(raw.x.coerceIn(w - w * newScale, 0f), raw.y.coerceIn(h - h * newScale, 0f))
                                    scale = newScale
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                    .pointerInput(title, dataKey, tapRadiusPx) {
                        detectTapGestures { tap ->
                            val point = (tap - offset) / scale
                            selected = hits.points.minByOrNull { it.distanceTo(point) }
                                ?.takeIf { it.distanceTo(point) <= tapRadiusPx / scale }
                        }
                    }
            ) {
                Canvas(
                    modifier = Modifier.fillMaxSize()
                        .drawWithContent {
                            layer.record { this@drawWithContent.drawContent() }
                            drawLayer(layer)
                        }
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                            transformOrigin = TransformOrigin(0f, 0f)
                        }
                ) {
                    hits.points.clear()
                    drawRect(colors.canvas)
                    onDraw(hits, measurer, colors)
                }
                val hit = selected
                if (hit != null) {
                    Canvas(Modifier.fillMaxSize()) {
                        val match = hits.points.firstOrNull { it.label == hit.label && it.x == hit.x && it.y == hit.y }
                        if (match != null) {
                            val point = Offset(match.x, match.y) * scale + offset
                            drawCircle(colors.canvas, 6.dp.toPx(), point)
                            drawCircle(colors.primary, 5.dp.toPx(), point, style = Stroke(width = 1.5.dp.toPx()))
                        }
                    }
                }
            }

            if (legend.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    legend.forEach { LegendItem(it, colors) }
                }
            }
            Row(
                Modifier.fillMaxWidth().background(scheme.surfaceContainer, MaterialTheme.shapes.small)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically
            ) {
                val hit = selected
                Text(
                    hit?.label ?: stringResource(R.string.chart_tap_point),
                    style = if (hit == null) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                    color = if (hit == null) scheme.onSurfaceVariant else scheme.onSurface,
                    modifier = Modifier.weight(1f).padding(vertical = 5.dp)
                )
                if (scale > 1f) {
                    TextButton(onClick = { scale = 1f; offset = Offset.Zero; selected = null }) {
                        Text(stringResource(R.string.chart_reset))
                    }
                } else if (hit != null) {
                    app.maximus.ui.components.GlyphButton(
                        app.maximus.ui.components.Glyph.BACK, stringResource(R.string.chart_clear_selection), { selected = null }
                    )
                }
            }
            if (exportFailed) Text(stringResource(R.string.chart_export_failed), color = scheme.error)
        }
    }
}

@Composable
private fun LegendItem(entry: ChartLegend, colors: ChartColors) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(width = 16.dp, height = 12.dp)) {
            when (entry.key) {
                ChartKey.POINT -> drawCircle(colors.primary, 3.dp.toPx())
                ChartKey.RING -> drawCircle(colors.secondary, 4.dp.toPx(), style = Stroke(1.5.dp.toPx()))
                ChartKey.BAND -> drawRect(colors.band)
                ChartKey.LINE, ChartKey.RECORD, ChartKey.FORECAST, ChartKey.TARGET -> {
                    val color = when (entry.key) {
                        ChartKey.RECORD -> colors.secondary
                        ChartKey.TARGET -> colors.tertiary
                        else -> colors.primary
                    }
                    val dashed = entry.key == ChartKey.FORECAST || entry.key == ChartKey.TARGET
                    drawLine(color, Offset(0f, center.y), Offset(size.width, center.y), strokeWidth = 2.dp.toPx(),
                        pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 2.dp.toPx())) else null)
                }
            }
        }
        Text(entry.label, color = colors.onSurface, style = MaterialTheme.typography.bodySmall)
    }
}
