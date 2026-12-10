package app.maximus.dnd.domain

/**
 * Expected damage of the evoker's damage spells against one target (2014 rules).
 *
 * Die mean with Elemental Adept: a 1 counts as a 2, so for an s-sided die
 *   E = (1/s)·(2 + 2 + 3 + … + s) = (s + 1)/2 + 1/s.
 * Saving-throw spells: the target fails with probability q = clamp((DC − 1 − save)/20, 0, 1) (no automatic
 * success or failure on saves), and takes half on a success, so E = D·(q + (1 − q)/2) = D·(1 + q)/2.
 * Attack spells use [DprMath.attack]: E = p·(D + F) + κ·D. Each scorching-ray ray and magic-missile dart is
 * its own damage roll, so Hexblade's Curse (+PB, crit on 19–20) applies per ray/dart; Empowered Evocation
 * (+INT) applies once per spell, except for magic missile where the darts share one roll (the generous
 * reading the Nuclear Wizard relies on — ask your DM).
 */
data class NukeContext(
    val spellAttack: Int,
    val spellDc: Int,
    val intMod: Int,
    val prof: Int,
    /** Empowered Evocation (Evocation wizard 10+). */
    val empowered: Boolean,
    /** Target is under Hexblade's Curse. */
    val cursed: Boolean,
    val adeptFire: Boolean,
    val targetAc: Int,
    val targetSave: Int,
    /** Target resists fire (ignored with Elemental Adept). */
    val resistant: Boolean = false,
    /** Overchannel (Evocation wizard 14+): maximise the dice of a spell of 5th level or lower. */
    val overchannel: Boolean = false,
    val characterLevel: Int = 1,
    /** Flames of Phlegethos: reroll 1s on fire damage dice once. */
    val phlegethos: Boolean = false
)

data class NukeLine(
    val key: String,
    val name: String,
    val slot: Int,
    /** Dice expression for one damage roll (one ray / dart / target), flat bonuses included. */
    val roll: String,
    val kind: String,
    val expected: Double,
    val maximised: Double? = null,
    val note: String
)

object NukeMath {
    /**
     * Mean of one fire damage die. Elemental Adept: a 1 counts as 2, m = (s + 1)/2 + 1/s.
     * Flames of Phlegethos: a 1 is rerolled once and the new roll is kept, so
     *   E = (1/s)·m + ((s − 1)/s)·(s + 2)/2,
     * where (s + 2)/2 is the mean of the faces 2…s. For a d6: 3.92 (reroll only), 3.94 (both).
     */
    fun dieMean(sides: Int, adept: Boolean, reroll: Boolean = false): Double {
        val m = (sides + 1) / 2.0 + if (adept) 1.0 / sides else 0.0
        return if (!reroll) m else m / sides + (sides - 1.0) / sides * (sides + 2) / 2.0
    }

    fun failChance(dc: Int, save: Int): Double = ((dc - 1 - save) / 20.0).coerceIn(0.0, 1.0)

    /** Expected damage of a save-for-half effect with mean damage [mean] on a failed save. */
    fun saveForHalf(mean: Double, dc: Int, save: Int): Double = mean * (1 + failChance(dc, save)) / 2

    private fun flat(v: Int) = if (v > 0) "+$v" else if (v < 0) "$v" else ""

    private data class SaveSpell(val key: String, val base: Int, val dice: Int, val sides: Int, val perSlot: Int, val perSlotSides: Int = sides, val extra: String = "")

    private val SAVES = listOf(
        SaveSpell("burning_hands", 1, 3, 6, 1),
        SaveSpell("aganazzars_scorcher", 2, 3, 8, 1),
        SaveSpell("create_bonfire", 0, 1, 8, 0, extra = "cantrip, scales with level"),
        SaveSpell("fireball", 3, 8, 6, 1),
        SaveSpell("wall_of_fire", 4, 5, 8, 1),
        SaveSpell("immolation", 5, 8, 6, 0, extra = "+4d6 each turn while burning"),
        SaveSpell("cinder_step", 2, 2, 6, 1, extra = "homebrew"),
        SaveSpell("phoenix_gate", 5, 6, 6, 0, extra = "homebrew"),
        SaveSpell("delayed_blast_fireball", 7, 12, 6, 1, extra = "+1d6 per round it is held"),
        SaveSpell("incendiary_cloud", 8, 10, 8, 0, extra = "each turn in the cloud"),
        SaveSpell("meteor_swarm", 9, 20, 6, 0, extra = "+20d6 bludgeoning (not fire)"),
        SaveSpell("heart_of_the_star", 9, 12, 6, 0, extra = "+12d6 radiant, homebrew")
    )

