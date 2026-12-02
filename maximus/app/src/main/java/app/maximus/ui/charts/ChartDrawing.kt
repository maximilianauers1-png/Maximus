package app.maximus.ui.charts

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.maximus.ui.theme.Inter
import java.text.NumberFormat
import kotlin.math.roundToInt
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** Linear map of a data interval onto a pixel interval. */
class Axis(private val d0: Double, private val d1: Double, private val p0: Float, private val p1: Float) {
    fun map(v: Double): Float = if (d1 == d0) (p0 + p1) / 2f else (p0 + (v - d0) / (d1 - d0) * (p1 - p0)).toFloat()
}

/** "Nice" tick values (1-2-5 series) spanning [lo, hi], Heckbert's algorithm. */
fun niceTicks(lo: Double, hi: Double, count: Int = 5): List<Double> {
    if (!lo.isFinite() || !hi.isFinite()) return listOf(0.0, 1.0)
    if (!(hi > lo)) return listOf(lo)
    fun nice(x: Double, round: Boolean): Double {
        val e = floor(log10(x))
        val f = x / 10.0.pow(e)
        val nf = if (round) when { f < 1.5 -> 1.0; f < 3 -> 2.0; f < 7 -> 5.0; else -> 10.0 }
        else when { f <= 1 -> 1.0; f <= 2 -> 2.0; f <= 5 -> 5.0; else -> 10.0 }
        return nf * 10.0.pow(e)
    }
    val range = nice(hi - lo, false)
    val step = nice(range / (count.coerceAtLeast(2) - 1), true)
    if (!step.isFinite() || step <= 0.0) return listOf(lo, hi)
    val start = floor(lo / step) * step
    val end = ceil(hi / step) * step
    if (!start.isFinite() || !end.isFinite() || start + step <= start) return listOf(lo, hi)
    val intervals = ((end - start) / step).roundToInt().coerceIn(1, 50)
    return (0..intervals).map { start + step * it }
}

internal val CHART_LABEL = TextStyle(fontFamily = Inter, fontSize = 11.sp, fontFeatureSettings = "tnum")

/** Gap between labels and the plot, and the outer safety margin, in dp (converted per density). */
private val GAP = 4.dp
private val EDGE = 2.dp

/**
 * Draws a label and keeps it fully inside the canvas: the anchor is moved inwards when the text
 * would leave the drawing area. This is what prevents clipped axis labels on high-density screens.
 */
fun DrawScope.label(m: TextMeasurer, text: String, at: Offset, color: Color, alignRight: Boolean = false, center: Boolean = false) {
    val layout = m.measure(text, CHART_LABEL.copy(color = color), maxLines = 1, overflow = TextOverflow.Ellipsis,
        constraints = Constraints(maxWidth = size.width.toInt().coerceAtLeast(1)))
    val w = layout.size.width.toFloat()
    val h = layout.size.height.toFloat()
    val rawX = when {
        alignRight -> at.x - w
        center -> at.x - w / 2f
        else -> at.x
    }
    val x = rawX.coerceIn(0f, max(0f, size.width - w))
    val y = (at.y - h / 2f).coerceIn(0f, max(0f, size.height - h))
    drawText(layout, topLeft = Offset(x, y))
}

private fun DrawScope.labelSize(m: TextMeasurer, text: String): Size {
    val s = m.measure(text, CHART_LABEL, maxLines = 1).size
    return Size(s.width.toFloat(), s.height.toFloat())
}

/** Tick label with as many decimals as the tick step needs (0.25 → "0.25", 50 → "50"). */
fun formatTick(v: Double, step: Double = 1.0): String {
    if (abs(v - Math.rint(v)) < 1e-9 && step >= 1.0) return NumberFormat.getIntegerInstance().format(v.toLong())
    val decimals = if (step > 0) (-floor(log10(step))).toInt().coerceIn(0, 6) else 1
    return String.format(java.util.Locale.getDefault(), "%.${max(decimals, 1)}f", v)
}

