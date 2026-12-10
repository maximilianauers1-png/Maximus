package app.maximus.dnd.domain

/**
 * Azanael, "The Nuclear Infernalist": the player template for the next campaign (2014 rules).
 * Mephistopheles Tiefling, Fighter 1 → Evocation Wizard 17 → Hexblade 1 → Fighter 2. Two damage engines:
 * Infernal Annihilation (fireball, Overchannel, meteor swarm with Flames of Phlegethos and Elemental Adept)
 * and the Force Printer (magic missile + Hexblade's Curse + Empowered Evocation + Action Surge).
 * Starting as a fighter gives Constitution save proficiency, armour and shields from level 1.
 */
object AzanaelGuide {
    const val KEY = "azanael"

    private fun s(str: Int, dex: Int, con: Int, int: Int, wis: Int, cha: Int) = mapOf(
        Ability.STR to str, Ability.DEX to dex, Ability.CON to con, Ability.INT to int, Ability.WIS to wis, Ability.CHA to cha
    )

    /** Level 1 fighter, levels 2–18 wizard, 19 warlock, 20 fighter. */
    private fun steps(): List<BuildStep> =
        listOf(BuildStep("fighter", "Defense style, CON saves, armour and shields")) +
            List(17) { BuildStep("wizard") } +
            BuildStep("warlock", "Hexblade's Curse, one pact slot") +
            BuildStep("fighter", "Action Surge")

