package emberwood

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WorldPlayersTest {
    private val world = TestWorlds.world()

    @Test
    fun joiningPlacesPlayerAtSpawnWithFullHealth() {
        val id = world.joinAs(CharacterClass.WARDEN)
        val p = world.player(id)!!
        assertEquals(TestWorlds.spawn, p.position)
        assertEquals(p.stats.maxHp, p.hp)
    }

    @Test
    fun savedPositionIsRestoredWhenWalkable() {
        val id = world.join(CharacterRecord("Ash", CharacterClass.RANGER, x = 12.5, y = 12.5))
        assertEquals(Vec2(12.5, 12.5), world.player(id)!!.position)
    }

    @Test
    fun invalidSavedPositionFallsBackToSpawn() {
        val id = world.join(CharacterRecord("Ash", CharacterClass.RANGER, x = 0.5, y = 0.5))
        assertEquals(TestWorlds.spawn, world.player(id)!!.position)
    }

    @Test
    fun leavingReturnsUpdatedRecord() {
        val id = world.joinAs(CharacterClass.MYSTIC, "Ash")
        world.place(id, Vec2(10.5, 10.5))
        val record = world.leave(id)
        assertEquals("Ash", record.name)
        assertEquals(10.5, record.x)
        assertNull(world.player(id))
    }

    @Test
    fun acceptsMovesWithinSpeedBudget() {
        val id = world.joinAs(CharacterClass.ROGUE)
        world.step(0.5)
        val target = TestWorlds.spawn + Vec2(1.0, 0.0)
        assertTrue(world.submitMove(id, target, Vec2(1.0, 0.0)))
        assertEquals(target, world.player(id)!!.position)
    }

    @Test
    fun rejectsTeleportHacksAndCorrectsClient() {
        val id = world.joinAs(CharacterClass.ROGUE)
        world.step(0.2)
        assertFalse(world.submitMove(id, TestWorlds.spawn + Vec2(10.0, 0.0), Vec2(1.0, 0.0)))
        assertEquals(TestWorlds.spawn, world.player(id)!!.position)
        val events = world.tick(World.TICK)
        assertTrue(events.any { it is WorldEvent.Teleport && it.id == id })
    }

    @Test
    fun rejectsMovesIntoWalls() {
        val id = world.joinAs(CharacterClass.ROGUE)
        world.place(id, Vec2(19.3, 5.5))
        world.step(0.5)
        assertFalse(world.submitMove(id, Vec2(20.5, 5.5), Vec2(1.0, 0.0)))
    }

    @Test
    fun snapshotShowsNearbyEntitiesAndNpcs() {
        val a = world.joinAs(CharacterClass.WARDEN, "Ash")
        val b = world.joinAs(CharacterClass.RANGER, "Bree")
        world.spawnMonster(MonsterType.SLIME, Vec2(12.5, 15.5))
        world.spawnMonster(MonsterType.SLIME, Vec2(38.0, 2.0))
        world.place(b, Vec2(6.5, 15.5))
        val snap = world.snapshot(a)
        val players = snap.entities.filter { it.kind == EntityKind.PLAYER }
        assertEquals(setOf("Ash", "Bree"), players.map { it.name }.toSet())
        assertEquals(1, snap.entities.count { it.kind == EntityKind.MONSTER })
        assertEquals(3, snap.entities.count { it.kind == EntityKind.NPC })
    }

    @Test
    fun selfStateReportsProgress() {
        val id = world.join(CharacterRecord("Ash", CharacterClass.NECROMANCER, level = 3, xp = 10, coins = 7))
        val self = world.selfState(id)
        assertNotNull(self)
        assertEquals(3, self.level)
        assertEquals(Leveling.xpToNext(3), self.xpNext)
        assertEquals(7, self.coins)
        assertEquals(CharacterClass.NECROMANCER.skills, self.skills)
    }
}
