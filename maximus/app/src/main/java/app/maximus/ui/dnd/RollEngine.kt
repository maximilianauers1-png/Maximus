@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.maximus.ui.dnd

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.res.stringResource
import app.maximus.R
import androidx.compose.ui.unit.dp
import app.maximus.dnd.domain.DiceParser
import app.maximus.dnd.domain.DiceProbability
import app.maximus.dnd.domain.DiceRoller
import app.maximus.dnd.domain.RollResult
import kotlin.random.Random

/** What the sheet asks the dice engine to roll when the user taps a line. */
data class RollRequest(
    val label: String,
    /** Flat modifier for a d20 test; ignored when [rawExpression] is set. */
    val modifier: Int = 0,
    val rawExpression: String? = null,
    /** Second expression rolled alongside, used for weapon damage next to the attack roll. */
    val damageExpression: String? = null,
    val damageLabel: String = "Damage",
    val critRange: Int = 20
)

internal fun d20Expression(modifier: Int, advantage: Int): String {
    val dice = when {
        advantage > 0 -> "2d20kh1"
        advantage < 0 -> "2d20kl1"
        else -> "1d20"
    }
    return if (modifier == 0) dice else dice + (if (modifier > 0) "+$modifier" else "$modifier")
}

/**
 * Roll dialog. A d20 test shows the natural die, the modifier and the total, plus the probability of
 * beating a chosen DC; a damage roll shows the dice and their mean. Advantage and disadvantage reroll
 * immediately, and a critical hit doubles the damage dice (not the flat modifier), as the rules say.
 */
@Composable
fun RollDialog(request: RollRequest, onDismiss: () -> Unit, onLog: (String, Int, String) -> Unit) {
    val random = remember { Random(System.nanoTime()) }
    var advantage by remember(request) { mutableStateOf(0) }
    var seed by remember(request) { mutableStateOf(0) }
    var dc by remember(request) { mutableStateOf(15) }
    var critOverride by remember(request) { mutableStateOf<Boolean?>(null) }

    val expression = request.rawExpression ?: d20Expression(request.modifier, advantage)
    val result: RollResult? = remember(expression, seed) {
        runCatching { DiceRoller.roll(DiceParser.parse(expression), random) }.getOrNull()
    }
    val natural = result?.pools?.firstOrNull()?.dice?.firstOrNull { it.kept }?.value
    val isD20 = request.rawExpression == null

    val crit = critOverride ?: (isD20 && natural != null && natural >= request.critRange)

    fun reroll(mode: Int = advantage) {
        critOverride = null
        advantage = mode
        seed++
    }

    val damageExpr = request.damageExpression?.let { if (crit) doubleDice(it) else it }
    val damage: RollResult? = remember(damageExpr, seed) {
        damageExpr?.let { e -> runCatching { DiceRoller.roll(DiceParser.parse(e), random) }.getOrNull() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(request.label) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(expression, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "${result?.total ?: "—"}",
                    style = MaterialTheme.typography.displaySmall,
                    color = when {
                        isD20 && natural == 20 -> MaterialTheme.colorScheme.primary
                        isD20 && natural == 1 -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )
                result?.let { r ->
                    Text(detailText(r), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (isD20) {
                    if (natural == 20) Text(stringResource(R.string.dnd_table_nat20), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    if (natural == 1) Text(stringResource(R.string.dnd_table_nat1), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(stringResource(R.string.dnd_roll_dc), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Stepper(dc, { dc = it }, min = 1, max = 35)
                    }
                    val chance = remember(request.modifier, advantage, dc) {
                        val d = DiceProbability.of(DiceParser.parse(d20Expression(request.modifier, advantage)))
                        d.atLeast(dc)
                    }
                    StatRow(stringResource(R.string.dnd_roll_chance), "${fmt1(100 * chance)} %")
                }
                if (damageExpr != null) {
                    if (damage == null) {
                        Text(stringResource(R.string.dnd_roll_bad_dice), color = MaterialTheme.colorScheme.error)
                    } else {
                        val label = if (crit) stringResource(R.string.dnd_roll_critical) else request.damageLabel
                        StatRow(label, damage.total.toString(), emphasise = true)
                        BodyText("$damageExpr · ${detailText(damage)}", muted = true)
                    }
                    FilterChip(
                        selected = crit,
                        onClick = { critOverride = !crit },
                        label = { Text(stringResource(R.string.dnd_roll_critical_switch)) }
                    )
                }
                if (isD20) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            0 to R.string.dnd_table_normal,
                            1 to R.string.dnd_table_advantage,
                            -1 to R.string.dnd_table_disadvantage
                        ).forEach { (mode, label) ->
                            FilterChip(advantage == mode, { reroll(mode) }, label = { Text(stringResource(label)) })
                        }
                    }
                }
                OutlinedButton(onClick = { reroll() }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.dnd_roll_again))
                }
            }
        },
        confirmButton = {
            Button(enabled = result != null, onClick = {
                if (result != null) {
                    val damageDetail = damage?.let { " · ${it.total} (${damageExpr})" }.orEmpty()
                    onLog(expression, result.total, detailText(result) + damageDetail)
                    onDismiss()
                }
            }) { Text(stringResource(R.string.dnd_roll_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.dnd_roll_close)) } }
    )
}

internal fun detailText(r: RollResult): String = r.pools.joinToString("; ") { p ->
    p.dice.joinToString(" ") { d -> if (d.kept) "${d.value}" else "(${d.value})" }
}

/**
 * Doubles only the dice of a damage expression, leaving flat modifiers alone: "1d8+3" becomes "2d8+3".
 * Expressions the parser cannot split are returned unchanged.
 */
fun doubleDice(expression: String): String {
    val regex = Regex("(\\d*)[dD](\\d+)")
    return regex.replace(expression) { m ->
        val count = m.groupValues[1].toIntOrNull() ?: 1
        "${count * 2}d${m.groupValues[2]}"
    }
}
