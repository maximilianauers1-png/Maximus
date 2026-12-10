@file:OptIn(ExperimentalLayoutApi::class)

package app.maximus.ui.dnd

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.maximus.R
import app.maximus.core.app.AppServices
import app.maximus.dnd.data.DndCodec
import app.maximus.dnd.domain.Ability
import app.maximus.dnd.domain.CharacterBuild
import app.maximus.dnd.domain.CharacterBuilder
import app.maximus.dnd.domain.CharacterSheet
import app.maximus.dnd.domain.AttackLine
import app.maximus.dnd.domain.adjustHitPoints
import app.maximus.dnd.domain.EldritchInvocations
import app.maximus.dnd.domain.FightingStyles
import app.maximus.dnd.domain.MetamagicOptions
import app.maximus.dnd.domain.PactBoons
import app.maximus.dnd.domain.Spell
import app.maximus.dnd.domain.Spells
import app.maximus.dnd.domain.SpellGroup
import app.maximus.dnd.domain.SpellOwnership
import app.maximus.dnd.domain.SrdClasses
import app.maximus.chat.domain.Focus
import app.maximus.chat.domain.ModuleContext
import app.maximus.ui.chat.AskMaximusButton
import app.maximus.ui.chat.AskMaximusSheet
import app.maximus.ui.chat.AskRequest
import app.maximus.ui.components.Glyph
import app.maximus.ui.components.GlyphButton
import app.maximus.ui.components.GlyphIcon
import app.maximus.ui.components.Hairline
import app.maximus.ui.components.MaximusTopBar
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

private val SHEET_TABS = listOf(
    R.string.dnd_sheet_overview, R.string.dnd_sheet_skills, R.string.dnd_nav_combat,
    R.string.dnd_sheet_spells, R.string.dnd_sheet_more
)
private val SHEET_DETAIL_TABS = listOf(R.string.dnd_sheet_gear, R.string.dnd_sheet_features, R.string.dnd_sheet_story)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharacterSheetScreen(
    services: AppServices,
    characterId: Long,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onOpenChat: () -> Unit = {},
    startInCombat: Boolean = false
) = DndTheme {
    var ask by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var build by remember { mutableStateOf<CharacterBuild?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableIntStateOf(if (startInCombat) 2 else 0) }
    var roll by remember { mutableStateOf<RollRequest?>(null) }
    var details by rememberSaveable { mutableIntStateOf(0) }
    var saveFailed by remember { mutableStateOf(false) }
    var leveling by rememberSaveable { mutableStateOf(false) }
    val sections = rememberSaveableStateHolder()

    LaunchedEffect(characterId) {
        build = services.dnd.character(characterId)?.let { DndCodec.decodeCharacter(it.payload) }
        loaded = true
    }

    /** Persists a change to the build immediately; the sheet is a live document, not a preview. */
    fun update(transform: (CharacterBuild) -> CharacterBuild) {
        val current = build ?: return
        val next = transform(current)
        build = next
        val sheet = CharacterBuilder.build(next)
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            withContext(NonCancellable) {
                saveFailed = runCatching {
                    services.dnd.saveCharacter(characterId, next.name.ifBlank { "Unnamed" }, summaryOf(sheet), DndCodec.encode(next))
                }.isFailure
            }
        }
    }

    val b = build
    Scaffold(
        topBar = {
            MaximusTopBar(
                title = b?.name?.ifBlank { "Unnamed" } ?: "Character",
                onBack = onBack,
                actions = {
                    if (build != null) AskMaximusButton(onClick = { ask = true }, compact = true)
                    GlyphButton(Glyph.GEAR, "Edit", { onEdit(characterId) })
                }
            )
        }
    ) { padding ->
        if (!loaded) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        if (b == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { Text("This character no longer exists.") }
            return@Scaffold
        }
        val sheet = remember(b) { CharacterBuilder.build(b) }
        Box(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.fillMaxSize()) {
                SheetHero(sheet, onLevelUp = { leveling = true })
                PrimaryScrollableTabRow(selectedTabIndex = tab, edgePadding = 12.dp) {
                    SHEET_TABS.forEachIndexed { index, label ->
                        Tab(selected = tab == index, onClick = { tab = index }, text = { Text(stringResource(label)) })
                    }
                }
                if (tab == 4) {
                    SecondaryTabRow(selectedTabIndex = details) {
                        SHEET_DETAIL_TABS.forEachIndexed { index, label ->
                            Tab(selected = details == index, onClick = { details = index }, text = { Text(stringResource(label)) })
                        }
                    }
                }
                if (saveFailed) Text(
                    stringResource(R.string.dnd_sheet_save_error),
                    color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp)
                )
                sections.SaveableStateProvider(if (tab == 4) "$tab/$details" else "$tab") {
                    when (tab) {
                        0 -> CoreTab(sheet, { roll = it }, ::update)
                        1 -> SkillsTab(sheet) { roll = it }
                        2 -> CombatTab(sheet, { roll = it }, ::update)
                        3 -> SpellsTab(sheet, { roll = it }, ::update)
                        else -> when (details) {
                            0 -> GearTab(sheet, ::update)
                            1 -> FeaturesTab(sheet)
                            else -> StoryTab(sheet)
                        }
                    }
                }
            }
            QuickRollBubble(services)
        }
    }

    val levelBuild = build
    if (leveling && levelBuild != null) {
        LevelUpScreen(
            build = levelBuild,
            onDismiss = { leveling = false },
            onConfirm = { next -> leveling = false; update { next } }
        )
    }

    roll?.let { r ->
        RollDialog(r, onDismiss = { roll = null }) { expr, total, detail ->
            scope.launch { services.dnd.addRoll(expr, r.label, total, detail) }
        }
    }

    val current = build
    if (ask && current != null) {
        AskMaximusSheet(
            services.chat,
            AskRequest(
                current.name.ifBlank { "Character" }, Focus.DND,
                listOf("How do I optimise this character up to level 20?", "Which spells should I prepare today?", "How do I play this character best in combat?",
                    "Which feats or invocations fit?", "Write me a short backstory"),
                context = { ModuleContext.dnd(CharacterBuilder.build(current)) }
            ),
            onDismiss = { ask = false },
            onOpenChat = { ask = false; onOpenChat() }
        )
    }
}

