package app.maximus.dnd.domain

/**
 * The dice tray: a pool of standard dice the player taps together (2d6 + 1d8 + 1d20 …), a flat
 * modifier and, when exactly one d20 is in the pool, advantage or disadvantage.
 */
object DiceTray {
    val SIDES = listOf(4, 6, 8, 10, 12, 20, 100)

    /** Dice expression for the pool, e.g. "2d6+1d8+2d20kh1+3"; empty when the pool is empty. */
    fun expression(counts: Map<Int, Int>, modifier: Int, advantage: Int): String {
        val parts = SIDES.mapNotNull { s ->
            val n = counts[s] ?: 0
            when {
                n <= 0 -> null
                s == 20 && n == 1 && advantage > 0 -> "2d20kh1"
                s == 20 && n == 1 && advantage < 0 -> "2d20kl1"
                else -> "${n}d$s"
            }
        }
        if (parts.isEmpty()) return ""
        val mod = when { modifier > 0 -> "+$modifier"; modifier < 0 -> "$modifier"; else -> "" }
        return parts.joinToString("+") + mod
    }

    /** Readable label without advantage notation, e.g. "2d6 + 1d8 + 1d20 + 3". */
    fun label(counts: Map<Int, Int>, modifier: Int): String {
        val parts = SIDES.filter { (counts[it] ?: 0) > 0 }.map { "${counts[it]}d$it" }
        if (parts.isEmpty()) return ""
        return parts.joinToString(" + ") + when { modifier > 0 -> " + $modifier"; modifier < 0 -> " − ${-modifier}"; else -> "" }
    }

    fun add(counts: Map<Int, Int>, sides: Int, delta: Int): Map<Int, Int> {
        val n = ((counts[sides] ?: 0) + delta).coerceIn(0, 99)
        return if (n == 0) counts - sides else counts + (sides to n)
    }
}
