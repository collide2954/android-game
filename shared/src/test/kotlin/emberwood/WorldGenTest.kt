package emberwood

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WorldGenTest {
    private val world = WorldGen.generate(WorldGen.DEFAULT_SEED)
    private val map = world.map

    @Test
    fun isDeterministicForSameSeed() {
        val other = WorldGen.generate(WorldGen.DEFAULT_SEED)
        assertTrue(map.tiles.contentEquals(other.map.tiles))
        assertEquals(world.spawns, other.spawns)
    }

    @Test
    fun differentSeedsProduceDifferentForests() {
        val other = WorldGen.generate(WorldGen.DEFAULT_SEED + 1)
        assertFalse(map.tiles.contentEquals(other.map.tiles))
    }

    @Test
    fun borderIsSolid() {
        for (x in 0 until map.width) {
            assertFalse(map.isWalkable(x, 0))
            assertFalse(map.isWalkable(x, map.height - 1))
        }
        for (y in 0 until map.height) {
            assertFalse(map.isWalkable(0, y))
            assertFalse(map.isWalkable(map.width - 1, y))
        }
    }

    @Test
    fun outOfBoundsIsSolid() {
        assertFalse(map.isWalkable(-1, 5))
        assertFalse(map.isWalkable(5, map.height))
    }

    @Test
    fun playerSpawnIsInsideSafeVillage() {
        val spawn = world.playerSpawn
        assertTrue(map.isWalkable(spawn.x.toInt(), spawn.y.toInt()))
        assertEquals(Zone.VILLAGE, map.zoneAt(spawn))
    }

    @Test
    fun everySpawnAndNpcIsReachableFromVillage() {
        val reachable = map.reachableFrom(world.playerSpawn.x.toInt(), world.playerSpawn.y.toInt())
        for (spawn in world.spawns) {
            assertTrue(reachable[spawn.tileIndex(map)], "unreachable ${spawn.type} at ${spawn.position}")
        }
        for (npc in world.npcs) {
            assertTrue(reachable[map.index(npc.position.x.toInt(), npc.position.y.toInt() + 1)], "npc ${npc.type} blocked")
        }
    }

    @Test
    fun monstersNeverSpawnInVillage() {
        assertTrue(world.spawns.isNotEmpty())
        for (spawn in world.spawns) assertFalse(map.zoneAt(spawn.position) == Zone.VILLAGE)
    }

    @Test
    fun containsEveryMonsterTypeAndOneBoss() {
        assertEquals(MonsterType.entries.toSet(), world.spawns.map { it.type }.toSet())
        assertEquals(1, world.spawns.count { it.type.boss })
    }

    @Test
    fun placesAllNpcsAndLanterns() {
        assertEquals(NpcType.entries.toSet(), world.npcs.map { it.type }.toSet())
        assertTrue(map.lanterns().size >= 6)
    }

    @Test
    fun zonesProgressEastward() {
        assertEquals(Zone.VILLAGE, map.zoneAt(world.playerSpawn))
        val boss = world.spawns.first { it.type.boss }
        assertEquals(Zone.HOLLOW, map.zoneAt(boss.position))
        val skeleton = world.spawns.first { it.type == MonsterType.SKELETON }
        assertEquals(Zone.GRAVEYARD, map.zoneAt(skeleton.position))
    }
}