/** Plot rectangle with margins sized from the measured labels. */
private fun DrawScope.measuredPlot(m: TextMeasurer, yLabels: List<String>, hasXLabels: Boolean, rightLabel: String? = null): Rect {
    val gap = GAP.toPx()
    val edge = EDGE.toPx()
    val lineH = labelSize(m, "0").height
    val yW = yLabels.maxOfOrNull { labelSize(m, it).width } ?: 0f
    val left = edge + yW + gap
    val right = size.width - edge - (rightLabel?.let { labelSize(m, it).width / 2f } ?: 0f)
    val top = edge + lineH / 2f
    val bottom = size.height - edge - if (hasXLabels) lineH + gap else lineH / 2f
    return Rect(left, top, max(left + 1f, right), max(top + 1f, bottom))
}

/** Draws horizontal grid and y labels; returns the plot rectangle and the y axis. */
fun DrawScope.plotArea(m: TextMeasurer, c: ChartColors, yLo: Double, yHi: Double, hasXLabels: Boolean = true): Pair<Rect, Axis> {
    val ticks = niceTicks(yLo, yHi)
    val step = if (ticks.size > 1) ticks[1] - ticks[0] else 1.0
    val labels = ticks.map { formatTick(it, step) }
    val rect = measuredPlot(m, labels, hasXLabels)
    val y = Axis(ticks.first(), ticks.last(), rect.bottom, rect.top)
    ticks.forEachIndexed { i, t ->
        val py = y.map(t)
        drawLine(c.grid, Offset(rect.left, py), Offset(rect.right, py), strokeWidth = 1f)
        label(m, labels[i], Offset(rect.left - GAP.toPx(), py), c.onSurface, alignRight = true)
    }
    return rect to y
}

/** y coordinate of the centre of an x-axis label line under [rect]. */
internal fun DrawScope.xLabelY(m: TextMeasurer, rect: Rect): Float = rect.bottom + GAP.toPx() + labelSize(m, "0").height / 2f

/** Keeps adjacent horizontal tick labels separate, reserving room for the last timestamp. */
internal fun DrawScope.axisLabels(
    m: TextMeasurer,
    ticks: List<Pair<Float, String>>,
    y: Float,
    color: Color
) {
    if (ticks.isEmpty()) return
    val gap = 7.dp.toPx()
    var right = -gap
    fun edge(x: Float, text: String): Float {
        val width = labelSize(m, text).width
        return (x - width / 2f).coerceIn(0f, (size.width - width).coerceAtLeast(0f))
    }
    val last = ticks.last()
    val endLeft = edge(last.first, last.second)
    ticks.forEachIndexed { index, (x, text) ->
        val left = edge(x, text)
        val next = left + labelSize(m, text).width + gap
        if (left >= right && (index == 0 || index == ticks.lastIndex || next <= endLeft)) {
            label(m, text, Offset(x, y), color, center = true)
            right = next
        }
    }
}

