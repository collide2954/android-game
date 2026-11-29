package emberwood

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CharacterClassTest {
    @Test
    fun hasFiveClassesWithTwoUniqueSkillsEach() {
        assertEquals(5, CharacterClass.entries.size)
        val skills = CharacterClass.entries.flatMap { it.skills }
        assertEquals(10, skills.size)
        assertEquals(skills.size, skills.toSet().size)
    }

    @Test
    fun wardenIsTankiestAndRogueCritsMost() {
        val level = 1
        val hp = CharacterClass.entries.associateWith { Stats.of(it, level).maxHp }
        assertEquals(CharacterClass.WARDEN, hp.maxBy { it.value }.key)
        val crit = CharacterClass.entries.associateWith { Stats.of(it, level).critChance }
        assertEquals(CharacterClass.ROGUE, crit.maxBy { it.value }.key)
    }

    @Test
    fun rangedClassesOutrangeMelee() {
        val ranged = listOf(CharacterClass.RANGER, CharacterClass.MYSTIC, CharacterClass.NECROMANCER)
        val melee = listOf(CharacterClass.WARDEN, CharacterClass.ROGUE)
        for (r in ranged) for (m in melee) assertTrue(Stats.of(r, 1).attackRange > Stats.of(m, 1).attackRange * 2)
    }

    @Test
    fun statsGrowWithLevel() {
        for (c in CharacterClass.entries) {
            val low = Stats.of(c, 1)
            val high = Stats.of(c, 10)
            assertTrue(high.maxHp > low.maxHp)
            assertTrue(high.attack > low.attack)
        }
    }

    @Test
    fun equipmentAddsStats() {
        val bare = Stats.of(CharacterClass.RANGER, 3)
        val geared = Stats.of(CharacterClass.RANGER, 3, ItemType.WOLFBANE_EDGE, ItemType.WOLFHIDE_VEST)
        assertEquals(bare.attack + ItemType.WOLFBANE_EDGE.attackBonus, geared.attack)
        assertEquals(bare.armor + ItemType.WOLFHIDE_VEST.armorBonus, geared.armor)
        assertEquals(bare.maxHp + ItemType.WOLFHIDE_VEST.hpBonus, geared.maxHp)
    }
}
