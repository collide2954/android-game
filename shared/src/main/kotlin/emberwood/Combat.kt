package emberwood

import kotlin.math.max
import kotlin.math.roundToInt

object Combat {
    const val CRIT_MULTIPLIER = 1.75
    const val HIGH_GROUND_BONUS = 1.15

    fun elevationMultiplier(attackerLevel: Int, targetLevel: Int): Double =
        if (attackerLevel > targetLevel) HIGH_GROUND_BONUS else 1.0

    fun damage(attack: Int, armor: Int, multiplier: Double, crit: Boolean, variance: Double): Int {
        val raw = attack * multiplier * variance * (if (crit) CRIT_MULTIPLIER else 1.0) * 100.0 / (100.0 + armor * 5.0)
        return max(1, raw.roundToInt())
    }

    fun styleOf(cls: CharacterClass): HitStyle = when (cls) {
        CharacterClass.WARDEN, CharacterClass.ROGUE -> HitStyle.MELEE
        CharacterClass.RANGER -> HitStyle.ARROW
        CharacterClass.MYSTIC -> HitStyle.MAGIC
        CharacterClass.NECROMANCER -> HitStyle.SHADOW
    }
}