/** Scatter + fitted line + shaded prediction band. */
fun DrawScope.drawTrendChart(
    hits: HitRegistry, m: TextMeasurer, c: ChartColors,
    xs: List<Double>, ys: List<Double>, pointLabels: List<String>,
    fitX: List<Double>, fitY: List<Double>, bandLo: List<Double>, bandHi: List<Double>,
    xLabel: (Double) -> String
) {
    if (xs.isEmpty()) return
    val yLo = (ys + bandLo).minOrNull()!!
    val yHi = (ys + bandHi).maxOrNull()!!
    val pad = max(1.0, (yHi - yLo) * 0.05)
    val (rect, yAxis) = plotArea(m, c, yLo - pad, yHi + pad)
    val xLo = xs.minOrNull()!!
    val xHi = max(xs.maxOrNull()!!, fitX.maxOrNull() ?: xLo)
    val inset = 5.dp.toPx()
    val xAxis = Axis(xLo, if (xHi > xLo) xHi else xLo + 1, rect.left + inset, rect.right - inset)
    if (fitX.size >= 2) {
        val band = Path()
        fitX.forEachIndexed { i, x -> if (i == 0) band.moveTo(xAxis.map(x), yAxis.map(bandHi[i])) else band.lineTo(xAxis.map(x), yAxis.map(bandHi[i])) }
        for (i in fitX.indices.reversed()) band.lineTo(xAxis.map(fitX[i]), yAxis.map(bandLo[i]))
        band.close()
        drawPath(band, Brush.verticalGradient(listOf(c.band, c.band.copy(alpha = 0.08f)), rect.top, rect.bottom))
        val line = Path()
        fitX.forEachIndexed { i, x -> if (i == 0) line.moveTo(xAxis.map(x), yAxis.map(fitY[i])) else line.lineTo(xAxis.map(x), yAxis.map(fitY[i])) }
        drawPath(line, c.secondary, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    val r = 3.5.dp.toPx()
    xs.indices.forEach { i ->
        val p = Offset(xAxis.map(xs[i]), yAxis.map(ys[i]))
        drawCircle(c.canvas, radius = r + 1.5.dp.toPx(), center = p)
        drawCircle(c.primary, radius = r, center = p)
        hits.add(p.x, p.y, pointLabels[i])
    }
    val ticks = if (xLo == xHi) listOf(xLo) else (0..4).map { xLo + (xHi - xLo) * it / 4.0 }
    val labels = ticks.map { xAxis.map(it) to xLabel(it) }.distinctBy { it.second }
    axisLabels(m, labels, xLabelY(m, rect), c.onSurface)
}

/** Vertical bars with category labels (every k-th label shown so that labels never overlap). */
fun DrawScope.drawBarChart(
    hits: HitRegistry, m: TextMeasurer, c: ChartColors,
    labels: List<String>, values: List<Double>, tooltips: List<String>,
    highlight: Int? = null
) {
    if (values.isEmpty()) return
    val (rect, yAxis) = plotArea(m, c, 0.0, max(1e-9, values.maxOrNull()!!))
    val n = values.size
    val slot = rect.width / n
    val barW = (slot * 0.68f).coerceAtMost(36.dp.toPx())
    val labelsAndPositions = values.mapIndexed { i, v ->
        val x = rect.left + i * slot + (slot - barW) / 2f
        val top = yAxis.map(v).coerceIn(rect.top, rect.bottom)
        val color = if (i == highlight) c.primary else c.secondary
        val barHeight = rect.bottom - top
        if (barHeight > 0) {
            val radius = minOf(4.dp.toPx(), barW / 2f, barHeight / 2f)
            drawRoundRect(
                Brush.verticalGradient(listOf(color, color.copy(alpha = 0.34f)), rect.top, rect.bottom),
                topLeft = Offset(x, top), size = Size(barW, barHeight), cornerRadius = CornerRadius(radius)
            )
        }
        hits.addArea(Rect(x, top, x + barW, rect.bottom), tooltips[i])
        (x + barW / 2f) to labels[i]
    }
    axisLabels(m, labelsAndPositions, xLabelY(m, rect), c.onSurface)
}

/** Heatmap: rows = weekdays (0 = Monday), columns = weeks; value in [0, 1] maps to alpha. */
fun DrawScope.drawHeatmap(
    hits: HitRegistry, m: TextMeasurer, c: ChartColors,
    columns: List<Long>, rowLabels: List<String>, value: (Long, Int) -> Double?, tooltip: (Long, Int, Double) -> String,
    columnLabel: (Long) -> String
) {
    if (columns.isEmpty()) return
    val gap = GAP.toPx()
    val edge = EDGE.toPx()
    val lineH = labelSize(m, "0").height
    val left = edge + (rowLabels.maxOfOrNull { labelSize(m, it).width } ?: 0f) + gap
    val top = edge
    val bottom = size.height - edge - lineH - gap
    val cellW = ((size.width - left - edge) / columns.size).coerceAtLeast(0.01f)
    val cellH = (bottom - top) / 7f
    for (r in 0 until 7) label(m, rowLabels[r], Offset(edge, top + r * cellH + cellH / 2f), c.onSurface)
    columns.forEachIndexed { ci, week ->
        for (r in 0 until 7) {
            val v = value(week, r)
            val topLeft = Offset(left + ci * cellW + 1f, top + r * cellH + 1f)
            val cell = Size(max(1f, cellW - 2f), max(1f, cellH - 2f))
            val rPx = minOf(3.dp.toPx(), cell.width / 3, cell.height / 3)
            val color = if (v == null) c.grid else c.secondary.copy(alpha = 0.20f + 0.80f * v.toFloat().coerceIn(0f, 1f))
            drawRoundRect(color, topLeft = topLeft, size = cell, cornerRadius = CornerRadius(rPx))
            if (v != null) hits.addArea(Rect(topLeft, cell), tooltip(week, r, v))
        }
    }
    val ly = bottom + gap + lineH / 2f
    axisLabels(m, columns.mapIndexed { index, week -> left + (index + 0.5f) * cellW to columnLabel(week) }, ly, c.onSurface)
}

/** Radar (spider) chart; values are normalized to the largest axis. Labels are kept inside the canvas. */
fun DrawScope.drawRadar(hits: HitRegistry, m: TextMeasurer, c: ChartColors, labels: List<String>, values: List<Double>, tooltips: List<String>) {
    val n = labels.size
    if (n < 3) return
    val lineH = labelSize(m, "0").height
    val widest = labels.maxOfOrNull { labelSize(m, it).width } ?: 0f
    val center = Offset(size.width / 2f, size.height / 2f)
    // Room for one label line above/below and for half the widest label left/right, capped so the web stays readable.
    val radius = max(
        24.dp.toPx(),
        min(size.height / 2f - lineH - GAP.toPx() * 2, size.width / 2f - min(widest, size.width / 3f) / 2f - GAP.toPx() * 2)
    )
    val maxV = max(1e-9, values.maxOrNull() ?: 1.0)
    fun point(i: Int, frac: Double): Offset {
        val a = -PI / 2 + 2 * PI * i / n
        return Offset((center.x + radius * frac * cos(a)).toFloat(), (center.y + radius * frac * sin(a)).toFloat())
    }
    for (ring in 1..4) {
        val p = Path()
        for (i in 0 until n) { val q = point(i, ring / 4.0); if (i == 0) p.moveTo(q.x, q.y) else p.lineTo(q.x, q.y) }
        p.close()
        drawPath(p, c.grid, style = Stroke(width = 1f))
    }
    val poly = Path()
    val labelFrac = 1.0 + (lineH / 2f + GAP.toPx()) / radius
    for (i in 0 until n) {
        drawLine(c.grid, center, point(i, 1.0))
        val q = point(i, values[i] / maxV)
        if (i == 0) poly.moveTo(q.x, q.y) else poly.lineTo(q.x, q.y)
        hits.add(q.x, q.y, tooltips[i])
        val lp = point(i, labelFrac)
        val dx = lp.x - center.x
        when {
            abs(dx) < 1f -> label(m, labels[i], lp, c.onSurface, center = true)
            dx > 0 -> label(m, labels[i], lp, c.onSurface)
            else -> label(m, labels[i], lp, c.onSurface, alignRight = true)
        }
    }
    poly.close()
    drawPath(poly, c.band)
    drawPath(poly, c.primary, style = Stroke(width = 2.dp.toPx()))
}

/** Timeline: x = day, one row per series; filled marker = e1RM PR, ring = rep PR. */
fun DrawScope.drawTimeline(
    hits: HitRegistry, m: TextMeasurer, c: ChartColors,
    rows: List<String>, events: List<Triple<Long, Int, Boolean>>, tooltips: List<String>, xLabel: (Double) -> String
) {
    if (events.isEmpty() || rows.isEmpty()) return
    val edge = EDGE.toPx()
    val lineH = labelSize(m, "0").height
    val rect = Rect(edge, edge, size.width - edge, size.height - edge - lineH - GAP.toPx())
    val rowH = rect.height / rows.size
    val xLo = events.minOf { it.first }.toDouble()
    val xHi = events.maxOf { it.first }.toDouble()
    val inset = 8.dp.toPx()
    val x = Axis(xLo, if (xHi > xLo) xHi else xLo + 1, rect.left + inset, rect.right - inset)
    rows.forEachIndexed { i, name ->
        val top = rect.top + i * rowH
        val y = top + rowH * 0.70f
        drawLine(c.grid, Offset(rect.left, y), Offset(rect.right, y))
        label(m, name, Offset(rect.left, top + lineH / 2f), c.onSurface)
    }
    val r = 4.dp.toPx()
    events.forEachIndexed { i, (day, row, e1rmPr) ->
        val p = Offset(x.map(day.toDouble()), rect.top + (row + 0.70f) * rowH)
        if (e1rmPr) drawCircle(c.primary, r, p) else drawCircle(c.secondary, r, p, style = Stroke(width = 1.6.dp.toPx()))
        hits.add(p.x, p.y, tooltips[i])
    }
    val ticks = listOf(xLo, (xLo + xHi) / 2.0, xHi).map { x.map(it) to xLabel(it) }.distinctBy { it.second }
    axisLabels(m, ticks, xLabelY(m, rect), c.onSurface)
}

/** One curve of a line chart. [dashed] draws it dashed (e.g. a reference or second series). */
data class LineSeries(val name: String, val xs: List<Double>, val ys: List<Double>, val color: Color, val dashed: Boolean = false, val markers: Boolean = false, val connect: Boolean = true)

/**
 * Multi-series line chart with nice ticks on both axes. Non-finite points split a curve (poles of a
 * plotted function). [yRange] fixes the vertical range; otherwise it is fitted to the data with 5 % padding.
 */
fun DrawScope.drawLineChart(
    hits: HitRegistry, m: TextMeasurer, c: ChartColors,
    series: List<LineSeries>,
    xFormat: ((Double) -> String)? = null,
    yRange: Pair<Double, Double>? = null,
    tooltip: (LineSeries, Int) -> String = { s, i -> "${s.name}: ${formatTick(s.xs[i], 0.01)} → ${formatTick(s.ys[i], 0.001)}" },
    hitEvery: Int = 1
) {
    val pts = series.flatMap { s -> s.xs.indices.filter { s.ys[it].isFinite() && s.xs[it].isFinite() }.map { s.xs[it] to s.ys[it] } }
    if (pts.isEmpty()) return
    val xLo = pts.minOf { it.first }
    val xHi = pts.maxOf { it.first }.let { if (it > xLo) it else xLo + 1 }
    val (yLo0, yHi0) = yRange ?: run {
        val lo = pts.minOf { it.second }
        val hi = pts.maxOf { it.second }
        val pad = if (hi > lo) (hi - lo) * 0.05 else max(1.0, abs(lo) * 0.1)
        (lo - pad) to (hi + pad)
    }
    val (rect, yAxis) = plotArea(m, c, yLo0, yHi0)
    val xTicks = niceTicks(xLo, xHi, 5)
    val xStep = if (xTicks.size > 1) xTicks[1] - xTicks[0] else 1.0
    // Markers are inset by their radius so that points on the plot edge are never cut off.
    val inset = if (series.any { it.markers }) 4.dp.toPx() else 0f
    val xAxis = Axis(xLo, xHi, rect.left + inset, rect.right - inset)
    val ly = xLabelY(m, rect)
    val labelledXTicks = xTicks.filter { it >= xLo - 1e-9 && it <= xHi + 1e-9 }.map { t ->
        val px = xAxis.map(t)
        drawLine(c.grid, Offset(px, rect.top), Offset(px, rect.bottom), strokeWidth = 1f)
        px to (xFormat?.invoke(t) ?: formatTick(t, xStep))
    }
    axisLabels(m, labelledXTicks.distinctBy { it.second }, ly, c.onSurface)
    // Zero lines for orientation.
    if (yLo0 < 0 && yHi0 > 0) drawLine(c.onSurface.copy(alpha = 0.35f), Offset(rect.left, yAxis.map(0.0)), Offset(rect.right, yAxis.map(0.0)), strokeWidth = 1.5f)
    if (xLo < 0 && xHi > 0) drawLine(c.onSurface.copy(alpha = 0.35f), Offset(xAxis.map(0.0), rect.top), Offset(xAxis.map(0.0), rect.bottom), strokeWidth = 1.5f)
    val stroke = 2.dp.toPx()
    val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
    for (s in series) {
        val path = Path()
        var pen = false
        s.xs.indices.forEach { i ->
            val y = s.ys[i]
            if (!s.xs[i].isFinite() || !y.isFinite() || y < yLo0 - (yHi0 - yLo0) * 4 || y > yHi0 + (yHi0 - yLo0) * 4) { pen = false; return@forEach }
            val px = xAxis.map(s.xs[i])
            val py = yAxis.map(y).coerceIn(rect.top - 2 * rect.height, rect.bottom + 2 * rect.height)
            if (pen) path.lineTo(px, py) else path.moveTo(px, py)
            pen = true
            if (i % hitEvery == 0 && py in rect.top..rect.bottom) hits.add(px, py, tooltip(s, i))
            if (s.markers && py in rect.top..rect.bottom) drawCircle(s.color, 3.dp.toPx(), Offset(px, py))
        }
        if (s.connect) clipRect(rect.left, rect.top - 1f, rect.right, rect.bottom + 1f) {
            drawPath(path, s.color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = if (s.dashed) dash else null))
        }
    }
}
