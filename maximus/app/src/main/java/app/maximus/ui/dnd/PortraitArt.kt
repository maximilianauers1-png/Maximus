package app.maximus.ui.dnd

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.maximus.dnd.domain.CharacterBuild
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Hand-drawn character portraits. Every portrait is vector art on a 100 × 100 grid, drawn in layers:
 * backdrop and class aura, robe or armour, neck and head (skin, hair, ears, horns, beard by species),
 * face, headgear by class, and a rim. Azanael has a bespoke portrait: ash-grey Mephistopheles tiefling with ember veins,
 * a charred wizard hat with an atom on the band, rising flames and a ring of teleport sparks.
 */
object PortraitStyles {
    /** Selectable portrait styles; "" means "pick from the class". */
    val all = listOf(
        "azanael" to "Azanael", "wizard" to "Wizard", "sorcerer" to "Sorcerer", "warlock" to "Warlock", "cleric" to "Cleric",
        "paladin" to "Paladin", "fighter" to "Fighter", "barbarian" to "Barbarian", "rogue" to "Rogue", "ranger" to "Ranger",
        "monk" to "Monk", "druid" to "Druid", "bard" to "Bard"
    )

    val tints = listOf(
        Color(0xFFE0313F), Color(0xFFFF7A3D), Color(0xFF8E5CFF), Color(0xFF2FBF71), Color(0xFF3FA7F5), Color(0xFFE8B04B), Color(0xFFCDD0D5)
    )
    val tintNames = listOf("Crimson", "Ember", "Arcane", "Verdant", "Frost", "Gold", "Silver")

    fun styleOf(b: CharacterBuild): String = b.portrait.ifBlank { b.mainClassKey }
}

private data class Look(
    val style: String,
    val race: String,
    val tint: Color,
    val skin: Color,
    val hair: Color,
    val eyes: Color,
    val glowEyes: Boolean,
    val seed: Int
)

private fun lookOf(b: CharacterBuild): Look {
    val style = PortraitStyles.styleOf(b)
    val seed = (b.name.ifBlank { "hero" }.hashCode() and 0x7fffffff)
    val race = b.raceKey
    val tint = PortraitStyles.tints[b.portraitTint.mod(PortraitStyles.tints.size)]
    val humanSkins = listOf(Color(0xFFF1C9A5), Color(0xFFD9A47A), Color(0xFFB57A52), Color(0xFF8A5638), Color(0xFF5E3A26))
    val hairs = listOf(Color(0xFF1B1412), Color(0xFF4A2A18), Color(0xFF8A5A2B), Color(0xFFC9A15C), Color(0xFFB8B8B8), Color(0xFF7A1E1E))
    val skin = when {
        style == "azanael" || race == "hexblood" -> Color(0xFF8E9293)
        race.startsWith("tiefling") -> Color(0xFFB4473E)
        race.startsWith("dragonborn") -> Color(0xFF9C3B2E)
        race == "half_orc" || race == "orc" -> Color(0xFF7C9A5E)
        race.startsWith("goliath") -> Color(0xFFA9A49B)
        race == "genasi_fire" || race == "cinderborn" -> Color(0xFFD0552D)
        race == "genasi_water" -> Color(0xFF3E8CA8)
        race == "genasi_air" -> Color(0xFFB9D3E6)
        race == "genasi_earth" -> Color(0xFF8A6E4B)
        race == "shadar_kai" -> Color(0xFFC9CDD3)
        race == "elf_drow" -> Color(0xFF4B4660)
        race == "astral_elf" || race == "starforged" -> Color(0xFFE9DCC0)
        race == "eladrin" || race == "fairy" -> Color(0xFFF2D6C2)
        race == "riftborn" -> Color(0xFF9D8FC9)
        race == "yuan_ti" -> Color(0xFF7FA36A)
        race == "warforged" -> Color(0xFF9A8F80)
        race == "githyanki" -> Color(0xFFC2C77E)
        race == "dhampir" || race == "reborn" -> Color(0xFFD8D4CF)
        else -> humanSkins[seed % humanSkins.size]
    }
    val hair = when {
        style == "azanael" -> Color(0xFF151214)
        race == "shadar_kai" || race == "elf_drow" -> Color(0xFFE6E6EA)
        race == "genasi_fire" || race == "cinderborn" -> Color(0xFFFF8A2A)
        race == "astral_elf" || race == "starforged" -> Color(0xFFF4E3A1)
        else -> hairs[(seed / 7) % hairs.size]
    }
    val glow = style in setOf("azanael", "warlock", "sorcerer") || race in setOf("genasi_fire", "cinderborn", "starforged", "riftborn")
    val eyes = when {
        style == "azanael" || race == "cinderborn" || race == "genasi_fire" -> Color(0xFFFFA43A)
        style == "warlock" -> Color(0xFFB57BFF)
        style == "sorcerer" -> tint
        race == "starforged" -> Color(0xFFFFE9A0)
        else -> Color(0xFF2A2522)
    }
    return Look(style, race, tint, skin, hair, eyes, glow, seed)
}

