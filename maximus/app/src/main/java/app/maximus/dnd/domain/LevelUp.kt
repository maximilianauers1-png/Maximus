package app.maximus.dnd.domain

/** Everything that changes when a character gains one level in [classKey]. */
data class LevelUpPreview(
    val fromLevel: Int,
    val toLevel: Int,
    val classKey: String,
    val className: String,
    val newClassLevel: Int,
    val newMulticlass: Boolean,
    val hitDie: Int,
    val conMod: Int,
    /** Hit points gained with the fixed value (average, or maximum if the character uses maximum HP). */
    val fixedHpGain: Int,
    val profBefore: Int,
    val profAfter: Int,
    val features: List<Pair<String, ClassFeature>>,
    val needsSubclass: Boolean,
    val subclassOptions: List<Subclass>,
    val asi: Boolean,
    val slotsBefore: IntArray,
    val slotsAfter: IntArray,
    val pactBefore: Pair<Int, Int>,
    val pactAfter: Pair<Int, Int>,
    val cantripsBefore: Int,
    val cantripsAfter: Int,
    val spellsKnownBefore: Int?,
    val spellsKnownAfter: Int?,
    val requirementWarning: String?
)

/**
 * Level-up bookkeeping. Hit points for later levels follow the builder: the first class's first level
 * is the full hit die, every other level gains the per-method value + CON. With rolled hit points the
 * roll list is kept in the builder's order (classes in order, levels ascending within a class), so a
 * new roll is inserted at the position of the class that gains the level.
 */
object LevelUp {
    fun canLevel(b: CharacterBuild): Boolean = b.classes.sumOf { it.level } < Rules.MAX_LEVEL

    /** Classes the character may take next: existing classes first, then every other class. */
    fun classOptions(b: CharacterBuild): List<CharacterClass> {
        val own = b.classes.mapNotNull { SrdClasses.byKey[it.classKey] }
        return own + SrdClasses.all.filter { c -> own.none { it.key == c.key } }
    }

    /** Class the attached build guide takes next, if any. */
    fun guideNext(b: CharacterBuild): BuildGuide? = b.guideKey?.let { BuildGuides.byKey[it] }?.takeIf { canLevel(b) }

    fun guideClass(b: CharacterBuild): String? = guideNext(b)?.steps?.getOrNull(b.totalLevel)?.classKey

    private fun fixedGain(method: HpMethod, die: Int): Int = if (method == HpMethod.MAX) die else die / 2 + 1

    fun preview(b: CharacterBuild, classKey: String): LevelUpPreview {
        val cls = SrdClasses.byKey.getValue(classKey)
        val before = CharacterBuilder.build(b)
        val existing = b.classes.firstOrNull { it.classKey == classKey }
        val newLevel = (existing?.level ?: 0) + 1
        val after = CharacterBuilder.build(raise(b, classKey, null))
        val conMod = before.modifiers.getValue(Ability.CON)
        val subclass = existing?.subclassKey
        val features = cls.features.filter { it.level == newLevel }.map { cls.name to it } +
            (subclass?.let { k -> SrdSubclasses.byKey[k] }?.let { sc -> sc.features.filter { it.level == newLevel }.map { sc.name to it } } ?: emptyList())
        val needsSubclass = newLevel >= cls.subclassLevel && subclass == null
        val newClass = existing == null && b.classes.isNotEmpty()
        val requirement = if (!newClass) null else {
            val scores = before.scores
            fun unmetFor(c: CharacterClass): Map<Ability, Int> = if (c.key == "fighter") {
                // Fighters need STR 13 or DEX 13.
                if (scores.getValue(Ability.STR) >= 13 || scores.getValue(Ability.DEX) >= 13) emptyMap() else mapOf(Ability.STR to 13)
            } else c.multiclassRequirement.filter { (a, v) -> scores.getValue(a) < v }
            val unmet = unmetFor(cls)
            val ownUnmet = b.classes.mapNotNull { SrdClasses.byKey[it.classKey] }.flatMap { c ->
                unmetFor(c).entries.map { "${c.name} ${it.key.short} ${it.value}" }
            }
            val parts = unmet.entries.map { "${cls.name} ${it.key.short} ${it.value}" } + ownUnmet
            if (parts.isEmpty()) null else "Multiclassing needs " + parts.joinToString(", ") + "."
        }
        val blockBefore = before.spellcasting.firstOrNull { it.classKey == classKey }
        val blockAfter = after.spellcasting.firstOrNull { it.classKey == classKey }
        return LevelUpPreview(
            fromLevel = b.totalLevel, toLevel = b.totalLevel + 1, classKey = classKey, className = cls.name,
            newClassLevel = newLevel, newMulticlass = newClass, hitDie = cls.hitDie.sides, conMod = conMod,
            fixedHpGain = maxOf(1, fixedGain(b.hpMethod, cls.hitDie.sides) + conMod),
            profBefore = before.proficiency, profAfter = after.proficiency,
            features = features, needsSubclass = needsSubclass,
            subclassOptions = if (needsSubclass) SrdSubclasses.byClass[classKey].orEmpty() else emptyList(),
            asi = newLevel in cls.asiLevels,
            slotsBefore = before.spellSlots, slotsAfter = after.spellSlots,
            pactBefore = before.pactSlots, pactAfter = after.pactSlots,
            cantripsBefore = blockBefore?.cantripsKnown ?: 0, cantripsAfter = blockAfter?.cantripsKnown ?: 0,
            spellsKnownBefore = blockBefore?.spellsKnown, spellsKnownAfter = blockAfter?.spellsKnown,
            requirementWarning = requirement
        )
    }

