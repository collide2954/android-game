package emberwood

import kotlin.test.Test
import kotlin.test.assertTrue

class BossTest {
    @Test
    fun wraithUnleashesNovaOnNearbyPlayers() {
        val world = TestWorlds.world()
        val id = world.joinAs(CharacterClass.WARDEN, level = 15)
        world.place(id, Vec2(20.5, 20.5))
        world.spawnMonster(MonsterType.HOLLOW_WRAITH, Vec2(22.0, 20.5))
        val events = world.step(World.NOVA_INTERVAL + 1.0)
        assertTrue(events.any { it is WorldEvent.Nova })
    }
}
