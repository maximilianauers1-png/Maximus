package app.maximus.dnd.domain

/**
 * Additional species and lineages. [SupplementLineages] summarise non-SRD books (Van Richten's Guide,
 * Mordenkainen Presents: Monsters of the Multiverse, Tasha's, Wildemount, Eberron) in our own words and
 * use the flexible origin rule: +2 and +1 (or +1/+1/+1) to any abilities, i.e. 3 points, at most 2 per
 * ability. [HomebrewLineages] are original creations for this app; agree them with your DM first.
 */
private fun t(name: String, text: String) = Trait(name, text)

private val SUP = ContentSource.SUPPLEMENT
private val HB = ContentSource.HOMEBREW
private val COMMON = listOf("Common")
private val DARK60 = t("Darkvision 60 ft", "See in dim light within 60 ft as if it were bright light, and in darkness as if it were dim light.")

object SupplementLineages {
    val all: List<Race> = listOf(
        // ---------------- Gothic lineages (Van Richten's Guide to Ravenloft) ----------------
        Race("hexblood", "Hexblood", "Gothic Lineage", freeAbilityPoints = 3, darkvision = 60,
            languages = COMMON + "Sylvan", source = SUP, creatureType = "Fey",
            innateSpells = listOf(1 to "disguise_self", 1 to "hex"),
            resources = listOf("Hex Magic" to "disguise self 1, hex 1 (long rest; also castable with slots)", "Eerie Token" to "1 (long rest)"),
            traits = listOf(
                t("Fey creature", "Your creature type is Fey, not Humanoid: hold person, charm person and similar Humanoid-only spells cannot target you."),
                DARK60,
                t("Eerie Token", "As a bonus action, pull off a lock of hair, a nail or a tooth and turn it into a token. While it exists you can send a short telepathic message to its holder within 10 miles, or, as an action, see and hear through it for 1 minute. Once per long rest."),
                t("Hex Magic", "Cast disguise self and hex once each without a slot per long rest (and normally with slots). Use INT, WIS or CHA as the spellcasting ability, chosen when you take the lineage."),
                t("Ancestral Legacy", "Optionally keep skill proficiencies and climbing or swimming speed from your previous species.")
            )),
        // ---------------- Tiefling bloodline (Mordenkainen's Tome of Foes) ----------------
        Race("tiefling_mephistopheles", "Tiefling (Mephistopheles)", "Tiefling", freeAbilityPoints = 3, darkvision = 60,
            languages = COMMON + "Infernal", source = SUP,
            innateSpells = listOf(1 to "mage_hand", 3 to "burning_hands", 5 to "flame_blade"),
            innateAbilities = listOf(Ability.CHA),
            resources = listOf("Legacy of Cania" to "burning hands (as 2nd level) 1, flame blade 1 (long rest)"),
            traits = listOf(
                DARK60,
                t("Hellish Resistance", "Resistance to fire damage."),
                t("Legacy of Cania", "Mage hand cantrip; burning hands at 3rd level (cast as a 2nd-level spell) and flame blade at 5th, once each per long rest without a slot. Charisma is the spellcasting ability."),
                t("Ability scores", "Book default +2 CHA / +1 INT. With Tasha's Customizing Your Origin (ask your DM) move them freely, e.g. +2 INT / +1 CON — the app uses the flexible 3 points."),
                t("Feat access", "Qualifies for the tiefling feat Flames of Phlegethos.")
            )),
        Race("dhampir", "Dhampir", "Gothic Lineage", freeAbilityPoints = 3, speed = 35, darkvision = 60,
            languages = COMMON, source = SUP,
            resources = listOf("Vampiric Bite empowerment" to "{PB} (long rest)"),
            traits = listOf(
                DARK60,
                t("Deathless Nature", "You do not need to breathe."),
                t("Spider Climb", "Climbing speed equal to your walking speed; from 3rd level you can move on walls and ceilings with your hands free."),
                t("Vampiric Bite", "Unarmed bite: 1d4 + CON piercing, advantage while you are at half HP or less. On a hit, PB times per long rest, heal the damage dealt or gain that much as a bonus to your next ability check or attack roll.")
            )),
        Race("reborn", "Reborn", "Gothic Lineage", freeAbilityPoints = 3, languages = COMMON, source = SUP,
            resources = listOf("Knowledge from a Past Life" to "{PB} (long rest)"),
            traits = listOf(
                t("Deathless Nature", "Advantage on saves against disease and poison, resistance to poison damage, advantage on death saves, no need to eat, drink or breathe, and a 4-hour inactive rest replaces sleep."),
                t("Knowledge from a Past Life", "After rolling an ability check that uses a skill, add 1d6 to it. PB times per long rest.")
            )),

        // ---------------- Fey and planar elves ----------------
        Race("eladrin", "Eladrin (choose a season)", "Elf", freeAbilityPoints = 3, darkvision = 60,
            skills = listOf(Skill.PERCEPTION), languages = COMMON + "Elvish", source = SUP,
            resources = listOf("Fey Step" to "{PB} (long rest): bonus-action teleport 30 ft"),
            traits = listOf(
                DARK60,
                t("Fey Ancestry", "Advantage on saves against being charmed."),
                t("Trance", "A 4-hour meditative trance gives the benefit of a long rest's sleep."),
                t("Fey Step", "Bonus action: teleport up to 30 ft to an unoccupied space you can see. PB times per long rest."),
                t("Season — Summer (fire)", "Right after a Fey Step, each creature of your choice within 5 ft of your arrival takes fire damage equal to your spellcasting modifier (minimum 1). The strongest teleport-and-burn species for a fire mage."),
                t("Season — Autumn / Winter / Spring", "Autumn: up to two creatures within 10 ft make a WIS save or are charmed for 1 minute. Winter: one creature within 5 ft of where you left makes a WIS save or is frightened until your next turn. Spring: teleport one willing creature within 5 ft instead of yourself.")
            )),
        Race("shadar_kai", "Shadar-kai", "Elf", freeAbilityPoints = 3, darkvision = 60,
            skills = listOf(Skill.PERCEPTION), languages = COMMON + "Elvish", source = SUP,
            resources = listOf("Blessing of the Raven Queen" to "{PB} (long rest): bonus-action teleport 30 ft"),
            traits = listOf(
                DARK60,
                t("Necrotic Shroud", "Resistance to necrotic damage; advantage on saves against being charmed."),
                t("Blessing of the Raven Queen", "Bonus action: teleport up to 30 ft to a space you can see, PB times per long rest. From 3rd level you also gain resistance to all damage until the start of your next turn."),
                t("Trance", "Four hours of trance replace sleep.")
            )),
        Race("astral_elf", "Astral Elf", "Elf", freeAbilityPoints = 3, darkvision = 60,
            skills = listOf(Skill.PERCEPTION), languages = COMMON + "Elvish", source = SUP,
            innateSpells = listOf(1 to "light"),
            resources = listOf("Starlight Step" to "{PB} (long rest): bonus-action teleport 30 ft"),
            traits = listOf(
                t("Astral Fire", "Know dancing lights, light or sacred flame (choose one)."),
                DARK60,
                t("Starlight Step", "Bonus action: teleport up to 30 ft, PB times per long rest."),
                t("Astral Trance", "Four hours of trance; afterwards gain proficiency in one skill and one weapon or tool until your next long rest.")
            )),
        Race("githyanki", "Githyanki", "Gith", freeAbilityPoints = 3, languages = COMMON + "Gith", source = SUP,
            innateSpells = listOf(1 to "mage_hand", 3 to "jump", 5 to "misty_step"),
            resources = listOf("Githyanki Psionics" to "jump 1, misty step 1 (long rest)"),
            traits = listOf(
                t("Astral Knowledge", "After a long rest gain proficiency in one skill and one weapon or tool until the next."),
                t("Githyanki Psionics", "Invisible mage hand; jump from 3rd level and misty step from 5th, each once per long rest without components."),
                t("Psychic Resilience", "Resistance to psychic damage.")
            )),

        // ---------------- Genasi ----------------
        Race("genasi_fire", "Fire Genasi", "Genasi", freeAbilityPoints = 3, darkvision = 60,
            languages = COMMON + "Primordial", source = SUP,
            innateSpells = listOf(1 to "produce_flame", 3 to "burning_hands", 5 to "flame_blade"),
            resources = listOf("Reach to the Blaze" to "burning hands 1, flame blade 1 (long rest)"),
            traits = listOf(
                DARK60,
                t("Fire Resistance", "Resistance to fire damage."),
                t("Reach to the Blaze", "Produce flame cantrip; burning hands from 3rd level and flame blade from 5th, once each per long rest without a slot (or with slots).")
            )),
        Race("genasi_air", "Air Genasi", "Genasi", freeAbilityPoints = 3, speed = 35, darkvision = 60,
            languages = COMMON + "Primordial", source = SUP,
            innateSpells = listOf(1 to "shocking_grasp", 3 to "feather_fall", 5 to "levitate"),
            traits = listOf(
                t("Unending Breath", "You can hold your breath indefinitely."),
                t("Lightning Resistance", "Resistance to lightning damage."),
                t("Mingle with the Wind", "Shocking grasp; feather fall from 3rd and levitate from 5th, once each per long rest.")
            )),
        Race("genasi_earth", "Earth Genasi", "Genasi", freeAbilityPoints = 3, darkvision = 60,
            languages = COMMON + "Primordial", source = SUP,
            innateSpells = listOf(1 to "blade_ward", 5 to "pass_without_trace"),
            traits = listOf(
                t("Earth Walk", "Difficult terrain made of earth or stone costs no extra movement."),
                t("Merge with Stone", "Blade ward as a bonus action PB times per long rest; pass without trace from 5th level once per long rest.")
            )),
        Race("genasi_water", "Water Genasi", "Genasi", freeAbilityPoints = 3, darkvision = 60,
            languages = COMMON + "Primordial", source = SUP,
            innateSpells = listOf(1 to "acid_splash", 3 to "create_or_destroy_water"),
            traits = listOf(
                t("Acid Resistance", "Resistance to acid damage."),
                t("Amphibious", "Breathe air and water; swimming speed equal to your speed."),
                t("Call to the Wave", "Acid splash; create or destroy water from 3rd level and water walk from 5th, once each per long rest.")
            )),

        // ---------------- Fey folk ----------------
        Race("fairy", "Fairy", "Fey Folk", freeAbilityPoints = 3, size = Size.SMALL, languages = COMMON + "Sylvan",
            source = SUP, creatureType = "Fey",
            innateSpells = listOf(1 to "druidcraft", 3 to "faerie_fire", 5 to "enlarge_reduce"),
            traits = listOf(
                t("Flight", "Flying speed equal to your walking speed, not in medium or heavy armour."),
                t("Fairy Magic", "Druidcraft; faerie fire from 3rd and enlarge/reduce from 5th, once each per long rest.")
            )),
        Race("satyr", "Satyr", "Fey Folk", freeAbilityPoints = 3, speed = 35,
            skills = listOf(Skill.PERFORMANCE, Skill.PERSUASION), languages = COMMON + "Sylvan", source = SUP, creatureType = "Fey",
            traits = listOf(
                t("Magic Resistance", "Advantage on saving throws against spells."),
                t("Ram", "Unarmed strike with your horns: 1d6 + STR bludgeoning."),
                t("Mirthful Leaps", "Add 1d8 feet to long and high jumps.")
            )),
        Race("harengon", "Harengon", "Fey Folk", freeAbilityPoints = 3, skills = listOf(Skill.PERCEPTION),
            languages = COMMON + "Sylvan", source = SUP, initiativeProficiency = true,
            resources = listOf("Rabbit Hop" to "{PB} (long rest): bonus-action jump 5 × PB ft without opportunity attacks"),
            traits = listOf(
                t("Hare-Trigger", "Add your proficiency bonus to initiative (applied on the sheet)."),
                t("Lucky Footwork", "Reaction: add 1d4 to a failed DEX save."),
                t("Rabbit Hop", "Bonus action: jump 5 × PB feet without provoking opportunity attacks, PB times per long rest.")
            )),
        Race("firbolg", "Firbolg", "Giant Kin", freeAbilityPoints = 3, languages = COMMON + "Giant", source = SUP,
            innateSpells = listOf(1 to "detect_magic", 1 to "disguise_self"),
            resources = listOf("Hidden Step" to "{PB} (long rest): bonus-action invisibility until your next turn", "Firbolg Magic" to "detect magic 1, disguise self 1 (long rest)"),
            traits = listOf(
                t("Hidden Step", "Bonus action: turn invisible until the start of your next turn or until you attack, deal damage or force a save. PB times per long rest."),
                t("Powerful Build", "Count as one size larger for carrying, pushing and lifting."),
                t("Speech of Beast and Leaf", "Beasts and plants understand the meaning of your words.")
            )),

        // ---------------- Other species ----------------
        Race("tabaxi", "Tabaxi", "Beastfolk", freeAbilityPoints = 3, darkvision = 60,
            skills = listOf(Skill.PERCEPTION, Skill.STEALTH), languages = COMMON, source = SUP,
            traits = listOf(
                t("Feline Agility", "Double your speed for one turn; recharges after a turn in which you move 0 ft."),
                t("Cat's Claws", "Climbing speed equal to walking speed; claws deal 1d6 + STR slashing.")
            )),
        Race("owlin", "Owlin", "Beastfolk", freeAbilityPoints = 3, darkvision = 120,
            skills = listOf(Skill.STEALTH), languages = COMMON, source = SUP,
            traits = listOf(
                t("Flight", "Flying speed equal to your walking speed, not in medium or heavy armour."),
                t("Silent Feathers", "Proficiency in Stealth."),
                t("Darkvision 120 ft", "Superior darkvision.")
            )),
        Race("changeling", "Changeling", "Shapechanger", freeAbilityPoints = 3, extraSkillChoices = 2,
            languages = COMMON, source = SUP,
            traits = listOf(
                t("Shapechanger", "As an action, change your appearance and voice to a Medium or Small humanoid form you have seen."),
                t("Changeling Instincts", "Proficiency in two of Deception, Insight, Intimidation, Performance or Persuasion.")
            )),
        Race("warforged", "Warforged", "Constructed", freeAbilityPoints = 3, extraSkillChoices = 1,
            languages = COMMON, source = SUP, acBonus = 1,
            traits = listOf(
                t("Constructed Resilience", "Advantage against poison, resistance to poison damage, immune to disease, no need to eat, drink, breathe or sleep."),
                t("Integrated Protection", "+1 AC (applied on the sheet); armour takes an hour to don and cannot be removed against your will."),
                t("Sentry's Rest", "Six hours of inactive but conscious rest replace a long rest.")
            )),
        Race("yuan_ti", "Yuan-ti", "Serpentfolk", freeAbilityPoints = 3, darkvision = 60,
            languages = COMMON + "Draconic", source = SUP,
            innateSpells = listOf(1 to "poison_spray", 1 to "animal_friendship", 3 to "suggestion"),
            traits = listOf(
                t("Magic Resistance", "Advantage on saving throws against spells."),
                t("Poison Resilience", "Advantage against being poisoned and resistance to poison damage."),
                t("Serpentine Spellcasting", "Poison spray; animal friendship on snakes at will; suggestion from 3rd level once per long rest.")
            )),
        Race("hobgoblin", "Hobgoblin", "Goblinoid", freeAbilityPoints = 3, darkvision = 60,
            languages = COMMON + "Goblin", source = SUP,
            resources = listOf("Fortune from the Many" to "{PB} (long rest)"),
            traits = listOf(
                t("Fey Gift", "Help action as a bonus action, PB times per long rest, with an extra hospitality, passage or spite rider from 3rd level."),
                t("Fortune from the Many", "After missing an attack or failing a check or save, add +1 per ally within 30 ft (max +3). PB times per long rest.")
            )),
        Race("aarakocra", "Aarakocra", "Beastfolk", freeAbilityPoints = 3, languages = COMMON + "Auran", source = SUP,
            innateSpells = listOf(3 to "gust_of_wind"),
            traits = listOf(
                t("Flight", "Flying speed equal to your walking speed, not in medium or heavy armour."),
                t("Talons", "Unarmed strikes deal 1d6 + STR slashing."),
                t("Wind Caller", "Gust of wind from 3rd level once per long rest.")
            ))
    )
}

