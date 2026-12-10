@file:OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)

package app.maximus.ui.dnd

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.maximus.core.app.AppServices
import app.maximus.dnd.domain.DiceParser
import app.maximus.dnd.domain.DiceProbability
import app.maximus.dnd.domain.DiceRoller
import app.maximus.dnd.domain.DiceTray
import app.maximus.dnd.domain.RollResult
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Outline of a d20 seen from a vertex: hexagonal silhouette with the central triangle face. */
@Composable
fun D20Glyph(modifier: Modifier = Modifier, color: Color, strokeDp: Float = 1.6f) {
    Canvas(modifier) {
        val r = size.minDimension / 2f * 0.92f
        val c = Offset(size.width / 2f, size.height / 2f)
        fun vertex(k: Int, rr: Float): Offset {
            val a = Math.toRadians(-90.0 + 60.0 * k)
            return Offset(c.x + rr * cos(a).toFloat(), c.y + rr * sin(a).toFloat())
        }
        val hex = Path().apply { for (k in 0 until 6) { val v = vertex(k, r); if (k == 0) moveTo(v.x, v.y) else lineTo(v.x, v.y) }; close() }
        val t = (0 until 3).map { k -> val a = Math.toRadians(-30.0 + 120.0 * k); Offset(c.x + r * 0.55f * cos(a).toFloat(), c.y + r * 0.55f * sin(a).toFloat()) }
        val tri = Path().apply { moveTo(t[0].x, t[0].y); lineTo(t[1].x, t[1].y); lineTo(t[2].x, t[2].y); close() }
        val stroke = Stroke(width = strokeDp.dp.toPx(), join = StrokeJoin.Round)
        drawPath(hex, color, style = stroke)
        drawPath(tri, color, style = stroke)
        listOf(0 to 1, 0 to 0, 1 to 2, 1 to 3, 2 to 4, 2 to 5).forEach { (ti, hk) -> drawLine(color, t[ti], vertex(hk, r), strokeWidth = stroke.width * 0.8f) }
    }
}

/**
 * Silhouette of each standard die: d4 triangle, d6 square, d8 diamond, d10 kite, d12 pentagon,
 * d20 hexagon with its face triangle, d100 two kites. Filled with [fill], outlined with [edge].
 */