fun summaryOf(s: CharacterSheet): String =
    "${s.race.name} · ${s.classLine} · AC ${s.armorClass} · ${s.maxHp} HP"

// ---------------------------------------------------------------- Core

@Composable
private fun CoreTab(s: CharacterSheet, onRoll: (RollRequest) -> Unit, update: ((CharacterBuild) -> CharacterBuild) -> Unit) {
    val b = s.build
    val currentHp = b.currentHp ?: s.maxHp
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            DndCard("Identity") {
                StatRow("Species", s.race.name)
                StatRow("Class", s.classLine)
                StatRow("Background", s.background.name)
                StatRow("Level", "${b.totalLevel}  (proficiency ${sign(s.proficiency)})", emphasise = true)
                if (b.alignment.isNotBlank()) StatRow("Alignment", b.alignment)
                if (b.player.isNotBlank()) StatRow("Player", b.player)
            }
        }
        item {
            DndCard("Ability scores — tap to roll a check") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Ability.entries.forEach { a ->
                        StatBox(
                            label = a.short,
                            big = sign(s.modifiers.getValue(a)),
                            small = "${s.scores.getValue(a)}",
                            modifier = Modifier.width(96.dp),
                            onClick = { onRoll(RollRequest("${a.short} check", s.modifiers.getValue(a))) }
                        )
                    }
                }
            }
        }
        item {
            DndCard("Saving throws — tap to roll") {
                Ability.entries.forEach { a ->
                    val proficient = a in s.saveProficiencies
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clickable { onRoll(RollRequest("${a.short} saving throw", s.saves.getValue(a))) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (proficient) "●" else "○",
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(22.dp)
                        )
                        Text(a.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text(sign(s.saves.getValue(a)), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        item {
            DndCard("Defence") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBox("Armour class", "${s.armorClass}", s.armorNote, modifier = Modifier.width(140.dp))
                    StatBox("Initiative", sign(s.initiative), "tap to roll", modifier = Modifier.width(110.dp)) {
                        onRoll(RollRequest("Initiative", s.initiative))
                    }
                    StatBox("Speed", "${s.speed} ft", if (s.darkvision > 0) "darkvision ${s.darkvision} ft" else null, modifier = Modifier.width(110.dp))
                }
            }
        }
        item {
            DndCard("Hit points") {
                StatRow("Maximum", "${s.maxHp}", emphasise = true)
                LinearProgressIndicator(
                    progress = { (currentHp.toFloat() / s.maxHp).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Current", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Stepper(currentHp, { v -> update { it.copy(currentHp = v) } }, min = 0, max = s.maxHp + 100)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Temporary", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Stepper(b.tempHp, { v -> update { it.copy(tempHp = v) } }, min = 0, max = 200)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Exhaustion", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Stepper(b.exhaustion, { v -> update { it.copy(exhaustion = v) } }, min = 0, max = 6)
                }
                StatRow("Hit dice", s.hitDice.entries.sortedBy { it.key }.joinToString("  ") { "${it.value}d${it.key}" })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                    TextButton(onClick = { onRoll(RollRequest("Death saving throw", 0)) }) { Text("Death save") }
                    TextButton(onClick = { update { it.copy(currentHp = s.maxHp, tempHp = 0, hitDiceSpent = 0, deathFailures = 0, deathSuccesses = 0) } }) {
                        Text("Long rest")
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(b.inspiration, { v -> update { it.copy(inspiration = v) } })
                    Text("Inspiration", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item {
            DndCard("Senses") {
                StatRow("Passive Perception", "${s.passivePerception}")
                StatRow("Passive Investigation", "${s.passiveInvestigation}")
                StatRow("Passive Insight", "${s.passiveInsight}")
                StatRow("Carrying capacity", "${fmt1(s.carriedLb)} / ${fmt1(s.carryCapacityLb)} lb")
            }
        }
        if (s.warnings.isNotEmpty()) {
            item {
                DndCard("Rule checks") {
                    s.warnings.forEach { w ->
                        Text(w, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp))
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Skills

@Composable
private fun SkillsTab(s: CharacterSheet, onRoll: (RollRequest) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            DndCard("Skills — tap to roll") {
                Text(
                    "◆ expertise   ● proficient   ◐ half proficiency   ○ untrained",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                )
                s.skills.sortedBy { it.skill.name }.forEach { line ->
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clickable { onRoll(RollRequest("${skillName(line.skill)} check", line.bonus)) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            when {
                                line.expert -> "◆"
                                line.proficient -> "●"
                                line.halfProficient -> "◐"
                                else -> "○"
                            },
                            color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(skillName(line.skill), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(line.skill.ability.short, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(sign(line.bonus), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        item {
            DndCard("Other proficiencies") {
                StatRow("Armour", s.classes.firstOrNull()?.first?.armor ?: "—")
                StatRow("Weapons", s.classes.firstOrNull()?.first?.weapons ?: "—")
                StatRow("Tools", listOf(s.classes.firstOrNull()?.first?.tools, s.background.tools, s.build.toolProficiencies)
                    .filter { !it.isNullOrBlank() && it != "—" }.joinToString(", ").ifBlank { "—" })
                StatRow("Languages", (s.race.languages + s.build.languages.split(",").map { it.trim() })
                    .filter { it.isNotBlank() }.joinToString(", "))
                if (s.build.otherProficiencies.isNotBlank()) BodyText(s.build.otherProficiencies)
            }
        }
    }
}

// ---------------------------------------------------------------- Combat

@Composable
private fun CombatTab(s: CharacterSheet, onRoll: (RollRequest) -> Unit, update: ((CharacterBuild) -> CharacterBuild) -> Unit) {
    var hpDialog by rememberSaveable { mutableStateOf(false) }
    val hp = s.build.currentHp ?: s.maxHp
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            DndCard(stringResource(R.string.dnd_vitals)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBox(stringResource(R.string.dnd_vitals_hp), "$hp / ${s.maxHp}", modifier = Modifier.weight(1.3f)) {
                        hpDialog = true
                    }
                    StatBox(stringResource(R.string.dnd_vitals_ac), s.armorClass.toString(), modifier = Modifier.weight(0.7f))
                    val initiative = stringResource(R.string.dnd_nav_initiative)
                    StatBox(initiative, sign(s.initiative), modifier = Modifier.weight(1f)) {
                        onRoll(RollRequest(initiative, s.initiative))
                    }
                }
                LinearProgressIndicator(
                    progress = { (hp.toFloat() / s.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
                )
                if (s.build.tempHp > 0) BodyText(stringResource(R.string.dnd_vitals_temp, s.build.tempHp), muted = true)
                OutlinedButton(onClick = { hpDialog = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.dnd_combat_hp_change))
                }
            }
        }
        item {
            DndCard(stringResource(R.string.dnd_attacks)) {
                if (s.attacks.isEmpty()) BodyText(stringResource(R.string.dnd_no_attacks), muted = true)
                s.attacks.forEachIndexed { index, attack ->
                    if (index != 0) Hairline()
                    CombatAttackRow(attack, onRoll)
                }
            }
        }
        if (s.spellAttacks.isNotEmpty()) {
            item {
                DndCard(stringResource(R.string.dnd_spell_attacks)) {
                    s.spellAttacks.forEachIndexed { index, attack ->
                        if (index != 0) Hairline()
                        CombatAttackRow(attack, onRoll)
                    }
                }
            }
        }
        if (s.spellcasting.isNotEmpty()) {
            item { NukeCard(s, onRoll) }
            item { MobilityCard(s) }
        }
        if (s.resources.isNotEmpty()) {
            item {
                DndCard(stringResource(R.string.dnd_class_resources)) {
                    s.resources.forEach { (name, value) -> StatRow(name, value) }
                }
            }
        }
        item {
            DndCard("Defence and movement") {
                StatRow("Armour class", "${s.armorClass}", emphasise = true)
                StatRow("Armour", s.armorNote)
                StatRow("Initiative", sign(s.initiative))
                StatRow("Speed", "${s.speed} ft")
                if (s.darkvision > 0) StatRow("Darkvision", "${s.darkvision} ft")
            }
        }
        item {
            DndCard("Hit points and resources") {
                val current = s.build.currentHp ?: s.maxHp
                StatRow("Hit points", "$current / ${s.maxHp}", emphasise = true)
                if (s.build.tempHp > 0) StatRow("Temporary", "${s.build.tempHp}")
                StatRow("Hit dice spent", "${s.build.hitDiceSpent}")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Spend a hit die", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Stepper(s.build.hitDiceSpent, { v -> update { it.copy(hitDiceSpent = v) } }, min = 0, max = s.build.totalLevel)
                }
                val die = s.hitDice.keys.maxOrNull() ?: 8
                TextButton(onClick = {
                    onRoll(RollRequest("Hit die (d$die + CON)", rawExpression = "1d$die${signExpr(s.modifiers.getValue(Ability.CON))}"))
                }) { Text("Roll a hit die") }
            }
        }
        item {
            DndCard("Conditions and death saves") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Death save successes", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Stepper(s.build.deathSuccesses, { v -> update { it.copy(deathSuccesses = v) } }, min = 0, max = 3)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Death save failures", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Stepper(s.build.deathFailures, { v -> update { it.copy(deathFailures = v) } }, min = 0, max = 3)
                }
                BodyText("Three successes stabilise you; three failures kill you. A natural 20 restores 1 hit point, a natural 1 counts as two failures.", muted = true)
            }
        }
    }
    if (hpDialog) {
        HpDialog(
            s.build.name, hp, s.maxHp, onDismiss = { hpDialog = false },
            onApply = { delta -> hpDialog = false; update { it.adjustHitPoints(s.maxHp, delta) } },
            tempHp = s.build.tempHp
        )
    }
}

@Composable
private fun CombatAttackRow(attack: AttackLine, onRoll: (RollRequest) -> Unit) {
    val damageLabel = stringResource(R.string.dnd_roll_damage, attack.damageType)
    Column(
        Modifier.fillMaxWidth().clickable {
            onRoll(RollRequest(attack.name, attack.attackBonus,
                damageExpression = attack.damage.filterNot(Char::isWhitespace), damageLabel = damageLabel))
        }.heightIn(min = 56.dp).padding(vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(attack.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(sign(attack.attackBonus), style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"))
            GlyphIcon(Glyph.DICE, tint = MaterialTheme.colorScheme.primary, size = 18.dp)
        }
        Text("${attack.damage} ${attack.damageType} · ${attack.range}",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (attack.properties.isNotBlank()) BodyText(attack.properties, muted = true)
    }
}

private fun signExpr(v: Int) = if (v >= 0) "+$v" else "$v"

// ---------------------------------------------------------------- Spells

/**
 * Spells split by the class that casts them. A Wizard / Warlock sees a wizard block (INT, its own DC and
 * attack) and a warlock block (CHA, pact slots), plus the species' innate magic and off-list spells.
 * Tapping the chip on a spell that two classes share moves it to the other class.
 */
@Composable
private fun SpellsTab(s: CharacterSheet, onRoll: (RollRequest) -> Unit, update: ((CharacterBuild) -> CharacterBuild) -> Unit) {
    val homebrewSpells = s.build.homebrew.filter { it.kind == app.maximus.dnd.domain.HomebrewKind.SPELL }
    var query by rememberSaveable { mutableStateOf("") }
    var preparedOnly by rememberSaveable { mutableStateOf(false) }
    var groupFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val prepared = s.build.preparedKeys
    val searched = query.trim()
    val groups = s.spellGroups.filter { groupFilter == null || it.key == groupFilter }
    val anySpells = s.spellGroups.any { it.spells.isNotEmpty() } || homebrewSpells.isNotEmpty()
    fun visible(spell: Spell, group: SpellGroup) = spell.name.contains(searched, ignoreCase = true) &&
        (!preparedOnly || spell.level == 0 || spell.key in prepared || group.key == SpellOwnership.SPECIES)
    val homebrewShown = if (preparedOnly || (groupFilter != null && groupFilter != SpellOwnership.OTHER)) emptyList()
        else homebrewSpells.filter { it.name.contains(searched, ignoreCase = true) }

    LazyColumn(contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (anySpells) {
            item {
                OutlinedTextField(
                    query, { query = it }, label = { Text(stringResource(R.string.dnd_spell_search)) },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                    if (s.spellGroups.size > 1) {
                        FilterChip(groupFilter == null, { groupFilter = null }, label = { Text("All sources") })
                        s.spellGroups.forEach { g ->
                            FilterChip(groupFilter == g.key, { groupFilter = g.key }, label = { Text(g.title.removeSuffix(" spells")) })
                        }
                    }
                    if (prepared.isNotEmpty()) {
                        FilterChip(preparedOnly, { preparedOnly = !preparedOnly }, label = { Text(stringResource(R.string.dnd_spell_prepared)) })
                    }
                }
            }
        }
        if (s.spellcasting.isEmpty() && !anySpells) {
            item { DndCard("Spellcasting") { BodyText("This character has no spellcasting.", muted = true) } }
        }
        if (query.isBlank() && !preparedOnly && groupFilter == null) item { SlotsCard(s) }
        groups.forEach { group ->
            val shown = group.spells.filter { visible(it, group) }
            val block = s.spellcasting.firstOrNull { it.classKey == group.key }
            if (shown.isEmpty() && query.isNotBlank()) return@forEach
            item(key = "group-${group.key}") {
                DndCard(group.title) {
                    if (group.note.isNotBlank()) BodyText(group.note, muted = true)
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        group.ability?.let { StatBox("Ability", it.short, modifier = Modifier.weight(1f)) }
                        group.saveDc?.let { StatBox("Save DC", "$it", modifier = Modifier.weight(1f)) }
                        group.attackBonus?.let { atk ->
                            StatBox("Attack", sign(atk), "tap to roll", modifier = Modifier.weight(1f)) {
                                onRoll(RollRequest("${group.title.removeSuffix(" spells")} spell attack", atk))
                            }
                        }
                    }
                    if (block != null) {
                        val mine = group.spells
                        val cantrips = mine.count { it.level == 0 }
                        val leveled = mine.count { it.level > 0 }
                        StatRow("Cantrips", "$cantrips / ${block.cantripsKnown}", emphasise = cantrips > block.cantripsKnown)
                        block.spellsKnown?.let { StatRow("Spells known", "$leveled / $it", emphasise = leveled > it) }
                        block.spellsPrepared?.let { StatRow("Can prepare", "$it  (marked: ${mine.count { sp -> sp.level > 0 && sp.key in prepared }})") }
                        if (block.classKey == "warlock" && s.pactSlots.first > 0) {
                            StatRow("Pact slots", "${s.pactSlots.first} × level ${s.pactSlots.second} (short rest)", emphasise = true)
                        }
                    }
                    if (shown.isEmpty()) BodyText(if (group.spells.isEmpty()) "No spells assigned yet. Add them in the editor." else stringResource(R.string.dnd_spell_empty_results), muted = true)
                    shown.groupBy { it.level }.toSortedMap().forEach { (level, spells) ->
                        Text(
                            if (level == 0) "Cantrips" else "Level $level",
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
                        )
                        spells.forEach { spell ->
                            val others = if (group.key == SpellOwnership.SPECIES) emptyList()
                                else SpellOwnership.candidates(s.build, spell).filter { it != group.key }
                            SpellRow(spell, spell.key in prepared || group.key == SpellOwnership.SPECIES, onRoll, others) { target ->
                                update { it.copy(spellClasses = it.spellClasses + (spell.key to target)) }
                            }
                        }
                    }
                }
            }
        }
        if (homebrewShown.isNotEmpty()) {
            item {
                DndCard("Homebrew spells") {
                    homebrewShown.forEach { h ->
                        Text(h.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                        BodyText(h.text, muted = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun SlotsCard(s: CharacterSheet) {
    DndCard("Spell slots") {
        val slots = s.spellSlots
        if (slots.all { it == 0 } && s.pactSlots.first == 0) {
            BodyText("No spell slots.", muted = true)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                slots.forEachIndexed { i, n -> if (n > 0) StatBox("Level ${i + 1}", "$n", modifier = Modifier.width(76.dp)) }
                if (s.pactSlots.first > 0) StatBox("Pact", "${s.pactSlots.first}×${s.pactSlots.second}", "short rest", modifier = Modifier.width(96.dp))
            }
            if (s.pactSlots.first > 0 && slots.any { it > 0 }) {
                BodyText("Multiclass rule: pact slots and spell slots are interchangeable — any of your spells can use either.", muted = true)
            }
        }
    }
}

@Composable
private fun SpellRow(spell: Spell, prepared: Boolean, onRoll: (RollRequest) -> Unit, moveTo: List<String> = emptyList(), onMove: (String) -> Unit = {}) {
    var open by remember(spell.key) { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth().clickable { open = !open }.padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (prepared) "●" else "○", color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(20.dp))
            Text(spell.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(spell.school.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            listOfNotNull(
                spell.castingTime, spell.range, spell.components, spell.duration,
                if (spell.concentration) "concentration" else null,
                if (spell.ritual) "ritual" else null,
                if (spell.source == app.maximus.dnd.domain.ContentSource.HOMEBREW) "homebrew" else null
            ).joinToString(" · "),
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(start = 20.dp)
        )
        if (open) {
            BodyText(spell.text, modifier = Modifier.padding(start = 20.dp))
            val dice = Regex("\\d+d\\d+").findAll(spell.text).map { it.value }.distinct().take(3).toList()
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(start = 20.dp, top = 4.dp)) {
                dice.forEach { d ->
                    AssistChip(onClick = { onRoll(RollRequest("${spell.name} — $d", rawExpression = d)) }, label = { Text("Roll $d") })
                }
                moveTo.forEach { k ->
                    AssistChip(onClick = { onMove(k) }, label = { Text("Cast as ${SrdClasses.byKey[k]?.name ?: k}") })
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Gear

@Composable
private fun GearTab(s: CharacterSheet, update: ((CharacterBuild) -> CharacterBuild) -> Unit) {
    val b = s.build
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            DndCard("Carried weight") {
                StatRow("Carried", "${fmt1(s.carriedLb)} lb")
                StatRow("Capacity", "${fmt1(s.carryCapacityLb)} lb")
                StatRow("Push, drag or lift", "${fmt1(2 * s.carryCapacityLb)} lb")
                if (s.carriedLb > s.carryCapacityLb) {
                    Text("You are over your capacity and cannot move.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                }
            }
        }
        item {
            DndCard("Money") {
                listOf("Platinum" to b.currency.pp, "Gold" to b.currency.gp, "Electrum" to b.currency.ep,
                    "Silver" to b.currency.sp, "Copper" to b.currency.cp).forEach { (label, value) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Stepper(value, { v ->
                            update {
                                it.copy(currency = when (label) {
                                    "Platinum" -> it.currency.copy(pp = v)
                                    "Gold" -> it.currency.copy(gp = v)
                                    "Electrum" -> it.currency.copy(ep = v)
                                    "Silver" -> it.currency.copy(sp = v)
                                    else -> it.currency.copy(cp = v)
                                })
                            }
                        }, min = 0, max = 99999, step = 1)
                    }
                }
                StatRow("Total value", "${fmt1(b.currency.totalGp)} gp")
            }
        }
        item {
            DndCard("Inventory") {
                if (b.inventory.isEmpty()) BodyText("Empty. Add items in the editor.", muted = true)
                b.inventory.forEachIndexed { index, item ->
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                item.name.ifBlank { "Item" },
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis
                            )
                            Stepper(item.quantity, { v ->
                                update { bb -> bb.copy(inventory = bb.inventory.mapIndexed { i, it2 -> if (i == index) it2.copy(quantity = v) else it2 }) }
                            }, min = 0, max = 999)
                        }
                        val meta = listOfNotNull(
                            if (item.weightLb > 0) "${fmt1(item.totalWeight)} lb" else null,
                            if (item.equipped) "equipped" else null,
                            if (item.attuned) "attuned" else null
                        ).joinToString(" · ")
                        if (meta.isNotBlank()) {
                            Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                        }
                        if (item.note.isNotBlank()) BodyText(item.note, muted = true)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Features

@Composable
private fun FeaturesTab(s: CharacterSheet) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            DndCard("${s.race.name} traits") {
                Text(s.race.source.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                s.race.traits.forEach { trait ->
                    Text(trait.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                    BodyText(trait.text, muted = true)
                }
            }
        }
        item {
            DndCard("Background: ${s.background.name}") {
                BodyText(s.background.feature)
                StatRow("Skills", s.background.skills.joinToString(", ") { skillName(it) })
                StatRow("Tools", s.background.tools)
                BodyText("Equipment: ${s.background.equipment}", muted = true)
            }
        }
        if (s.feats.isNotEmpty()) {
            item {
                DndCard("Feats") {
                    s.feats.forEach { feat ->
                        Text(feat.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                        if (feat.prerequisite != "—") {
                            Text("Prerequisite: ${feat.prerequisite}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                        }
                        BodyText(feat.text, muted = true)
                    }
                }
            }
        }
        val b = s.build
        val options = b.invocationKeys.mapNotNull { EldritchInvocations.byKey[it] }.map { "Invocation" to it } +
            b.metamagicKeys.mapNotNull { MetamagicOptions.byKey[it] }.map { "Metamagic" to it } +
            listOfNotNull(b.pactBoon?.let { PactBoons.byKey[it] }).map { "Pact boon" to it } +
            b.fightingStyles.mapNotNull { FightingStyles.byKey[it] }.map { "Fighting style" to it }
        if (options.isNotEmpty()) {
            item {
                DndCard("Class options") {
                    options.forEach { (kind, o) ->
                        Text(o.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                        Text("$kind · ${o.source.label}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                        BodyText(o.text, muted = true)
                    }
                }
            }
        }
        item {
            DndCard("Class features") {
                if (s.features.isEmpty()) BodyText("None yet.", muted = true)
                s.features.forEach { (source, feature) ->
                    Text(
                        "${feature.level}. ${feature.name}",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                    Text(source, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                    BodyText(feature.text, muted = true)
                }
            }
        }
        val homebrew = s.build.homebrew.filter { it.kind != app.maximus.dnd.domain.HomebrewKind.SPELL }
        if (homebrew.isNotEmpty()) {
            item {
                DndCard("Homebrew") {
                    homebrew.forEach { h ->
                        Text(h.name.ifBlank { h.kind.label }, style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                        Text(h.kind.label + if (h.effect.isNotBlank()) "  ·  effect ${h.effect}" else "",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                        BodyText(h.text, muted = true)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Story

@Composable
private fun StoryTab(s: CharacterSheet) {
    val b = s.build
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            DndCard("Personality") {
                if (b.personality.isBlank() && b.ideals.isBlank() && b.bonds.isBlank() && b.flaws.isBlank()) {
                    BodyText("Nothing written yet. Fill this in from the editor.", muted = true)
                }
                if (b.personality.isNotBlank()) { StatRow("Traits", ""); BodyText(b.personality) }
                if (b.ideals.isNotBlank()) { StatRow("Ideals", ""); BodyText(b.ideals) }
                if (b.bonds.isNotBlank()) { StatRow("Bonds", ""); BodyText(b.bonds) }
                if (b.flaws.isNotBlank()) { StatRow("Flaws", ""); BodyText(b.flaws) }
            }
        }
        if (b.appearance.isNotBlank()) item { DndCard("Appearance") { BodyText(b.appearance) } }
        if (b.backstory.isNotBlank()) item { DndCard("Backstory") { BodyText(b.backstory) } }
        if (b.notes.isNotBlank()) item { DndCard("Notes") { BodyText(b.notes) } }
    }
}