    val guide = BuildGuide(
        key = KEY,
        name = "Azanael",
        characterName = "Azanael",
        tagline = "The Nuclear Infernalist · Mephistopheles Tiefling · Fighter 2 / Evocation Wizard 17 / Hexblade 1",
        concept = "A hybrid with two damage engines. Infernal Annihilation: fireball, Overchannel and meteor swarm, made reliable by Flames of Phlegethos " +
            "(reroll fire 1s) and Elemental Adept (Fire) (ignore resistance, a remaining 1 counts as 2). The Force Printer: Hexblade's Curse as a bonus action, " +
            "a 9th-level magic missile (11 darts), Action Surge, an 8th-level magic missile (10 darts) — 21 darts × 14.5 = 304.5 force damage on the shared-roll reading. " +
            "The fighter start gives CON save proficiency for concentration and AC 20 with half plate, shield and the Defense style.",
        raceKey = "tiefling_mephistopheles", backgroundKey = "sage",
        baseScores = s(str = 8, dex = 14, con = 13, int = 15, wis = 9, cha = 13),
        freeBonuses = mapOf(Ability.INT to 2, Ability.CON to 1),
        steps = steps(),
        subclasses = mapOf("wizard" to "evocation", "warlock" to "hexblade", "fighter" to "champion"),
        asiPlan = listOf(
            AsiChoice("flames_of_phlegethos", mapOf(Ability.INT to 1)),
            AsiChoice(bonuses = mapOf(Ability.INT to 2)),
            AsiChoice("elemental_adept_fire"),
            AsiChoice("war_caster")
        ),
        fightingStyles = setOf("defense"),
        spellPlan = listOf(
            // Level 2, Wizard 1: three cantrips and six spellbook spells (mage hand comes from the species).
            2 to "fire_bolt", 2 to "mind_sliver", 2 to "minor_illusion",
            2 to "magic_missile", 2 to "shield", 2 to "absorb_elements", 2 to "burning_hands", 2 to "find_familiar", 2 to "mage_armor",
            3 to "detect_magic", 3 to "silvery_barbs",
            4 to "scorching_ray", 4 to "misty_step",
            5 to "prestidigitation", 5 to "web", 5 to "aganazzars_scorcher",
            6 to "fireball", 6 to "counterspell",
            7 to "hypnotic_pattern", 7 to "fly",
            8 to "wall_of_fire", 8 to "greater_invisibility",
            9 to "banishment", 9 to "dimension_door",
            10 to "wall_of_force", 10 to "synaptic_static",
            11 to "create_bonfire", 11 to "far_step", 11 to "teleportation_circle",
            12 to "chain_lightning", 12 to "disintegrate",
            13 to "contingency", 13 to "investiture_of_flame",
            14 to "forcecage", 14 to "teleport",
            15 to "delayed_blast_fireball", 15 to "plane_shift",
            16 to "maze", 16 to "demiplane",
            17 to "incendiary_cloud", 17 to "sunburst",
            18 to "meteor_swarm", 18 to "wish",
            // Level 19, Hexblade 1: two warlock cantrips and two warlock spells (CHA, one pact slot).
            19 to "eldritch_blast", 19 to "toll_the_dead", 19 to "hellish_rebuke", 19 to "armor_of_agathys"
        ),
        spellClasses = mapOf("eldritch_blast" to "warlock", "toll_the_dead" to "warlock", "hellish_rebuke" to "warlock", "armor_of_agathys" to "warlock"),
        armorByLevel = listOf(1 to "Scale mail", 9 to "Half plate"),
        shield = true, weapon = "Quarterstaff",
        skills = setOf(Skill.INVESTIGATION, Skill.INSIGHT),
        sections = listOf(
            GuideSection("Final build",
                "Level 20: Wizard 17 (School of Evocation), Fighter 2 (Action Surge), Warlock 1 (Hexblade). Mephistopheles Tiefling, Sage, Defense fighting style. " +
                    "Endgame: INT 20, CON 14, DEX 14, CHA 13 · spell save DC 8 + 6 + 5 = 19 · spell attack +11 · CON save +2 + 6 = +8 · AC 15 + 2 + 2 + 1 = 20 " +
                    "(half plate, shield, Defense; 21 with a ring of protection)."),
            GuideSection("Species: Mephistopheles Tiefling",
                "Fire resistance, darkvision 60 ft, mage hand, burning hands (as 2nd level) from level 3 and flame blade from level 5, once each per long rest, " +
                    "and access to Flames of Phlegethos. With Tasha's Customizing Your Origin (DM permission) the bonuses go to +2 INT / +1 CON. " +
                    "Without it: +2 CHA / +1 INT — start INT 16, take +2 INT at levels 5 and 9 and Flames of Phlegethos at 13 (INT 20 at 13, two levels later)."),
            GuideSection("Ability scores (point buy 27)",
                "STR 8 · DEX 14 · CON 13 + 1 = 14 · INT 15 + 2 = 17 · WIS 9 · CHA 13. Multiclass gates: INT 13 (wizard), CHA 13 (warlock), DEX 13 (fighter). " +
                    "INT 17 → 18 (Flames of Phlegethos, level 5) → 20 (level 9)."),
            GuideSection("Level order",
                "1 Fighter 1 (Defense, CON saves, Second Wind, armour and shields) · 2 Wizard 1 · 3 Wizard 2 Evocation (Sculpt Spells) · 4 scorching ray, misty step · " +
                    "5 Flames of Phlegethos · 6 fireball, counterspell, hypnotic pattern · 7 Potent Cantrip · 8 wall of fire · 9 INT 20 · 10 wall of force · " +
                    "11 Empowered Evocation · 12 disintegrate · 13 Elemental Adept (Fire) · 14 forcecage, teleport · 15 Overchannel · 16 maze · 17 War Caster · " +
                    "18 meteor swarm, wish · 19 Hexblade 1 (curse, one pact slot) · 20 Fighter 2 (Action Surge). The Level-up screen follows this order with one tap."),
            GuideSection("Feats",
                "Wizard 4 (level 5): Flames of Phlegethos, +1 INT. Wizard 8 (level 9): +2 INT. Wizard 12 (level 13): Elemental Adept (Fire). Wizard 16 (level 17): War Caster " +
                    "(advantage on concentration, cast with a shield in hand). Fire immunity is never bypassed."),
            GuideSection("Fire dice: Flames of Phlegethos + Elemental Adept",
                "For an s-sided die with Elemental Adept alone, E = (s + 1)/2 + 1/s (d6: 3.667). Flames of Phlegethos rerolls a 1 once: " +
                    "E = (1/s)·m + ((s − 1)/s)·(s + 2)/2 with m the adept mean, so a d6 averages 3.944 (+12.7 % over 3.5) and a d10 6.06 (+10.2 %). " +
                    "Fireball at slot 3: 8 × 3.944 = 31.6 instead of 28. Every fire spell also wreathes you in flame: 1d4 fire to melee attackers."),
            GuideSection("Force Printer: 304.5 average",
                "Per dart D = 1d4 + 1 + INT + PB = 1d4 + 12 at level 20, mean 2.5 + 12 = 14.5. Bonus action Hexblade's Curse, action 9th-level magic missile (11 darts), " +
                    "Action Surge, 8th-level magic missile (10 darts): 21 × 14.5 = 304.5 force. Assumes the shared-roll reading in which Empowered Evocation and the curse " +
                    "apply to every dart — agree it with your DM. A shield spell blocks the whole volley. Hexblade's Curse is a class feature, not a bonus-action spell, " +
                    "so two levelled spells in one turn are legal."),
            GuideSection("Infernal Annihilation",
                "Overchannel (wizard 14) maximises a 1st–5th-level wizard spell: a 5th-level fireball is 10d6 + 5 → 10 × 6 + 5 = 65 on a failed save, 32.5 on a success " +
                    "(40 on average without Overchannel; the first use per long rest is free, later uses deal 2d12 necrotic per spell level to you, +1d12 each time). " +
                    "Meteor swarm: 20d6 fire + 20d6 bludgeoning, mean 140 + 5 = 145 (with Flames of Phlegethos and Adept on the fire half: 20 × 3.944 + 70 + 5 = 153.9), maximum 245. " +
                    "Overchannel does not work on 9th-level spells."),
            GuideSection("Combat rotation",
                "Many weak enemies: fireball (sculpt allies out). Fire-resistant crowds: fireball anyway (Elemental Adept). One dangerous target: Hexblade's Curse + magic missile. " +
                    "Slow enemy: wall of fire. Magic-resistant target: disintegrate. Several bosses: meteor swarm. Must remove now: forcecage or maze. Enemy casters: counterspell. " +
                    "Movement: misty step, dimension door, far step, teleport."),
            GuideSection("Equipment",
                "Scale mail and shield from level 1 (AC 14 + 2 + 2 + 1 = 19; STR 8 is no problem, scale mail has no STR requirement), half plate when you can afford 750 gp " +
                    "(AC 20), ring of protection (+1 AC and saves), spellbook and arcane focus. Before War Caster keep one hand free for somatic components."),
            GuideSection("Ask your DM",
                "1. Does magic missile use one damage roll for all darts (the 304.5 nova depends on it)? 2. May the Mephistopheles Tiefling move its bonuses with Tasha's Customizing Your Origin?")
        ),
        story = GuideStory(
            alignment = "Chaotic Good",
            personality = "Speaks softly and precisely, then sets the room on fire. Counts everything: steps, seconds, heartbeats, embers. Cannot resist correcting someone's arcane theory.",
            ideals = "Mastery. Power is a formula, and every formula can be improved.",
            bonds = "The infernal mark of Cania on my hand ties me to a bargain my bloodline made; one day I will burn that contract away.",
            flaws = "When I see a chance for a bigger explosion, I take it — even when quiet would be wiser.",
            appearance = "Ash-grey skin with ember-red veins, eyes like banked coals, two curved tiefling horns, a thin tail and a crown of black hair with smouldering tips. " +
                "A charred grey-and-crimson robe, a staff capped with a caged spark, and the faint smell of ozone after every teleport.",
            backstory = "Azanael was born marked: a great-grandmother bargained with Mephistopheles, lord of frozen Cania, and the fire of that pact still runs in the bloodline. " +
                "Raised among a garrison's sell-swords, Azanael learned to hold a shield and a line before learning a single spell (the fighter start). A library-keeper then " +
                "found the child reading forbidden equations of fire and folded space, and the training became a wizard's. Later a sentient cursed blade offered a pact " +
                "(the Hexblade dip) that teaches Azanael to brand one enemy at a time. Now Azanael chases the theory of a 'star in a bottle': " +
                "a fire so dense it would end a war in one word.",
            homebrew = listOf(
                HomebrewEntry(HomebrewKind.NOTE, "Ember Blink (optional, ask your DM)",
                    "Flavour: every teleport leaves a ring of drifting embers and a smell of ozone. Optional homebrew rule: once per turn, when you teleport, " +
                        "one creature within 5 ft of your departure point takes fire damage equal to your proficiency bonus.")
            ),
            portrait = "azanael",
            portraitTint = 0
        )
    )
}