@Composable
fun DieShape(sides: Int, modifier: Modifier, fill: Color, edge: Color) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val c = Offset(w / 2f, h / 2f)
        val r = minOf(w, h) / 2f * 0.9f
        val stroke = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round)
        fun polygon(n: Int, start: Double, rr: Float = r, cx: Float = c.x, cy: Float = c.y) = Path().apply {
            for (k in 0 until n) {
                val a = Math.toRadians(start + 360.0 * k / n)
                val x = cx + rr * cos(a).toFloat()
                val y = cy + rr * sin(a).toFloat()
                if (k == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        fun kite(cx: Float, rr: Float) = Path().apply {
            moveTo(cx, c.y - rr); lineTo(cx + rr * 0.78f, c.y - rr * 0.05f); lineTo(cx, c.y + rr); lineTo(cx - rr * 0.78f, c.y - rr * 0.05f); close()
        }
        val paths = when (sides) {
            4 -> listOf(polygon(3, -90.0, r * 1.05f, cy = c.y + r * 0.12f))
            6 -> listOf(polygon(4, 45.0, r * 1.02f))
            8 -> listOf(polygon(4, -90.0, r * 1.05f))
            10 -> listOf(kite(c.x, r))
            12 -> listOf(polygon(5, -90.0, r))
            20 -> listOf(polygon(6, -90.0, r))
            else -> listOf(kite(c.x - r * 0.38f, r * 0.72f), kite(c.x + r * 0.38f, r * 0.72f))
        }
        paths.forEach { p ->
            drawPath(p, fill)
            drawPath(p, edge, style = stroke)
        }
        when (sides) {
            8 -> drawLine(edge, Offset(c.x - r * 1.05f, c.y), Offset(c.x + r * 1.05f, c.y), strokeWidth = stroke.width * 0.6f)
            20 -> {
                val t = (0 until 3).map { k -> val a = Math.toRadians(-30.0 + 120.0 * k); Offset(c.x + r * 0.5f * cos(a).toFloat(), c.y + r * 0.5f * sin(a).toFloat()) }
                drawPath(Path().apply { moveTo(t[0].x, t[0].y); lineTo(t[1].x, t[1].y); lineTo(t[2].x, t[2].y); close() }, edge, style = Stroke(stroke.width * 0.6f))
            }
            12 -> drawPath(polygon(5, -90.0, r * 0.5f), edge, style = Stroke(stroke.width * 0.6f))
        }
    }
}

private data class TrayRoll(val id: Int, val expression: String, val label: String, val result: RollResult)

/**
 * Floating dice tray for the whole D&D module. The crimson d20 bubble can be dragged anywhere; tapping it
 * opens the tray: tap a die as often as you want it in the pool (several kinds at once), long-press a
 * die to take one out, add a modifier, roll everything together, or clear the pool. Every roll lands in
 * the shared dice history.
 */
@Composable
fun BoxScope.QuickRollBubble(services: AppServices) {
    var open by rememberSaveable { mutableStateOf(false) }
    var dragX by rememberSaveable { mutableStateOf(0f) }
    var dragY by rememberSaveable { mutableStateOf(0f) }
    var pool by rememberSaveable { mutableStateOf(emptyMap<Int, Int>()) }
    val pressScale by animateFloatAsState(if (open) 0.9f else 1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "bubble")
    val turn by animateFloatAsState(if (open) 180f else 0f, tween(350, easing = FastOutSlowInEasing), label = "turn")
    val pooled = pool.values.sum()

    AnimatedVisibility(
        visible = open,
        enter = fadeIn(tween(160)) + scaleIn(tween(220, easing = FastOutSlowInEasing), initialScale = 0.6f, transformOrigin = TransformOrigin(1f, 1f)),
        exit = fadeOut(tween(140)) + scaleOut(tween(160), targetScale = 0.6f, transformOrigin = TransformOrigin(1f, 1f)),
        modifier = Modifier.align(Alignment.BottomEnd).padding(start = 12.dp, end = 12.dp, bottom = 90.dp)
    ) {
        DiceTrayWindow(services, pool, onPool = { pool = it }, onClose = { open = false })
    }

    Box(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 18.dp, bottom = 18.dp)
            .offset { IntOffset(dragX.roundToInt(), dragY.roundToInt()) }
            .size(62.dp)
            .scale(pressScale)
            .shadow(12.dp, CircleShape)
            .background(Brush.radialGradient(listOf(DndPalette.CrimsonBright, DndPalette.Crimson, DndPalette.Blood)), CircleShape)
            .border(1.5.dp, DndPalette.Bone.copy(alpha = 0.85f), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures { change, amount ->
                    change.consume()
                    dragX = (dragX + amount.x).coerceIn(-size.width * 5f, 0f)
                    dragY = (dragY + amount.y).coerceIn(-size.height * 11f, 0f)
                }
            }
            .clickable { open = !open }
            .semantics { contentDescription = if (open) "Close dice tray" else "Open dice tray" },
        contentAlignment = Alignment.Center
    ) {
        D20Glyph(Modifier.size(38.dp).rotate(turn), color = DndPalette.Bone, strokeDp = 2f)
        Text("20", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = DndPalette.Bone)
        if (pooled > 0) {
            Box(
                Modifier.align(Alignment.TopEnd).size(22.dp).background(DndPalette.Bone, CircleShape).border(1.dp, DndPalette.Blood, CircleShape),
                contentAlignment = Alignment.Center
            ) { Text("$pooled", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = DndPalette.Blood) }
        }
    }
}

