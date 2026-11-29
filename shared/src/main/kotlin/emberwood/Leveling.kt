package emberwood

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object Leveling {
    const val MAX_LEVEL = 20

    data class Result(val level: Int, val xp: Int, val levelsGained: Int)

    fun xpToNext(level: Int): Int = 40 + 20 * level * level

    fun addXp(level: Int, xp: Int, gained: Int): Result {
        if (level >= MAX_LEVEL) return Result(MAX_LEVEL, 0, 0)
        var l = level
        var x = xp + gained
        var levels = 0
        while (l < MAX_LEVEL && x >= xpToNext(l)) {
            x -= xpToNext(l)
            l++
            levels++
        }
        if (l >= MAX_LEVEL) x = 0
        return Result(l, x, levels)
    }

    fun xpReward(type: MonsterType, playerLevel: Int): Int {
        val diff = playerLevel - type.level
        val factor = when {
            diff > 2 -> max(0.1, 1.0 - 0.2 * (diff - 2))
            diff < 0 -> 1.0 + 0.1 * min(-diff, 5)
            else -> 1.0
        }
        return max(1, (type.xp * factor).roundToInt())
    }
}

object NameRules {
    private val pattern = Regex("^[A-Za-z0-9]+( [A-Za-z0-9]+)*$")

    fun normalize(name: String) = name.trim()

    fun problem(name: String): String? {
        val n = normalize(name)
        if (n.length !in 3..16) return "Name must be 3-16 characters"
        if (!pattern.matches(n)) return "Use letters, numbers and single spaces"
        return null
    }
}
