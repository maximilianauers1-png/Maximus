@file:OptIn(ExperimentalLayoutApi::class)

package app.maximus.ui.dnd

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.maximus.dnd.domain.Ability
import app.maximus.dnd.domain.BuildGuides
import app.maximus.dnd.domain.CharacterSheet
import app.maximus.dnd.domain.LevelUp
import app.maximus.dnd.domain.NukeContext
import app.maximus.dnd.domain.NukeMath
import app.maximus.dnd.domain.Rules

/** Portrait, name, class line and the level-up button at the top of the sheet. */
@Composable
internal fun SheetHero(s: CharacterSheet, onLevelUp: () -> Unit) {
    val b = s.build
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.surface)))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CharacterPortrait(b, 72.dp, animated = true)
        Column(Modifier.weight(1f)) {
            Text(b.name.ifBlank { "Unnamed" }, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(s.classLine, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                "${s.race.name} · level ${b.totalLevel} · HP ${b.currentHp ?: s.maxHp}/${s.maxHp} · AC ${s.armorClass}",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (LevelUp.canLevel(b)) {
            Button(onClick = onLevelUp, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), modifier = Modifier.heightIn(min = 44.dp)) {
                Text("Level\nup", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/**
 * Fire and nuke calculator for evokers: every damage spell the character knows, cast with the best
 * slot, with Hexblade's Curse, Empowered Evocation, Elemental Adept (Fire) and Overchannel applied.
 * Expected values follow [NukeMath]; tap a line to roll one damage roll.
 */
@Composable
internal fun NukeCard(s: CharacterSheet, onRoll: (RollRequest) -> Unit) {
    val b = s.build
    val block = s.spellcasting.firstOrNull { it.classKey == "wizard" } ?: s.spellcasting.maxByOrNull { it.attackBonus } ?: return
    val wiz = b.levelOf("wizard")
    val evoker = b.classes.any { it.subclassKey == "evocation" }
    val hexblade = b.classes.any { it.subclassKey == "hexblade" }
    val known = b.spellKeys + s.spellGroups.flatMap { g -> g.spells.map { it.key } }
    val slots = buildList {
        s.spellSlots.forEachIndexed { i, n -> repeat(n) { add(i + 1) } }
        repeat(s.pactSlots.first) { add(s.pactSlots.second) }
    }
    var cursed by rememberSaveable { mutableStateOf(hexblade) }
    var resistant by rememberSaveable { mutableStateOf(false) }
    var targetAc by rememberSaveable { mutableIntStateOf(BuildGuides.typicalAc(b.totalLevel)) }
    var targetSave by rememberSaveable { mutableIntStateOf(2 + b.totalLevel / 4) }
    val ctx = NukeContext(
        spellAttack = block.attackBonus, spellDc = block.saveDc, intMod = s.modifiers.getValue(Ability.INT), prof = s.proficiency,
        empowered = evoker && wiz >= 10, cursed = cursed && hexblade, adeptFire = "elemental_adept_fire" in b.featKeys,
        targetAc = targetAc, targetSave = targetSave, resistant = resistant, overchannel = evoker && wiz >= 14,
        characterLevel = b.totalLevel, phlegethos = "flames_of_phlegethos" in b.featKeys
    )
    val lines = remember(ctx, known, slots) { NukeMath.lines(ctx, known, slots) }
    if (lines.isEmpty()) return

    DndCard("Fire & nuke calculator") {
        BodyText(
            listOfNotNull(
                if (ctx.empowered) "Empowered Evocation +${ctx.intMod}" else null,
                if (hexblade) "Hexblade's Curse +${ctx.prof}, crit 19–20" else null,
                if (ctx.phlegethos) "Flames of Phlegethos: fire 1s rerolled" else null,
                if (ctx.adeptFire) "Elemental Adept: fire 1s count as 2, resistance ignored" else null,
                if (ctx.overchannel) "Overchannel available" else null
            ).joinToString(" · ").ifBlank { "Expected damage against one target with your best slot." },
            muted = true
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
            if (hexblade) FilterChip(cursed, { cursed = !cursed }, label = { Text("Target cursed") })
            FilterChip(resistant, { resistant = !resistant }, label = { Text("Resists fire") })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Target AC", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Stepper(targetAc, { targetAc = it }, min = 5, max = 30)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Target save bonus", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Stepper(targetSave, { targetSave = it }, min = -5, max = 20)
        }
        lines.forEach { line ->
            Column(
                Modifier.fillMaxWidth().clickable {
                    onRoll(RollRequest("${line.name}" + if (line.slot > 0) " (level ${line.slot})" else "", rawExpression = line.roll))
                }.padding(vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(line.name + if (line.slot > 0) "  ·  slot ${line.slot}" else "", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text("≈ ${fmt1(line.expected)}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                }
                Text(
                    "${line.roll} · ${line.kind} · ${line.note}" + (line.maximised?.let { "  ·  overchannel ${fmt1(it)}" } ?: ""),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        BodyText("Save spells: expected = damage × (1 + fail chance) / 2. Typical AC for CR = your level: ${BuildGuides.typicalAc(b.totalLevel)}.", muted = true)
    }
}

/** Teleports the character can reach right now: spells, species features and feat spells. */
@Composable
internal fun MobilityCard(s: CharacterSheet) {
    val teleports = setOf("misty_step", "thunder_step", "dimension_door", "far_step", "benign_transposition", "scatter", "teleport",
        "teleportation_circle", "arcane_gate", "plane_shift", "cinder_step", "phoenix_gate", "blink", "word_of_recall")
    val spells = s.spellGroups.flatMap { g -> g.spells.filter { it.key in teleports }.map { it to g.title.removeSuffix(" spells") } }
        .distinctBy { it.first.key }.sortedBy { it.first.level }
    val traits = s.resources.filter { (name, uses) -> "teleport" in uses.lowercase() || name in setOf("Fey Step", "Phase Step", "Githyanki Psionics") }
    if (spells.isEmpty() && traits.isEmpty()) return
    DndCard("Teleport & mobility") {
        traits.forEach { (name, uses) -> StatRow(name, uses, emphasise = true) }
        spells.forEach { (spell, source) ->
            StatRow("${spell.name} (${if (spell.level == 0) "cantrip" else "level ${spell.level}"})", "${spell.castingTime} · ${spell.range} · $source")
        }
        val highest = (s.spellSlots.indexOfLast { it > 0 } + 1).coerceAtLeast(s.pactSlots.second)
        if (highest > 0) BodyText("Highest slot: level $highest. Proficiency bonus ${sign(s.proficiency)} · level ${s.build.totalLevel} of ${Rules.MAX_LEVEL}.", muted = true)
    }
}