/** Round portrait medallion for a character. [animated] lets flames and eyes flicker (sheet header). */
@Composable
fun CharacterPortrait(build: CharacterBuild, size: Dp, modifier: Modifier = Modifier, animated: Boolean = false) {
    val look = lookOf(build)
    val phase = if (animated) {
        val t = rememberInfiniteTransition(label = "portrait")
        t.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart), label = "phase").value
    } else 0.25f
    Canvas(modifier.size(size).semantics { contentDescription = "Portrait of ${build.name.ifBlank { "the character" }}" }) {
        drawPortrait(look, phase)
    }
}

private fun DrawScope.drawPortrait(look: Look, phase: Float) {
    val u = size.minDimension / 100f
    fun p(x: Float, y: Float) = Offset(x * u, y * u)
    fun path(block: Path.() -> Unit) = Path().apply(block)
    fun Path.m(x: Float, y: Float) = moveTo(x * u, y * u)
    fun Path.l(x: Float, y: Float) = lineTo(x * u, y * u)
    fun Path.q(cx: Float, cy: Float, x: Float, y: Float) = quadraticTo(cx * u, cy * u, x * u, y * u)
    fun Path.c(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) = cubicTo(x1 * u, y1 * u, x2 * u, y2 * u, x * u, y * u)
    fun oval(cx: Float, cy: Float, rx: Float, ry: Float, color: Color) = drawOval(color, Offset((cx - rx) * u, (cy - ry) * u), Size(2 * rx * u, 2 * ry * u))
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Color, w: Float) = drawLine(color, p(x1, y1), p(x2, y2), strokeWidth = w * u, cap = StrokeCap.Round)
    fun stroke(w: Float) = Stroke(width = w * u, cap = StrokeCap.Round, join = StrokeJoin.Round)

    val style = look.style
    val tint = look.tint
    val ink = Color(0xFF0B0A0B)
    val outline = Color(0xFF151214).copy(alpha = 0.85f)
    val circle = path { addOval(androidx.compose.ui.geometry.Rect(0f, 0f, 100f * u, 100f * u)) }
    val flick = sin(phase * 2 * PI).toFloat()

    clipPath(circle) {
        // ---------- backdrop ----------
        drawRect(Brush.radialGradient(listOf(tint.copy(alpha = 0.55f), Color(0xFF1A0E10), ink), center = p(50f, 42f), radius = 70f * u))
        when (style) {
            "wizard", "azanael" -> repeat(14) { i ->
                val a = (look.seed % 97 + i * 53) % 100
                val b = (look.seed % 89 + i * 37) % 60
                drawCircle(Color.White.copy(alpha = 0.25f + 0.25f * ((i % 3) / 2f)), radius = (0.5f + (i % 3) * 0.35f) * u, center = p(a.toFloat(), b.toFloat()))
            }
            "warlock" -> { // eldritch eye sigil
                drawCircle(tint.copy(alpha = 0.35f), radius = 34f * u, center = p(50f, 40f), style = stroke(0.8f))
                drawCircle(tint.copy(alpha = 0.25f), radius = 40f * u, center = p(50f, 40f), style = stroke(0.6f))
                repeat(12) { i ->
                    val a = i * PI / 6
                    line(50f + 34f * cos(a).toFloat(), 40f + 34f * sin(a).toFloat(), 50f + 40f * cos(a).toFloat(), 40f + 40f * sin(a).toFloat(), tint.copy(alpha = 0.4f), 0.6f)
                }
            }
            "cleric", "paladin" -> repeat(16) { i -> // sun rays
                val a = i * PI / 8
                line(50f + 22f * cos(a).toFloat(), 36f + 22f * sin(a).toFloat(), 50f + 48f * cos(a).toFloat(), 36f + 48f * sin(a).toFloat(), Color(0xFFFFE7A3).copy(alpha = 0.18f), 2.2f)
            }
            "druid", "ranger" -> repeat(7) { i -> // leaves
                val x = 8f + i * 14f
                val y = 18f + ((i * 13) % 30)
                drawPath(path { m(x, y); q(x + 5f, y - 6f, x + 10f, y); q(x + 5f, y + 6f, x, y); close() }, Color(0xFF2FBF71).copy(alpha = 0.25f))
            }
            "sorcerer" -> repeat(3) { i -> // swirling aura
                rotate(phase * 360f * (if (i % 2 == 0) 1 else -1), p(50f, 45f)) {
                    drawArc(tint.copy(alpha = 0.35f - i * 0.08f), 20f + i * 50f, 120f, false, p(12f + i * 3, 8f + i * 3), Size((76f - i * 6) * u, (76f - i * 6) * u), style = stroke(1.4f))
                }
            }
            else -> {
                line(0f, 70f, 100f, 30f, Color.White.copy(alpha = 0.04f), 10f)
                line(0f, 90f, 100f, 50f, Color.White.copy(alpha = 0.03f), 6f)
            }
        }

        // ---------- Azanael: flames behind and teleport ring ----------
        if (style == "azanael") {
            val flameColors = listOf(Color(0xFFFFD27A), Color(0xFFFF7A3D), Color(0xFFE0313F), Color(0x00E0313F))
            for (i in 0 until 7) {
                val x = 6f + i * 14.5f
                val h = 30f + ((i * 17) % 14) + 4f * sin((phase * 2 * PI) + i).toFloat()
                val f = path { m(x - 8f, 100f); c(x - 9f, 100f - h * 0.5f, x - 2f, 100f - h * 0.7f, x + 1f, 100f - h); c(x + 3f, 100f - h * 0.6f, x + 9f, 100f - h * 0.45f, x + 8f, 100f); close() }
                drawPath(f, Brush.verticalGradient(flameColors.reversed(), startY = (100f - h) * u, endY = 100f * u), alpha = 0.85f)
            }
            rotate(phase * 360f, p(50f, 44f)) {
                repeat(10) { i ->
                    val a = i * 2 * PI / 10
                    val r = 41f
                    drawCircle(Color(0xFFB9A6FF).copy(alpha = 0.55f + 0.4f * ((i % 2).toFloat())), radius = (0.7f + (i % 3) * 0.4f) * u,
                        center = p(50f + r * cos(a).toFloat(), 44f + r * sin(a).toFloat() * 0.92f))
                }
            }
            drawCircle(Color(0xFFB9A6FF).copy(alpha = 0.18f), radius = 41f * u, center = p(50f, 44f), style = stroke(0.6f))
        }

        // ---------- back hair ----------
        val hatted = style in setOf("wizard", "azanael", "warlock", "rogue", "ranger", "bard", "cleric")
        if (style != "monk") {
            val long = look.seed % 3 != 0 || style == "azanael"
            drawPath(path {
                m(31f, 44f); c(28f, 58f, 30f, if (long) 74f else 62f, 36f, if (long) 78f else 64f)
                l(64f, if (long) 78f else 64f); c(70f, if (long) 74f else 62f, 72f, 58f, 69f, 44f); close()
            }, look.hair)
        }

        // ---------- body ----------
        val robe = when (style) {
            "azanael" -> listOf(Color(0xFF3A3436), Color(0xFF1B1718))
            "wizard" -> listOf(tint.copy(alpha = 1f).darken(0.45f), tint.darken(0.75f))
            "warlock" -> listOf(Color(0xFF2A2233), Color(0xFF120E16))
            "sorcerer" -> listOf(tint.darken(0.35f), tint.darken(0.7f))
            "cleric" -> listOf(Color(0xFFEDE7DA), Color(0xFFB9AE98))
            "paladin", "fighter" -> listOf(Color(0xFFD7DADF), Color(0xFF6E737B))
            "barbarian" -> listOf(Color(0xFF7A5534), Color(0xFF3E2A1A))
            "rogue" -> listOf(Color(0xFF34302E), Color(0xFF151313))
            "ranger" -> listOf(Color(0xFF3E5A35), Color(0xFF1E2E1A))
            "monk" -> listOf(Color(0xFFE08A2E), Color(0xFF8A4A13))
            "druid" -> listOf(Color(0xFF5B7A3A), Color(0xFF2B3D1C))
            "bard" -> listOf(Color(0xFF7B2D5E), Color(0xFF3A1230))
            else -> listOf(tint.darken(0.4f), tint.darken(0.75f))
        }
        val body = path { m(8f, 100f); c(10f, 86f, 18f, 78f, 34f, 74f); q(50f, 79f, 66f, 74f); c(82f, 78f, 90f, 86f, 92f, 100f); close() }
        drawPath(body, Brush.verticalGradient(robe, startY = 72f * u, endY = 100f * u))
        drawPath(body, outline, style = stroke(0.8f))
        when (style) {
            "paladin", "fighter" -> { // pauldrons and breastplate ridge
                oval(22f, 82f, 12f, 8f, Color(0xFFBFC4CB)); oval(78f, 82f, 12f, 8f, Color(0xFFBFC4CB))
                drawOval(outline, p(10f, 74f), Size(24f * u, 16f * u), style = stroke(0.6f))
                drawOval(outline, p(66f, 74f), Size(24f * u, 16f * u), style = stroke(0.6f))
                line(50f, 80f, 50f, 100f, Color(0xFF6E737B), 1f)
                if (style == "paladin") {
                    line(50f, 84f, 50f, 96f, Color(0xFFE8B04B), 2f); line(45f, 88f, 55f, 88f, Color(0xFFE8B04B), 2f)
                }
            }
            "wizard", "azanael", "sorcerer", "warlock", "cleric", "druid", "bard" -> { // collar and clasp
                drawPath(path { m(34f, 74f); l(50f, 90f); l(66f, 74f) }, if (style == "cleric") Color(0xFFE8B04B) else Color.Black.copy(alpha = 0.35f), style = stroke(1.6f))
                drawCircle(if (style == "azanael") Color(0xFFFF7A3D) else tint, radius = 2.4f * u, center = p(50f, 89f))
            }
            "barbarian" -> { // fur mantle
                repeat(9) { i -> oval(14f + i * 9f, 79f + (i % 2) * 2f, 6f, 4.5f, Color(0xFF9C7A55)) }
            }
            "rogue", "ranger" -> line(26f, 78f, 70f, 100f, Color(0xFF5A3B22), 2.6f) // bandolier / quiver strap
            "monk" -> line(30f, 80f, 70f, 80f, Color(0xFF3A2A1A), 2f)
        }
        if (style == "azanael") { // ember trim on the robe
            drawPath(path { m(12f, 96f); c(24f, 92f, 34f, 98f, 50f, 94f); c(66f, 98f, 76f, 92f, 88f, 96f) }, Color(0xFFFF7A3D).copy(alpha = 0.9f), style = stroke(1.2f))
        }

        // ---------- neck and head ----------
        drawRect(look.skin.darken(0.18f), p(43.5f, 62f), Size(13f * u, 14f * u))
        val earPointed = look.race.startsWith("elf") || look.race in setOf("half_elf", "eladrin", "shadar_kai", "astral_elf", "elf_drow", "fairy")
        if (look.race != "warforged") {
            if (earPointed) {
                drawPath(path { m(33.5f, 46f); l(22f, 36f); l(34.5f, 53f); close() }, look.skin)
                drawPath(path { m(66.5f, 46f); l(78f, 36f); l(65.5f, 53f); close() }, look.skin)
            } else {
                oval(33.5f, 49f, 3f, 4.5f, look.skin.darken(0.06f)); oval(66.5f, 49f, 3f, 4.5f, look.skin.darken(0.06f))
            }
        }
        val head = path { m(50f, 28f); c(61f, 28f, 67f, 37f, 66.5f, 48f); c(66f, 59f, 58f, 67f, 50f, 67f); c(42f, 67f, 34f, 59f, 33.5f, 48f); c(33f, 37f, 39f, 28f, 50f, 28f); close() }
        drawPath(head, Brush.radialGradient(listOf(look.skin.lighten(0.12f), look.skin, look.skin.darken(0.2f)), center = p(46f, 44f), radius = 24f * u))
        drawPath(head, outline, style = stroke(0.7f))
        if (look.race == "warforged") { // plating seams
            line(50f, 29f, 50f, 40f, outline, 0.6f); line(36f, 52f, 42f, 60f, outline, 0.6f); line(64f, 52f, 58f, 60f, outline, 0.6f)
        }
        if (look.race.startsWith("dragonborn")) { // scales
            repeat(6) { i -> drawArc(look.skin.darken(0.3f), 0f, 180f, false, p(38f + (i % 3) * 8f, 32f + (i / 3) * 5f), Size(6f * u, 4f * u), style = stroke(0.5f)) }
        }
        if (style == "azanael" || look.race == "hexblood") { // ember / hex veins
            val vein = if (style == "azanael") Color(0xFFFF6A2A) else Color(0xFF7FD18B)
            val a = 0.55f + 0.35f * flick
            drawPath(path { m(36f, 52f); q(40f, 56f, 38f, 61f); m(38.5f, 55.5f); l(41f, 55f) }, vein.copy(alpha = a), style = stroke(0.6f))
            drawPath(path { m(64f, 52f); q(60f, 56f, 62f, 61f); m(61.5f, 55.5f); l(59f, 55f) }, vein.copy(alpha = a), style = stroke(0.6f))
        }

        // ---------- face ----------
        val eyeY = 48f
        if (style == "rogue") drawRect(Color(0xFF151313), p(34f, 44.5f), Size(32f * u, 7f * u))
        listOf(43f, 57f).forEach { x ->
            if (look.glowEyes) {
                drawCircle(Brush.radialGradient(listOf(look.eyes.copy(alpha = 0.7f + 0.2f * flick), Color.Transparent), center = p(x, eyeY), radius = 5f * u), radius = 5f * u, center = p(x, eyeY))
                oval(x, eyeY, 2.6f, 1.5f, look.eyes.lighten(0.3f))
            } else {
                oval(x, eyeY, 2.6f, 1.6f, Color(0xFFF7F1EA))
                drawCircle(look.eyes, radius = 1.2f * u, center = p(x, eyeY))
            }
        }
        line(39.5f, 44f, 46f, 43.2f, look.hair.darken(0.2f), 1.1f) // brows
        line(54f, 43.2f, 60.5f, 44f, look.hair.darken(0.2f), 1.1f)
        drawPath(path { m(50f, 49f); l(48.5f, 55.5f); l(51f, 56f) }, look.skin.darken(0.35f), style = stroke(0.7f))
        drawPath(path { m(45.5f, 60f); q(50f, if (style in setOf("bard", "monk")) 63f else 61.5f, 54.5f, 60f) }, Color(0xFF6B2E2A), style = stroke(0.9f))
        if (look.race in setOf("half_orc", "orc")) { // tusks
            drawPath(path { m(45f, 61f); l(44.5f, 57.5f); l(46.5f, 60.5f) }, Color(0xFFF2EAD8))
            drawPath(path { m(55f, 61f); l(55.5f, 57.5f); l(53.5f, 60.5f) }, Color(0xFFF2EAD8))
        }
        if (look.race.startsWith("dwarf") || style == "barbarian" && look.seed % 2 == 0) { // beard
            drawPath(path { m(35f, 54f); c(36f, 70f, 44f, 76f, 50f, 76f); c(56f, 76f, 64f, 70f, 65f, 54f); q(58f, 62f, 50f, 62.5f); q(42f, 62f, 35f, 54f); close() }, look.hair)
        }
        if (style == "barbarian") { // war paint
            line(38f, 52f, 44f, 54f, Color(0xFFE0313F).copy(alpha = 0.8f), 1.2f); line(62f, 52f, 56f, 54f, Color(0xFFE0313F).copy(alpha = 0.8f), 1.2f)
        }

        // ---------- horns (drawn before hats so the hat brim covers their roots) ----------
        val horned = look.race.startsWith("tiefling") || look.race == "hexblood" || style == "azanael" || look.race == "satyr"
        if (horned) {
            val hornColor = Color(0xFF2A2124)
            drawPath(path { m(38f, 33f); c(30f, 28f, 28f, 20f, 33f, 13f); c(32f, 21f, 36f, 26f, 42f, 30f); close() }, hornColor)
            drawPath(path { m(62f, 33f); c(70f, 28f, 72f, 20f, 67f, 13f); c(68f, 21f, 64f, 26f, 58f, 30f); close() }, hornColor)
            if (style == "azanael") {
                drawCircle(Color(0xFFFF7A3D).copy(alpha = 0.8f), radius = 0.9f * u, center = p(33f, 13.5f))
                drawCircle(Color(0xFFFF7A3D).copy(alpha = 0.8f), radius = 0.9f * u, center = p(67f, 13.5f))
            }
        }

        // ---------- fringe ----------
        if (!hatted && style !in setOf("fighter", "paladin", "monk")) {
            drawPath(path { m(33.5f, 46f); c(33f, 33f, 40f, 26f, 50f, 26f); c(60f, 26f, 67f, 33f, 66.5f, 46f); c(62f, 38f, 56f, 34f, 50f, 36f); c(44f, 34f, 38f, 38f, 33.5f, 46f); close() }, look.hair)
            if (look.race == "genasi_fire" || look.race == "cinderborn") { // flame hair
                repeat(5) { i ->
                    val x = 38f + i * 6f
                    drawPath(path { m(x - 3f, 30f); q(x - 1f, 20f - (i % 2) * 4f + 2f * flick, x + 1f, 14f + (i % 3) * 2f); q(x + 2f, 22f, x + 3f, 30f); close() }, Color(0xFFFF8A2A).copy(alpha = 0.9f))
                }
            }
        }

        // ---------- headgear ----------
        when (style) {
            "wizard", "azanael" -> {
                val hatTop = if (style == "azanael") listOf(Color(0xFF2B2628), Color(0xFF0F0D0E)) else listOf(tint.darken(0.35f), tint.darken(0.7f))
                val cone = path { m(30f, 34f); c(38f, 24f, 44f, 10f, 58f, 2f); c(56f, 10f, 60f, 16f, 66f, 20f); c(62f, 24f, 68f, 30f, 70f, 34f); close() }
                drawPath(cone, Brush.verticalGradient(hatTop, startY = 2f * u, endY = 34f * u))
                drawPath(cone, outline, style = stroke(0.7f))
                oval(50f, 35f, 24f, 4.5f, hatTop[1])
                drawOval(outline, p(26f, 30.5f), Size(48f * u, 9f * u), style = stroke(0.6f))
                val band = if (style == "azanael") Color(0xFFE0313F) else Color(0xFFE8B04B)
                drawPath(path { m(32f, 31f); q(50f, 27f, 68f, 31f) }, band, style = stroke(2.4f))
                if (style == "azanael") {
                    // Atom on the hat band: three orbits and a glowing nucleus.
                    val cx = 50f; val cy = 23f
                    listOf(0f, 60f, 120f).forEach { deg ->
                        rotate(deg + phase * 40f, p(cx, cy)) { drawOval(Color(0xFFFFB25A), p(cx - 5.5f, cy - 2.2f), Size(11f * u, 4.4f * u), style = stroke(0.5f)) }
                    }
                    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF1C9), Color(0xFFFF7A3D), Color.Transparent), center = p(cx, cy), radius = 2.6f * u), radius = 2.6f * u, center = p(cx, cy))
                    // Ember flame dancing on the hat tip.
                    val fh = 7f + 1.5f * flick
                    drawPath(path { m(55f, 5f); q(56f, 5f - fh * 0.6f, 59f, 2f - fh); q(60f, 5f - fh * 0.4f, 62f, 5f); close() },
                        Brush.verticalGradient(listOf(Color(0xFFFFE29A), Color(0xFFFF7A3D)), startY = (2f - fh) * u, endY = 5f * u))
                } else {
                    drawCircle(Color(0xFFFFF4C2), radius = 1.2f * u, center = p(44f, 22f))
                    drawCircle(Color(0xFFFFF4C2), radius = 0.8f * u, center = p(55f, 14f))
                }
            }
            "warlock" -> {
                val hood = path { m(26f, 66f); c(24f, 40f, 32f, 20f, 50f, 18f); c(68f, 20f, 76f, 40f, 74f, 66f); c(70f, 52f, 66f, 40f, 50f, 36f); c(34f, 40f, 30f, 52f, 26f, 66f); close() }
                drawPath(hood, Brush.verticalGradient(listOf(Color(0xFF2D2338), Color(0xFF0F0B13)), startY = 18f * u, endY = 66f * u))
                drawPath(hood, outline, style = stroke(0.7f))
                drawCircle(tint, radius = 1.6f * u, center = p(50f, 30f))
                drawCircle(tint.copy(alpha = 0.3f), radius = 3.6f * u, center = p(50f, 30f))
            }
            "sorcerer" -> {
                drawPath(path { m(34f, 38f); q(50f, 30f, 66f, 38f) }, Color(0xFFE8B04B), style = stroke(1.4f))
                drawPath(path { m(50f, 30f); l(47.5f, 34f); l(50f, 38f); l(52.5f, 34f); close() }, tint)
            }
            "fighter", "paladin" -> {
                val helm = path { m(32f, 50f); c(31f, 32f, 39f, 24f, 50f, 24f); c(61f, 24f, 69f, 32f, 68f, 50f); l(63f, 50f); c(62f, 40f, 58f, 37f, 50f, 37f); c(42f, 37f, 38f, 40f, 37f, 50f); close() }
                drawPath(helm, Brush.linearGradient(listOf(Color(0xFFEDEFF2), Color(0xFF7D838B)), start = p(36f, 24f), end = p(66f, 50f)))
                drawPath(helm, outline, style = stroke(0.7f))
                line(50f, 37f, 50f, 53f, Color(0xFFB6BBC2), 2.2f) // nose guard
                if (style == "paladin") {
                    drawPath(path { m(50f, 24f); c(56f, 14f, 66f, 12f, 72f, 18f); c(64f, 18f, 58f, 20f, 52f, 26f) }, Color(0xFFE0313F))
                    drawOval(Color(0xFFFFE7A3).copy(alpha = 0.6f), p(34f, 14f), Size(32f * u, 7f * u), style = stroke(0.9f))
                }
            }
            "cleric" -> {
                val mitre = path { m(38f, 34f); l(40f, 16f); l(50f, 10f); l(60f, 16f); l(62f, 34f); q(50f, 30f, 38f, 34f); close() }
                drawPath(mitre, Brush.verticalGradient(listOf(Color(0xFFF7F2E6), Color(0xFFCFC4AB)), startY = 10f * u, endY = 34f * u))
                drawPath(mitre, outline, style = stroke(0.6f))
                line(50f, 15f, 50f, 29f, Color(0xFFE8B04B), 1.6f); line(45.5f, 20f, 54.5f, 20f, Color(0xFFE8B04B), 1.6f)
            }
            "rogue", "ranger" -> {
                val c1 = if (style == "rogue") Color(0xFF2A2624) else Color(0xFF3E5A35)
                val hood = path { m(28f, 64f); c(25f, 40f, 33f, 22f, 50f, 20f); c(67f, 22f, 75f, 40f, 72f, 64f); c(68f, 50f, 64f, 38f, 50f, 35f); c(36f, 38f, 32f, 50f, 28f, 64f); close() }
                drawPath(hood, Brush.verticalGradient(listOf(c1.lighten(0.1f), c1.darken(0.5f)), startY = 20f * u, endY = 64f * u))
                drawPath(hood, outline, style = stroke(0.7f))
                if (style == "ranger") drawPath(path { m(66f, 30f); q(76f, 18f, 84f, 14f); q(78f, 22f, 68f, 33f); close() }, Color(0xFFE0313F))
            }
            "barbarian" -> {
                drawPath(path { m(33.5f, 46f); c(33f, 33f, 40f, 26f, 50f, 26f); c(60f, 26f, 67f, 33f, 66.5f, 46f); c(62f, 38f, 56f, 34f, 50f, 36f); c(44f, 34f, 38f, 38f, 33.5f, 46f); close() }, look.hair)
                line(34f, 38f, 66f, 38f, Color(0xFF8A5A2B), 2.4f)
            }
            "monk" -> line(34f, 38f, 66f, 38f, Color(0xFFE0313F), 2.2f)
            "druid" -> {
                listOf(-1f, 1f).forEach { s ->
                    val x = 50f + s * 10f
                    drawPath(path { m(x, 32f); l(x + s * 8f, 16f); m(x + s * 4f, 24f); l(x + s * 12f, 22f); m(x + s * 6f, 20f); l(x + s * 6f, 12f) }, Color(0xFF8A6A45), style = stroke(1.4f))
                }
                repeat(5) { i -> oval(38f + i * 6f, 33f, 2.6f, 1.6f, Color(0xFF4FA35A)) }
            }
            "bard" -> {
                drawPath(path { m(32f, 36f); c(36f, 24f, 60f, 22f, 70f, 32f); q(50f, 30f, 32f, 36f); close() }, Color(0xFF7B2D5E))
                drawPath(path { m(64f, 29f); c(74f, 18f, 84f, 16f, 90f, 18f); c(82f, 22f, 74f, 26f, 66f, 31f); close() }, Color(0xFFE8B04B))
            }
        }
        if (style == "wizard" || style == "azanael") {
            // Fringe peeking out under the hat brim.
            drawPath(path { m(35f, 38f); q(40f, 44f, 42f, 40f); q(46f, 45f, 48f, 39f); m(65f, 38f); q(60f, 44f, 58f, 40f) }, look.hair, style = stroke(1.6f))
        }

        // ---------- vignette ----------
        drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)), center = p(50f, 45f), radius = 62f * u))
    }

    // ---------- rim ----------
    drawCircle(Brush.sweepGradient(listOf(tint, Color(0xFFF7F4F1), tint.darken(0.4f), tint), center = p(50f, 50f)), radius = 49f * u, center = p(50f, 50f), style = stroke(2f))
    drawCircle(Color.Black.copy(alpha = 0.6f), radius = 47.6f * u, center = p(50f, 50f), style = stroke(0.6f))
}

private fun Color.darken(f: Float) = Color(red * (1 - f), green * (1 - f), blue * (1 - f), alpha)
private fun Color.lighten(f: Float) = Color(red + (1 - red) * f, green + (1 - green) * f, blue + (1 - blue) * f, alpha)
