@file:OptIn(ExperimentalLayoutApi::class)

package app.maximus.ui.dnd

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.maximus.dnd.domain.BuildGuides
import app.maximus.dnd.domain.CharacterBuild
import app.maximus.dnd.domain.LevelUp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Full-screen level-up ceremony: a burst of embers and the new level, then the choices (follow the
 * build guide or pick a class, fixed or rolled hit points, subclass) and a summary of everything gained.
 */
@Composable
fun LevelUpScreen(build: CharacterBuild, onDismiss: () -> Unit, onConfirm: (CharacterBuild) -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        DndTheme { LevelUpContent(build, onDismiss, onConfirm) }
    }
}

@Composable
private fun LevelUpContent(build: CharacterBuild, onDismiss: () -> Unit, onConfirm: (CharacterBuild) -> Unit) {
    val guideClass = remember(build) { LevelUp.guideClass(build) }
    val guide = remember(build) { LevelUp.guideNext(build) }
    val options = remember(build) { LevelUp.classOptions(build) }
    var followGuide by rememberSaveable { mutableStateOf(guideClass != null) }
    var classKey by rememberSaveable { mutableStateOf(guideClass ?: build.classes.firstOrNull()?.classKey ?: options.first().key) }
    var subclass by rememberSaveable { mutableStateOf<String?>(null) }
    var rolled by rememberSaveable { mutableStateOf<Int?>(null) }
    var rolling by remember { mutableStateOf(false) }
    var shown by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    val chosen = if (followGuide && guideClass != null) guideClass else classKey
    val preview = remember(build, chosen) { LevelUp.preview(build, chosen) }
    val gains = remember(build, followGuide) { if (followGuide) LevelUp.guideGains(build) else emptyList() }
    val guideSub = remember(build, followGuide) {
        if (!followGuide || guide == null) null
        else BuildGuides.buildAt(guide, build.totalLevel + 1).classes.firstOrNull { it.classKey == chosen }?.subclassKey
    }
    val subclassMissing = preview.needsSubclass && !followGuide && subclass == null

    // Entrance: the number pops in after the burst.
    val pop = remember { Animatable(0.4f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, tween(650, easing = FastOutSlowInEasing)) }

    Surface(Modifier.fillMaxSize(), color = DndPalette.Ink) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Box(Modifier.fillMaxWidth().height(230.dp), contentAlignment = Alignment.Center) {
                EmberBurst(Modifier.fillMaxSize())
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.scale(pop.value)) {
                    Text("LEVEL UP", style = MaterialTheme.typography.labelLarge, color = DndPalette.Gold, letterSpacing = 4.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${preview.fromLevel}", fontSize = 40.sp, color = DndPalette.Ash, fontWeight = FontWeight.Light)
                        Text("  →  ", fontSize = 28.sp, color = DndPalette.Ember)
                        Text("${preview.toLevel}", fontSize = 76.sp, color = DndPalette.Bone, fontWeight = FontWeight.Black)
                    }
                    Text(
                        "${build.name.ifBlank { "Your hero" }} · ${preview.className} ${preview.newClassLevel}",
                        style = MaterialTheme.typography.titleMedium, color = DndPalette.Fog
                    )
                }
            }

            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // ----- Path -----
                if (guideClass != null && guide != null) {
                    ChoiceCard(
                        selected = followGuide,
                        title = "Follow the ${guide.name} plan",
                        subtitle = "Next: ${preview.takeIf { followGuide }?.className ?: guideClass.replaceFirstChar { it.uppercase() }}" +
                            (guide.steps.getOrNull(build.totalLevel)?.note?.takeIf { it.isNotBlank() }?.let { " — $it" } ?: ""),
                        onClick = { followGuide = true }
                    )
                    ChoiceCard(
                        selected = !followGuide,
                        title = "Choose freely",
                        subtitle = "Pick any class; feats and spells are added in the editor.",
                        onClick = { followGuide = false }
                    )
                }
                if (!followGuide || guideClass == null) {
                    DndCard("Class") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            options.forEach { c ->
                                val lvl = build.levelOf(c.key)
                                FilterChip(
                                    selected = classKey == c.key,
                                    onClick = { classKey = c.key; subclass = null },
                                    label = { Text(if (lvl > 0) "${c.name} $lvl → ${lvl + 1}" else "${c.name} (new)") }
                                )
                            }
                        }
                    }
                }
                preview.requirementWarning?.let { w ->
                    Text(w, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }

                // ----- Hit points -----
                DndCard("Hit points") {
                    val conText = if (preview.conMod >= 0) "+${preview.conMod}" else "${preview.conMod}"
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        HpOption(
                            selected = rolled == null && !rolling, big = "+${preview.fixedHpGain}", small = "Fixed (d${preview.hitDie} average $conText)",
                            modifier = Modifier.weight(1f), onClick = { rolled = null }
                        )
                        val rollGain = (rolled ?: shown).takeIf { rolled != null || rolling }?.let { maxOf(1, it + preview.conMod) }
                        HpOption(
                            selected = rolled != null || rolling,
                            big = rollGain?.let { "+$it" } ?: "d${preview.hitDie}",
                            small = rolled?.let { "Rolled $it $conText" } ?: if (rolling) "Rolling…" else "Tap to roll the hit die",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (!rolling) scope.launch {
                                    rolling = true
                                    repeat(12) { i -> shown = Random.nextInt(1, preview.hitDie + 1); delay(40L + i * 12L) }
                                    rolled = Random.nextInt(1, preview.hitDie + 1)
                                    rolling = false
                                }
                            }
                        )
                    }
                    BodyText("Rolling switches this character to rolled hit points; earlier levels keep their current values.", muted = true)
                }

                // ----- Subclass -----
                if (preview.needsSubclass) {
                    DndCard("Choose a subclass") {
                        if (followGuide && guideSub != null) {
                            StatRow("Plan", preview.subclassOptions.firstOrNull { it.key == guideSub }?.name ?: guideSub, emphasise = true)
                        } else FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            preview.subclassOptions.forEach { sc ->
                                FilterChip(selected = subclass == sc.key, onClick = { subclass = sc.key }, label = { Text(sc.name) })
                            }
                        }
                    }
                }

                // ----- What you gain -----
                DndCard("What you gain") {
                    if (preview.profAfter != preview.profBefore) StatRow("Proficiency bonus", "+${preview.profBefore} → +${preview.profAfter}", emphasise = true)
                    preview.features.forEach { (source, f) ->
                        Column(Modifier.padding(vertical = 4.dp)) {
                            Text(f.name, style = MaterialTheme.typography.titleSmall, color = DndPalette.CrimsonBright)
                            Text("$source · ${f.text}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (preview.asi) StatRow("Ability Score Improvement", if (followGuide) "from the plan" else "set it in the editor", emphasise = true)
                    gains.forEach { g -> Text("• $g", style = MaterialTheme.typography.bodyMedium) }
                    if (preview.features.isEmpty() && !preview.asi && gains.isEmpty() && preview.profAfter == preview.profBefore) {
                        BodyText("More hit points and a step closer to the next feature.", muted = true)
                    }
                }

                // ----- Spellcasting -----
                val slotsChanged = !preview.slotsBefore.contentEquals(preview.slotsAfter)
                val pactChanged = preview.pactBefore != preview.pactAfter
                if (slotsChanged || pactChanged || preview.cantripsAfter != preview.cantripsBefore || preview.spellsKnownAfter != preview.spellsKnownBefore) {
                    DndCard("Spellcasting") {
                        if (slotsChanged) {
                            (1..9).forEach { lvl ->
                                val a = preview.slotsBefore.getOrElse(lvl - 1) { 0 }
                                val z = preview.slotsAfter.getOrElse(lvl - 1) { 0 }
                                if (a != z) StatRow("Level $lvl slots", "$a → $z", emphasise = true)
                            }
                        }
                        if (pactChanged) StatRow(
                            "Pact slots",
                            "${preview.pactBefore.first} × L${preview.pactBefore.second} → ${preview.pactAfter.first} × L${preview.pactAfter.second}",
                            emphasise = true
                        )
                        if (preview.cantripsAfter != preview.cantripsBefore) StatRow("${preview.className} cantrips", "${preview.cantripsBefore} → ${preview.cantripsAfter}")
                        if (preview.spellsKnownAfter != preview.spellsKnownBefore) {
                            StatRow("${preview.className} spells known", "${preview.spellsKnownBefore ?: 0} → ${preview.spellsKnownAfter ?: 0}")
                        }
                        if (preview.classKey == "wizard") BodyText("Wizards copy two new spells into the spellbook every level.", muted = true)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { Text("Not now") }
                Button(
                    enabled = !rolling && !subclassMissing,
                    onClick = {
                        val next = if (followGuide && guideClass != null) LevelUp.applyGuide(build, rolled)
                        else LevelUp.apply(build, classKey, rolled, subclass)
                        onConfirm(next)
                    },
                    modifier = Modifier.weight(1.6f).heightIn(min = 52.dp)
                ) {
                    Text(if (subclassMissing) "Pick a subclass" else "Become level ${preview.toLevel}", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ChoiceCard(selected: Boolean, title: String, subtitle: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) DndPalette.Blood else DndPalette.Graphite,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) DndPalette.Crimson else DndPalette.Hairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = DndPalette.Bone)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = DndPalette.Fog)
        }
    }
}

@Composable
private fun HpOption(selected: Boolean, big: String, small: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .background(
                if (selected) Brush.verticalGradient(listOf(DndPalette.Crimson, DndPalette.Blood))
                else Brush.verticalGradient(listOf(DndPalette.Iron, DndPalette.Graphite)),
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(big, fontSize = 30.sp, fontWeight = FontWeight.Black, color = DndPalette.Bone)
        Text(small, style = MaterialTheme.typography.labelSmall, color = DndPalette.Fog, textAlign = TextAlign.Center)
    }
}

/** A radial flare with rotating rays and rising embers, drawn on a Canvas. */
@Composable
private fun EmberBurst(modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "burst")
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(18000, easing = LinearEasing)), label = "spin")
    val pulse by t.animateFloat(0.85f, 1.1f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")
    val rise by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "rise")
    val embers = remember { List(34) { Triple(Random.nextFloat(), Random.nextFloat(), 1.5f + Random.nextFloat() * 3.5f) } }
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height / 2)
        val r = size.minDimension * 0.42f * pulse
        drawCircle(
            Brush.radialGradient(listOf(DndPalette.Ember.copy(alpha = 0.55f), DndPalette.Crimson.copy(alpha = 0.25f), Color.Transparent), c, r * 1.6f),
            r * 1.6f, c
        )
        repeat(16) { i ->
            val a = ((spin + i * 22.5f) * PI / 180).toFloat()
            val inner = r * 0.55f
            val outer = r * (if (i % 2 == 0) 1.5f else 1.15f)
            drawLine(
                DndPalette.Gold.copy(alpha = if (i % 2 == 0) 0.35f else 0.18f),
                Offset(c.x + cos(a) * inner, c.y + sin(a) * inner), Offset(c.x + cos(a) * outer, c.y + sin(a) * outer),
                strokeWidth = if (i % 2 == 0) 4f else 2f
            )
        }
        drawCircle(DndPalette.Crimson.copy(alpha = 0.6f), r * 0.62f, c, style = Stroke(3f))
        drawCircle(DndPalette.Gold.copy(alpha = 0.35f), r * 0.7f, c, style = Stroke(1.5f))
        embers.forEach { (x, phase, radius) ->
            val p = (rise + phase) % 1f
            val y = size.height * (1f - p)
            val drift = sin((p * 6f + x * 10f).toDouble()).toFloat() * 14f
            drawCircle(
                (if (radius > 3.5f) DndPalette.Gold else DndPalette.Ember).copy(alpha = (1f - p) * 0.9f),
                radius, Offset(size.width * x + drift, y)
            )
        }
    }
}