    /**
     * Damage lines for every damage spell in [known] cast with the highest slot in [slots] that can hold it.
     * [slots] lists the available slot levels (any order, duplicates allowed).
     */
    fun lines(ctx: NukeContext, known: Set<String>, slots: List<Int>): List<NukeLine> {
        val best = slots.maxOrNull() ?: 0
        val curse = if (ctx.cursed) ctx.prof else 0
        val emp = if (ctx.empowered) ctx.intMod else 0
        val critMin = if (ctx.cursed) 19 else 20
        val resist = if (ctx.resistant && !ctx.adeptFire) 0.5 else 1.0
        val tier = SpellAttacks.tier(ctx.characterLevel)
        val out = ArrayList<NukeLine>()

        if ("fire_bolt" in known) {
            val mean = tier * dieMean(10, ctx.adeptFire, ctx.phlegethos)
            val e = DprMath.attack(ctx.spellAttack, ctx.targetAc, mean, (curse + emp).toDouble(), critMin) * resist
            out += NukeLine("fire_bolt", "Fire Bolt", 0, "${tier}d10${flat(curse + emp)}", "attack", e,
                note = "spell attack ${sign(ctx.spellAttack)}, crit on $critMin–20")
        }
        if ("scorching_ray" in known && best >= 2) {
            val rays = best + 1
            val rayMean = 2 * dieMean(6, ctx.adeptFire, ctx.phlegethos)
            val p = DprMath.hitChance(ctx.spellAttack, ctx.targetAc, critMin)
            val e = (rays * DprMath.attack(ctx.spellAttack, ctx.targetAc, rayMean, curse.toDouble(), critMin) + p * emp) * resist
            out += NukeLine("scorching_ray", "Scorching Ray", best, "2d6${flat(curse)}", "attack × $rays", e,
                note = "$rays rays, each rolled separately" + if (emp > 0) "; +$emp on one ray" else "")
        }
        if ("magic_missile" in known && best >= 1) {
            fun mm(slot: Int, maxed: Boolean) = (slot + 2) * ((if (maxed) 4.0 else 2.5) + 1 + curse + emp)
            val maxed = if (ctx.overchannel) mm(minOf(best, 5), true) else null
            out += NukeLine("magic_missile", "Magic Missile", best, "1d4${flat(1 + curse + emp)}", "auto × ${best + 2}", mm(best, false), maxed,
                note = "${best + 2} darts, never miss; force (not fire)")
        }
        for (sp in SAVES) {
            if (sp.key !in known) continue
            val slot = if (sp.base == 0) 0 else best.takeIf { it >= sp.base } ?: continue
            val dice = if (sp.base == 0) tier * sp.dice else sp.dice + sp.perSlot * (slot - sp.base)
            val spell = Spells.byKey[sp.key]
            val evocation = spell?.school == SpellSchool.EVOCATION
            val bonus = curse + if (evocation) emp else 0
            val mean = dice * dieMean(sp.sides, ctx.adeptFire, ctx.phlegethos) + bonus
            val e = saveForHalf(mean, ctx.spellDc, ctx.targetSave) * resist
            val maxed = if (ctx.overchannel && evocation && slot in 1..5) (dice * sp.sides + bonus) * resist else null
            out += NukeLine(sp.key, spell?.name ?: sp.key, slot, "${dice}d${sp.sides}${flat(bonus)}", "save DC ${ctx.spellDc}", e, maxed,
                note = listOfNotNull(
                    "fail ${Math.round(100 * failChance(ctx.spellDc, ctx.targetSave))} %",
                    sp.extra.ifBlank { null }
                ).joinToString(" · "))
        }
        return out.sortedByDescending { it.expected }
    }

    private fun sign(v: Int) = if (v >= 0) "+$v" else "$v"
}
