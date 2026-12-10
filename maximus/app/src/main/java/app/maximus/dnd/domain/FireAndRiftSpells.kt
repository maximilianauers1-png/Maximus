package app.maximus.dnd.domain

/**
 * Fire and teleportation spells that complete the lists for fire evokers and blink casters. SRD spells
 * are condensed like the rest of [Spells]; supplement spells are summarised in our own words; the
 * homebrew spells at the end are original and marked [ContentSource.HOMEBREW].
 */
object FireAndRiftSpells {
    private const val SOR = "sorcerer"
    private const val WAR = "warlock"
    private const val WIZ = "wizard"

    private fun sp(
        key: String, name: String, level: Int, school: SpellSchool, time: String, range: String,
        comp: String, duration: String, classes: String, text: String,
        conc: Boolean = false, source: ContentSource = ContentSource.SUPPLEMENT
    ) = Spell(key, name, level, school, time, range, comp, duration, classes.split(",").map { it.trim() }.toSet(), text, conc, false, source)

    private val A = SpellSchool.ABJURATION
    private val C = SpellSchool.CONJURATION
    private val V = SpellSchool.EVOCATION
    private val T = SpellSchool.TRANSMUTATION
    private val SRD = ContentSource.SRD51
    private val HB = ContentSource.HOMEBREW

    val all: List<Spell> = listOf(
        // ---------------- Fire ----------------
        sp("flame_blade", "Flame Blade", 2, V, "1 bonus action", "Self", "V, S, M", "10 minutes", "druid,$SOR",
            "A fiery scimitar forms in your hand: melee spell attack for 3d6 fire, bright light 10 ft. +1d6 per two slot levels above 2nd.", conc = true, source = SRD),
        sp("aganazzars_scorcher", "Aganazzar's Scorcher", 2, V, "1 action", "30 ft", "V, S, M", "Instantaneous", "$SOR,$WIZ",
            "A 30 ft long, 5 ft wide line of fire: DEX save or 3d8 fire, half on a success. +1d8 per slot level above 2nd. Best 2nd-level fire area spell."),
        sp("fire_shield", "Fire Shield", 4, V, "1 action", "Self", "V, S, M", "10 minutes", WIZ,
            "Warm shield: resistance to cold; chill shield: resistance to fire. A creature that hits you in melee from within 5 ft takes 2d8 fire (warm) or cold (chill).", source = SRD),
        sp("immolation", "Immolation", 5, V, "1 action", "90 ft", "V", "1 minute", "$SOR,$WIZ",
            "DEX save or 8d6 fire and the target burns (half and no burning on a success); while burning it takes 4d6 fire at the end of each of its turns and repeats the save. A creature killed by it turns to ash.", conc = true),
        sp("investiture_of_flame", "Investiture of Flame", 6, T, "1 action", "Self", "V, S", "10 minutes", "druid,$SOR,$WAR,$WIZ",
            "You wreathe in flame: immunity to fire, resistance to cold, creatures that end their turn within 5 ft take 1d10 fire, and as an action a 15 ft line deals 4d8 fire (DEX save half).", conc = true),
        sp("fire_storm", "Fire Storm", 7, V, "1 action", "150 ft", "V, S", "Instantaneous", "cleric,druid,$SOR",
            "Up to ten 10 ft cubes of fire: DEX save or 7d10 fire, half on a success; you may spare plants.", source = SRD),
        sp("incendiary_cloud", "Incendiary Cloud", 8, C, "1 action", "150 ft", "V, S", "1 minute", "$SOR,$WIZ",
            "A 20 ft radius cloud of embers that drifts 10 ft each round: DEX save or 10d8 fire, half on a success, when a creature enters it or starts its turn there.", conc = true, source = SRD),

        // ---------------- Teleportation ----------------
        sp("benign_transposition", "Benign Transposition", 4, C, "1 action", "30 ft", "V, S", "1 minute", "$SOR,$WIZ",
            "Teleport to a space you can see, or swap places with a willing creature. Until the spell ends, when you or a willing creature cast a conjuration spell of 1st level or higher you may swap again as a reaction.", conc = true),
        sp("teleportation_circle", "Teleportation Circle", 5, C, "1 minute", "10 ft", "V, M", "1 round", "bard,$SOR,$WIZ",
            "Open a portal to a permanent teleportation circle whose sigil sequence you know.", source = SRD),
        sp("scatter", "Scatter", 6, C, "1 action", "30 ft", "V", "Instantaneous", "$SOR,$WAR,$WIZ",
            "Up to five creatures you can see teleport to spaces within 120 ft of you; unwilling ones get a WIS save."),
        sp("arcane_gate", "Arcane Gate", 6, C, "1 action", "500 ft", "V, S", "10 minutes", "$SOR,$WAR,$WIZ",
            "Two linked portals within 500 ft; anything entering one exits the other.", conc = true, source = SRD),
        sp("word_of_recall", "Word of Recall", 6, C, "1 action", "5 ft", "V", "Instantaneous", "cleric",
            "You and up to five willing creatures teleport to a sanctuary you designated earlier.", source = SRD),

        // ---------------- Homebrew (original) ----------------
        sp("cinder_step", "Cinder Step", 2, C, "1 bonus action", "Self", "V", "Instantaneous", "$SOR,$WAR,$WIZ",
            "HOMEBREW. Teleport up to 30 ft to a space you can see. Each creature within 5 ft of the space you left makes a DEX save or takes 2d6 fire. +1d6 fire and +10 ft per slot level above 2nd. Misty step that leaves a crater.", source = HB),
        sp("phoenix_gate", "Phoenix Gate", 5, C, "1 action", "Self (30 ft)", "V, S, M", "Instantaneous", "$SOR,$WIZ",
            "HOMEBREW. You and up to four willing creatures within 30 ft teleport up to 1 mile to a place you have seen. The departure area erupts: creatures in a 15 ft radius make a DEX save or take 6d6 fire, half on a success.", source = HB),
        // ---------------- High-level control and utility (SRD) ----------------
        sp("contingency", "Contingency", 6, V, "10 minutes", "Self", "V, S, M", "10 days", WIZ,
            "Store a spell of 5th level or lower that targets you; it takes effect the instant a condition you describe occurs. Only one contingency at a time.", source = SRD),
        sp("forcecage", "Forcecage", 7, V, "1 action", "100 ft", "V, S, M", "1 hour", "bard,$WAR,$WIZ",
            "An invisible cage (20 ft bars or a 10 ft solid box) of force; nothing passes. A creature trying to teleport out must succeed on a CHA save. Cannot be dispelled by dispel magic.", source = SRD),
        sp("maze", "Maze", 8, C, "1 action", "60 ft", "V, S", "10 minutes", WIZ,
            "Banish a creature into a labyrinthine demiplane; as its action it makes a DC 20 INT check to escape. Minotaurs and goristros succeed automatically.", conc = true, source = SRD),
        sp("demiplane", "Demiplane", 8, C, "1 action", "60 ft", "S", "1 hour", "$WAR,$WIZ",
            "A shadowy door opens onto a 30 ft stone room; it can be a new empty demiplane or one you created before. Whatever is inside stays when the spell ends.", source = SRD),
        sp("heart_of_the_star", "Heart of the Star", 9, V, "1 action", "1 mile", "V, S", "Instantaneous", "$SOR,$WIZ",
            "HOMEBREW — the 'nuclear' option. A point you can see collapses into a miniature sun: creatures in a 40 ft radius make a CON save or take 12d6 fire + 12d6 radiant and are blinded for 1 minute, half and not blinded on a success. Objects ignite; you gain one level of exhaustion.", source = HB)
    )
}