/** Original species for this app, built around elemental and spatial magic. */
object HomebrewLineages {
    val all: List<Race> = listOf(
        Race("cinderborn", "Cinderborn", "Homebrew", freeAbilityPoints = 3, darkvision = 60,
            languages = COMMON + "Ignan", source = HB,
            innateSpells = listOf(1 to "create_bonfire", 3 to "burning_hands", 5 to "scorching_ray"),
            resources = listOf("Ashen Stride" to "once per turn, free", "Living Furnace" to "burning hands 1, scorching ray 1 (long rest)"),
            traits = listOf(
                t("Kindled Blood", "Resistance to fire damage; you shed dim light in a 5 ft radius when you choose."),
                t("Ashen Stride", "Whenever you teleport, you may leave a burst of embers where you stood: each creature of your choice within 5 ft of that point takes fire damage equal to your proficiency bonus. Once per turn."),
                t("Living Furnace", "Create bonfire; burning hands from 3rd level and scorching ray from 5th, once each per long rest without a slot, using INT, WIS or CHA."),
                t("DM note", "Homebrew: Ashen Stride roughly matches the Summer Eladrin rider; agree it with your DM.")
            )),
        Race("riftborn", "Riftborn", "Homebrew", freeAbilityPoints = 3, darkvision = 60,
            languages = COMMON + "Deep Speech", source = HB, creatureType = "Humanoid (planar)",
            innateSpells = listOf(3 to "misty_step", 9 to "dimension_door"),
            resources = listOf("Phase Step" to "{PB} (long rest): bonus-action teleport 15 ft", "Rift Magic" to "misty step 1, dimension door 1 (long rest)"),
            traits = listOf(
                t("Phase Step", "Bonus action: teleport up to 15 ft to a space you can see, PB times per long rest."),
                t("Rift Sense", "You feel teleportation within 60 ft and know the origin and destination points."),
                t("Unanchored", "Advantage on saves against being restrained or grappled; escaping a grapple costs you 5 ft of movement instead of an action."),
                t("Rift Magic", "Misty step from 3rd level and dimension door from 9th, once each per long rest without a slot.")
            )),
        Race("starforged", "Starforged", "Homebrew", freeAbilityPoints = 3, darkvision = 60,
            languages = COMMON + "Celestial", source = HB,
            innateSpells = listOf(1 to "light", 5 to "daylight"),
            resources = listOf("Stellar Flare" to "1 (short rest)"),
            traits = listOf(
                t("Fusion Heart", "Resistance to fire and radiant damage."),
                t("Stellar Flare", "Once per short rest, when a spell of yours deals fire damage, one target of it takes extra radiant damage equal to twice your proficiency bonus."),
                t("Sunlit Eyes", "You cannot be blinded by bright light; darkvision 60 ft."),
                t("DM note", "Homebrew built for 'nuclear' fire casters; agree it with your DM.")
            ))
    )
}