@Composable
private fun DiceTrayWindow(services: AppServices, pool: Map<Int, Int>, onPool: (Map<Int, Int>) -> Unit, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val random = remember { Random(System.nanoTime()) }
    var modifier by rememberSaveable { mutableIntStateOf(0) }
    var advantage by rememberSaveable { mutableIntStateOf(0) }
    var last by remember { mutableStateOf<TrayRoll?>(null) }
    var recent by remember { mutableStateOf<List<TrayRoll>>(emptyList()) }
    var display by remember { mutableStateOf<String?>(null) }
    var nextId by remember { mutableIntStateOf(0) }
    val spin = remember { Animatable(0f) }

    val singleD20 = (pool[20] ?: 0) == 1
    val expression = DiceTray.expression(pool, modifier, if (singleD20) advantage else 0)
    val label = DiceTray.label(pool, modifier)
    val mean = remember(expression) { if (expression.isBlank()) null else runCatching { DiceProbability.of(DiceParser.parse(expression)).mean }.getOrNull() }

    fun roll() {
        if (expression.isBlank()) return
        val node = runCatching { DiceParser.parse(expression) }.getOrNull() ?: return
        val r = DiceRoller.roll(node, random)
        val q = TrayRoll(nextId++, expression, label + when { singleD20 && advantage > 0 -> " (adv.)"; singleD20 && advantage < 0 -> " (disadv.)"; else -> "" }, r)
        last = q
        recent = (listOf(q) + recent).take(5)
        scope.launch {
            services.dnd.addRoll(expression, "Dice tray", r.total, r.pools.joinToString("; ") { p -> p.dice.joinToString(" ") { d -> if (d.kept) "${d.value}" else "(${d.value})" } })
        }
    }

    // Tumbling animation: random totals flicker while the die spins, then the real total lands.
    LaunchedEffect(last?.id) {
        val q = last ?: return@LaunchedEffect
        launch { spin.snapTo(0f); spin.animateTo(720f, tween(560, easing = FastOutSlowInEasing)) }
        val lo = q.result.pools.sumOf { it.spec.count.coerceAtMost(1) } + modifier
        repeat(9) {
            val hiSpread = q.result.pools.sumOf { it.spec.sides * it.spec.count }.coerceAtLeast(2)
            display = (lo + random.nextInt(hiSpread)).toString()
            delay(50)
        }
        display = q.result.total.toString()
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        shadowElevation = 14.dp,
        modifier = Modifier.widthIn(max = 380.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Dice tray", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                TextButton(onClick = onClose) { Text("Close") }
            }
            Text("Tap a die to add it, long-press to remove one.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                DiceTray.SIDES.forEach { s ->
                    TrayDie(s, pool[s] ?: 0, onAdd = { onPool(DiceTray.add(pool, s, 1)) }, onRemove = { onPool(DiceTray.add(pool, s, -1)) })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Modifier", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Stepper(modifier, { modifier = it }, min = -20, max = 30)
            }
            if (singleD20) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(advantage == 0, { advantage = 0 }, label = { Text("Normal") })
                    FilterChip(advantage > 0, { advantage = 1 }, label = { Text("Advantage") })
                    FilterChip(advantage < 0, { advantage = -1 }, label = { Text("Disadvantage") })
                }
            }
            // Result face.
            Box(
                modifier = Modifier.fillMaxWidth().height(104.dp)
                    .background(
                        Brush.verticalGradient(listOf(MaterialTheme.colorScheme.surfaceContainerLowest, MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))),
                        RoundedCornerShape(16.dp)
                    )
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                    .clickable(enabled = expression.isNotBlank()) { roll() },
                contentAlignment = Alignment.Center
            ) {
                D20Glyph(Modifier.size(92.dp).rotate(spin.value), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                val q = last
                val d20 = q?.result?.pools?.firstOrNull { it.spec.sides == 20 }
                val natural = d20?.dice?.firstOrNull { it.kept }?.value
                val landed = q != null && display == q.result.total.toString()
                val crit = landed && natural == 20
                val fumble = landed && natural == 1
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        display ?: if (expression.isBlank()) "Add dice" else "Tap to roll",
                        style = if (display == null) MaterialTheme.typography.titleMedium else MaterialTheme.typography.displaySmall,
                        color = when { crit -> DndPalette.Gold; fumble -> MaterialTheme.colorScheme.error; else -> MaterialTheme.colorScheme.onSurface }
                    )
                    if (crit) Text("NATURAL 20", style = MaterialTheme.typography.labelMedium, color = DndPalette.Gold)
                    if (fumble) Text("NATURAL 1", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                }
            }
            last?.let { q ->
                q.result.pools.forEach { p ->
                    val dice = p.dice.joinToString(" ") { d -> if (d.kept) "${d.value}" else "(${d.value})" }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        DieShape(p.spec.sides, Modifier.size(16.dp), MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                        Text(" ${p.spec.count}d${p.spec.sides}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.widthIn(min = 56.dp))
                        Text(dice, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        Text("${p.total}", style = MaterialTheme.typography.titleSmall)
                    }
                }
                if (modifier != 0) Text("Modifier ${sign(modifier)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = { onPool(emptyMap()); modifier = 0; advantage = 0; last = null; display = null },
                    enabled = pool.isNotEmpty() || modifier != 0,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) { Text("Clear dice") }
                Button(
                    onClick = { roll() },
                    enabled = expression.isNotBlank(),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        if (expression.isBlank()) "Roll" else "Roll $label" + (mean?.let { "  ·  avg ${fmt1(it)}" } ?: ""),
                        textAlign = TextAlign.Center, maxLines = 2
                    )
                }
            }
            if (recent.size > 1) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    recent.drop(1).forEach {
                        Text("${it.label} = ${it.result.total}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                    }
                }
            }
        }
    }
}

@Composable
private fun TrayDie(sides: Int, count: Int, onAdd: () -> Unit, onRemove: () -> Unit) {
    val active = count > 0
    val bump by animateFloatAsState(if (active) 1.08f else 1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "die")
    Box(
        modifier = Modifier.size(width = 44.dp, height = 56.dp)
            .combinedClickable(onClick = onAdd, onLongClick = onRemove, onLongClickLabel = "Remove one d$sides")
            .semantics { contentDescription = "Add d$sides, $count in pool" },
        contentAlignment = Alignment.TopCenter
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(38.dp).scale(bump), contentAlignment = Alignment.Center) {
                DieShape(
                    sides, Modifier.size(38.dp),
                    fill = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                    edge = if (active) DndPalette.Bone else MaterialTheme.colorScheme.outline
                )
                Text(
                    if (sides == 100) "%" else "$sides",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurface
                )
            }
            Text("d$sides", style = MaterialTheme.typography.labelSmall, color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (active) {
            Box(
                Modifier.align(Alignment.TopEnd).size(18.dp).background(DndPalette.Bone, CircleShape),
                contentAlignment = Alignment.Center
            ) { Text("$count", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = DndPalette.Blood) }
        }
    }
}
