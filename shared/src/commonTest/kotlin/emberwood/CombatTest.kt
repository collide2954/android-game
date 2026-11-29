package emberwood

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CombatTest {
    private val world = TestWorlds.world()

    @Test
    fun damageFormulaRespectsArmorCritAndFloor() {
        assertEquals(10, Combat.damage(attack = 10, armor = 0, multiplier = 1.0, crit = false, variance = 1.0))
        assertTrue(Combat.damage(10, 10, 1.0, false, 1.0) < 10)
        assertTrue(Combat.damage(10, 0, 1.0, true, 1.0) > 10)
        assertEquals(1, Combat.damage(1, 500, 1.0, false, 1.0))
    }

    @Test
    fun attackingHitsMonsterInRangeOncePerCooldown() {
        val id = world.joinAs(CharacterClass.WARDEN)
        world.place(id, Vec2(10.5, 15.5))
        val m = world.spawnMonster(MonsterType.WOLF, Vec2(11.5, 15.5))
        world.setAttacking(id, true)
        val hits = world.step(0.5).filterIsInstance<WorldEvent.Hit>().filter { it.source == id }
        assertEquals(1, hits.size)
        assertTrue(world.monster(m)!!.hp < MonsterType.WOLF.maxHp)
    }

    @Test
    fun attacksNothingWhenOutOfRange() {
        val id = world.joinAs(CharacterClass.WARDEN)
        world.place(id, Vec2(10.5, 15.5))
        world.spawnMonster(MonsterType.SLIME, Vec2(20.5, 25.5))
        world.setAttacking(id, true)
        assertTrue(world.step(1.0).none { it is WorldEvent.Hit && it.source == id })
    }

    @Test
    fun autoTargetsNearestMonster() {
        val id = world.joinAs(CharacterClass.RANGER)
        world.place(id, Vec2(10.5, 15.5))
        val far = world.spawnMonster(MonsterType.WOLF, Vec2(15.5, 15.5))
        val near = world.spawnMonster(MonsterType.WOLF, Vec2(12.5, 15.5))
        world.setAttacking(id, true)
        val hit = world.step(0.2).filterIsInstance<WorldEvent.Hit>().first { it.source == id }
        assertEquals(near, hit.target)
        assertTrue(far != hit.target)
        assertEquals(HitStyle.ARROW, hit.style)
    }

    @Test
    fun killingMonsterGrantsXpDropsCoinsAndRespawns() {
        val id = world.joinAs(CharacterClass.ROGUE)
        world.place(id, Vec2(10.5, 15.5))
        val m = world.spawnMonster(MonsterType.SLIME, Vec2(11.4, 15.5))
        world.setAttacking(id, true)
        val events = world.step(8.0)
        assertTrue(events.any { it is WorldEvent.Died && it.id == m })
        assertTrue(world.player(id)!!.record.xp > 0)
        assertTrue(world.player(id)!!.record.coins > 0 || world.loot().isNotEmpty())
        world.setAttacking(id, false)
        world.place(id, Vec2(30.5, 25.5))
        world.step(MonsterType.SLIME.respawnSeconds + 1)
        assertTrue(world.monster(m)!!.alive)
    }

    @Test
    fun walkingOverLootPicksItUp() {
        val id = world.joinAs(CharacterClass.ROGUE)
        world.dropLoot(null, 25, Vec2(12.5, 15.5))
        world.place(id, Vec2(12.4, 15.5))
        world.step(0.1)
        assertEquals(25, world.player(id)!!.record.coins)
        assertTrue(world.loot().isEmpty())
    }

    @Test
    fun monsterChasesAndHurtsPlayerInWilds() {
        val id = world.joinAs(CharacterClass.MYSTIC)
        world.place(id, Vec2(15.5, 15.5))
        world.spawnMonster(MonsterType.WOLF, Vec2(19.5, 15.5))
        world.step(4.0)
        assertTrue(world.player(id)!!.hp < world.player(id)!!.stats.maxHp)
    }

    @Test
    fun monstersNeverEnterTheVillage() {
        val id = world.joinAs(CharacterClass.MYSTIC)
        world.place(id, Vec2(5.5, 15.5))
        val m = world.spawnMonster(MonsterType.WOLF, Vec2(9.5, 15.5))
        world.step(5.0)
        assertEquals(world.player(id)!!.stats.maxHp, world.player(id)!!.hp)
        assertTrue(world.monster(m)!!.position.x >= 8.0)
    }

    @Test
    fun deadPlayersRespawnInVillageWithFullHealth() {
        val id = world.joinAs(CharacterClass.MYSTIC)
        world.place(id, Vec2(15.5, 15.5))
        world.damagePlayer(id, 10_000)
        val p = world.player(id)!!
        assertTrue(p.dead)
        assertFalse(world.submitMove(id, Vec2(15.6, 15.5), Vec2(1.0, 0.0)))
        val events = world.step(World.RESPAWN_SECONDS + 0.5)
        assertFalse(p.dead)
        assertEquals(p.stats.maxHp, p.hp)
        assertEquals(TestWorlds.spawn, p.position)
        assertTrue(events.any { it is WorldEvent.Teleport && it.id == id })
    }

    @Test
    fun everyoneWhoFoughtSharesXp() {
        val a = world.joinAs(CharacterClass.WARDEN, "Ash")
        val b = world.joinAs(CharacterClass.RANGER, "Bree")
        world.place(a, Vec2(10.5, 15.5))
        world.place(b, Vec2(13.5, 15.5))
        world.spawnMonster(MonsterType.SLIME, Vec2(11.4, 15.5))
        world.setAttacking(a, true)
        world.setAttacking(b, true)
        world.step(6.0)
        assertTrue(world.player(a)!!.record.xp > 0)
        assertTrue(world.player(b)!!.record.xp > 0)
    }

    @Test
    fun levelingUpRestoresHealthAndAnnounces() {
        val id = world.joinAs(CharacterClass.WARDEN)
        world.place(id, Vec2(10.5, 15.5))
        world.damagePlayer(id, 20)
        val events = world.grantXp(id, Leveling.xpToNext(1))
        assertEquals(2, world.player(id)!!.record.level)
        assertEquals(world.player(id)!!.stats.maxHp, world.player(id)!!.hp)
        assertTrue(events.any { it is WorldEvent.LevelUp && it.id == id && it.level == 2 })
    }

    @Test
    fun villageRegeneratesHealthQuickly() {
        val id = world.joinAs(CharacterClass.WARDEN)
        world.damagePlayer(id, 50)
        world.step(3.0)
        assertEquals(world.player(id)!!.stats.maxHp, world.player(id)!!.hp)
    }
}