    private fun raise(b: CharacterBuild, classKey: String, subclassKey: String?): CharacterBuild {
        val exists = b.classes.any { it.classKey == classKey }
        val classes = if (exists) b.classes.map {
            if (it.classKey == classKey) it.copy(level = it.level + 1, subclassKey = it.subclassKey ?: subclassKey) else it
        } else b.classes + ClassLevel(classKey, 1, subclassKey)
        return b.copy(classes = classes)
    }

    /** The per-level hit point values the builder currently uses, in builder order. */
    fun hpValues(b: CharacterBuild): List<Int> {
        val out = ArrayList<Int>()
        b.classes.forEachIndexed { index, cl ->
            val die = SrdClasses.byKey[cl.classKey]?.hitDie?.sides ?: return@forEachIndexed
            val counted = if (index == 0) cl.level - 1 else cl.level
            repeat(counted) {
                out += when (b.hpMethod) {
                    HpMethod.MAX -> die
                    HpMethod.AVERAGE -> die / 2 + 1
                    HpMethod.ROLL -> b.hpRolls.getOrNull(out.size) ?: (die / 2 + 1)
                }
            }
        }
        return out
    }

    /**
     * Gains one level in [classKey]. [rolled] is the hit die result if the player rolled (switching the
     * character to rolled hit points with all earlier levels kept), or null for the fixed value.
     * Current hit points rise by the maximum's increase.
     */
    fun apply(b: CharacterBuild, classKey: String, rolled: Int?, subclassKey: String? = null): CharacterBuild {
        if (!canLevel(b)) return b
        val beforeMax = CharacterBuilder.build(b).maxHp
        var next = raise(b, classKey, subclassKey)
        if (rolled != null || b.hpMethod == HpMethod.ROLL) {
            val values = hpValues(b).toMutableList()
            val die = SrdClasses.byKey[classKey]?.hitDie?.sides ?: 8
            val position = run {
                var offset = 0
                var found = -1
                b.classes.forEachIndexed { index, cl ->
                    val counted = if (index == 0) cl.level - 1 else cl.level
                    if (cl.classKey == classKey) found = offset + counted
                    offset += counted
                }
                if (found >= 0) found else offset
            }
            // A brand-new first class (empty build) has no roll: its first level is the full die.
            if (b.classes.isNotEmpty()) values.add(position.coerceIn(0, values.size), (rolled ?: (die / 2 + 1)).coerceIn(1, die))
            next = next.copy(hpMethod = HpMethod.ROLL, hpRolls = values)
        }
        val afterMax = CharacterBuilder.build(next).maxHp
        return next.copy(currentHp = b.currentHp?.let { it + (afterMax - beforeMax) })
    }

    /**
     * Levels up along the attached guide: the guide's class for the next level plus everything the guide
     * adds at that level (feats, ability increases, spells, invocations, metamagic, armour).
     */
    fun applyGuide(b: CharacterBuild, rolled: Int?): CharacterBuild {
        val guide = guideNext(b) ?: return b
        val level = b.totalLevel
        val step = guide.steps.getOrNull(level) ?: return b
        val before = BuildGuides.buildAt(guide, level)
        val after = BuildGuides.buildAt(guide, level + 1)
        val sub = after.classes.firstOrNull { it.classKey == step.classKey }?.subclassKey
        var next = apply(b, step.classKey, rolled, sub)
        val asi = next.asiBonuses.toMutableMap()
        Ability.entries.forEach { a ->
            val delta = (after.asiBonuses[a] ?: 0) - (before.asiBonuses[a] ?: 0)
            if (delta != 0) asi[a] = (asi[a] ?: 0) + delta
        }
        val newSpells = after.spellKeys - before.spellKeys
        next = next.copy(
            asiBonuses = asi.filterValues { it != 0 },
            featKeys = next.featKeys + (after.featKeys - before.featKeys),
            invocationKeys = next.invocationKeys + (after.invocationKeys - before.invocationKeys),
            metamagicKeys = next.metamagicKeys + (after.metamagicKeys - before.metamagicKeys),
            spellKeys = next.spellKeys + newSpells,
            preparedKeys = next.preparedKeys + (after.preparedKeys - before.preparedKeys),
            spellClasses = next.spellClasses + after.spellClasses.filterKeys { it in newSpells },
            armorName = if (after.armorName != before.armorName) after.armorName else next.armorName,
            pactBoon = next.pactBoon ?: after.pactBoon
        )
        return next
    }

    /** What following the guide adds at the next level, for the preview. */
    fun guideGains(b: CharacterBuild): List<String> {
        val guide = guideNext(b) ?: return emptyList()
        val level = b.totalLevel
        val before = BuildGuides.buildAt(guide, level)
        val after = BuildGuides.buildAt(guide, level + 1)
        val out = ArrayList<String>()
        (after.featKeys - before.featKeys).forEach { out += "Feat: ${SrdFeats.byKey[it]?.name ?: it}" }
        Ability.entries.forEach { a ->
            val d = (after.asiBonuses[a] ?: 0) - (before.asiBonuses[a] ?: 0)
            if (d > 0) out += "${a.short} +$d"
        }
        (after.spellKeys - before.spellKeys).mapNotNull { Spells.byKey[it] }.sortedBy { it.level }
            .forEach { out += "Spell: ${it.name} (${it.levelLabel})" }
        if (after.armorName != before.armorName) out += "Armour: ${after.armorName}"
        return out
    }
}
