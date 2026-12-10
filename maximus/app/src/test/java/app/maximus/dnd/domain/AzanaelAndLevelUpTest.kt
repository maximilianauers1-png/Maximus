package app.maximus.dnd.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AzanaelAndLevelUpTest {
    private val azanael = AzanaelGuide.guide

    @Test fun newLineagesAndSpellsExist() {
        listOf("hexblood", "eladrin", "shadar_kai", "genasi_fire", "githyanki", "cinderborn", "riftborn", "starforged")
            .forEach { assertTrue(it, it in SrdRaces.byKey) }
        for (r in SrdRaces.all) r.innateSpells.forEach { (lvl, k) -> assertTrue("${r.key}: $k", k in Spells.byKey && lvl in 1..20) }
        assertEquals("Fey", SrdRaces.byKey.getValue("hexblood").creatureType)
        listOf("aganazzars_scorcher", "immolation", "fire_shield", "benign_transposition", "scatter", "cinder_step", "heart_of_the_star")
            .forEach { assertTrue(it, it in Spells.byKey) }
        assertEquals(ContentSource.HOMEBREW, Spells.byKey.getValue("cinder_step").source)
    }

    @Test fun azanaelAtLevel20() {
        val b = BuildGuides.buildAt(azanael, 20)
        assertEquals("Azanael", b.name)
        assertEquals("tiefling_mephistopheles", b.raceKey)
        assertEquals(AzanaelGuide.KEY, b.guideKey)
        assertEquals(listOf("fighter" to 2, "wizard" to 17, "warlock" to 1), b.classes.map { it.classKey to it.level })
        val s = CharacterBuilder.build(b)
        assertEquals(20, s.scores[Ability.INT])
        assertEquals(14, s.scores[Ability.CON])
        assertEquals(14, s.scores[Ability.DEX])
        assertEquals(13, s.scores[Ability.CHA])
        // Fighter first: CON save proficiency, +2 + 6 = +8.
        assertTrue(Ability.CON in s.saveProficiencies)
        assertEquals(setOf("flames_of_phlegethos", "elemental_adept_fire", "war_caster"), b.featKeys)
        // Half plate 15 + DEX 2 + shield 2 + Defense 1.
        assertEquals(20, s.armorClass)
        assertTrue(s.warnings.joinToString(), s.warnings.isEmpty())
        assertTrue(listOf("meteor_swarm", "wish", "forcecage", "maze", "contingency", "demiplane").all { it in b.spellKeys })
    }

    @Test fun azanaelLevelOneIsAFighter() {
        val b = BuildGuides.buildAt(azanael, 1)
        assertEquals(listOf("fighter" to 1), b.classes.map { it.classKey to it.level })
        val s = CharacterBuilder.build(b)
        assertTrue(Ability.CON in s.saveProficiencies)
        // Scale mail 14 + DEX 2 + shield 2 + Defense 1.
        assertEquals(19, s.armorClass)
    }

    @Test fun multiclassSpellsAreSplitByClass() {
        val s = CharacterBuilder.build(BuildGuides.buildAt(azanael, 20))
        val groups = s.spellGroups.associateBy { it.key }
        val wizard = groups.getValue("wizard")
        val warlock = groups.getValue("warlock")
        assertTrue(wizard.spells.any { it.key == "fireball" } && wizard.spells.any { it.key == "magic_missile" })
        assertEquals(setOf("eldritch_blast", "toll_the_dead", "hellish_rebuke", "armor_of_agathys"), warlock.spells.map { it.key }.toSet())
        assertEquals(Ability.INT, wizard.ability)
        assertEquals(Ability.CHA, warlock.ability)
        // INT 20, PB 6: DC 8 + 6 + 5 = 19, attack +11. CHA 13: DC 8 + 6 + 1 = 15.
        assertEquals(19, wizard.saveDc)
        assertEquals(11, wizard.attackBonus)
        assertEquals(15, warlock.saveDc)
        // Mephistopheles species magic gets its own group.
        assertTrue(groups.getValue(SpellOwnership.SPECIES).spells.map { it.key }.containsAll(listOf("mage_hand", "flame_blade")))
    }

    @Test fun forcePrinterNovaIs304Point5() {
        val p = BuildGuides.dpr(azanael, 20)
        // 9th-level (11 darts) + Action Surge 8th-level (10 darts), 1d4 + 1 + 5 + 6 = 14.5 per dart.
        assertEquals(21 * 14.5, p.nova, 1e-9)
        // No curse and no Action Surge before levels 19 and 20.
        assertTrue(BuildGuides.dpr(azanael, 18).nova < 200)
    }

    @Test fun flamesOfPhlegethosMean() {
        assertEquals(3.5 / 6 + 5.0 / 6 * 4, NukeMath.dieMean(6, false, true), 1e-12)
        assertEquals((22.0 / 6) / 6 + 5.0 / 6 * 4, NukeMath.dieMean(6, true, true), 1e-12)
        assertEquals(5.6 / 10 + 0.9 * 6, NukeMath.dieMean(10, true, true), 1e-12)
        val ctx = NukeContext(spellAttack = 11, spellDc = 19, intMod = 5, prof = 6, empowered = true, cursed = false,
            adeptFire = true, targetAc = 18, targetSave = 2, overchannel = true, characterLevel = 20, phlegethos = true)
        val fb = NukeMath.lines(ctx, setOf("fireball"), listOf(5)).single()
        assertEquals("10d6+5", fb.roll)
        assertEquals(65.0, fb.maximised!!, 1e-9)
        assertTrue("flames_of_phlegethos" in SrdFeats.byKey && "tiefling_mephistopheles" in SrdRaces.byKey)
    }

    @Test fun explicitSpellClassWins() {
        val b = CharacterBuild(classes = listOf(ClassLevel("wizard", 3), ClassLevel("sorcerer", 3)), spellKeys = setOf("fire_bolt"))
        assertEquals("wizard", SpellOwnership.classFor(b, Spells.byKey.getValue("fire_bolt")))
        val b2 = b.copy(spellClasses = mapOf("fire_bolt" to "sorcerer"))
        assertEquals("sorcerer", SpellOwnership.classFor(b2, Spells.byKey.getValue("fire_bolt")))
    }

    @Test fun elementalAdeptMeanAndSaves() {
        assertEquals(22.0 / 6, NukeMath.dieMean(6, true), 1e-12)
        assertEquals(5.6, NukeMath.dieMean(10, true), 1e-12)
        assertEquals(3.5, NukeMath.dieMean(6, false), 1e-12)
        // DC 17 vs +2: fail on 1..14 → q = 0.7; expected = D (1 + q)/2.
        assertEquals(0.7, NukeMath.failChance(17, 2), 1e-12)
        assertEquals(28.0 * 0.85, NukeMath.saveForHalf(28.0, 17, 2), 1e-12)
    }

    @Test fun fireballLineAtLevel17() {
        val ctx = NukeContext(spellAttack = 11, spellDc = 19, intMod = 5, prof = 6, empowered = true, cursed = true,
            adeptFire = true, targetAc = 18, targetSave = 2, overchannel = true, characterLevel = 17)
        val lines = NukeMath.lines(ctx, setOf("fireball", "magic_missile", "fire_bolt", "scorching_ray"), listOf(9, 8, 5, 1))
        val fireball = lines.first { it.key == "fireball" }
        assertEquals(9, fireball.slot)
        assertEquals("14d6+11", fireball.roll)
        val mean = 14 * 22.0 / 6 + 11
        assertEquals(mean * (1 + 16.0 / 20) / 2, fireball.expected, 1e-9)
        val mm = lines.first { it.key == "magic_missile" }
        assertEquals(11 * 14.5, mm.expected, 1e-9)
        assertEquals(7 * 16.0, mm.maximised!!, 1e-9)
    }

    @Test fun levelUpAddsHpAndFeatures() {
        val b = BuildGuides.buildAt(azanael, 5).copy(currentHp = 20)
        val p = LevelUp.preview(b, "warlock")
        assertTrue(p.newMulticlass)
        assertNull(p.requirementWarning)
        assertTrue(p.needsSubclass)
        assertEquals(8, p.hitDie)
        assertEquals(1, p.pactAfter.first)
        val con = p.conMod
        val up = LevelUp.apply(b, "warlock", null, "hexblade")
        assertEquals(6, up.totalLevel)
        assertEquals(20 + 5 + con, up.currentHp)
        assertEquals("hexblade", up.classes.first { it.classKey == "warlock" }.subclassKey)
    }

    @Test fun rolledHitPointsKeepEarlierLevels() {
        val b = CharacterBuild(classes = listOf(ClassLevel("wizard", 3), ClassLevel("fighter", 1)), baseScores = Ability.entries.associateWith { 10 })
        val before = CharacterBuilder.build(b).maxHp
        // Roll a 2 on the wizard's d6: inserted after the two existing wizard rolls.
        val up = LevelUp.apply(b, "wizard", 2)
        assertEquals(HpMethod.ROLL, up.hpMethod)
        assertEquals(listOf(4, 4, 2, 6), up.hpRolls)
        assertEquals(before + 2, CharacterBuilder.build(up).maxHp)
    }

    @Test fun guideLevelUpMatchesTheGuide() {
        var b = BuildGuides.buildAt(azanael, 1)
        for (level in 2..20) {
            assertNotNull(LevelUp.guideClass(b))
            b = LevelUp.applyGuide(b, null)
            assertEquals(level, b.totalLevel)
        }
        val target = BuildGuides.buildAt(azanael, 20)
        assertEquals(target.classes, b.classes)
        assertEquals(target.featKeys, b.featKeys)
        assertEquals(target.spellKeys, b.spellKeys)
        assertEquals(CharacterBuilder.build(target).scores, CharacterBuilder.build(b).scores)
        assertEquals(CharacterBuilder.build(target).maxHp, CharacterBuilder.build(b).maxHp)
        assertNull(LevelUp.guideClass(b))
    }

    @Test fun raceMechanics() {
        val warforged = CharacterBuilder.build(CharacterBuild(raceKey = "warforged", armorName = "No armour"))
        assertEquals(10 + warforged.modifiers.getValue(Ability.DEX) + 1, warforged.armorClass)
        val harengon = CharacterBuilder.build(CharacterBuild(raceKey = "harengon"))
        assertEquals(harengon.modifiers.getValue(Ability.DEX) + 2, harengon.initiative)
        val eladrin = CharacterBuilder.build(CharacterBuild(raceKey = "eladrin", classes = listOf(ClassLevel("wizard", 9))))
        assertTrue(eladrin.resources.any { it.first == "Fey Step" && it.second.startsWith("4") })
    }
}

class DiceTrayTest {
    @Test fun trayExpressions() {
        var pool = emptyMap<Int, Int>()
        pool = DiceTray.add(pool, 6, 1); pool = DiceTray.add(pool, 6, 1); pool = DiceTray.add(pool, 20, 1); pool = DiceTray.add(pool, 8, 1)
        assertEquals("2d6+1d8+1d20+3", DiceTray.expression(pool, 3, 0))
        assertEquals("2d6+1d8+2d20kh1-1", DiceTray.expression(pool, -1, 1))
        assertEquals("2d6 + 1d8 + 1d20 − 1", DiceTray.label(pool, -1))
        pool = DiceTray.add(pool, 20, 1)
        assertEquals("2d6+1d8+2d20", DiceTray.expression(pool, 0, 1))
        assertEquals("", DiceTray.expression(emptyMap(), 5, 0))
        val r = DiceRoller.roll(DiceParser.parse(DiceTray.expression(pool, 0, 0)))
        assertEquals(listOf(6, 8, 20), r.pools.map { it.spec.sides })
    }
}
