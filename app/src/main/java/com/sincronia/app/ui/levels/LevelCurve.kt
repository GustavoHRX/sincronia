package com.sincronia.app.ui.levels

/**
 * Sprint 8: 100 levels, a prestige every 10. Level N costs `BASE + STEP × N` XP to reach from N−1
 * (request of 12/12: "2 anos vai demorar muito"): level 10 in about 5 days, 100 in about 6 months for a
 * steady user. Pure, tested without Android.
 */
object LevelCurve {
    const val MAX_LEVEL = 100
    const val LEVELS_PER_PRESTIGE = 10
    const val MAX_PRESTIGES = 10
    private const val BASE = 30
    private const val STEP = 3

    /** XP to go from level − 1 to [level]. */
    fun cost(level: Int): Int = BASE + STEP * level

    /** XP needed, from zero, to reach [level]. */
    fun totalFor(level: Int): Int = (1..level.coerceIn(0, MAX_LEVEL)).sumOf(::cost)

    /** Level reached with [xp], ignoring prestiges. */
    fun levelFor(xp: Int): Int {
        var level = 0
        var left = xp
        while (level < MAX_LEVEL && left >= cost(level + 1)) {
            left -= cost(level + 1)
            level++
        }
        return level
    }

    /** Highest level open after [prestiges] prestiges: 10 before the first, 20 after it, and so on. */
    fun cap(prestiges: Int): Int = ((prestiges + 1) * LEVELS_PER_PRESTIGE).coerceAtMost(MAX_LEVEL)

    data class Status(
        val xp: Int,
        val level: Int,
        val prestiges: Int,
        /** XP inside the current level (0 at the start of it). */
        val intoLevel: Int,
        /** XP the next level costs; 0 at the cap or at 100. */
        val levelCost: Int,
    ) {
        /**
         * At 10, 20… 100 with the prestige still to do: the bar stops full and XP keeps being saved.
         * The 10th prestige, at level 100, opens the last theme (Lenda).
         */
        val canPrestige: Boolean get() = level == cap(prestiges) && prestiges < MAX_PRESTIGES
        val atMax: Boolean get() = level == MAX_LEVEL
        val fraction: Float get() = if (levelCost == 0) 1f else intoLevel.toFloat() / levelCost
    }

    /**
     * Where [xp] puts the user after [prestiges] prestiges. The level stops at the cap until the next
     * prestige; the XP beyond it is not lost and counts as soon as the prestige is done.
     */
    fun status(xp: Int, prestiges: Int): Status {
        val level = minOf(levelFor(xp), cap(prestiges))
        val atCap = level == cap(prestiges) || level == MAX_LEVEL
        return Status(
            xp = xp, level = level, prestiges = prestiges,
            intoLevel = if (atCap) 0 else xp - totalFor(level),
            levelCost = if (atCap) 0 else cost(level + 1),
        )
    }
}
