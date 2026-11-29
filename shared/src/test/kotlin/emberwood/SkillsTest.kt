package emberwood

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SkillsTest {
    private val world = TestWorlds.world()

    private fun hero(cls: CharacterClass, at: Vec2 = Vec2(15.5, 15.5)): Int {
        val id = world.joinAs(cls)
        world.place(id, at)
        world.face(id, Vec2(1.0, 0.0))
        return id
    }

    @Test
    fun skillsGoOnCooldown() {
        val id = hero(CharacterClass.MYSTIC)
        assertTrue(world.cast(id, 0))
        assertFalse(world.cast(id, 0))
        world.step(SkillType.MEND.cooldown + 0.1)
        assertTrue(world.cast(id, 0))
    }

    @Test
    fun targetedSkillsNeedATarget() {
        val id = hero(CharacterClass.MYSTIC)
        assertFalse(world.cast(id, 1))
        assertEquals(0.0, world.selfState(id)!!.cooldowns[1])
    }

    @Test
    fun shieldBashStunsTarget() {
        val id = hero(CharacterClass.WARDEN)
        val m = world.spawnMonster(MonsterType.WOLF, Vec2(16.7, 15.5))
        assertTrue(world.cast(id, 0))
        assertTrue(world.monster(m)!!.stunned)
        val events = world.step(1.0)
        assertTrue(events.none { it is WorldEvent.Hit && it.source == m })
    }

    @Test
    fun bulwarkHalvesDamageAndTaunts() {
        val warden = hero(CharacterClass.WARDEN)
        val mystic = hero(CharacterClass.MYSTIC, Vec2(17.5, 17.5))
        val m = world.spawnMonster(MonsterType.WOLF, Vec2(18.5, 17.5))
        world.step(0.5)
        assertTrue(world.cast(warden, 1))
        assertEquals(warden, world.monster(m)!!.targetId)
        val before = world.player(warden)!!.hp
        world.damagePlayer(warden, 40)
        assertEquals(before - 20, world.player(warden)!!.hp)
        assertTrue(world.player(mystic)!!.hp > 0)
    }

    @Test
    fun volleyHitsEveryFoeAhead() {
        val id = hero(CharacterClass.RANGER)
        val a = world.spawnMonster(MonsterType.WOLF, Vec2(19.5, 15.5))
        val b = world.spawnMonster(MonsterType.WOLF, Vec2(20.5, 16.5))
        val behind = world.spawnMonster(MonsterType.WOLF, Vec2(11.5, 15.5))
        assertTrue(world.cast(id, 0))
        val targets = world.tick(World.TICK).filterIsInstance<WorldEvent.Hit>().filter { it.source == id }.map { it.target }.toSet()
        assertTrue(a in targets && b in targets)
        assertFalse(behind in targets)
    }

    @Test
    fun rollDashesAndGrantsInvulnerability() {
        val id = hero(CharacterClass.RANGER)
        assertTrue(world.cast(id, 1))
        val p = world.player(id)!!
        assertTrue(p.position.x > 18.0)
        val hp = p.hp
        world.damagePlayer(id, 30)
        assertEquals(hp, p.hp)
        assertTrue(world.tick(World.TICK).any { it is WorldEvent.Teleport && it.id == id })
    }

    @Test
    fun mendHealsNearbyAlliesOnly() {
        val mystic = hero(CharacterClass.MYSTIC)
        val near = hero(CharacterClass.WARDEN, Vec2(17.5, 15.5))
        val far = hero(CharacterClass.WARDEN, Vec2(30.5, 15.5))
        world.damagePlayer(near, 40)
        world.damagePlayer(far, 40)
        world.cast(mystic, 0)
        assertEquals(world.player(near)!!.stats.maxHp, world.player(near)!!.hp)
        assertTrue(world.player(far)!!.hp < world.player(far)!!.stats.maxHp)
    }

    @Test
    fun smiteHitsHard() {
        val id = hero(CharacterClass.MYSTIC)
        val m = world.spawnMonster(MonsterType.WOLF, Vec2(19.5, 15.5))
        assertTrue(world.cast(id, 1))
        assertTrue(world.monster(m)!!.hp < MonsterType.WOLF.maxHp)
    }

    @Test
    fun shadowstepBlinksBehindTarget() {
        val id = hero(CharacterClass.ROGUE)
        val m = world.spawnMonster(MonsterType.WOLF, Vec2(20.5, 15.5))
        assertTrue(world.cast(id, 0))
        assertTrue(world.player(id)!!.position.x > 20.5)
        assertTrue(world.monster(m)!!.hp < MonsterType.WOLF.maxHp)
    }

    @Test
    fun poisonBladeDealsDamageOverTime() {
        val id = hero(CharacterClass.ROGUE)
        val m = world.spawnMonster(MonsterType.SKELETON, Vec2(16.6, 15.5))
        assertTrue(world.cast(id, 1))
        val afterHit = world.monster(m)!!.hp
        world.step(2.1)
        assertTrue(world.monster(m)!!.hp < afterHit)
        assertTrue(world.monster(m)!!.poisoned)
    }

    @Test
    fun soulDrainHealsCaster() {
        val id = hero(CharacterClass.NECROMANCER)
        world.damagePlayer(id, 30)
        val hurt = world.player(id)!!.hp
        world.spawnMonster(MonsterType.SKELETON, Vec2(19.5, 15.5))
        assertTrue(world.cast(id, 0))
        assertTrue(world.player(id)!!.hp > hurt)
    }

    @Test
    fun witherRotsAllFoesAroundTarget() {
        val id = hero(CharacterClass.NECROMANCER)
        val a = world.spawnMonster(MonsterType.SKELETON, Vec2(19.5, 15.5))
        val b = world.spawnMonster(MonsterType.SKELETON, Vec2(20.5, 16.5))
        assertTrue(world.cast(id, 1))
        world.step(2.1)
        assertTrue(world.monster(a)!!.hp < MonsterType.SKELETON.maxHp)
        assertTrue(world.monster(b)!!.hp < MonsterType.SKELETON.maxHp)
    }

    @Test
    fun deadPlayersCannotCast() {
        val id = hero(CharacterClass.MYSTIC)
        world.damagePlayer(id, 10_000)
        assertFalse(world.cast(id, 0))
    }
}
