package emberwood

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WorldElevationTest {
    private fun world(): World {
        val g = TestWorlds.generated()
        for (y in 1 until 29) for (x in 20 until 39) g.map.setHeight(x, y, 1)
        g.map[20, 25] = Tile.GRASS
        g.map.setHeight(19, 25, 0)
        g.map[19, 25] = Tile.RAMP
        return World(g, 7)
    }

    @Test
    fun rejectsMovesThatJumpDownCliffs() {
        val w = world()
        val id = w.joinAs(CharacterClass.ROGUE)
        w.place(id, Vec2(20.5, 10.5))
        w.step(0.5)
        assertFalse(w.submitMove(id, Vec2(19.0, 10.5), Vec2(-1.0, 0.0)))
    }

    @Test
    fun acceptsMovesUpRamps() {
        val w = world()
        val id = w.joinAs(CharacterClass.ROGUE)
        w.place(id, Vec2(18.5, 25.5))
        w.step(0.5)
        assertTrue(w.submitMove(id, Vec2(20.5, 25.5), Vec2(1.0, 0.0)))
    }

    @Test
    fun cannotShootThroughAHill() {
        val w = World(TestWorlds.generated().also { g -> for (y in 1 until 29) g.map.setHeight(15, y, 3) }, 7)
        val id = w.joinAs(CharacterClass.RANGER)
        w.place(id, Vec2(12.5, 15.5))
        w.spawnMonster(MonsterType.WOLF, Vec2(17.5, 15.5))
        w.setAttacking(id, true)
        assertTrue(w.step(1.0).none { it is WorldEvent.Hit && it.source == id })
    }

    @Test
    fun monstersIgnorePlayersTheyCannotSee() {
        val w = World(TestWorlds.generated().also { g -> for (y in 1 until 29) g.map.setHeight(15, y, 3) }, 7)
        val id = w.joinAs(CharacterClass.MYSTIC)
        w.place(id, Vec2(13.5, 15.5))
        val m = w.spawnMonster(MonsterType.WOLF, Vec2(17.5, 15.5))
        w.step(1.0)
        assertEquals(null, w.monster(m)!!.targetId)
    }

    @Test
    fun monstersPathAroundCliffsToReachYou() {
        val w = world()
        val id = w.joinAs(CharacterClass.MYSTIC)
        w.place(id, Vec2(17.5, 18.5))
        val m = w.spawnMonster(MonsterType.WOLF, Vec2(22.5, 22.5))
        w.monster(m)!!.targetId
        w.provoke(m, id)
        w.step(8.0)
        assertTrue(w.player(id)!!.hp < w.player(id)!!.stats.maxHp)
        assertTrue(w.monster(m)!!.position.x < 20.0)
    }
}
