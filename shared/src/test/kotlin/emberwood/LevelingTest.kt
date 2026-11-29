package emberwood

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LevelingTest {
    @Test
    fun xpRequirementGrows() {
        for (level in 1 until Leveling.MAX_LEVEL - 1) {
            assertTrue(Leveling.xpToNext(level + 1) > Leveling.xpToNext(level))
        }
    }

    @Test
    fun gainingXpLevelsUpAndCarriesRemainder() {
        val need = Leveling.xpToNext(1)
        val result = Leveling.addXp(level = 1, xp = 0, gained = need + 5)
        assertEquals(2, result.level)
        assertEquals(5, result.xp)
        assertEquals(1, result.levelsGained)
    }

    @Test
    fun canGainSeveralLevelsAtOnce() {
        val result = Leveling.addXp(1, 0, Leveling.xpToNext(1) + Leveling.xpToNext(2) + Leveling.xpToNext(3))
        assertEquals(4, result.level)
        assertEquals(3, result.levelsGained)
    }

    @Test
    fun stopsAtMaxLevel() {
        val result = Leveling.addXp(Leveling.MAX_LEVEL, 0, 1_000_000)
        assertEquals(Leveling.MAX_LEVEL, result.level)
        assertEquals(0, result.xp)
        assertEquals(0, result.levelsGained)
    }

    @Test
    fun highLevelPlayersEarnLessFromWeakMonsters() {
        assertTrue(Leveling.xpReward(MonsterType.SLIME, playerLevel = 10) < Leveling.xpReward(MonsterType.SLIME, playerLevel = 1))
        assertTrue(Leveling.xpReward(MonsterType.SLIME, playerLevel = 20) >= 1)
    }
}
